package com.service.product.product.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.service.product.common.error.BusinessException;
import com.service.product.common.error.ErrorCode;
import com.service.product.common.i18n.MessageConfig;
import com.service.product.common.paging.PageResponse;
import com.service.product.config.security.JsonAuthenticationEntryPoint;
import com.service.product.config.security.JwtAuthenticationFilter;
import com.service.product.config.security.JwtTokenVerifier;
import com.service.product.config.security.SecurityConfig;
import com.service.product.config.security.TokenBlacklistChecker;
import com.service.product.product.api.response.ProductResponse;
import com.service.product.product.application.ProductService;

/** Contract HTTP của ProductController: 200/201/400/401/403/404 kèm ErrorResponse i18n. */
@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JsonAuthenticationEntryPoint.class, MessageConfig.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173")
class ProductControllerTest {

    private static final String VALID_BODY = """
            {"proName":"Áo thun","proPrice":150000,"proStock":10,"proDes":"Cotton","categoryId":1}
            """;

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private JwtTokenVerifier tokenVerifier;
    @MockitoBean
    private TokenBlacklistChecker blacklistChecker;
    /** ProductApplication khai báo bean migrate cột ảnh cần JdbcTemplate */
    @MockitoBean
    private JdbcTemplate jdbcTemplate;

    private String loginAs(String role) {
        when(tokenVerifier.verify("token-" + role))
                .thenReturn(new JwtTokenVerifier.AuthUser(20L, "u-" + role, List.of(role), "jti-" + role));
        return "Bearer token-" + role;
    }

    @Test
    void search_public_tra200() throws Exception {
        when(productService.search(any())).thenReturn(new PageResponse<>(0, 1, 20, 0, List.of()));

        mockMvc.perform(get("/api/v1/product").param("keyword", "áo").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void getById_khongTonTai_tra404() throws Exception {
        when(productService.getById(9L)).thenThrow(new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

        mockMvc.perform(get("/api/v1/product/9").header("Accept-Language", "vi"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PRODUCT_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy sản phẩm"));
    }

    @Test
    void getMine_khongDangNhap_tra401() throws Exception {
        mockMvc.perform(get("/api/v1/product/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void create_seller_tra201VaLocation() throws Exception {
        when(productService.create(eq(20L), any())).thenReturn(ProductResponse.builder().id(77L).build());

        mockMvc.perform(post("/api/v1/product").header("Authorization", loginAs("SELLER_VENDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/product/77"));
    }

    @Test
    void create_userThuong_tra403() throws Exception {
        mockMvc.perform(post("/api/v1/product").header("Authorization", loginAs("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void create_thieuTruong_tra400KemFieldsTiengAnh() throws Exception {
        mockMvc.perform(post("/api/v1/product").header("Authorization", loginAs("SELLER_VENDOR"))
                        .header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"proPrice\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fields.proName").value("Must not be blank"))
                .andExpect(jsonPath("$.fields.proPrice").value("Must not be negative"));
    }

    @Test
    void create_bodySaiDinhDang_tra400Malformed() throws Exception {
        mockMvc.perform(post("/api/v1/product").header("Authorization", loginAs("SELLER_VENDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }
}
