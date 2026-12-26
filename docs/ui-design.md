# LaptopGG UI 기준: 2026-12-26 개편

기준일 2026-12-26. 화면 작업은 Kotlin/Spring Boot/Thymeleaf와 일반 CSS/JavaScript만 사용한다. React나 UI 라이브러리, 새 npm 패키지, 인라인 스타일·인라인 스크립트는 도입하지 않는다. 값은 `web-app/src/main/resources/static/styles.css`의 `:root` 토큰과 컴포넌트 규칙을 기준으로 한다.

## 토큰

| 변수 | 값 | 용도 |
|---|---|---|
| `--paper` | `#FFFFFF` | 페이지, 카드, 입력 배경 |
| `--wash` | `#F3F5F7` | 결과·폼 배경, 보조 카드, 보조 버튼 |
| `--ink` | `#17202B` | 본문, 제목, 주 행동 버튼 |
| `--sub` | `#55606E` | 보조 설명, 날짜, 라벨 |
| `--line` | `#D9DEE4` | 구분선, 입력 테두리 |
| `--tag` | `#FFDD33` | 노란 대화 화면, 결과 배지, 선택 상태, 차액 상자 |
| `--link` | `#0B5CAD` | 링크, 포커스 링 |
| `--good` / `--good-wash` | `#0A6B45` / `#E8F5EE` | 충분, 긍정 상태 |
| `--warn` / `--warn-wash` | `#8A4B00` / `#FFF3DF` | 주의, 부족, 추가 질문 |
| `--bad` | `#B3261E` | 오류, 잘못된 입력 |
| `--r-card` | `24px` | 기본 카드 모서리 (결과 카드는 `28px`) |
| `--r-ctl` | `12px` | 버튼, 입력, 작은 컨트롤 |
| `--shadow` | `0 1px 2px rgb(23 32 43/.06), 0 16px 40px rgb(23 32 43/.10)` | 카드와 플로팅 컨트롤 그림자 |
| `--content` | `1120px` | 데스크톱 콘텐츠 최대 폭 |

- 글꼴: self-hosted `Pretendard Variable`, 대체 글꼴 `system-ui`, `Apple SD Gothic Neo`, `Malgun Gothic`, `sans-serif`.
- 본문 16px/1.6, `word-break: keep-all`, `overflow-wrap: anywhere`.
- 새 색을 직접 쓰지 않고 위 변수와 지정된 투명도(`rgb(23 32 43/.07)` 등)만 사용한다.
- 예전 `price-tag`(노란 가격표 모양·구멍·작은 라벨)는 사이트 전체에서 제거한다. 가격은 배경색 없는 큰 텍스트(`.price strong`, `.goods-price`, `.product-price`)로 표시한다.

## 공통 레이아웃

### 헤더·브랜드·파비콘

- 헤더 높이 64px(모바일 56px), 좌우 패딩 `max(20px, calc((100% - var(--content)) / 2))`(모바일 16px).
- 브랜드: `26×20` 노트북 SVG 마크 + `Laptop.GG` 텍스트(20px/800, 모바일 17px). 마크 안쪽 화면은 일반 화면에서 `--tag`, 노란 대화 화면(`.stage`)에서는 `--paper`다. 예전 `brand-tag` 점 모양은 쓰지 않는다.
- 아이콘: `favicon.svg`(둥근 노란 배경 `#FFDD33` 위에 짙은 노트북 마크), `favicon.ico`(16·32·48), `apple-touch-icon.png`(180)를 정적 파일로 제공한다. `<head>`에서 세 아이콘을 연결하며 해시가 붙지 않은 `/favicon.ico`, `/favicon.svg`, `/apple-touch-icon.png` 직접 주소도 올바른 Content-Type으로 200을 반환한다.
- 내비게이션: `추천받기`, `구매 전 확인`, `노트북 도감`. 각 링크는 최소 높이 44px, 15px/600, 모바일 13px.
- 푸터: `--line` 위 구분선, `--sub` 13px, 좌우 패딩은 콘텐츠 기준과 동일. 인스타그램 모음 링크와 수수료/쿠팡 파트너스 고지 문구를 유지한다.

