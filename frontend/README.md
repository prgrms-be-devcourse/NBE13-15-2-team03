# frontend

API를 화면에서 직접 눌러 보며 시연하고 테스트하는 웹 프론트엔드입니다. 백엔드 빌드와 분리된 별도 프로젝트이며, 시연용으로 `https://fe.be15-algo-study.xyz`에 배포합니다.

- 스택: React, Vite, TypeScript, React Router, TanStack Query, CSS Modules
- 데스크톱 전용(1440px 고정)
- API 기준: [docs/api-spec.md](../docs/api-spec.md)

## 실행 방법

준비물은 Node.js 20.19 이상(또는 22.12 이상)과 `http://localhost:8080`에 떠 있는 백엔드입니다. 백엔드 실행은 [루트 README](../README.md)를 참고합니다.

```bash
cd frontend
npm install
npm run dev
```

브라우저에서 `http://localhost:5173`을 엽니다.

## 백엔드 연결

브라우저가 백엔드 주소(`http://localhost:8080`)를 직접 호출합니다. 프론트와 출처가 달라서 백엔드의 CORS 허용 출처에 프론트 주소가 있어야 하며, `http://localhost:5173`과 `https://fe.be15-algo-study.xyz`는 이미 허용돼 있습니다.

백엔드를 다른 주소로 띄웠다면 `.env.local`의 `VITE_API_BASE`에 적습니다.

```bash
VITE_API_BASE=http://localhost:9090
```

## 소셜 로그인

로그인 화면의 카카오·구글 버튼은 백엔드의 `/oauth2/authorization/{provider}`로 이동합니다. 로그인을 마치면 백엔드가 `/oauth/callback`으로 돌려보내고, 처음 가입한 계정은 내 정보 화면으로 이동합니다.

- 백엔드 `.env`에 카카오·구글 키가 있어야 합니다.
- 제공자 콘솔에 `http://localhost:8080/login/oauth2/code/kakao`, `http://localhost:8080/login/oauth2/code/google`이 Redirect URI로 등록돼 있어야 합니다.
- 배포된 프론트(`https://fe.be15-algo-study.xyz`)에서 로컬 백엔드를 쓸 때는 백엔드 `.env`에 `FRONTEND_URL=https://fe.be15-algo-study.xyz`, `COOKIE_SAME_SITE=None`, `COOKIE_SECURE=true`를 넣고 다시 실행합니다. 크롬과 파이어폭스에서만 동작합니다.

## 시드 계정 빠른 로그인 (선택)

로그인 화면에서 시드 계정을 눌러 바로 로그인하려면 공통 비밀번호를 넣어 둡니다. `.env.local`은 git에 올라가지 않습니다.

```bash
cp .env.example .env.local
# .env.local 의 VITE_SEED_PASSWORD 에 시드 계정 비밀번호 입력
```

값을 바꾼 뒤에는 개발 서버를 다시 실행합니다.

## 알아 둘 점

- 화면 아래의 개발 도구 바(토큰 남은 시간, 최근 API 호출)와 시드 계정 빠른 로그인은 `npm run dev`에서는 항상 보이고, 빌드본에서는 `VITE_DEV_TOOLS=true`로 빌드했을 때만 보입니다.
- Access 토큰은 메모리에만 두고, 새로고침하면 `POST /api/auth/reissue`로 다시 받습니다.
- 호스트 차단(13장)은 호스트 센터의 예약 현황에서 예약 상세를 열어 차단하고, 차단 관리 메뉴에서 목록을 보고 해제합니다. 예약 목록의 "차단됨" 표시는 차단 목록 앞 100건까지만 반영합니다.
- 객실 등록·수정·삭제(8.1~8.3)처럼 백엔드에 아직 없는 API는 화면에서 요청하면 실패 응답이 그대로 표시됩니다.

## 배포

develop에 병합된 변경에 `frontend/`가 들어 있으면 GitHub Actions(`.github/workflows/frontend.yml`)가 린트와 빌드를 돌리고, 통과하면 결과물(`dist/`)을 서버의 `/var/www/frontend/`로 복사합니다. 서버는 GCP Compute Engine VM이고 nginx가 정적 파일을 제공합니다(`deploy/nginx.conf`).

**환경변수**는 빌드할 때 JS 안에 값으로 들어갑니다. 서버에는 `.env`가 없고, GitHub secret `FRONTEND_ENV`에 `.env` 내용 전체를 넣어 관리합니다. 변수를 추가하거나 바꿀 때는 이 secret의 값을 고친 뒤 Actions에서 워크플로를 다시 실행합니다. 배포된 JS는 누구나 볼 수 있으니 비밀 값은 넣지 않습니다.

```
VITE_API_BASE=http://localhost:8080
VITE_DEV_TOOLS=true
VITE_SEED_PASSWORD=...
```

| secret | 내용 |
|---|---|
| `FRONTEND_ENV` | 위 `.env` 내용 전체 |
| `DEPLOY_HOST` | 서버 주소 |
| `DEPLOY_USER` | 배포 전용 계정 |
| `DEPLOY_SSH_KEY` | 배포 전용 개인키 |
| `DEPLOY_KNOWN_HOSTS` | 서버의 호스트 키(`ssh-keyscan` 결과) |

**배포된 프론트를 쓸 때**: 배포본은 접속한 사람의 로컬 백엔드(`http://localhost:8080`)를 호출합니다. 백엔드 `.env`에 아래 세 줄을 넣고 다시 실행합니다. 크롬과 파이어폭스에서만 동작합니다.

```
FRONTEND_URL=https://fe.be15-algo-study.xyz
COOKIE_SAME_SITE=None
COOKIE_SECURE=true
```

## 점검

```bash
npm run build   # 타입 검사 + 빌드
npm run lint
```
