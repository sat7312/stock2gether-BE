package com.back.stock2gether.global.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenHashUtilTest {

    @Test
    @DisplayName("같은 token은 같은 URL-safe SHA-256 hash를 만든다")
    void sha256_isDeterministicAndUrlSafe() {
        String hash = TokenHashUtil.sha256("refresh-token");

        assertThat(hash)
                .isEqualTo(TokenHashUtil.sha256("refresh-token"))
                .doesNotContain("+", "/", "=");
    }

    @Test
    @DisplayName("다른 token은 다른 hash를 만든다")
    void sha256_distinguishesTokens() {
        assertThat(TokenHashUtil.sha256("refresh-token-1"))
                .isNotEqualTo(TokenHashUtil.sha256("refresh-token-2"));
    }
}