### 버튼과 컨트롤

- `.button`: 최소 높이 52px, 좌우 22px, `--r-ctl`(12px), 16px/700, 배경 `--wash`. hover는 `#E6EAEE`, active는 `scale(.98)`.
- `.button-primary`: 배경 `--ink`, 글자 흰색. hover `#2B3747`.
- `.button-small`: 최소 높이 44px, 좌우 16px, 15px.
- `.secondary-button`, `.primary-button`, `.ghost-button`, `.chip-button`도 같은 계열 토큰을 쓴다. 터치 가능한 모든 버튼/링크/요약은 44px 이상을 유지한다.
- 입력/선택: 최소 높이 52px, `--r-ctl`, `--line` 테두리. 포커스는 `:focus-visible` 3px `--link` 링(또는 흰 카드 안 컴포저의 2px `--ink` 링)로 표시한다. 예전 `:user-invalid`의 빨간 테두리도 유지한다.
- CSP 때문에 `style` 속성, `<script>` 인라인 코드, 인라인 이벤트 핸들러를 쓰지 않는다. 애니메이션과 숨김 상태는 CSS 클래스/속성으로 제어한다.

## 홈 `/`

### 입력 화면

- `body.stage`로 헤더는 `--tag`, `.stage-band`는 `--tag` 배경, 안쪽 `.stage-in`은 최대 720px.
- H1: `어떤 노트북이 필요하세요?` (clamp 30–52px, 800, 자간 `-.035em`, 가운데).
- 컴포저 `.composer`: 흰 카드, `--r-card`(24px), `--shadow`, 패딩 12px(모바일 8px). 포커스 시 `0 0 0 2px var(--ink)` 링을 겹친다.
- 텍스트영역: placeholder `원하는 노트북을 적어 주세요`, 최소 높이 112px(모바일 124px), 18px/1.55, 최대 500자, `required`. 라벨은 `.sr-only`.
- 컴포저 바: 왼쪽 보조 버튼 링크 `직접 고를게요`(`/recommends`), 오른쪽 주 버튼 `노트북 추천 받기`.
- 해석 실패(`interpretError`)는 컴포저 안 `.form-error`로 표시하고 입력값을 유지한다.
- 예시 칩 `.pill`: `100만원 대학생`, `170만원 코딩`, `150만원 사진`. 짧은 라벨을 보여 주되 `data-example-text`에 기존 전체 문장을 담아 클릭하면 전체 문장을 채우고 즉시 제출한다. 텍스트영역에 글이 있으면 예시 영역을 숨겨 사용자가 적은 문장을 덮지 않는다. JavaScript가 없으면 예시 버튼은 숨겨 두고 기본 폼 제출만 동작한다.
- 하단: `이미 봐 둔 노트북이 있나요?` + 검색 필드 + `확인하기`(GET `/check`). 모바일에서도 입력칸과 버튼을 한 줄에 둔다. `가격 부담이 적은 노트북` + `모두 보기`(`/laptops`), 4열(모바일 2열) 상품 카드.
- 홈 상품 카드 순서: 사진 → 이름 → `화면 · RAM · SSD` 한 줄 → 가격 → (윈도우 구입비 별도인 제품은 `윈도우 구입비 별도`) → `M월 D일 확인`. 이름은 추천 결과와 같은 표시 규칙으로 `WIN11`과 사양과 같은 끝부분 `(RAM/SSD)`를 줄인다. 가격 부담이 적은 제품은 가격 오름차순이다.

### 문장 해석 중 상태

