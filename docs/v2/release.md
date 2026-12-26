# v2 출시 안내

기준일 2026-12-25. 설계는 [design.md](design.md), 자동화는 [automation.md](automation.md), 서버 설치·백업·배포 상세는 [RUNBOOK](../../ops/RUNBOOK.md), 복구·오프사이트 백업·롤백 원칙은 [RECOVERY](../../ops/RECOVERY.md)를 본다. 이 문서는 v2 전환에 필요한 결정과 확인 항목만 정리한다.

## 1. 출시 전 준비

### 런타임

- 현재 운영 앱 서버는 Java 17, systemd + JAR symlink, Docker 없음이다. v2 코드는 Java 21 toolchain, Spring Boot 4.2.1, Gradle 9.9.4를 쓴다.
- 배포 전에 **Java 21 설치(예: `openjdk-21-jre-headless`) 또는 컨테이너 전환**을 결정한다. 컨테이너 전환 시 `ops/docker/Dockerfile`과 [compose](../../ops/docker/compose.yml)는 Java 21 JRE와 512MB 메모리 제한·읽기 전용 루트를 전제로 한다. systemd 방식은 [laptopgg.service](../../ops/systemd/laptopgg.service)와 [RUNBOOK](../../ops/RUNBOOK.md)의 Web App Setup을 따른다.
- 앱 서버 1GB 메모리에서 힙(`JAVA_OPTS`, 현재 예시 `-Xmx384m`)과 startup/readiness 시간을 배포 전에 확인한다. 컨테이너를 쓰면 compose가 `postgres` 프로필만 쓰고 `deploy` 프로필의 `127.0.0.1` 바인딩을 쓰지 않는 점을 확인한다.

### 환경변수 키

운영 파일은 [laptopgg.env.example](../../ops/env/laptopgg.env.example)을 기준으로 하되 아래 키를 확인한다. 비밀번호·토큰·해시는 저장소·로그·명령 인수에 남기지 않는다.

| 구분 | 키 |
|---|---|
| 프로필·DB | `SPRING_PROFILES_ACTIVE=postgres,deploy`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_FLYWAY_BASELINE_ON_MIGRATE=false` |
| 풀·서버 | `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE`, `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE`, `SERVER_TOMCAT_THREADS_MAX`, `SERVER_TOMCAT_THREADS_MIN_SPARE`(선택), `SPRING_LIFECYCLE_TIMEOUT_PER_SHUTDOWN_PHASE` |
| JVM·보안 | `JAVA_OPTS`, `APP_SECURITY_PASSWORD_BCRYPT_STRENGTH`, `LAPTOPGG_ADMIN_USERNAME`, `LAPTOPGG_ADMIN_PASSWORD_HASH`(BCrypt 해시), `LAPTOPGG_ADMIN_API_TOKEN`(32자 이상) |
| 카탈로그·가격 | `LAPTOPGG_AFFILIATE_ONLY`(기본 `true`), `LAPTOPGG_PRICE_MAX_AGE`(기본 `48h`), `LAPTOPGG_WINDOWS_LICENSE_WON`(선택, 없으면 별도 비용) |
| AI(선택) | `LAPTOPGG_AI_ENABLED`(기본 `false`), `OPENAI_API_KEY`, `LAPTOPGG_AI_MODEL`, `LAPTOPGG_AI_DAILY_LIMIT_USD`, `LAPTOPGG_AI_MONTHLY_LIMIT_USD`, 필요 시 `LAPTOPGG_AI_TIMEOUT`, `LAPTOPGG_AI_MAX_RETRIES`, `LAPTOPGG_AI_MAX_COMPLETION_TOKENS`, `LAPTOPGG_AI_REASONING_EFFORT`, `LAPTOPGG_AI_STORE` |
| 백업·알림 | [offsite.env.example](../../ops/env/offsite.env.example), [alert.env.example](../../ops/env/alert.env.example)의 키. 설치는 [RECOVERY](../../ops/RECOVERY.md) 1절 |

`LAPTOPGG_ADMIN_PASSWORD_HASH`와 `LAPTOPGG_ADMIN_API_TOKEN`이 없으면 해당 관리자 경로는 열리지 않는다. AI 키가 없거나 비어 있으면 AI는 꺼지고 규칙 해석으로 동작한다.

### 백업 직전 확인

배포 전에 최신 백업이 정상인지 확인한다. 절차·명령은 [RUNBOOK의 DB Backup](../../ops/RUNBOOK.md)과 [RECOVERY의 복구 연습](../../ops/RECOVERY.md)에 있다. 최소한 다음을 확인한다.

- [ ] DB 서버 `laptopgg-backup.timer`의 최근 실행이 성공했고 검증된 덤프가 있으며 `check-backup-age.sh`가 통과한다.
- [ ] 오프사이트 암호문·`.sha256`이 최신이고, 오프라인 개인키 보관과 복호화·복원 연습 결과를 알고 있다.
- [ ] DB 여유 공간이 있다(V19~V21은 컬럼·테이블 추가만 함). 문제가 있으면 배포하지 않는다.
- [ ] 배포 전 현재 릴리스 JAR과 이전 rollback 대상(`readlink -f app.jar`, `ls -lt releases`)을 확인한다.

## 2. 배포 순서

1. Java 21 런타임 준비와 환경변수 키를 확인한다.
2. 변경을 main에 반영하거나 소유자가 수동 배포를 시작한다. 수동 배포는 `gh workflow run ci.yml --ref main`을 쓴다. PR은 배포하지 않는다.
3. CI가 UI 검사(26개)와 서버 검사·PostgreSQL/Flyway 검증·JAR 빌드를 실행한다. 두 job이 모두 성공해야 같은 run의 검증된 `web-release-<sha>` JAR로 배포 job이 실행된다.
4. Deploy Web이 JAR를 `/home/ubuntu/laptopgg/releases/<sha>/`에 올리고 `app.jar` symlink를 교체한 뒤 `laptopgg`를 재시작한다. 앱 기동 시 Flyway가 V19~V21을 포함한 미적용 마이그레이션을 적용한다.
5. readiness 확인이 실패하거나 재시작이 실패하면 배포 workflow가 이전 symlink로 자동 롤백한다. 성공하면 오래된 release를 정리한다.
6. 운영에서 [확인 목록](#3-확인-목록)을 확인한다. 자세한 서버 동작은 [RUNBOOK의 Deploy Flow](../../ops/RUNBOOK.md)를 본다.

## 3. 확인 목록

### 주소

- `https://laptopgg.com/`(홈), `/laptops`, `/recommends`, `/instagram`, `/sitemap.xml`, `/robots.txt`, 공개 상품 상세 `/laptops/{id}`가 열리고 레이아웃·가격·링크가 정상인지 확인한다. 옛 `/check`는 `/laptops`로 301 되는지 확인한다.
- 서버 내부에서 `http://127.0.0.1:8080/actuator/health/readiness`가 성공하고, 공개 Nginx/Cloudflare 경로에서 `/actuator/*`와 `/api/crawl/*`가 노출되지 않는지 확인한다. 배포 후 CDN을 거친 공개 브라우저에서 CSS·JS·폰트의 내용 해시 URL이 반영됐는지 확인한다.

