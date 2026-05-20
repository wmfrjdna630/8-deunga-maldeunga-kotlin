# 8thLayer Backend
8thLayer 백엔드는 경매 등록, 입찰, 주문/결제, 회원 권한 신청, OAuth 연동, 실시간 경매 알림을 제공하는 Spring Boot 기반 API 서버입니다.

### 시스템 구성도

![img.png](img.png)

## 프로젝트명
### **8든가 사든가**
- 사용자가 실시간 입찰을 통해 상품의 진정한 가치를 결정하고 거래할 수 있는 실시간 경매 플랫폼입니다. 기존 중고 거래의 비효율성을 기술적으로 해결하여 가장 합리적이고 역동적인 거래 경험을 제공합니다.

## 기술 스택

- Java 25
- Kotlin 2.3.0
- Spring Boot 4.0.5
- Spring Security, OAuth2 Client, JWT
- Spring Data JPA, Querydsl
- H2, MySQL
- Redis
- WebSocket(STOMP), SSE
- Springdoc OpenAPI
- AWS S3 SDK
- Gradle Kotlin DSL

## 주요 기능

- 사용자 회원가입, 로그인, 토큰 재발급, 로그아웃
- Google/Naver OAuth 로그인 및 계정 연동
- 경매 상품 등록, 조회, 수정, 삭제
- 입찰 생성 및 입찰 내역 조회
- SSE 또는 WebSocket 기반 실시간 경매 이벤트 전송
- 낙찰 이후 주문 조회, 배송지 입력, 결제, 운송장 등록
- PortOne 결제 검증 및 웹훅 처리
- 판매자/회원 권한 신청 및 관리자 심사
- 로컬 파일 업로드 또는 S3 이미지 저장소 연동

## 프로젝트 구조

```text
src/main/java/com/team8/backend
├── domain
│   ├── auction      # 경매, 이미지 업로드, 경매 스케줄러
│   ├── bid          # 입찰, 입찰 이벤트, 입찰 조회
│   ├── membership   # 회원 권한 신청 및 심사
│   ├── oauth        # OAuth 계정 연동
│   ├── order        # 주문, 결제, 배송, 주문 스케줄러
│   └── user         # 사용자, JWT/Refresh Token
└── global
    ├── config       # Querydsl, S3, Web, Realtime 설정
    ├── exception    # 공통 예외 처리
    ├── realtime     # 실시간 이벤트 추상화
    ├── security     # Spring Security, JWT, OAuth2
    ├── sse          # SSE 연결/발행
    └── websocket    # WebSocket/STOMP 설정
```

## 사전 준비

- JDK 25
- Gradle Wrapper 사용 권장
- 로컬 개발은 기본값으로 H2 파일 DB를 사용하므로 별도 DB 설치 없이 실행할 수 있습니다.
- Redis는 `redis` 프로필을 켤 때만 필요합니다.
- 운영 또는 MySQL 연동 환경에서는 MySQL 접속 정보가 필요합니다.

## 로컬 실행

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

서버가 실행되면 기본 포트는 `8080`입니다.

- API 서버: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- H2 Console: `http://localhost:8080/h2-console`
- Actuator Health: `http://localhost:8080/actuator/health`

H2 콘솔 접속 정보:

```text
JDBC URL: jdbc:h2:./db_dev;MODE=MySQL
User Name: sa
Password:
```

## 테스트

```bash
./gradlew test
```

테스트 프로필은 인메모리 H2 DB와 `test-uploads` 디렉터리를 사용합니다. PortOne, S3 관련 값은 테스트 기본 더미 값이 설정되어 있습니다.

## 빌드

```bash
./gradlew clean bootJar
```

생성된 JAR 파일은 `build/libs/` 아래에 만들어집니다.

## Docker

```bash
docker build -t 8thlayer-backend .
docker run --rm -p 8080:8080 8thlayer-backend
```

프로덕션 프로필이나 외부 DB를 사용할 경우 `-e` 옵션으로 환경변수를 전달하세요.

## 프로필

| 프로필 | 설명 |
| --- | --- |
| `dev` | 로컬 개발용. H2 콘솔 활성화, JPA `ddl-auto=update` |
| `test` | 테스트용. 인메모리 H2 DB, 테스트 업로드 디렉터리 사용 |
| `prod` | 운영용. MySQL 드라이버 사용, Actuator health만 노출 |
| `redis` | Redis 기반 Refresh Token 저장소 활성화 |
| `k6` | 성능 테스트용 데이터 초기화/설정에 사용 |