- 제출하거나 예시를 클릭하면 즉시 H1이 `AI가 문장을 읽고 있어요`로 바뀌고, 입력 카드와 예시가 보이지 않게 되며 `.waiting` 카드가 보인다.
- `.waiting`: 고정 최소 높이 없이 입력 영역 높이에 맞춰 늘어나는 흰 카드(`--r-card`, `--shadow`). 스캔 일러스트는 92px, 안쪽 여백은 24px(모바일 16px), 간격 12px이며 3줄 문장과 진행 트랙이 들어간다. 문장은 `textContent`로만 넣고 3줄로 클램프한다.
- 노란 영역 높이가 변하지 않게 입력 레이어와 대기 레이어를 같은 CSS Grid 셀에 겹쳐 두고 `visibility`/`inert`로 전환한다. 아래 콘텐츠가 위아래로 튀지 않아야 한다.
- 애니메이션은 `transform`/`opacity`만 사용한다(`scan`, `slide`, `spin`). `prefers-reduced-motion: reduce`에서는 애니메이션과 전환을 모두 멈춘다.
- 대기 중에는 제목(`h1`)으로 포커스를 옮기고, 별도 `role="status" aria-live="polite"` 영역으로 `AI가 문장을 읽고 있어요`를 알린다. 추가 대기 시간이나 가짜 단계는 두지 않는다.
- `pageshow`(bfcache 복귀)와 15초 타임아웃에서 입력 화면으로 복구하고 문장을 유지한다. 입력한 문장은 `history.state`에도 저장해 뒤로 가기로 홈에 돌아왔을 때 복원한다. 중복 제출은 막는다.

## 질문 카드 `/recommends/ask`

- `body.stage` + `.stage-band.ask-stage`(헤더 제외 뷰포트 높이) + 흰 `.ask` 카드(`--r-card`, `--shadow`, 패딩 32px/모바일 24px 20px).
- 진행 표시는 기존 `progress` 값(`index / total`)을 사용한다. 단계 막대 `.steps`는 전체 개수만큼 그리고 현재 단계까지 `.on`으로 칠하며, 숫자 텍스트는 `.sr-only`로 남긴다. 질문이 하나뿐이면(`progress == null`) 막대와 숫자를 모두 숨긴다.
- 선택지는 `.choices` 세로 1열, `.choice` 최소 높이 64px(모바일 60px), 16px/17px 700, `--wash`, 모서리 16px. 오른쪽에 화살표 SVG.
- 선택지를 누르면 즉시 `.choice.busy`(배경 `--ink`, 흰 글자)로 바뀌고 화살표를 `.spin`으로 교체한다. 제출 중에는 다른 선택과 중복 제출을 막는다. 응답이 15초 동안 없거나 `pageshow`로 돌아오면 busy 상태를 풀어 다시 누를 수 있게 한다.
- 예산 직접 입력은 같은 `.choice`·`.budget-row` 시각 규칙을 쓴다: 입력 높이 60px, 모서리 16px, 22px/800, `만원` 단위, `확인` 버튼에도 화살표와 스피너.

## 직접 선택 폼 `/recommends`

- `body.page-recommend-form`은 `--wash` 배경, `.form-shell`은 최대 760px, 위 패딩 40px(모바일 24px).
- 각 `fieldset`과 `<details class="more-conditions">`은 흰 카드(`--r-card`, 패딩 28px/모바일 20px 16px)이며 간격 12px. 구분선 `.form-divider`는 숨긴다.
- `legend`는 19px/800, 아래 16px. 선택지:
  - `.choice-list`, `.compact-list`: 데스크톱 3열, 모바일 `.purpose-list`·`.compact-list`는 2열, 그 밖의 `.choice-list`는 1열.
  - `.choice-card`/`.choice-inline`/`.compact-list label`: 최소 높이 60px(모바일 56px), 모서리 16px, 배경 `--wash`, 입력은 오른쪽 22px 원형(체크박스는 7px 둥근 사각형).
  - 선택된 항목은 배경 `--tag`, 체크 표시는 `--ink`와 흰 체크 SVG. 비활성 항목은 불투명도 45%.
  - 키보드 포커스는 해당 `label`에 3px `--link` 링. 입력 자체의 포커스 링은 숨긴다.
