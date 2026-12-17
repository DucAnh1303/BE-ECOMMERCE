package com.service.order.order.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.service.order.common.error.BusinessException;
import com.service.order.common.error.ErrorCode;
import com.service.order.common.i18n.MessageConfig;
import com.service.order.config.SecurityConfig;
import com.service.order.config.jwt.JsonAuthenticationEntryPoint;
import com.service.order.config.jwt.JwtAuthenticationFilter;
import com.service.order.config.jwt.JwtTokenVerifier;
import com.service.order.config.jwt.TokenBlacklistChecker;
import com.service.order.order.api.response.OrderResponse;
import com.service.order.order.application.OrderService;

/** Contract HTTP của OrderController: 201/400/401/403/404 kèm ErrorResponse i18n. */
@WebMvcTest(OrderController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JsonAuthenticationEntryPoint.class, MessageConfig.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173")
class OrderControllerTest {

    private static final String TOKEN = "Bearer test-token";
    private static final String VALID_BODY = """
            {"shippingAddress":"1 Lê Lợi","items":[{"productId":1,"productName":"Áo","quantity":2,"unitPrice":1000}]}
            """;

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private JwtTokenVerifier tokenVerifier;
    @MockitoBean
    private TokenBlacklistChecker blacklistChecker;

    @BeforeEach
    void authenticate() {
        when(tokenVerifier.verify("test-token"))
                .thenReturn(new JwtTokenVerifier.AuthUser(10L, "buyer", List.of("USER"), "jti-1"));
    }

    @Test
    void create_hopLe_tra201VaLocation() throws Exception {
        when(orderService.createOrder(any(), any())).thenReturn(OrderResponse.builder().orderId(55L).build());

        mockMvc.perform(post("/api/v1/order").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/order/55"))
                .andExpect(jsonPath("$.orderId").value(55));
    }

    @Test
    void create_thieuDuLieu_tra400KemFieldsTiengViet() throws Exception {
        mockMvc.perform(post("/api/v1/order").header("Authorization", TOKEN).header("Accept-Language", "vi")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fields.shippingAddress").value("Không được để trống"))
                .andExpect(jsonPath("$.fields.items").exists());
    }

    @Test
    void create_khongCoToken_tra401() throws Exception {
        mockMvc.perform(post("/api/v1/order").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void create_tokenBiThuHoi_tra401TokenRevoked() throws Exception {
        when(blacklistChecker.isRevoked("jti-1")).thenReturn(true);

        mockMvc.perform(post("/api/v1/order").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("TOKEN_REVOKED"));
    }

    @Test
    void create_nguoiBan_tra403() throws Exception {
        when(orderService.createOrder(any(), any()))
                .thenThrow(new BusinessException(ErrorCode.ORDER_SELLER_NOT_ALLOWED));

        mockMvc.perform(post("/api/v1/order").header("Authorization", TOKEN).header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ORDER_SELLER_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value("Seller accounts cannot place orders"));
    }

    @Test
    void getById_donNguoiKhac_tra404() throws Exception {
        when(orderService.getOrderById(any(), eq(7L))).thenThrow(new BusinessException(ErrorCode.ORDER_NOT_FOUND));

        mockMvc.perform(get("/api/v1/order/7").header("Authorization", TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ORDER_NOT_FOUND"));
    }

    @Test
    void getMine_sortKhongHopLe_tra400() throws Exception {
        when(orderService.getMyOrders(eq(10L), any()))
                .thenThrow(BusinessException.withArgs(ErrorCode.INVALID_SORT, "password,asc"));

        mockMvc.perform(get("/api/v1/order/me").param("sort", "password,asc").header("Authorization", TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_SORT"));
    }
}