### 관리자 API

- 토큰 없이 `GET /api/admin/laptops/quality`가 401인지 확인한다.
- 유효한 Bearer 토큰으로 `GET /api/admin/laptops/quality`가 200과 `issues`·`counts`·`total`을 돌려주는지 확인한다.
- 같은 토큰으로 `GET /api/admin/laptops/insight/demand?days=14`가 200과 `gaps`·`emptyConditions`·`slotConversion`을 돌려주는지 확인한다.
- `/admin/laptops` 브라우저 로그인이 동작하는지 확인한다. 토큰·비밀번호를 명령 기록이나 보고서에 남기지 않는다.

### 가격 배치 1건

- 가격 갱신 방식이 승인된 경우에만 승인된 배치로 실제 상품 1건을 갱신한다. 공식 Open API 또는 승인 확인 전이면 이 항목을 실행하지 말고 "미실행"으로 기록한다(오프라인 합성 검사는 `price-tracking-fixtures` workflow뿐이며 실제 가격 갱신이 아니다).
- API 응답이 200이고 `price`·`priceCheckedAt`이 갱신됐는지 `GET /api/admin/laptops/{id}`로 확인한다. 가격이나 링크가 바뀌었으면 `laptop_offer_price_history`에 한 줄이 생겼는지 읽기 전용 조회로 확인하고, 바뀌지 않았으면 이력이 늘지 않고 확인 시각만 갱신됐는지 본다.
- 공개 상세에서 표시 가격과 확인일이 맞는지 확인한다. 실패하면 기존 가격·확인 시각이 유지되는지 보고, 날짜만 연장하지 않는다.

## 4. 롤백

기본 조작은 [RUNBOOK의 Manual rollback](../../ops/RUNBOOK.md)과 [RECOVERY의 앱 롤백](../../ops/RECOVERY.md)을 따른다. 이전 JAR로 symlink를 되돌리고 `laptopgg`를 재시작한 뒤 readiness와 주요 화면을 확인한다. Docker 방식도 이전 JAR를 넣은 이미지로 교체하고 DB 볼륨은 되돌리지 않는다.

