# LaptopGG

예산·용도·휴대 조건·운영체제를 입력하면 조건에 맞는 노트북을 추천하고, 가격 이력·노트북 도감·인스타그램 모음을 제공하는 서비스입니다.

## 구성

모듈은 두 개다.

- `recommendation-engine`: Spring·DB에 의존하지 않는 순수 Java 추천 엔진. 칩 등급(`chips.csv`), 용도 판정, 추천·구매 전 검증 규칙을 담당한다.
- `web-app`: Java 21, Spring Boot 4.2.1, Gradle 9.9.4, Thymeleaf SSR과 일반 CSS/JavaScript. 화면·REST API·관리자·Flyway/PostgreSQL·선택적 AI 해석을 담당한다.

`web-app` 패키지(`going9.laptopgg`)

| 패키지 | 책임 |
|---|---|
| `catalog` | 상품·판매 옵션, 관리자 등록·수정, 공개 도감, 인스타그램 컬렉션 |
| `pricing` | 제휴 가격 이력, 신선도, 가격 추이 |
| `advice` | 추천·비교 유스케이스 |
| `ai` | 자연어 조건 해석, 비용 한도, 호출 제한 |
| `insight` | 사용자 행동 집계, 수요·품질 분석 |
| `comment` | 댓글 |
| `web` | 컨트롤러, 화면 모델, 오류 처리, SEO |
| `config` | 보안, 시계 등 설정 |
| `recommendation` | 추천 유스케이스 enum |

의존 방향은 `web → advice/ai/insight/comment → pricing/catalog → recommendation-engine`이며, 추천 규칙은 `recommendation-engine`에서만 바꾸고 [설계 문서](docs/v2/design.md)를 함께 수정한다.

## 로컬 실행

JDK 21과 Docker Compose가 필요하다. 먼저 DB만 띄운다.

```bash
docker compose --env-file ops/env/dev.env.example \
  -f ops/docker/compose.yml -f ops/docker/compose.dev.yml up -d db
```

이어서 필요한 환경변수를 지정하고 웹 앱을 실행한다. `postgres` 프로필에서 Flyway가 스키마를 맞춘다.

```bash
export SPRING_PROFILES_ACTIVE=postgres
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/laptopgg
export SPRING_DATASOURCE_USERNAME=laptopgg
export SPRING_DATASOURCE_PASSWORD=laptopgg
./gradlew :web-app:bootRun
```

- 기본 주소: `http://localhost:8080` (`/`, `/recommends`, `/laptops`, `/instagram`)
- 관리자 화면(`/admin/laptops`)은 `LAPTOPGG_ADMIN_USERNAME`·`LAPTOPGG_ADMIN_PASSWORD_HASH`(BCrypt), 관리자 API(`/api/admin/laptops/**`)는 `LAPTOPGG_ADMIN_API_TOKEN`(32자 이상)이 필요하다. 비어 있으면 해당 경로는 열리지 않는다.
- 가격 유효기간은 `LAPTOPGG_PRICE_MAX_AGE`(기본 `48h`)로 조정한다. 전체 환경변수 예시는 [laptopgg.env.example](ops/env/laptopgg.env.example)에 있다.

## 테스트

```bash
./gradlew test
./gradlew :web-app:bootJar
npm ci
npx playwright install --with-deps chromium webkit
npm run test:ui
python3 -m unittest discover -s tests/ops -v
python3 -m unittest discover -s ops/tests -v
```

PostgreSQL/Flyway 통합 테스트는 `POSTGRES_INTEGRATION_TESTS=true`와 `POSTGRES_INTEGRATION_JDBC_URL`·`POSTGRES_INTEGRATION_USERNAME`·`POSTGRES_INTEGRATION_PASSWORD`를 설정해 실행한다. CI 구성은 [ci.yml](.github/workflows/ci.yml), UI 검사 상세는 [tests/ui/README.md](tests/ui/README.md)를 본다.

## AI 기능

키가 없거나 `LAPTOPGG_AI_ENABLED=false`(기본값)이면 AI는 꺼지고 규칙 기반 해석으로 동작한다. AI를 켜려면 다음을 설정한다.

```bash
export LAPTOPGG_AI_ENABLED=true
export OPENAI_API_KEY=<OpenAI API 키>
# 선택: LAPTOPGG_AI_MODEL, LAPTOPGG_AI_TIMEOUT(기본 5s), LAPTOPGG_AI_MAX_COMPLETION_TOKENS(기본 400), LAPTOPGG_AI_REASONING_EFFORT(기본 none), LAPTOPGG_AI_DAILY_LIMIT_USD(기본 1), LAPTOPGG_AI_MONTHLY_LIMIT_USD(기본 10)
```

AI는 문장을 조건으로 바꾸는 보조 기능이며, Spring AI나 OpenAI SDK 없이 `POST https://api.openai.com/v1/chat/completions`를 JDK `HttpClient`로 한 번만 호출한다. 요청 본문의 `store`는 항상 `false`라 사용자 문장을 OpenAI에 저장하지 않는다. 키·한도·장애 시 규칙 해석으로 떨어지며, 호출이 실패하거나 응답이 비어 있거나 거절·잘림·JSON 아님·200 아님·시간 초과면 재시도하지 않는다. 제한 시간(기본 5초)은 응답 본문을 다 받을 때까지 전체에 걸린다. 응답은 서버에서 검증하며 상품·가격·사양·순위는 AI 응답에서 가져오지 않는다. 실제 병합 기준은 용도·휴대 빈도·운영체제·우선순위 등에서 AI 값이 우선하고, 예산은 규칙이 우선한다. 최대 무게·최소 RAM·최소 저장 공간·화면 크기 범위는 규칙만으로 정하고 AI에 묻지 않는다. 문장에 윈도우만 언급하면 윈도우 포함 제품만 허용하고, 프리도스 수용·윈도우 직접 설치·윈도우 라이선스(제품키) 보유 등 근거가 분명할 때만 `WINDOWS_SELF_INSTALL`을 함께 허용한다. AI가 근거 없이 `WINDOWS_SELF_INSTALL`을 돌려줘도 서버에서 제거하고, 남은 목록이 없으면 규칙 해석 값을 쓴다. 상품 문구를 해석하는 AI 호출은 없앴다. 키·사용자 문장·응답 본문은 로그에 남기지 않고, 호출 요약과 실패 시 예외 종류 이름 또는 HTTP 상태 숫자만 남긴다.

## 문서

- 설계·패키지·추천 규칙: [docs/v2/design.md](docs/v2/design.md)
- UI·접근성 기준: [docs/ui-design.md](docs/ui-design.md)
- 배포·출시 절차: [docs/v2/release.md](docs/v2/release.md)
- 복구·오프사이트 백업: [ops/RECOVERY.md](ops/RECOVERY.md)
- 서버 운영 Runbook: [ops/RUNBOOK.md](ops/RUNBOOK.md)
- 자동화 봇: [docs/v2/automation.md](docs/v2/automation.md)
- 쿠팡 상품 운영: [docs/coupang-catalog.md](docs/coupang-catalog.md)
- 관리자 카탈로그 API: [docs/coupang-admin-api.md](docs/coupang-admin-api.md)
