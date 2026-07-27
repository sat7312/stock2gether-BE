package com.back.stock2gether.global.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenCookieManagerTest {

    private final RefreshTokenCookieManager cookieManager =
            new RefreshTokenCookieManager(604800);

    @Test
    @DisplayName("Refresh Token 쿠키를 보안 속성과 JWT 만료시간으로 발급한다")
    void addRefreshTokenCookie_setsSecurityAttributesAndMaxAge() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookieManager.addRefreshTokenCookie(response, "refresh-token");

        Cookie cookie = response.getCookie(RefreshTokenCookieManager.COOKIE_NAME);
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isEqualTo("refresh-token");
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getDomain()).isEqualTo("localhost");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
        assertThat(cookie.getMaxAge()).isEqualTo(604800);
    }

    @Test
    @DisplayName("Refresh Token 삭제 쿠키에도 동일한 보안 속성을 유지한다")
    void deleteRefreshTokenCookie_preservesAttributesAndExpiresImmediately() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookieManager.deleteRefreshTokenCookie(response);

        Cookie cookie = response.getCookie(RefreshTokenCookieManager.COOKIE_NAME);
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getDomain()).isEqualTo("localhost");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
        assertThat(cookie.getMaxAge()).isZero();
    }
}
