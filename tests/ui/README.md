# LaptopGG UI 검사

실제 Spring MVC/Thymeleaf 서버를 Playwright Test로 검사한다. React나 프런트 개발 서버는 사용하지 않는다. 루트에서 명령을 실행한다.

## 설치와 서버

JDK 21, Node 24/npm, Ubuntu 24.04 기준. 다른 OS에서도 실행할 수 있다.

```bash
npm ci
npx playwright install --with-deps chromium webkit
npm run test:ui:server
```

`npm install --save-dev --save-exact @playwright/test@1.64.0`으로 구성했고 lockfile을 고정했다. 설치와 실제 브라우저 검사는 로컬 Ubuntu 24.04에서 수행했다.

수동 서버는 `http://127.0.0.1:18080`에서 동작한다. 준비 확인은 `curl -fsS http://127.0.0.1:18080/actuator/health/readiness`. 종료는 실행 터미널의 Ctrl+C. 종료 후 같은 curl이 연결 실패해야 한다. 서버 래퍼가 Gradle/JVM 프로세스 그룹에 종료 신호를 전달한다.

`npm run test:ui`는 서버 실행·readiness 확인·종료를 자동 처리한다. 수동 서버를 종료한 뒤 실행한다. 다른 서버를 재사용하지 않으며 18080이 이미 사용 중이면 실패한다. DB는 기동 시 생성되고 프로세스 종료 시 사라진다. 같은 작업 디렉터리에서 UI 서버 시작과 별도 Gradle 빌드를 동시에 실행하지 않는다. 서로 생성 중인 Java 클래스/JAR를 읽어 컴파일 실패가 발생할 수 있다.

## 실행

```bash
npm run test:ui
npm run test:ui -- --grep 'form:'
npm run test:ui -- --grep 'results:' --project=webkit-360
```

Chromium 1440×900과 WebKit 360×800에서 배치·상호작용 검사를 실행한다. 1440 프로젝트의 stress 테스트는 599/600, 899/900 경계를, 360 프로젝트의 도감 테스트는 320px 헤더를 추가로 확인한다. DOM 준비·폰트 준비·이미지 로드·assertion과 Playwright 자동 대기를 사용하며 고정 sleep이 없다.

화면 사진 비교는 하지 않는다. 의도한 화면 변경마다 기준 이미지를 다시 만들어야 했고 CI에서 결함을 찾은 기록이 없어 제거했다. 색·간격 같은 외관은 직접 확인한다.

## 페이지·상태와 준비 조건