- **확인한 것**: 2026-12-25에 합성 데이터로 v1 → v2 → v1 기동과 등록·조회를 확인했다.
- **확인하지 않은 것**: 운영 데이터로 v1 롤백을 확인하지 않았다. 운영 적용 전에 복구 연습 DB에서 이전 JAR 기동·Flyway 검증·JPA 스키마 검증·주요 조회를 확인한다.
- 스키마는 자동으로 되돌리지 않는다. Flyway 마이그레이션은 추가만 하므로 새 컬럼·테이블은 남는다. 이전 JAR가 미래 마이그레이션 검증이나 새 데이터를 해석하지 못하면 즉시 새 JAR로 되돌리고 수동 스키마 수정 없이 전방 수정 배포를 준비한다.
- v2는 `laptop_profile`·`recommendation_score`를 갱신하지 않는다. v1로 되돌리면 전환 뒤 v2에서 등록한 상품은 옛 추천에 나오도록 다시 저장해야 한다([design.md](design.md) 8절).

## 5. 출시 후 관찰

- **첫 1시간**: readiness, 재시작 횟수, 5xx, startup 로그의 Flyway/JPA 오류, 관리자 인증 401/403 급증 여부.
- **첫 24시간**: 추천 결과 없음·제외 사유 분포, 품질 목록의 `STALE_PRICE`·`SPEC_ISSUE`·`MISSING_EVIDENCE` 추이, 수요 집계(`/api/admin/laptops/insight/demand`)의 `insight_daily` 기록 여부, AI 사용 한도·실패 로그(입력 원문 비노출).
- **48시간 이후**: 가격 확인이 48시간을 넘긴 상품이 추천에서 빠지는지, 가격 갱신 배치가 성공했는지.
- **매일**: 백업·오프사이트·백업 나이 타이머와 `OnFailure` 알림, 디스크·메모리, 공개 화면 가격·링크 표시. 백업/복구 세부는 [RUNBOOK](../../ops/RUNBOOK.md), [RECOVERY](../../ops/RECOVERY.md)를 본다.

## 6. 알려진 한계

- v2 코드·테스트는 Java 21 기준이나 운영 서버는 Java 17이다. 운영 배포와 롤백은 합성 데이터 외에는 검증하지 않았다.
- 쿠팡 파트너스 자동 접근·가격 갱신 방식은 2026-12-04 보도 이후 공식 문구를 확인하지 못했다. 공식 Open API 전환 또는 승인 확인 전까지 가격 갱신은 소유자 결정 사항이다([automation.md](automation.md)).
- 48시간 가격 유효기간은 실시간 가격 일치를 보장하지 않는다. 가격 갱신이 2일 멈추면 오래된 가격 상품이 추천에서 빠져 후보가 줄 수 있다.
- AI는 문장을 조건으로 바꾸는 보조 기능이며 키·한도·장애 시 규칙 해석으로 떨어진다. 현재 코드는 용도·휴대 빈도·운영체제·우선순위 등에서 AI 값을 우선하고, 예산·최대 무게·최소 RAM·최소 저장 공간·화면 크기는 규칙 값을 우선한다(규칙 값이 없으면 문장에 숫자와 단위가 있는 AI 값만 쓴다). 운영체제는 윈도우만 언급하면 윈도우 포함 제품만 허용하고, 프리도스 수용·윈도우 직접 설치·윈도우 라이선스 보유 등 직접 설치 근거가 분명할 때만 `WINDOWS_SELF_INSTALL`을 함께 허용한다. AI가 근거 없이 `WINDOWS_SELF_INSTALL`을 돌려줘도 서버에서 제거하고 남은 목록이 없으면 규칙 값을 쓴다.
- 추천 CPU·GPU 등급은 실측 벤치마크가 아닌 스펙 기반 휴리스틱이다. 색 정확도·배터리 실사용 시간 등 확인되지 않은 값은 표시하지 않는다.
- 저가 상품·특정 조건의 공백은 코드만으로 해결되지 않으며 수요 분석의 `gaps`로 발굴에 넘긴다.
- 백업은 같은 클라우드 계정·리전의 복제본과 설정된 오프사이트 저장소에 의존한다. 오프사이트·알림의 실제 운영 동작은 [RECOVERY](../../ops/RECOVERY.md)의 미검증 항목을 본다.
- 운영 데이터 기준 v1←v2 롤백 호환성, 외부 branch protection, 실제 휴대폰·운영 계정에서의 종단 확인은 아직 검증하지 않았다.
