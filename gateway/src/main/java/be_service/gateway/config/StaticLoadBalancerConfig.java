package be_service.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class StaticLoadBalancerConfig {

    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setExposedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // 1. Auth & User routes (/api/v1/auth/**, /api/v1/user/**)
                .route("auth-service", r -> r
                        .path("/api/v1/auth", "/api/v1/auth/**", "/api/v1/user", "/api/v1/user/**")
                        .filters(f -> f.removeRequestHeader("Origin"))
                        .uri("lb://AUTH-SERVICE"))

                // 2. Product routes (/api/v1/product, /api/v1/product/{id}, /api/v1/product/categories...)
                .route("product-service", r -> r
                        .path("/api/v1/product", "/api/v1/product/**")
                        .filters(f -> f.removeRequestHeader("Origin"))
                        .uri("lb://PRODUCT-SERVICE"))

                // 3. Order routes (/api/v1/order/create, /api/v1/order/{id}, /api/v1/order/my-orders...)
                .route("order-service", r -> r
                        .path("/api/v1/order", "/api/v1/order/**")
                        .filters(f -> f.removeRequestHeader("Origin"))
                        .uri("lb://ORDER-SERVICE"))

                // 4. Notice WebSocket (ws://gateway:8080/ws/notice, SockJS: /ws/notice/sockjs/**)
                .route("notice-service-ws", r -> r
                        .path("/ws/notice", "/ws/notice/**")
                        .uri("lb://NOTICE-SERVICE"))
                .build();
    }
}