- 예산 입력: 180×60px, 모서리 16px, 22px/800, `만원` 단위. 빠른 예산 버튼 `.chip-button`은 44px 원형 칩, 선택 시 `--tag`.
- `조건 더 정하기`: 요약 72px, 화살표 회전, 내부 2열(700px 이상) 입력/체크박스.
- 해석 확인 화면(`from=text`)의 `.interpret-summary`는 흰 카드(`--r-card`, `--shadow`, 패딩 28px/20px 16px)로 두고 요약은 `--wash` 칩, 첫 질문 이동 링크는 `--tag` 칩으로 표시한다. `답해 주세요` `.ask-badge`는 노란 둥근 배지(12px/800)로 표시한다.
- 하단 `.form-submit-bar`: `position: sticky; bottom: 0`, 배경 `rgb(243 245 247 / .94)`, 패딩 12px 16px + safe-area, 좌우 -16px 확장. 버튼은 너비 100%, 최소 높이 60px, 18px.
- 제출하면 OS 누락 검증을 먼저 통과한 경우 `.spin`을 보이고 라벨을 `노트북을 찾고 있어요`로 바꾼다. `aria-busy`/`aria-disabled`/상태 영역을 갱신하고 중복 제출을 막는다. `pageshow`와 15초 타임아웃에서 원래 라벨과 스피너를 복구한다.
- `/check`의 상품 문구 해석 버튼도 같은 스피너 패턴으로 `AI가 문장을 읽고 있어요`를 표시하며 `pageshow`와 15초 타임아웃에서 복구한다.

## 추천 결과 `/recommends/result`

- `--wash` 배경, `.result` 패딩 36px 20px 72px(모바일 24px 16px 56px). `.result-in`은 단일 결과에서 600px, A/B 두 결과에서 최대 `--content`(1120px).
- 상단 `.result-top`: H1 `추천 결과`, `조건 바꾸기` 버튼(흰 배경 `.button.button-small`), 조건 줄, 쿠팡 파트너스 고지(구매 버튼보다 위에 한 번만).
- 카드 순서(단일·A·B 동일):
  1. `.photo` + 왼쪽 위 노란 `.badge`
  2. `.pick-name`
  3. `.price`: 큰 금액 → 라벨/확인일 → 윈도우 비용 메모
  4. `.fits`: 선택한 용도 판정(아이콘+텍스트)
  5. `.tiles`: 무게·화면·RAM·SSD 4칸
  6. `.rows`: CPU·그래픽·운영체제
  7. `.notes`: 맞는 이유 → 감수할 점 → 확인 못 함. 아이콘으로 구분하고 눈에 보이는 제목은 없앤다. 각 항목 앞에 `.sr-only` 범주(`맞는 이유:`, `감수할 점:`, `확인 못 함:`)를 둔다. 확인 못 함은 짧은 라벨을 나열한 한 문장으로 표시한다: `화면 색 범위는 확인하지 못했어요.`, 여러 항목이면 받침에 맞춘 조사로 `화면 색 범위, 배터리 용량은 확인하지 못했어요.`
  8. `.buy`: `쿠팡에서 가격 보기`(제휴 링크가 있을 때) + `자세히 보기` 두 버튼
- 데이터가 없는 사양은 해당 타일 또는 행만 조건부로 생략한다. 없는 값을 0이나 추정값으로 채우지 않는다.
- 판정 아이콘은 충분(체크 원), 가능(반쪽 체크 원), 부족(경고 삼각형), 확인 필요(물음표 원)로 모양이 다르며 색만으로 구분하지 않는다. 결과의 부족/확인 필요 판정에는 해당 아이콘을 반드시 표시한다.
- 가격 라벨:
  - 윈도우 구입비를 모르면(`windowsCostUnknown`): 라벨 `판매가`, 아래 `윈도우 구입비 별도`, 확인일 표시. 같은 사실을 확인 못 함 목록에 중복 표시하지 않는다.
  - 총비용을 알면: 라벨 `총비용`, 별도 비용 메모 없음.
- A와 B가 모두 있을 때 `.picks`의 첫 자식으로 노란 `.delta` 상자를 두고, 그 안에 모바일용 `.duo`(작은 사진·`A/B 이름`·가격 링크)를 먼저 둔다. `.duo` 링크는 각각 `#pick-a`, `#pick-b`로 스크롤한다.
- 900px 이상:
  - `.two .picks`는 2열, 9행 그리드(1행 차액 상자, 2~9행 카드 8개 행)이며 `.two .pick`은 `grid-template-rows: subgrid`로 두 카드의 사진·이름·가격·판정·타일·행·노트·버튼 행을 맞춘다.
  - `.duo`는 숨긴다. `.two .delta`는 두 열 전체 폭에 가로 배치한다.
