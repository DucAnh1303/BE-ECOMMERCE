package com.service.order.order.api;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.service.order.common.error.ErrorResponse;
import com.service.order.common.paging.PageQuery;
import com.service.order.common.paging.PageResponse;
import com.service.order.common.web.Caller;
import com.service.order.order.api.request.OrderCreateRequest;
import com.service.order.order.api.request.PaymentConfirmRequest;
import com.service.order.order.api.request.PaymentRequest;
import com.service.order.order.api.response.OrderResponse;
import com.service.order.order.application.OrderService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * API đơn hàng. Mọi endpoint cần đăng nhập; danh tính lấy từ header {@code X-User-*}
 * đã được verify. Đơn của người khác trả 404 (không lộ là đơn tồn tại), trừ ADMIN.
 */
@RestController
@RequestMapping("/api/v1/order")
@RequiredArgsConstructor
@Tag(name = "Order")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "Chưa đăng nhập / token hết hạn",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
public class OrderController {

    private final OrderService orderService;

    /**
     * POST /api/v1/order — user (không phải SELLER_VENDOR) tạo đơn, khởi động saga.
     * Trả 201 + Location; đơn ở trạng thái PENDING, theo dõi tiếp qua GET /{orderId} hoặc WebSocket.
     */
    @PostMapping
    @Operation(summary = "Tạo đơn hàng (khởi động saga giữ hàng)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Đã tạo đơn PENDING"),
            @ApiResponse(responseCode = "403", description = "ORDER_SELLER_NOT_ALLOWED",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "429", description = "RATE_LIMIT_EXCEEDED",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> create(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Parameter(hidden = true) @RequestHeader("X-User-Name") String userName,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody OrderCreateRequest request) {
        OrderResponse body = orderService.createOrder(Caller.of(userId, userName, roles), request);
        return ResponseEntity.created(URI.create("/api/v1/order/" + body.getOrderId())).body(body);
    }

    /**
     * GET /api/v1/order/me?page=&size=&sort= — đơn của người gọi, mới nhất trước.
     * sort: createTime | totalAmount, kèm ,asc|desc.
     */
    @GetMapping("/me")
    @Operation(summary = "Danh sách đơn của tôi (phân trang)")
    public ResponseEntity<PageResponse<OrderResponse>> getMine(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Valid PageQuery query) {
        return ResponseEntity.ok(orderService.getMyOrders(userId, query));
    }

    /** GET /api/v1/order/{orderId} — chủ đơn hoặc ADMIN. */
    @GetMapping("/{orderId}")
    @Operation(summary = "Chi tiết đơn hàng")
    @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND (kể cả đơn của người khác)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<OrderResponse> getById(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getOrderById(Caller.of(userId, null, roles), orderId));
    }

    /** POST /api/v1/order/{orderId}/pay — chủ đơn thanh toán đơn đã giữ hàng (STOCK_RESERVED). */
    @PostMapping("/{orderId}/pay")
    @Operation(summary = "Thanh toán đơn hàng")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "ORDER_EXPIRED / ORDER_INVALID_STATUS / ORDER_RESERVATION_PENDING",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> pay(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long orderId,
            @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.ok(orderService.payOrder(orderId, userId, request));
    }

    /**
     * POST /api/v1/order/{orderId}/confirm-payment — cổng thanh toán (webhook/IPN) hoặc admin xác nhận.
     * Lưu ý: chưa verify chữ ký webhook (lỗ hổng đã biết, xem security.md).
     */
    @PostMapping("/{orderId}/confirm-payment")
    @Operation(summary = "Xác nhận kết quả thanh toán (webhook / admin)")
    @ApiResponse(responseCode = "409", description = "ORDER_EXPIRED / ORDER_INVALID_STATUS",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<OrderResponse> confirmPayment(
            @PathVariable Long orderId,
            @Valid @RequestBody PaymentConfirmRequest request) {
        return ResponseEntity.ok(orderService.confirmPayment(orderId, request));
    }

    /** POST /api/v1/order/{orderId}/cancel — chủ đơn huỷ đơn chưa hoàn tất; product hoàn kho qua saga. */
    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Huỷ đơn hàng")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "ORDER_ALREADY_COMPLETED",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> cancel(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.cancelOrder(orderId, userId));
    }
}
