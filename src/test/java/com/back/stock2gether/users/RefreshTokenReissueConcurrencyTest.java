package com.back.stock2gether.users;

import com.back.stock2gether.global.exception.InvalidRefreshTokenException;
import com.back.stock2gether.global.util.TokenHashUtil;
import com.back.stock2gether.ranking.service.RankingSeasonService;
import com.back.stock2gether.users.entity.Users;
import com.back.stock2gether.users.repository.UsersRepository;
import com.back.stock2gether.users.service.UsersService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 Refresh Token으로 재발급 요청이 동시에 들어올 때 한 요청만 토큰을 교체하는지 검증한다.
 *
 * 운영 프로필(prod)과 로컬 시크릿 설정을 타지 않도록 JPA 슬라이스와 임베디드 H2로 실행한다.
 * 각 요청 스레드가 실제로 커밋해야 하므로 테스트 트랜잭션은 쓰지 않고 데이터를 직접 정리한다.
 */
@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "jwt.secret=test-secret-key-must-be-32-bytes!!",
        "jwt.access-expire-seconds=900",
        "jwt.refresh-expire-seconds=604800"
})
@Import({UsersService.class, RefreshTokenReissueConcurrencyTest.CacheConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("Refresh Token 동시 재발급 통합 테스트 (H2)")
class RefreshTokenReissueConcurrencyTest {

    private static final int REQUEST_COUNT = 10;
    private static final long TIMEOUT_SECONDS = 10L;

    @Autowired
    private UsersService usersService;

    @Autowired
    private UsersRepository usersRepository;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private RankingSeasonService rankingSeasonService;

    private Users user;

    // 애플리케이션의 @EnableCaching이 CacheManager를 요구하므로 슬라이스 테스트에서는 캐시를 끈다.
    @TestConfiguration
    static class CacheConfig {
        @Bean
        CacheManager cacheManager() {
            return new NoOpCacheManager();
        }
    }

    @AfterEach
    void tearDown() {
        if (user != null) {
            usersRepository.deleteById(user.getId());
        }
    }

    @Test
    @DisplayName("같은 Refresh Token으로 재발급 요청이 동시에 오면 한 요청만 새 토큰을 받고 나머지는 거부된다")
    void concurrentReissueRotatesOnce() throws Exception {
        // given
        String oldToken = UUID.randomUUID().toString();
        user = new Users("reissue-" + UUID.randomUUID().toString().substring(0, 8), "encoded", "재발급");
        user.updateRefreshToken(TokenHashUtil.sha256(oldToken), LocalDateTime.now().plusDays(7));
        user = usersRepository.saveAndFlush(user);

        CountDownLatch ready = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        ConcurrentLinkedQueue<String> issuedTokens = new ConcurrentLinkedQueue<>();
        ConcurrentLinkedQueue<Throwable> rejected = new ConcurrentLinkedQueue<>();

        // when
        ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < REQUEST_COUNT; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        issuedTokens.add(usersService.reissueToken(oldToken)[1]);
                    } catch (Throwable throwable) {
                        rejected.add(throwable);
                    }
                }));
            }
            ready.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            start.countDown();
            for (Future<?> future : futures) {
                future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        // then: 새 토큰을 받은 요청은 하나이고, 그 토큰이 DB에 남은 토큰이다.
        assertThat(issuedTokens).as("새 토큰을 받은 요청 수").hasSize(1);
        assertThat(rejected).hasSize(REQUEST_COUNT - 1)
                .allSatisfy(throwable -> assertThat(throwable)
                        .isInstanceOf(InvalidRefreshTokenException.class));

        Users saved = usersRepository.findById(user.getId()).orElseThrow();
        assertThat(saved.getRefreshToken()).isEqualTo(TokenHashUtil.sha256(issuedTokens.peek()));
    }
}