| 화면 / 상태 | 진입 / 준비 | 검증 |
| --- | --- | --- |
| 홈·도감 | GET `/`, `/laptops` | 홈 진입점·예시·최근 상품과 가격, canonical·SEO, 도감 검색·카테고리·이미지, 상세 연결, 오래된 가격 상품의 구매 버튼·스티키 바 숨김 |
| 관리자 | GET `/admin/laptops`, `/admin/quality`, `/admin/demand`, `/admin/ai-usage` | 합성 인증·noindex, 메뉴·상품 목록·검색·사진·상세·편집·화면 색 사양, 노출 중단 취소, 품질·수요·AI 사용량 화면 |
| 추천 입력 | GET `/recommends` | 예산 프리셋, radio/checkbox·비활성/선택, 조건 더 정하기, 본문 건너뛰기·키보드 초점, 운영체제 미선택 제출 차단, 스티키 제출 바, 공유·이벤트 수집 |
| 추천 결과 | 문장 입력·조건 제출 실제 결과 | A+B 카드, 조건 요약, 추천 이유·감수할 점, 총비용·판매가, 공유·조정 링크, 모바일 `.duo`, 다시 고르기 |
| 조건 수정 | 결과의 「조건 바꾸기」 | 예산·용도·함께 하는 일·휴대·OS 재표시, 다시 제출 |
| 상세 / 긴 제품명 | GET `/laptops/1`, `/laptops/27` | 이미지 비율, 원화 가격, 긴 한글/영문 제목과 괄호 유지, 판정 7개, 섹션 순서·접힘, 구매 버튼·제휴 고지, 댓글 접힘 |
| 가격 변동 | GET `/laptops/29`, `/laptops/28`, `/laptops/1` | 최저·최고·현재 지표, 그래프 크기·히트 영역, 변동 내역 키보드 열기, 변동 없는 상품 안내, 기록 없는 상품 미표시 |
| 누락 | GET `/laptops/26` | 가격 확인 불가, 이미지 placeholder, 미확인 사양 표시 |
| 이미지 요청 실패 | 상세 2의 image src를 없는 로컬 주소로 변경 | 상세 2의 로컬 placeholder 대체 |
| 빈 결과 | 예산 10만원 결과, 조건 완화 제안 | 카드 없음, 맞지 않은 이유 1~3개, 완화 링크 3개·금액·클릭 추적, 도감·공유 |
| 404 | GET `/nope`, `/laptops/999999` | 상태 코드, 한국어 오류 화면, API JSON 오류, 홈·추천 복귀 |
| 400 | GET `/laptops/invalid-id`, `/recommends/result?budget=0&purpose=NOPE` | 바인딩·입력 검증 오류, 다시 고르기 |
| 폼 검증 | 홈 빈 문장 제출, 운영체제 미선택 제출 | 제출 차단, `:user-invalid`·오류 메시지, 입력·필드 초점, 오류 테두리 |
| 댓글 / 403 | 프로젝트별 상세 2~3 | 255자 실제 DB 생성, 256자 생성/수정 요청 400 거부와 데이터 보존, 잘못된 비밀번호 거부, 수정·새로고침 후 유지, 삭제·새로고침 후 없음, 수정 details의 Enter 열기/닫기 |
| 긴 제품명·안내 문장/URL / 경계 | 실제 결과 후 DOM 스트레스 + 599/600, 899/900 | 줄바꿈·배치·가림·가로 넘침 |
| 대기·스피너 상태 | 실제 홈/폼·문장 카드 제출과 15초 타이머, `pageshow` | 대기 카드·문장 표시, 영역 높이 고정, reduced motion 정지, 중복 제출 차단, 15초·`pageshow` 복구 |
| 결과 카드 배치 | 실제 A/B·단일·빈 결과 | 600px 단일 카드, 900px 이상 subgrid 행 정렬, 가격·버튼 높이 일치, 모바일 `.duo` 링크, 360px 넘침 없음 |

`layout.js`는 문서 가로 넘침, 의미 있는 형제 카드/컨트롤 겹침, 주요 텍스트·버튼 잘림, 주요 행동 hit-test/44px 터치 영역, 이미지 로드와 `object-fit: contain`을 검사한다. label/input 같은 의도한 중첩이나 모든 DOM 쌍을 비교하지 않는다.

## 격리와 통합 범위

`web-app/src/test/java/going9/laptopgg/ui/UiTestServer.java`는 테스트 클래스패스에서만 실행된다. 기존 `application-test.yml`을 재사용하며 JVM 인자로 loopback/port/H2 driver/url/계정/create-drop/Flyway off를 강제한다. DataSource URL도 fixture 삽입 전에 검사한다. 앱은 web 전용 클래스패스만 쓴다. 운영 환경변수와 JVM 주입 변수를 래퍼에서 제거한다.

29개 합성 노트북과 가격 이력·사양 근거·인스타 컬렉션을 서버 측 JDBC로 생성한다. 실제 추천 서비스·JPA query·Thymeleaf를 사용한다. DB 스키마를 UI 작업에 변경하지 않는다. 이미지와 구매 링크는 loopback fixture, 폰트는 저장소의 로컬 OFL 폰트다. 브라우저의 loopback 외 요청은 차단한다. 메일/유료 API/외부 쓰기 호출이 없다.

댓글은 프로젝트별 다른 노트북 ID로 충돌을 피하고 기존 실제 컨트롤러·Bcrypt·DB 저장 로직을 사용한다. 기존 저장 한도 255자를 입력창과 공통 생성/수정 validator에 맞추고 경계값을 실제 저장하여 확인한다. 매번 생성한 비밀번호를 코드/로그/Git에 저장하지 않는다. HTTP 본문이 남는 trace는 댓글 파일에서만 끈다.

