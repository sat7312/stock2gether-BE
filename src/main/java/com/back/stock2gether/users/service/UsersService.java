package com.back.stock2gether.users.service;

import com.back.stock2gether.asset.entity.UserAccount;
import com.back.stock2gether.asset.repository.UserAccountRepository;
import com.back.stock2gether.global.exception.InvalidRefreshTokenException;
import com.back.stock2gether.global.util.JwtUtil;
import com.back.stock2gether.global.util.TokenHashUtil;
import com.back.stock2gether.ranking.service.RankingSeasonService;
import com.back.stock2gether.users.dto.request.LoginReq;
import com.back.stock2gether.users.dto.request.SignupReq;
import com.back.stock2gether.users.entity.Users;
import com.back.stock2gether.users.repository.UsersRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class UsersService {

    private final UsersRepository usersRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    private final RankingSeasonService rankingSeasonService;

    private static final long INITIAL_DEPOSIT = 50_000_000L;

    private final String jwtSecret;
    private final long accessExpireSeconds;
    private final long refreshExpireSeconds;

    public UsersService(
            UsersRepository usersRepository,
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            RankingSeasonService rankingSeasonService,
            @Value("${jwt.secret}") String jwtSecret,
            @Value("${jwt.access-expire-seconds}") long accessExpireSeconds,
            @Value("${jwt.refresh-expire-seconds}") long refreshExpireSeconds
    ) {
        this.usersRepository = usersRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.rankingSeasonService = rankingSeasonService;
        this.jwtSecret = jwtSecret;
        this.accessExpireSeconds = accessExpireSeconds;
        this.refreshExpireSeconds = refreshExpireSeconds;
    }

    @Transactional
    public void signup(SignupReq req) {

        if (usersRepository.findByUsername(req.username()).isPresent()) {
            throw new IllegalArgumentException("이미 사용중인 아이디입니다.");
        }

        if (!req.password().equals(req.passwordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        String encodedPassword = passwordEncoder.encode(req.password());
        if (encodedPassword == null) {
            throw new IllegalArgumentException("비밀번호 암호화에 실패했습니다.");
        }

        // db에 [회원가입 한 user] 저장
        Users user = new Users(
                req.username(),
                encodedPassword,
                req.nickname()
        );

        usersRepository.save(user);
        userAccountRepository.save(new UserAccount(user, 0L, INITIAL_DEPOSIT));
        rankingSeasonService.createSeasonForUser(user, LocalDate.now());
    }

    public long count() {
        return usersRepository.count();
    }

    @Transactional
    public String[] login(LoginReq req) {

        Users user = usersRepository
                .findByUsername(req.username())
                .orElseThrow(
                        () -> new IllegalArgumentException("아이디 또는 비밀번호가 올바르지 않습니다.")
                );

        if (!passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new IllegalArgumentException("아이디 또는 비밀번호가 올바르지 않습니다.");
        }

        // AccessToken 발급
        String accessToken = JwtUtil.generateAccessToken(
                jwtSecret,
                accessExpireSeconds,
                createAccessTokenBody(user)
        );

        // RefreshToken 발급
        String refreshToken = UUID.randomUUID().toString();
        user.updateRefreshToken(
                TokenHashUtil.sha256(refreshToken),
                LocalDateTime.now().plusSeconds(refreshExpireSeconds)
        );

        return new String[]{accessToken, refreshToken};
    }

    @Transactional
    public void logout(String refreshToken) {

        Users user = usersRepository
                .findByRefreshToken(TokenHashUtil.sha256(refreshToken))
                .orElseThrow(
                        () -> new IllegalArgumentException("유효하지 않은 리프레시 토큰입니다.")
                );

        user.clearRefreshToken();
    }

    @Transactional
    public String[] reissueToken(String refreshToken) {

        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException("유효하지 않은 리프레시 토큰입니다.");
        }

        String oldRefreshTokenHash = TokenHashUtil.sha256(refreshToken);
        Users user = usersRepository
                .findByRefreshToken(oldRefreshTokenHash)
                .orElseThrow(
                        () -> new InvalidRefreshTokenException("유효하지 않은 리프레시 토큰입니다.")
                );

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime refreshTokenExpiration = user.getRefreshTokenExpiration();
        if (refreshTokenExpiration == null || refreshTokenExpiration.isBefore(now)) {
            throw new InvalidRefreshTokenException("리프레시 토큰이 만료되었습니다.");
        }

        // RefreshToken 교체: 조회 후 dirty checking으로 덮어쓰면 동시 요청이 모두 통과하므로
        // 저장된 토큰이 요청한 토큰일 때만 바꾸는 조건부 UPDATE로 한 요청만 교체한다.
        String newRefreshToken = UUID.randomUUID().toString();
        int rotated = usersRepository.rotateRefreshToken(
                user.getId(),
                oldRefreshTokenHash,
                TokenHashUtil.sha256(newRefreshToken),
                now.plusSeconds(refreshExpireSeconds),
                now
        );
        if (rotated == 0) {
            throw new InvalidRefreshTokenException("유효하지 않은 리프레시 토큰입니다.");
        }

        // AccessToken 갱신
        String newAccessToken = JwtUtil.generateAccessToken(
                jwtSecret,
                accessExpireSeconds,
                createAccessTokenBody(user)
        );

        return new String[]{newAccessToken, newRefreshToken};
    }

    private Map<String, Object> createAccessTokenBody(Users user) {
        return Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "nickname", user.getNickname()
        );
    }
}
