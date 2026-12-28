# LaptopGG 개발 규칙

## 실제 구성과 공통 UI

Java 21, Spring Boot 4.2.1, Gradle 9.9.4, Thymeleaf, 일반 CSS/JavaScript.
React나 UI 라이브러리로 전환하지 않는다. 모듈은 `recommendation-engine`(Spring·DB에 의존하지 않는 순수 Java 추천 엔진)과 `web-app` 두 개다. `web-app` 패키지는 `catalog`, `pricing`, `advice`, `ai`, `insight`, `comment`, `question`, `web`, `config`, `recommendation`이며 의존 방향은 `web → advice/ai/insight/comment/question → pricing/catalog → recommendation-engine`이다.

정적 파일은 `web-app/src/main/resources/static/`의 `styles.css`(공통 스타일), `fonts.css`(로컬 Pretendard), `ui.js`(이미지 대체·미리보기·공유·숨김 확인·이벤트 수집), `recommendation-form.js`(추천 입력 동작)다. 공통 head/header/footer/hidden fields/product image는 `templates/fragments/layout.html`, 도감 카드는 `templates/fragments/catalog.html`에 있다.

페이지 템플릿(`web-app/src/main/resources/templates/`)의 역할:

- `home.html`: 홈·최근 상품·자연어 조건 입력
- `recommendation-form.html`: 추천 조건 입력(`/recommends`), `recommendation-result.html`: 추천 결과(`/recommends/result`)
- `compare.html`: 노트북 비교(`/compare`)
- `catalog.html`: 노트북 도감(`/laptops`), `laptop-detail.html`: 상품 상세(`/laptops/{id}`)
- `questions.html`: 직접 문의 목록·작성(`/questions`), `question-thread.html`: 문의 상세·글쓴이 답글·삭제
- `admin/questions.html`: 문의 관리 목록, `admin/question-thread.html`: 큐레이터 답글·삭제
- `instagram.html`: 인스타그램 모음(`/instagram`)
- `admin/laptops.html`: 관리 목록, `admin/laptop-detail.html`: 관리 상세, `admin/laptop-edit.html`: 관리 등록·수정, `admin/display-color.html`: 화면 색 사양 관리
- `error/application-error.html`: 오류 화면

## UI 변경 전 확인

- 루트와 해당 하위 AGENTS.md를 읽고 실제 체크아웃을 기준으로 조사한다.
- 공통 파일의 모든 호출부, 화면, 테스트, fixture, 배포 workflow까지 영향을 확인한다.
- 요청 파라미터, `th:object`/`th:field`, JavaScript의 ID/data 속성을 함께 확인한다. 추천 입력·결과 화면은 `RecommendationNeeds`·`RecommendationFormPageModel` 같은 화면 모델을 컨트롤러가 직접 모델에 넣는다(`RecommendationPageController`의 `/recommends`, `/recommends/result`). 관리자 폼은 `form`(`AdminLaptopForm`)이다. 중첩 모델은 field 이름에 접두사를 만들어 서버 바인딩을 깨뜨릴 수 있다.
- 추천 로직과 DB 스키마 변경을 UI 변경에 섞지 않는다. 사용자 동작·검증·오류 처리를 보존한다. 댓글 내용은 기존 DB 한도 255자와 입력창/공통 생성·수정 validator가 일치해야 한다. 경계값 저장과 초과 요청 거부를 검사한다.
- 추천 규칙·등급·판정·비용 계산은 `recommendation-engine`에서만 바꾸고 `docs/v2/design.md`의 해당 규칙을 함께 수정한다.
- Flyway 마이그레이션은 새 파일을 추가만 한다. 이미 적용된 마이그레이션 파일은 고치지 않는다.
- 별도 브랜치에서 작업한다. 승인 없이 main push/병합/배포하지 않는다.

## 디자인·반응형·접근성

`docs/ui-design.md` 기준과 기존 CSS 변수를 사용한다. 흰색·중립색과 절제된 강조색, 정상 한글 자간, 일관된 간격·글자 크기·44px 컨트롤·작은 모서리를 유지한다. 중복/미사용 CSS는 삭제하며 덮어쓰기, 불필요한 `!important`, 고정 높이, absolute 배치로 문제를 가리지 않는다.

모바일 우선 360~1440px. 페이지 `overflow-x:hidden` 금지. 유동 열, `min-width:0`, 긴 제목·URL 줄바꿈으로 해결한다. 필요한 표 등의 내부 스크롤만 허용한다. 이미지 비율과 `object-fit:contain`을 유지하고 누락/실패 이미지를 처리한다.

레이블, 실제 radio/checkbox, 선택/비활성/오류 상태, 명확한 `:focus-visible`, 키보드 조작, 본문 건너뛰기를 유지한다. hover만으로 필수 정보를 전달하지 않는다. 모달/팝오버 추가 시 Escape, 초점 이동·복귀, 열기·닫기 검사를 함께 만든다. 장식 애니메이션은 피하고 필요한 모션은 `prefers-reduced-motion`을 지원한다.

