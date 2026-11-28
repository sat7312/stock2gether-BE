package com.back.stock2gether.users;

import com.back.stock2gether.global.exception.InvalidRefreshTokenException;
import com.back.stock2gether.global.exceptionHandler.GlobalExceptionHandler;
import com.back.stock2gether.global.security.RefreshTokenCookieManager;
import com.back.stock2gether.users.controller.UsersController;
import com.back.stock2gether.users.service.UsersService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 재발급 실패를 인증 실패(401)로 응답하는지 MVC 계층에서 확인한다. 보안 필터는 대상이 아니다.
@DisplayName("토큰 재발급 API 실패 응답")
class UsersControllerReissueTest {

    private UsersService usersService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        usersService = mock(UsersService.class);
        UsersController controller = new UsersController(usersService, new RefreshTokenCookieManager(604800));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("무효한 Refresh Token이면 401로 응답한다")
    void invalidRefreshTokenReturns401() throws Exception {
        when(usersService.reissueToken(any()))
                .thenThrow(new InvalidRefreshTokenException("유효하지 않은 리프레시 토큰입니다."));

        mockMvc.perform(post("/api/users/token")
                        .cookie(new Cookie(RefreshTokenCookieManager.COOKIE_NAME, "stale-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("유효하지 않은 리프레시 토큰입니다."));
    }

    @Test
    @DisplayName("Refresh Token 쿠키가 없으면 500이 아니라 401로 응답한다")
    void missingCookieReturns401() throws Exception {
        when(usersService.reissueToken(null))
                .thenThrow(new InvalidRefreshTokenException("유효하지 않은 리프레시 토큰입니다."));

        mockMvc.perform(post("/api/users/token"))
                .andExpect(status().isUnauthorized());
    }
}
