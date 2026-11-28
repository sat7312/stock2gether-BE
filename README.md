# 주식 두개더 (stock2gether) — Backend

> 주식 초보자를 위한 모의 투자 서비스

실제 시세를 바탕으로 가상 자산으로 매수·매도를 연습하고, 자산 추이와 랭킹·업적으로 투자 습관을 돌아볼 수 있는 모의 투자 서비스의 백엔드입니다.

- 기간: 2026.04 (프로그래머스 백엔드 데브코스 9기 2차 프로젝트)
- 인원: 6명
- 프론트엔드: [sat7312/stock2gether-fe](https://github.com/sat7312/stock2gether-fe)

## 기술 스택

- Java 25, Spring Boot 4, Spring Security, Spring Data JPA
- JWT (jjwt), Caffeine Cache, Java-WebSocket (한국투자증권 실시간 시세)
- MySQL (운영), H2 (개발·테스트)
- JUnit 5, Mockito

## 주요 기능

| 도메인 | 기능 |
|--------|------|
| `users` | 회원가입, 로그인, 토큰 재발급, 로그아웃 |
| `stock`, `chart` | 종목 조회, 기간별 차트 |
| `trade` | 매수·매도 (멱등성 키 기반 중복 주문 방지) |
| `asset` | 계좌·자산 조회, 일별·월별 스냅샷 |
| `ranking`, `achievement` | 수익률 랭킹, 업적 |

## 담당: 회원 인증·인가 (정준용)

세션 없이 요청마다 Access Token을 검증하는 Stateless 인증과, Refresh Token의 발급·교체·무효화를 맡았습니다.

### 인증 흐름

```
Authorization: Bearer <Access Token>
  → CustomAuthenticationFilter (서명·만료 검증)
  → SecurityContext에 사용자 등록
  → SecurityConfig의 공개/보호 API 정책 적용 (401 인증 없음 · 403 권한 부족)
```

- 공개 API: 회원가입, 로그인, 토큰 재발급, 종목 조회
- 보호 API: 자산 조회, 매수·매도 등 사용자 기능

### 토큰 설계

| | Access Token | Refresh Token |
|---|---|---|
| 형태 | JWT | UUID 난수 |
| 만료 | 15분 | 7일 |
| 전달 | `Authorization` 헤더 | `HttpOnly` · `Secure` · `SameSite=Strict` 쿠키 |
| 저장 | 저장하지 않음 | DB에 SHA-256 해시만 저장 |

- 재발급 시 기존 Refresh Token을 새 토큰으로 교체(Rotation)해, 교체 전 토큰은 DB 조회에 실패하고 거부됩니다.
- 교체는 저장된 토큰이 요청한 토큰일 때만 바꾸는 조건부 UPDATE(`rotateRefreshToken`)로 합니다. 같은 토큰으로 재발급이 동시에 들어와도 한 요청만 새 토큰을 받습니다. 이 프로젝트에는 Redis가 없어서 분산 락을 들이는 대신 기존 컬럼에 대한 UPDATE 한 번으로 해결했습니다. (프로젝트 종료 후 보강)
- 재발급 실패(없는 토큰, 만료, 동시 요청에서 밀림, 쿠키 없음)는 401로 응답합니다.
- 로그아웃 시 DB와 쿠키에서 함께 제거합니다.
- DB에는 해시만 남기 때문에 DB가 노출돼도 원문 토큰을 재사용할 수 없습니다. (프로젝트 종료 후 원문 저장에서 해시 저장으로 보강)

### 코드 위치

| 파일 | 역할 |
|------|------|
| [`global/security/SecurityConfig.java`](src/main/java/com/back/stock2gether/global/security/SecurityConfig.java) | 공개·보호 API 접근 정책, 필터 등록 |
| [`global/security/CustomAuthenticationFilter.java`](src/main/java/com/back/stock2gether/global/security/CustomAuthenticationFilter.java) | Bearer 토큰 검증, SecurityContext 등록 |
| [`global/security/RefreshTokenCookieManager.java`](src/main/java/com/back/stock2gether/global/security/RefreshTokenCookieManager.java) | Refresh Token 쿠키 발급·삭제 |
| [`global/util/JwtUtil.java`](src/main/java/com/back/stock2gether/global/util/JwtUtil.java) | JWT 생성·검증 |
| [`global/util/TokenHashUtil.java`](src/main/java/com/back/stock2gether/global/util/TokenHashUtil.java) | Refresh Token SHA-256 해시 |
| [`users/service/UsersService.java`](src/main/java/com/back/stock2gether/users/service/UsersService.java) | 로그인·재발급·로그아웃 |
| [`users/repository/UsersRepository.java`](src/main/java/com/back/stock2gether/users/repository/UsersRepository.java) | Refresh Token 조건부 교체 쿼리 |

### 테스트

인증 관련 테스트 30개

- 단위 테스트: `UsersServiceTest` 15, `CustomAuthenticationFilterTest` 7, `JwtUtilTest` 5
- 재발급 보강 테스트: `RefreshTokenReissueConcurrencyTest` 1 (JPA 슬라이스, 임베디드 H2), `UsersControllerReissueTest` 2 (401 응답)
  - 동시 재발급 테스트는 같은 토큰으로 요청 10건을 동시에 보내 1건만 교체되는지 확인합니다. 수정 전 코드에서는 10건 모두 성공해 실패합니다.

```bash
./gradlew test --tests '*UsersServiceTest' --tests '*CustomAuthenticationFilterTest' --tests '*JwtUtilTest' \
  --tests '*RefreshTokenReissueConcurrencyTest' --tests '*UsersControllerReissueTest'
```

> 기본 프로필이 `prod`라서 `@SpringBootTest` 기반 테스트는 운영 설정을 읽습니다. 위 테스트는 운영 설정 없이 실행됩니다.