- 900px 미만: `.duo`를 노란 차액 상자 안에서 보여 주고 카드보다 먼저 나타난다. 카드는 세로로 쌓는다.
- B가 없을 때는 차액 상자나 `더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요` 문구를 표시하지 않는다.
- cautions에서 사진 색 관련 주의(`SRGB_LOW`)는 선택한 용도에 `PHOTO_DESIGN` 또는 `VIDEO_EDIT`가 있을 때만 결과에 표시한다. 다른 주의는 숨기지 않는다. 상세 화면의 감수할 점은 기존대로 표시한다.
- 결과의 `조건을 바꿔 보면`(`.alt.adjustments`)은 흰 링크 카드 목록으로 표시한다. `자세히 보기` 링크와 모든 추적용 `data-track-*` 속성, `rel="nofollow sponsored noopener"`, `target="_blank"`는 유지한다.
- 빈 결과 `.empty-result`는 흰 카드(`--r-card`, `--shadow`)로 표시하고 완화 제안(`.relaxation-link`)은 아이콘/화살표가 있는 카드형 링크, 맞지 않은 이유는 목록으로 표시한다. 입력 오류 `.error-panel[role=alert]`도 최대 600px의 흰 카드로 표시한다.
- 결과 오류의 `처음부터 고르기`, 빈 결과의 `노트북 도감 보기`, 직접 폼의 `처음부터 다시 고르기`는 밑줄 글자 링크가 아니라 보조 `.button` 모양으로 표시한다.

## 이미지

- 표시할 때만 쿠팡 CDN 이미지 URL의 `/thumbnails/remote/<W>x<H>ex/` 크기 구간을 `/thumbnails/remote/640x640ex/`로 바꾼다(`ProductImageUrls.upgradeCoupang`, 템플릿에서는 `productImageUrl.resolve`). 저장된 URL과 DB 값은 바꾸지 않는다.
- 이미지가 없거나 로드에 실패하면 `/image-placeholder.svg`를 사용한다. 카드 이미지는 `object-fit: contain`.

## 다른 공개 화면(도감·상세·비교·점검·인스타그램·관리자)

- 이번 개편에서는 구조를 크게 바꾸지 않지만 공통 토큰을 따른다: 헤더·푸터, 52px 버튼/12px 모서리, 24px 카드 모서리와 그림자, 큰 텍스트 가격(`.product-price`).
- 기존 노란 가격표 모양은 도감 카드·상세·비교에서도 모두 `.product-price` 텍스트 가격으로 바꾼다. 가격 라벨/날짜/별도 비용 메모 규칙은 유지한다.
- 상세 화면의 상단 가격과 모바일 하단 고정 바의 `윈도우 구입비 별도` 표시는 유지한다.
- 구매 전 확인 폼의 `legend`는 직접 고르기 폼처럼 흰 카드 안쪽 패딩에서 시작한다(떠 있는 제목처럼 카드 경계에 걸치지 않는다).
- 도감/비교/점검의 기존 검색, 비교 선택 유지, 상세 연결, 점검 접기/펼치기, 추적 속성은 그대로 동작해야 한다.

## 접근성·검사

- 포커스 가능한 컨트롤은 최소 44px 터치 영역과 보이는 포커스 링을 가진다. 스피너는 `aria-hidden`이고 상태 변화는 `role=status`/`aria-live`로 알린다.
- 주요 텍스트·버튼은 360px에서 가로 넘침/잘림이 없어야 하며, 1440px에서는 결과 카드 행 정렬과 600px 단일 카드 폭을 검증한다.
- `npm run test:ui`의 Chromium 1440×900 / WebKit 360×800 검사와 `./gradlew test`로 레이아웃, 스피너·복구, 대기 카드 높이 고정, 360px 넘침, 접근성·추적을 확인한다.
