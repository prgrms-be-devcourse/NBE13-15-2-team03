# NBE13-15-2-team03 숙소 예약 서비스

호스트가 숙소와 객실을 등록하고, 게스트가 조회·예약·결제(모의)·리뷰를 하는 숙소 예약 서비스입니다.
게스트는 예약 전에 숙소 호스트에게 문의 채팅을 보낼 수 있습니다.

## 주요 기능

| 영역 | 기능 |
|---|---|
| 인증·회원 | 회원가입·로그인(JWT Access + Refresh), 토큰 재발급·로그아웃, 카카오·구글 소셜 로그인, 내 정보 수정·비밀번호 변경·탈퇴, 로그아웃 시 Access 토큰 즉시 무효화, 로그인 실패 제한 |
| 숙소·객실 | 숙소·객실 등록·수정·삭제, 지역·날짜·인원·가격·편의시설 조건 검색, 객실별 예약 불가 날짜 조회 |
| 예약·결제 | 예약 생성·조회·취소, 모의 결제, 생성 후 10분 안에 결제하지 않은 예약 자동 만료(`FAILED`) |
| 포인트·리뷰 | 결제 시 포인트 사용, 체크아웃 다음 날 적립, 리뷰 작성·수정·삭제, 이미지 업로드(GCS) |
| 호스트 차단 | 호스트가 자기 숙소를 예약한 적 있는 게스트를 차단하면, 그 게스트는 해당 호스트 숙소에 새 예약과 문의 채팅을 할 수 없음 (기존 예약은 유지) |
| 숙소 문의 채팅 | 숙소·게스트별 대화방, 메시지 목록(커서), 안 읽은 수·읽음 처리, WebSocket(STOMP) 실시간 수신 |

자세한 규칙과 요청·응답은 [API 명세](docs/api-spec.md)에 있습니다.

## 기술 스택

| 구분 | 사용 |
|---|---|
| 백엔드 | Java 21, Spring Boot 4.2.0, Gradle, Spring Data JPA, Spring Security, OAuth2 Client, JWT(jjwt), WebSocket(STOMP) |
| 저장소 | MySQL, Redis 7 (Refresh 토큰, Access 토큰 무효화, 로그인 실패 횟수, 지연 작업), Google Cloud Storage (이미지) |
| 프론트엔드 (시연용) | React, Vite, TypeScript, TanStack Query → [frontend/README.md](frontend/README.md) |

## 팀원과 담당

| 담당 | 이름 | 도메인 | 그 외 역할 |
|---|---|---|---|
| A | 임재상 | 인증, 회원, 소셜 로그인, 보안 설정, 호스트 차단, 숙소 문의 채팅 | GitHub 저장소 설정, Redis 연결 설정 |
| B | 김진형 | 숙소, 객실 (관리와 조회·필터링) | API 명세 작성 |
| C | 천승혁 | 예약, 결제, 예약 일정 조회, 미결제 예약 만료 | 기본 엔티티, 스프링 부트 초기 설정 |
| D | 최건 | 포인트, 리뷰, 이미지 업로드, 공통 모듈 | DB 초기 설정, 시연용 프론트엔드 |

## 실행 방법

준비물: JDK 21, MySQL, Docker(Redis 용)

### 1. 환경 변수 (`.env`)

프로젝트 루트에 `.env` 파일을 만들고 아래 값을 채웁니다. 이 파일은 git 에 올리지 않습니다. 키 값은 팀 채널에서 받습니다.

| 이름 | 설명 | 기본값 |
|---|---|---|
| `DB_URL` | 예: `jdbc:mysql://localhost:3306/reservation` | 필수 |
| `DB_USERNAME`, `DB_PASSWORD` | MySQL 계정 | 필수 |
| `JWT_SECRET` | JWT 서명 키. Base64 로 32바이트 이상 (`openssl rand -base64 48`) | 필수 |
| `REDIS_HOST`, `REDIS_PORT` | Redis 주소 | `localhost`, `6380` |
| `GCS_BUCKET`, `GCS_CREDENTIALS_PATH` | 이미지 업로드용 GCS 버킷과 서비스 계정 키 파일 경로 | 필수 |
| `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET` | 카카오 로그인 | 없으면 소셜 로그인만 안 됨 |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | 구글 로그인 | 없으면 소셜 로그인만 안 됨 |
| `FRONTEND_URL` | 소셜 로그인 후 돌아갈 프론트 주소 | `http://localhost:5173` |
| `COOKIE_SECURE`, `COOKIE_SAME_SITE` | Refresh 토큰 쿠키 설정. 프론트와 백엔드가 다른 사이트면 `true`, `None` | `false`, `Lax` |

### 2. MySQL

`ddl-auto: none` 이라 테이블을 직접 만듭니다. 빈 DB 에서 순서대로 실행합니다.

```bash
mysql -u {계정} -p {DB이름} < db/01_schema.sql   # 테이블 + 편의시설 기준 데이터
mysql -u {계정} -p {DB이름} < db/02_seed.sql     # 시연용 데이터 (선택)
```

이미 만들어 둔 DB 에는 해당하는 스크립트만 실행합니다.

| 파일 | 언제 |
|---|---|
| `db/03_fix_user_phone_format.sql` | 예전 `02_seed.sql` 로 채운 DB (전화번호 하이픈 제거) |
| `db/04_sync_feature_index_names.sql` | 예전 `01_schema.sql` 로 만든 DB (인덱스 이름 맞추기, 한 번만) |
| `db/05_add_chat_tables.sql` | 채팅 테이블이 없는 DB |

### 3. Redis

```bash
docker compose up -d      # reservation-redis 컨테이너, 내 컴퓨터 포트 6380
```

6380 을 다른 곳에서 쓰고 있으면 `.env` 의 `REDIS_PORT` 를 바꿉니다.

### 4. 서버

```bash
./gradlew bootRun         # http://localhost:8080
```

### 5. 프론트엔드 (선택)

```bash
cd frontend
npm install
npm run dev               # http://localhost:5173
```

자세한 설정은 [frontend/README.md](frontend/README.md)에 있습니다.

## 문서

- [API 명세](docs/api-spec.md): 확정한 결정, 에러 코드, 엔드포인트별 요청·응답
- [ERD](docs/erd.md)
- [채팅 실시간 테스트 화면](docs/chat-test.html): 백엔드를 켠 뒤 `docs` 폴더에서 `python -m http.server 5173` 으로 띄우고 `http://localhost:5173/chat-test.html` 을 엽니다. 창 두 개로 게스트·호스트를 로그인해 메시지를 주고받습니다
- [프론트엔드](frontend/README.md)