긴 추천 이유·오류 안내·URL은 별도로 DOM을 늘리는 배치 스트레스 검사다. 서버의 초기 HTML 데이터를 browser API mocking으로 바꿨다고 주장하지 않는다. 결과·상세·오류 화면은 고정 서버 fixture이고, 추천 제출·정렬·이동·댓글은 실제 서버/H2 통합 검사다. H2 검사는 운영 PostgreSQL 데이터나 실제 휴대폰 검사를 대신하지 않는다.

## 실패 분석과 증거

```bash
npx playwright show-report output/ui/report
npx playwright show-trace output/ui/results/<실패한-테스트>/trace.zip
```

`output/ui/results.json`, HTML report, 실패 screenshot, error-context, trace가 생성된다. 별도 실행 전에 보존하려면 해당 디렉터리를 `output/ui/<실행명>` 아래 복사한다. trace가 없는 댓글 실패는 screenshot/DOM 상태/서버 로그로 분석한다. 이전 실행 증거도 `output/ui/` 아래에 수동 보관한다.

스크린샷과 DOM 좌표로 실제 가림/넘침 원인을 찾고, trace에서 URL·제출 파라미터·응답 상태를 확인한다. 원인을 수정한 후 영향 검사를 먼저 다시 실행한다. 새 변경·실패·미해결 우려 없이 성공한 전체 검사를 반복하지 않는다. assertions 삭제·skip으로 실패를 숨기지 않는다. 네이티브 검증 말풍선처럼 의도된 중첩은 먼저 해당 상태를 확인한 뒤 Escape 및 Tab으로 다음 컨트롤에 초점을 옮겨 닫는다.

## CI와 로컬 차이

`.github/workflows/ui.yml`은 재사용 workflow이며 `ci.yml`이 한 번 호출한다. CI의 `deploy` job은 `needs: [ui, test]`로 UI 검사와 서버 검사가 모두 성공한 뒤에만 `deploy-web.yml`을 호출한다. 배포는 같은 workflow run의 `web-release-<sha>` artifact를 내려받아 사용하며 검사·DB 준비·JAR 빌드를 반복하지 않는다. main push와 CI workflow의 수동 실행이 같은 경로를 따른다. 수동 배포는 `gh workflow run ci.yml --ref main`으로 실행한다. feature 브랜치를 `--ref`로 지정하면 검사만 수행하고 배포하지 않는다. PR에서는 배포·운영용 artifact 업로드가 실행되지 않는다. UI는 H2라 별도 DB service가 필요 없고, 서버 단위/PostgreSQL 통합 테스트는 기존 job의 PostgreSQL 16 service DB를 사용한다.

실패 시에만 HTML·스크린샷·trace·JSON을 `ui-checks-<run_id>` artifact에 1일 보관한다. 성공한 UI 검사 결과는 업로드하지 않는다. 로컬 `output/`은 Git에 넣지 않는다. 로컬은 증거를 수동 보관한다.

웹 JAR는 job 간 전달에만 사용하고 배포가 끝나거나 실패·생략되면 `cleanup` job이 같은 run의 임시 JAR artifact를 삭제한다. 정리가 실행되지 못한 경우에도 1일 후 만료된다. 배포를 재시도할 때는 삭제된 JAR를 내려받는 deploy job만 재실행하지 말고 CI 전체를 다시 실행한다. 서버에 보관된 릴리스와 롤백 파일에는 영향을 주지 않는다.

2026-10-14 GitHub API 조회에서 main branch protection은 `Branch not protected`(404), rulesets는 `[]`였다. PR 병합 차단을 보장하지 않는다. 관리자가 이 변경으로 실행되는 `UI Checks / UI Checks` 체크(새 설정의 예상 이름, 원격 실행으로 확인)와 기존 `test` 체크를 required로 지정하고, 우회/관리자 정책을 검토해야 한다. 실제 Actions 실행의 체크 이름을 확인한 뒤 지정한다. 후속 요청으로 원격 push·병합·배포를 실행했다. 보호 설정은 변경하지 않았다. 실행 결과는 CI run과 `output/ui/` 증거로 확인한다.
