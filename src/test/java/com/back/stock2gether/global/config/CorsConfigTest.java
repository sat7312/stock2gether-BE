package com.back.stock2gether.global.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    @Test
    @DisplayName("설정된 프론트 Origin만 credential CORS 요청을 허용한다")
    void corsConfiguration_allowsConfiguredOriginsOnly() {
        CorsProperties properties = new CorsProperties();
        UrlBasedCorsConfigurationSource source =
                new CorsConfig(properties).corsConfigurationSource();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/users/login");

        CorsConfiguration configuration = source.getCorsConfiguration(request);

        assertThat(configuration).isNotNull();
        assertThat(configuration.checkOrigin("http://localhost:3000"))
                .isEqualTo("http://localhost:3000");
        assertThat(configuration.checkOrigin("https://untrusted.example")).isNull();
        assertThat(configuration.getAllowCredentials()).isTrue();
        assertThat(configuration.getMaxAge()).isEqualTo(3600L);
    }
}
