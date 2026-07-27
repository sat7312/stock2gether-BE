package com.back.stock2gether.global.security;

import com.back.stock2gether.global.util.JwtUtil;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CustomAuthenticationFilterTest {

    private static final String SECRET = "test-secret-key-must-be-32-bytes!!";

    private CustomAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new CustomAuthenticationFilter(SECRET);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("정상 Bearer token이면 SecurityContext에 인증 정보가 저장된다")
    void validBearerToken_setsAuthentication() throws ServletException, IOException {
        String token = generateToken(
                Map.of("id", 1L, "username", "testuser", "nickname", "테스터")
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isInstanceOf(SecurityUser.class);

        SecurityUser principal = (SecurityUser) authentication.getPrincipal();
        assertThat(principal.getId()).isEqualTo(1L);
        assertThat(principal.getUsername()).isEqualTo("testuser");
        assertThat(principal.getNickname()).isEqualTo("테스터");
    }

    @Test
    @DisplayName("token이 없으면 인증 정보를 저장하지 않고 다음 필터로 통과한다")
    void noToken_doesNotSetAuthentication() throws ServletException, IOException {
        filter.doFilter(
                new MockHttpServletRequest(),
                new MockHttpServletResponse(),
                new MockFilterChain()
        );

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("잘못된 Bearer token이면 인증 정보를 저장하지 않는다")
    void invalidBearerToken_doesNotSetAuthentication() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("Bearer prefix가 아니면 Authorization 헤더를 token으로 사용하지 않는다")
    void nonBearerHeader_doesNotSetAuthentication() throws ServletException, IOException {
        String token = generateToken(
                Map.of("id", 1L, "username", "testuser", "nickname", "테스터")
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("URL parameter token으로도 인증 정보가 저장된다")
    void queryParameterToken_setsAuthentication() throws ServletException, IOException {
        String token = generateToken(
                Map.of("id", 1L, "username", "testuser", "nickname", "테스터")
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("token", token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isInstanceOf(SecurityUser.class);
    }

    @Test
    @DisplayName("payload에 필수 claim이 없으면 인증 정보를 저장하지 않는다")
    void missingRequiredClaims_doesNotSetAuthentication() throws ServletException, IOException {
        String token = generateToken(Map.of("id", 1L, "username", "testuser"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("payload의 필수 claim 타입이 잘못되면 인증 정보를 저장하지 않는다")
    void invalidRequiredClaimTypes_doNotSetAuthentication() throws ServletException, IOException {
        String token = generateToken(
                Map.of("id", 1L, "username", 1234L, "nickname", "테스터")
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private String generateToken(Map<String, Object> body) {
        return JwtUtil.generateAccessToken(SECRET, 3600L, body);
    }
}