## 실행 기준

변경 영향과 위험에 맞는 최소한의 검사를 선택한다. UI 검사는 `npm run test:ui` 하나이며 Chromium 1440×900과 WebKit 360×800에서 배치·상호작용 검사를 실행한다.

- 문서·주석·UI에 영향 없는 변경: 관련 정적 검사 또는 서버 테스트만 수행한다.
- 한 화면의 문구·스타일·동작: `npm run test:ui -- --grep 'detail:'`처럼 영향 화면만 실행하고 모바일·데스크톱을 직접 확인한다.
- 공통 CSS/fragment/입력 동작이나 여러 화면 변경: 전체 `npm run test:ui`를 실행한다. 599/600, 899/900 경계는 stress 검사에 포함된다.
- 화면 사진 비교는 하지 않는다. 색·간격 같은 외관은 직접 확인한다.
- 서버 변경은 관련 Gradle 테스트/빌드로 검증한다. 데이터 저장·인증·입력 검증·접근성·핵심 사용자 동작은 비용 때문에 생략하지 않는다. 기능 검증과 화면 크기별 배치 검증을 구분한다.
- 코드 변경·새 실패·미해결 우려 없이 성공한 검사를 반복하지 않는다. 동일 결과물을 CI에서 검증했다면 같은 전체 검사를 로컬에서 다시 할 필요는 없다. 실패 수정 후에는 영향 검사부터 재실행하고 넓은 영향이 확인될 때만 확대한다.
- assertion과 자동 대기로 성공 조건을 증명한다. 고정 sleep과 모든 DOM 쌍의 겹침 비교는 금지하고 의미 있는 형제 카드·컨트롤·hit-test로 제한한다.

## 브라우저와 실패 처리

UI를 바꾼 화면은 Playwright MCP 또는 실제 Playwright 브라우저로 대표 모바일·데스크톱에서 확인한다. 긴/누락/빈/오류 상태는 변경과 관련된 상태를 선택한다. 이미 확인한 화면을 새 이유 없이 전부 재검토하지 않는다. 에뮬레이션을 실제 휴대폰 검사라고 보고하지 않는다.

실패하면 보고서 요약부터 읽고 실패한 항목의 스크린샷·DOM 좌표·trace로 원인을 확인한다. 필요한 assertion을 삭제해 실패를 숨기지 않는다. 오탐은 의도한 중첩·내부 스크롤과 근거를 문서화한 뒤 대상을 조정한다.

## 격리

UI 테스트는 `:web-app:uiServer`가 실행하는 `going9.laptopgg.ui.UiTestServer`(`web-app/src/test/java/going9/laptopgg/ui/UiTestServer.java`)와 테스트 클래스패스, loopback:18080, 생성/종료 시 사라지는 H2와 서버 측 합성 데이터만 사용한다. 운영 DB/API/계정/메일/유료 API는 사용하지 않는다. 외부 상품 이미지·폰트는 로컬 fixture/폰트로 통제하고 운영 환경변수를 상속하지 않는다. 브라우저 API mock으로 서버 초기 HTML을 대체했다고 가정하지 않는다.

비밀번호/세션/토큰을 코드·로그·Git·스크린샷에 남기지 않는다. 댓글 테스트 자격정보는 매번 생성하고 요청 본문이 기록되는 trace를 끈다. 테스트 시작 시 새 DB와 fixture가 생성되고 종료 시 프로세스 그룹과 DB가 정리된다. 기존 서버 재사용을 금지한다.

## 완료 보고

변경 화면/동작·디자인 결정·주요 파일, 실제 명령·성공/실패/skip 수, 브라우저/뷰포트, 직접 시각 검토한 화면, MCP 결과/미사용 이유, 보고서/스크린샷/trace 위치, CI와 실제 배포 의존성, 미검증 사항을 보고한다. 고정 fixture 화면과 실제 DB에 제출/저장한 통합 동작을 구분한다. 실행하지 못한 검사를 성공이라고 하지 않는다. 외부 branch protection은 확인 없이 보장하지 않는다.

정적 CSS·JavaScript·폰트는 Spring content resource chain과 Thymeleaf `@{...}`로
내용 해시 URL을 생성한다. 공통 템플릿에 원본 정적 파일 경로를 직접 쓰지 말고,
CSS 안의 폰트 URL과 preload URL이 같은 버전인지 검사한다. 배포 후 CDN을 거친
공개 브라우저에서 리소스 반영도 확인한다.

동일 커밋의 UI 검사·서버 검사·빌드를 한 번 실행한다. 배포 job은 두 검사에 의존하고 같은 run의 검증된 JAR artifact를 사용한다. 배포에 동일 검사를 다시 추가하지 않는다. 수동 배포도 CI workflow의 main 실행을 사용한다.