여러 프로필은 쉼표로 함께 사용할 수 있습니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=dev,redis'
```

## 환경변수

| 변수 | 기본값 | 설명 |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:h2:./db_dev;MODE=MySQL` | DB URL |
| `SPRING_DATASOURCE_USERNAME` | `sa` | DB 사용자명 |
| `SPRING_DATASOURCE_PASSWORD` | 빈 값 | DB 비밀번호 |
| `GOOGLE_OAUTH_CLIENT_ID` | `google-client-id` | Google OAuth Client ID |
| `GOOGLE_OAUTH_CLIENT_SECRET` | `google-client-secret` | Google OAuth Client Secret |
| `NAVER_OAUTH_CLIENT_ID` | `naver-client-id` | Naver OAuth Client ID |
| `NAVER_OAUTH_CLIENT_SECRET` | `naver-client-secret` | Naver OAuth Client Secret |
| `NAVER_OAUTH_REDIRECT_URI` | `{baseUrl}/login/oauth2/code/{registrationId}` | Naver OAuth Redirect URI |
| `OAUTH_FRONTEND_CALLBACK_URL` | `http://localhost:3000/oauth/callback` | OAuth 성공 후 프론트엔드 콜백 URL |
| `JWT_SECRET` | 테스트용 기본 secret | JWT 서명 secret |
| `JWT_EXPRIRE_SECONDS` | `1800` | Access Token 만료 시간. 현재 설정 키 이름 기준 |
| `JWT_REFRESH_EXPIRE_SECONDS` | `1209600` | Refresh Token 만료 시간 |
| `IS_COOKIE_SECURE` | `false` | 쿠키 Secure 옵션 |
| `SPRING_DATA_REDIS_HOST` | `localhost` | Redis host |
| `SPRING_DATA_REDIS_PORT` | `6379` | Redis port |
| `AWS_S3_BUCKET` | 빈 값 | S3 버킷명 |
| `AWS_ACCESS_KEY` | 빈 값 | AWS Access Key |
| `AWS_SECRET_KEY` | 빈 값 | AWS Secret Key |
| `PORTONE_API_KEY` | 없음 | PortOne API Key |
| `PORTONE_API_SECRET` | 없음 | PortOne API Secret |

## API 엔드포인트 요약

상세 요청/응답 스펙은 로컬 실행 후 Swagger UI에서 확인할 수 있습니다.

| 영역 | 엔드포인트 |
| --- | --- |
| 사용자 | `POST /api/users/signup`, `POST /api/users/login`, `POST /api/users/refresh`, `POST /api/users/logout`, `GET /api/users/me`, `PUT /api/users/me` |
| OAuth | `GET /oauth2/authorization/{provider}`, `POST /api/oauth/{provider}/link/start` |
| 경매 | `GET /api/auctions`, `GET /api/auctions/{auctionId}`, `POST /api/auctions`, `PATCH /api/auctions/{auctionId}`, `DELETE /api/auctions/{auctionId}` |
| 입찰 | `POST /api/auctions/bids`, `POST /api/auctions/bids/atomic`, `GET /api/auctions/{auctionId}/bids`, `GET /api/bids/me` |
| 주문 | `GET /api/orders/{orderId}`, `GET /api/orders/me`, `POST /api/orders/{orderId}/shipping`, `POST /api/orders/{orderId}/pay`, `POST /api/orders/{orderId}/tracking`, `POST /api/orders/webhook` |
| 회원 권한 | `GET /api/membership`, `POST /api/membership/apply`, `PATCH /api/membership/{id}` |
| 실시간 | `GET /api/sse/auction/{auctionId}`, WebSocket `ws://localhost:8080/ws`, 구독 `/topic/auction/{auctionId}` |

## 인증

일부 조회 API와 Swagger, H2 Console, Health Check, SSE/WebSocket 연결은 인증 없이 접근할 수 있습니다. 그 외 `/api/**` 요청은 JWT 인증이 필요합니다.

로그인 성공 시 발급된 Access Token을 다음 형식으로 전달합니다.

```http
Authorization: Bearer {accessToken}
```

## 실시간 경매 알림

실시간 전송 방식은 `realtime.type`으로 선택합니다.

```yaml
realtime:
  type: sse
```

사용 가능한 값:

- `sse`
- `websocket`

SSE는 `GET /api/sse/auction/{auctionId}`로 연결합니다. WebSocket은 `ws://localhost:8080/ws`에 STOMP로 연결한 뒤 `/topic/auction/{auctionId}`를 구독합니다.

## 파일 업로드

기본 업로드 경로는 `uploads`입니다.

```yaml
file:
  upload-dir: uploads
```

S3를 사용하려면 AWS 관련 환경변수와 S3 설정을 채운 뒤 `S3ImageService`를 사용하는 프로필/설정을 적용해야 합니다.

## 운영 참고

- `prod` 프로필은 MySQL 드라이버를 사용합니다.
- `prod` 프로필의 JPA 설정은 현재 `ddl-auto=create`입니다. 운영 배포 전 데이터 보존 정책에 맞게 `validate` 또는 `none` 등으로 조정하는 것을 권장합니다.
- `prod` 프로필에서는 Springdoc API 문서가 비활성화됩니다.
- CORS 허용 origin은 기본적으로 `http://localhost:3000`입니다.
