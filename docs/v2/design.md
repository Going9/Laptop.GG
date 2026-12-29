# Laptop.GG v2 설계

기준일 2026-12-25. 작업 브랜치 `feat/v2-overhaul`(기준 `origin/main` 98ea025).

## 1. 현황 요약

| 항목 | 확인한 사실 |
|---|---|
| 코드 | Kotlin 1.9.25, Spring Boot 3.5.14, JDK 17, Gradle 16개 모듈. 은퇴한 다나와 크롤러 코드는 제거했다 |
| 기준선 테스트 | 328개, 실패 0, 건너뜀 9(PostgreSQL 필요) |
| 앱 서버 | OCI, Ubuntu 24.04, 2 vCPU, 메모리 1GB, Java 17, systemd + JAR symlink, Docker 없음 |
| DB 서버 | OCI, PostgreSQL 16.16, DB 45MB, 확장 기능은 plpgsql뿐 |
| 상품 | laptop 8,539행, 그중 공개(제휴 활성) 101개. 100만원 이하 3개, 프리도스 30개 |
| 가격 | 매일 10:30 소유자 PC의 systemd 타이머가 관리자 API로 갱신. 이력은 `laptop_offer_price_history` |
| 백업 | 매일 pg_dump → 임시 DB 복원 확인 → 앱 서버로 SFTP 복제. 같은 클라우드 계정 안에만 있고 저장 시 암호화·원격 알림이 없음 |
| 배포 | main 병합 → CI → JAR 업로드 → readiness 확인 → 실패 시 이전 JAR 자동 복귀 |

## 2. 기술 결정

| 결정 | 선택 | 이유 |
|---|---|---|
| 언어 | Java 21, Kotlin 제거 | 요구사항. 웹 쪽 코드가 약 5천 줄이라 혼용 기간을 두지 않고 한 브랜치에서 조각별로 옮긴다 |
| 프레임워크 | Spring Boot 4.2.1 | 3.5.x는 2026-06-30에 무료 지원이 끝났다. 4.2.x는 2027-12-31까지 |
| AI | OpenAI Chat Completions 직접 HTTP 호출 | 73MB OpenAI SDK와 Spring AI를 싣지 않아 메모리 1GB 서버 부담을 줄인다 |
| 빌드 | Gradle 9.x | Boot 4.2는 Gradle 8.14 이상 또는 9.x를 요구한다 |
| 화면 | Thymeleaf SSR + 일반 CSS/JavaScript | 검색 노출과 초기 속도에 유리하고, 메모리 1GB 서버에 Node 프로세스를 추가하지 않아도 된다 |
| 모듈 | `recommendation-engine`(순수 Java) + `web-app` | 추천 규칙이 Spring·DB에 의존하지 못하도록 컴파일 단계에서 막는다. 나머지는 패키지로 구분한다 |
| DB | 기존 PostgreSQL, 마이그레이션은 추가만 | 기존 표와 컬럼을 지우거나 이름을 바꾸지 않는다. 다나와 레거시 정리는 예외다. V1~V21 파일은 한 글자도 수정하지 않는다 |
| 크롤러 | 제거 | 다나와 크롤러와 관련 레거시 코드·DB를 제거했다 |

도입하지 않는 것: Kubernetes, 마이크로서비스, 메시지 큐, Redis, 벡터 DB, React.

## 3. 패키지 경계 (web-app, `going9.laptopgg`)

| 패키지 | 책임 |
|---|---|
| `catalog` | 상품·판매 옵션 엔티티와 저장소, 관리자 등록·수정, 공개 도감 조회, 인스타그램 컬렉션 |
| `pricing` | 제휴 가격 이력, 신선도, 가격 추이 |
| `advice` | 엔진 호출, 추천·비교·구매 전 검증 유스케이스 |
| `ai` | 자연어 조건 해석, 비용 한도, 호출 제한 |
| `insight` | 사용자 행동 집계, 수요·품질 분석 |
| `comment` | 댓글 |
| `question` | 공개 문의·답글, 비밀번호 검증, 큐레이터 제품 카드 |
| `web` | 컨트롤러, 화면 모델, 오류 처리, SEO |
| `config` | 보안, 시계 등 설정 |

의존 방향은 `web → advice/ai/insight/comment/question → pricing/catalog → recommendation-engine`이다. 아래 패키지가 위 패키지를 import하지 않는다.

## 4. 판매 옵션

`laptop` 한 행이 쿠팡 판매 옵션 하나다. 같은 모델의 다른 구성은 별도 행이고 `model_family`로 묶는다. 별도 offer 테이블은 만들지 않는다.

추천 자격(모두 만족해야 한다):

1. `affiliate_active = true`이고 `affiliate_url`이 `https://link.coupang.com/...`이다.
2. `source_product_url`에 `itemId`와 `vendorItemId`가 있어 연결되는 옵션을 특정할 수 있다.
3. `offer_status = 'AVAILABLE'`이다.
4. 가격이 0보다 크고 `price_checked_at`이 48시간 이내다(설정으로 변경 가능).
5. 사양 이상 검사에서 보류되지 않았다.
6. 이동 빈도가 `DAILY`이면 무게가 확인되어 있어야 한다. 무게가 없으면 `REQUIRED_UNKNOWN`으로 제외한다.

수수료율은 데이터로 저장하지 않고 엔진 입력에도 없다.

### 제조사

- `laptop.manufacturer`는 `varchar(32) NOT NULL`이다. `recommendation-engine`의 `Manufacturer` enum이 값(`SAMSUNG` 등), 표시 이름(`삼성전자` 등), AS 등급(1~3)을 한곳에 정의한다. DB·관리자 응답·`GET /api/laptops`·`LaptopOffer`에는 enum 값을 쓴다.
- V24가 기존 행의 제품명 첫 낱말을 대소문자 구분 없이 대조해 백필한 뒤 NOT NULL로 바꾼다. 지원 표기는 삼성·삼성전자·Samsung, LG·LG전자, HP, 델·DELL, 애플·Apple, 마이크로소프트·Microsoft, 레이저·Razer, MSI, 에이수스·ASUS, 레노버·Lenovo, 에이서·Acer, 기가바이트·Gigabyte다. 첫 낱말로 확인하지 못한 행이 하나라도 있으면 마이그레이션이 실패하며 기존 값은 지우거나 바꾸지 않는다.
- 관리자 등록·수정 API는 `manufacturer`를 선택으로 받는다. 생략하면 제품명 첫 낱말로 정하고, 둘 다 확인할 수 없으면 400과 `제조사를 확인할 수 없어요.`를 돌려준다. 보낸 값이 이름에서 찾은 제조사와 다르면 400으로 거절한다. 이름을 바꾸면 제조사를 다시 정한다. `manufacturer`를 보내지 않는 기존 등록 프로그램도 제품명으로 그대로 등록된다.
- 관리자 조회 응답과 `GET /api/laptops` 응답에는 `manufacturer` 값을 포함한다. 관리자 화면에는 이 값만 표시하고, 방문자 화면에는 AS 등급이나 티어를 표시하거나 언급하지 않는다. `LaptopOffer`는 제조사를 전달하지만 이번 단계에서는 추천 순위·필터에 사용하지 않는다.

**구매 링크 노출은 추천 자격과 같다.** 추천·상세·비교·도감의 구매 링크는 모두 위 1~5 조건을 만족할 때만 노출한다. 가격 확인이 48시간을 넘은 상품은 금액과 확인 날짜만 보여주고 구매 링크는 숨기며, "최근에 확인한 가격이 없어 다시 확인하는 중이에요."라고 안내한다.

## 5. 추천 엔진 규칙

입력 `BuyerNeeds`:

- `budgetWon`(필수, 넘으면 제외), `primaryPurpose`, `secondaryPurposes`
- `carry`: DAILY / SOMETIMES / HOME
- `allowedOs`: WINDOWS_PREINSTALLED / WINDOWS_SELF_INSTALL / MACOS 중 하나 이상, `hasWindowsLicense`. WINDOWS_SELF_INSTALL은 프리도스·리눅스 등 미포함 제품뿐 아니라 윈도우 포함 제품도 허용한다(내부적으로 WINDOWS_PREINSTALLED를 함께 채운다). 문장 해석에서는 윈도우만 언급하면 WINDOWS_PREINSTALLED만 쓰고, 프리도스 수용·윈도우 직접 설치·윈도우 없어도 됨·윈도우 미포함 수용·윈도우 라이선스 보유처럼 직접 설치 근거가 분명할 때만 WINDOWS_SELF_INSTALL을 함께 넣는다. 부정·반대 표현은 직접 설치로 보지 않는다.
- 조건(`required`, `preferred`, `categoryPreferred`): `required`는 꼭 지킬 조건, `preferred`는 사용자가 말한 되도록 조건, `categoryPreferred`는 카테고리의 되도록 조건이다. 각 조건은 `Condition → 값` 불변 맵 `Conditions`로 담는다.
- `asWeight`: 카테고리의 AS 중요도(`HIGH` / `NORMAL` / `LOW`)
- `priority`: BALANCED / PERFORMANCE / PORTABILITY
- `carryCharger`: 충전기를 함께 들고 다니는지

조건 enum `Condition`은 `web-app`의 `needs-template.json` 칸 이름과 같은 key, 비교 방향(`MIN`, `MAX`, `EQUALS`, `INCLUDE`, `EXCLUDE`), 제품 값을 읽는 방법, 단위를 한곳에 둔다. `carry`, `os`, `license`, `priority`, `charger`를 뺀 템플릿 칸은 모두 여기에 있어야 하며 `NeedsTemplateCatalog`가 시작할 때 확인한다. 조건은 `weight`, `ram`, `ramUpgrade`, `storage`, `screenMin`, `screenMax`, `cpuTier`, `gpuTier`, `resolution`(가로 화소), `brightness`, `refreshRate`, `color`(sRGB % 기준, P3 90%=sRGB 95%, NTSC 72%=sRGB 100%), `battery`, `usbC`(USB-C 충전), `brandInclude`, `brandExclude`, `asTier`(제조사 AS 등급, 최대)다. `LaptopOffer`에도 USB-C 충전 값을 이어 준다. `Requirements`는 `required`를 돌며 값이 없는 제품을 `REQUIRED_UNKNOWN`으로 제외하고, `Preferences`와 `Relaxations`도 조건 이름별 분기 없이 조건을 돌며 처리한다.

용도 `Purpose`: DOCUMENT(문서·강의), CODING, PHOTO_DESIGN, VIDEO_EDIT, LIGHT_GAME(롤·발로란트), HEAVY_GAME, CAD_3D.
판정 `Fit`: UNKNOWN / INSUFFICIENT / POSSIBLE / SUFFICIENT.

### 칩 등급

`chips.csv` 한 파일에서 정규식으로 찾는다. 찾지 못하면 기본값을 주지 않고 UNKNOWN으로 둔다.

CPU 등급: 1 저전력 입문(N100, Core 3, Ryzen 5 40, Ryzen 3 30, Ryzen 110, 7330U·7335U), 2 기본(i5-1334U, 120U, 150U, 115U, Core 5 320, Core 7 350·360, Ryzen 7730U, Ryzen 5 125·130, Ryzen 210, Ryzen 7235HS·7440U·7535U·8440U), 3 무난(Ultra 125U·255U·226V·258V·322·325·355, 12600H, Ryzen 155·160·440, Ryzen 7533HS·150·7535HS·7640HS·7735U·8540U·8640HS, Ryzen 7 170·220·230·AI 340·430·435, Snapdragon X·X2P-42), 4 빠름(125H·210H·220H·240H·250H·255H·270H·356H·358H·368H·386H·388H, 12650H·12800H·12900H·13905H, Ryzen 6800H·6800HS·6900HS·6900HX·7435HS·7645HX·7840U·8745H·8745HS·250·260·AI 350·445·450, 애플 M4·M5·M6), 5 최상(285H, 12600HX·12650HX·12800HX·12850HX·12900HX·13500HX·13600HX·13850HX·13900HX·13950HX·235HX·245HX·265HX·270HX·285HX·290HX, i5-14500HX, i7-13645HX·14650HX, Ryzen 8840HX·9850HX·7945HX3D·8940HX·9955HX3D·388·392·475, AI HX 370, 애플 Pro·Max).

GPU 등급: 0 기본 내장(Intel Graphics, Intel Arc Graphics, Iris Xe, 세부 이름이 없는 Radeon Graphics·Arc, Radeon 820M), 1 좋은 내장(Radeon 680M·660M·740M·760M·780M·840M·860M·890M, Arc 130V·140V·140T·130T·7코어·8코어, Adreno, 애플 기본형), 2 강한 내장·입문 외장(Arc B370·B390은 내장 GPU로 본다, RTX 2050·3050, RTX PRO 500, 애플 Pro·Max), 3 RTX 4050·5050·PRO 1000, 4 RTX 4060·5060·4070·PRO 2000, 5 RTX 5070·PRO 3000, 6 RTX 5070 Ti·4080·4090·5080·5090·PRO 4000·5000. RTX PRO 500과 5000은 숫자 경계로 구분한다.

- Apple A18 Pro는 CPU 2(Apple M1과 같은 등급), GPU 1(애플 기본형)이다. Pro 접미사가 있어도 M 계열 Pro 규칙을 적용하지 않는다.

숫자만 있는 모델명(예: `350`)은 제조사 값과 함께 해석한다.

### 용도별 판정

| 용도 | 충분 | 가능 |
|---|---|---|
| DOCUMENT | CPU 2+, RAM 16+ | CPU 1+, RAM 8+ |
| CODING | CPU 3+, RAM 16+, 저장 512+ | CPU 2+, RAM 16+ |
| PHOTO_DESIGN | CPU 3+, RAM 16+, 저장 512+, 색역 sRGB 95% 또는 P3 90% 이상 확인 | CPU 3+, RAM 16+ |
| VIDEO_EDIT | CPU 4+, RAM 32+, GPU 3+, 저장 1000+ (맥은 CPU 4+, RAM 24+) | CPU 3+, RAM 16+, GPU 2+ (맥은 GPU 1+) |
| LIGHT_GAME | GPU 1+, CPU 3+, RAM 16+ | GPU 0+, CPU 2+, RAM 8+ |
| HEAVY_GAME | GPU 4+, CPU 1+, RAM 16+ | GPU 3+, CPU 1+, RAM 16+ |
| CAD_3D | GPU 4+, CPU 4+, RAM 32+ | GPU 3+, CPU 3+, RAM 16+ |

- 맥과 스냅드래곤은 게임과 CAD에서 INSUFFICIENT다. 국내 프로그램 호환 제한을 이유로 적는다.
- 외장 GPU의 TGP가 확인됐고 60W 미만이면 HEAVY_GAME 판정을 한 단계 낮춘다.
- 판정에 필요한 값이 없으면 UNKNOWN이다. 단, 다른 확인된 값만으로 이미 미달이면 INSUFFICIENT다.
- HEAVY_GAME은 CPU 등급이 확인된 경우에만 판정한다. CPU 등급이 없으면 UNKNOWN이다.

### 고르는 순서

1. 추천 자격 → 필수 조건 → 운영체제 → 총구매 비용이 예산 이내인지 → 고른 용도(주 용도와 부가 용도) 전부의 판정이 POSSIBLE 이상인지 순서로 거른다. 부가 용도 판정이 INSUFFICIENT면 PURPOSE_INSUFFICIENT, UNKNOWN이면 PURPOSE_UNKNOWN으로 제외한다. 탈락 이유를 센다. 이 탈락 조건은 점수와 별개로 그대로 유지한다.
2. 필수 조건을 확인할 값이 비어 있으면 만족한 것으로 치지 않고 제외한다. 이유는 "확인되지 않음"으로 구분한다.
3. 남은 후보마다 구매자에 대한 맞춤 점수(0~100)를 한 번 계산한다. 계산은 `recommendation-engine`의 package-private `MatchScore`에 모은다. 항목은 용도 성능(`perf`), 화면 품질(`display`), 배터리 시간(`battery`), 무게(`weight`), 화면 크기(`screen`), 저장 공간(`storage`), RAM(`ram`), 가격(`price`), 운영체제 포함(`os`), RAM 증설 가능(`upg`), 주사율(`refresh`), 스냅드래곤 호환(`compat`) 12개다. 항목 값은 0~1이고, 가중치는 `MatchScore`의 이름 있는 가중치 상수와 구매자 조건(용도, 이동 빈도, 우선순위)으로 계산한 `weights`다(용도별 성능 가중치는 `Purpose`로 찾는다). 점수는 앞의 12개 항목의 가중평균에 100을 곱한 값에서 되도록 조건의 `가중치 × 모자란 정도(0~1)`를 뺀 값이다. 가중치는 사용자 조건 14, 카테고리 조건 2이고, `asTier`는 카테고리에서 `HIGH` 13·`NORMAL` 3·`LOW` 0, 사용자가 말했으면 20이다. 모자란 정도는 `MIN`이면 (원하는 값−실제 값)÷(원하는 값의 절반), `MAX`이면 (실제 값−원하는 값)÷(원하는 값의 30%)이고 1을 넘지 않는다. 등급(`cpuTier`, `gpuTier`, `asTier`)은 한 단계 모자라면 0.6, 두 단계부터 1, 참·거짓과 제조사는 1, 값을 모르면 0.5다. 이 숫자는 `PreferenceScore` 상수에 모으고, `MatchScore`의 다른 가중치는 바꾸지 않는다. 값이 비어 있는 제품도 기본값으로 예외 없이 점수를 낸다.
4. 그래픽 세기는 `GpuPower`의 고정 목록(정규식, 세기, 기준 전력)으로 계산한다. RTX 5060 115W를 100으로 두고, TGP가 있으면 `(TGP/기준 전력)^0.45`를 0.25~1.15로 제한해 곱하며, TGP가 없으면 기준 전력의 70%로 본다. 이 표와 가중치는 가상 구매자 60명의 심사 결과로 맞춘 값이므로 감으로 바꾸지 않는다.
5. A는 점수가 높은 순 → 총비용이 낮은 순 → 가격 확인이 최신인 순 → id가 작은 순으로 첫 번째다. 같은 점수·비용이면 최신 가격 확인과 id가 순서를 정한다. A·B의 `Pick`은 점수를 소수 첫째 자리까지 반올림해 담고, `/api/recommendations`는 그 값을 `score`로 내보낸다. 화면에는 점수를 표시하지 않는다.
6. 매일 휴대(`DAILY`)이고 A가 무거움(`Preferences.isHeavyWeight`)이면 무게가 확인된 2kg 미만 후보에 아래 기존 선택 순서를 먼저 적용해 이유를 유지한다. 없으면 그 후보 중 점수가 A보다 14점 넘게 낮지 않은 후보를 `PICK_ORDER`로 골라 `LIGHTER`로 선택하되 A가 스냅드래곤이 아니면 스냅드래곤은 제외하며, 그래도 없으면 전체 후보에 아래 기존 순서를 적용한다. B는 A가 아닌 후보 중 매일 휴대(`DAILY`)에서 2.0kg 이상이면서 A보다 무거운 후보, A가 스냅드래곤이 아닌데 스냅드래곤인 후보를 뺀다. `asWeight`가 HIGH이고 A의 AS 등급이 3이면, 먼저 AS 등급이 2 이하이고 점수가 A보다 12점 넘게 낮지 않은 후보 중 점수가 가장 높은 하나를 `SERVICE`로 고르고, 없으면 아래 순서로 돌아간다. 그 밖에는 먼저 「더 싸다」 조건(총비용이 A의 88% 이하이고 점수가 A보다 14점 넘게 낮지 않음)을 만족하는 후보에서 `점수 + 25 × (1 − B비용/A비용)`이 가장 큰 하나를 B로 고른다. 없으면 점수가 A보다 7점 넘게 낮지 않고 A와 다른 강점이 있는 후보 중 점수가 가장 높은 하나를 B로 고른다. 강점 종류는 `CHEAPER`, `SERVICE`, `LIGHTER`, `FASTER`, `RAM`, `BATTERY`, `BIGGER_SCREEN`, `BETTER_DISPLAY` 순서로 먼저 맞는 것을 쓰며, NORMAL의 `SERVICE`는 점수 차 10점 이내이고 AS 등급이 2 이하인 후보다. `LIGHTER`는 A보다 0.2kg(가끔 휴대는 0.3kg) 이상 가벼움, `FASTER`는 게임·영상·CAD 용도에서 그래픽 세기가 A의 1.2배 이상, `RAM`은 A의 1.5배 이상, `BATTERY`는 배터리 항목 값이 A보다 0.2 이상(집 제외), `BIGGER_SCREEN`은 A보다 2형 이상 큼, `BETTER_DISPLAY`는 화면 품질 항목 값이 A보다 0.2 이상 크다.
7. B가 없으면 한 대만 보여준다. A도 없으면 이유와, 조건 하나만 바꿨을 때 가능한 가장 작은 변화를 최대 3개 구한다. 제안 순서는 윈도우 직접 설치 허용, 부가 용도 하나 빼기, 예산 올리기, 윈도우 직접 설치+예산 올리기, 조건 완화, macOS 허용이다. 조건 완화는 `Condition` 하나와 새 값(`Relaxation.Kind.CONDITION`)으로 표현하며 예전 `RAISE_WEIGHT`, `LOWER_RAM`, `LOWER_STORAGE`, `WIDEN_SCREEN`, `DROP_RAM_UPGRADE`를 합쳤다. 조건 완화가 여럿이면 원래 값에서 바뀌는 비율이 작은 것부터 정렬해 앞의 세 개까지만 남긴다. 결과 화면은 `relaxations` 앞에서부터 최대 2개를 서로 다른 제품의 큰 카드로 보여주고(배지는 바꿔야 할 조건: 「예산 1,390,000원이면」, 「윈도우를 직접 설치하면」, 「직접 설치하고 예산 1,290,000원이면」, 「롤·발로란트를 빼면」, 「맥북도 괜찮다면」, 「무게 1.4kg까지 보면」 등), 2장이면 PC에서는 A·B처럼 가로 두 칸으로 나란히 놓아 높이와 단추를 맞추고 휴대폰에서는 위아래로 쌓는다. 카드로 못 보여준 제안만 기존 목록에 남긴다. 제안이 하나도 없으면 기존 빈 결과 화면을 그대로 보여준다. 부가 용도 하나 빼기는 고른 부가 용도를 하나씩 빼 본 결과 중 점수 순 첫 후보가 총구매 비용이 가장 낮은 제안 하나만 넣고, 하나를 빼도 결과가 없으면 넣지 않는다.
8. A가 있어도 조건 하나(선호 하나)를 양보하면 A와 B 중 더 싼 쪽보다 5만원 이상 싸지는 제품이 있으면 한 줄로 알려준다.

- 윈도우 직접 설치+예산 올리기 제안은 윈도우 포함만 허용 중이고 직접 설치를 허용해도 예산 내 후보가 없을 때만 만든다. 직접 설치를 허용한 조건에서 예산만 넘어 제외된 고른 용도 전부 POSSIBLE 이상 상품 중 가장 싼 상품이 윈도우 미포함이고, 예산만 올리기 제안의 상품보다 싸거나 예산만 올리기 제안이 없을 때만 넣는다(같은 제안을 두 번 내지 않는다). value는 그 상품의 총비용을 예산으로 올린 값이고 예시 상품도 그 상품이다.

추천 이유(`NoteFactory.buildReasons`): 실제로 점수를 올린 장점은 항목 값이 0.75 이상인 것만 `가중치 × 항목 값`이 큰 순서로 최대 3개 고른다. 용도 판정 문구(`PRIMARY_FIT_OK`, `SECONDARY_FIT_OK`)와 OS 문구(`OS_INCLUDED`)는 기존처럼 별도로 두고 이 3개에 넣지 않는다.
- 그래픽(게임·영상·3D가 주 용도이고 주 용도 판정이 `SUFFICIENT`): 「그래픽이 좋아 영상 편집에 여유가 있어요(RTX 5060, 115W).」 그래픽 이름은 `RTX`·`GTX`로 시작하는 짧은 이름만 뽑아 쓰고(「RTX PRO 2000」, 「RTX 5070 Ti」 포함), TGP가 없으면 이름만 괄호에 넣는다. `RTX`·`GTX`가 없는 내장 그래픽·맥 이름은 괄호를 뺀다.
- 무게(집 제외): 「1.2kg이라 매일 들고 다니기 가벼워요.」 가끔 휴대면 「가끔」.
- 화면(밝기와 해상도를 둘 다 알고 밝기 400니트 이상): 「화면이 밝고 또렷해요(500니트, 2880×1800).」
- 색(사진·영상 용도이고 색역 기준 충족): 「색 표현이 넓어 사진·영상 작업에 좋아요.」
- 배터리(집 제외): 「배터리 용량이 넉넉해요(70Wh).」
- RAM 24GB 이상: 「RAM 32GB라 여러 작업을 함께 해도 넉넉해요.」
- 저장 공간 1000GB 이상: 「저장 공간이 1TB라 넉넉해요.」
- 가격(총비용이 예산의 80% 이하): 「예산보다 60만원 덜 들어요.」 만원 단위로 내린다.
- 카드에는 이 중 용도·OS 문구를 뺀 추천 이유를 최대 3개 보여주고 `ResultShortCopy.reason`은 문장을 그대로 쓴다.

추천 결과 화면의 카드와 선택 안내:
- A 배지는 「가장 잘 맞는 추천」, B 배지는 종류에 따라 「더 저렴한 선택」, 「AS가 편한 선택」, 「더 가벼운 선택」, 「그래픽이 더 강한 선택」, 「RAM이 더 넉넉한 선택」, 「배터리가 더 큰 선택」, 「화면이 더 큰 선택」, 「화면이 더 좋은 선택」이다. B가 있을 때 A 배지 앞에는 「A 」, B 배지 앞에는 「B 」를 붙인다.
- A/B 차이 띠 제목은 B가 비싸면 「B는 310,000원 더 내면」, 싸면 「B는 310,000원 아끼는 대신」, 같으면 「B는 같은 가격에」다. 차이 목록은 좋아져요·나빠져요·달라져요 방향마다 이름표를 한 번만 쓰고 항목을 가운뎃점(·)으로 이어, PC에서는 방향별 줄로 가지런히 두고 휴대폰에서는 이름표 오른쪽에서 항목 단위로 줄을 바꾼다.
- A/B 선택 안내 문장(`differenceAdvice`)은 종류마다 하나다. `CHEAPER`는 「가격을 아끼려면 B, 아니면 A가 맞아요.」, `SERVICE`는 「AS가 편한 제품을 원하면 B, 아니면 A가 맞아요.」, `LIGHTER`는 기존 무게 안내, `FASTER`는 기존 그래픽 안내, `RAM`·`BATTERY`·`BIGGER_SCREEN`·`BETTER_DISPLAY`는 각각 RAM·배터리·화면 크기·화면 품질을 원할 때 B를 권하는 문장을 쓴다. 예전 이점 점수용 안내와 `fallbackAdvice`는 쓰지 않는다.
- 사용자 되도록 조건(`preferred`)이 어긋나면 조건별 주의 문구를 보여 주고, 카테고리 되도록 조건(`categoryPreferred`)은 문구를 내지 않는다. 방문자에게 보이는 문구에는 「티어」·「등급」이라는 말을 쓰지 않는다. 예: 「배터리가 59Wh라 원하는 65Wh보다 적어요.」, 「AS가 편한 제조사가 아니에요.」
- 카드 조각은 `fragments/recommendation-pick.html` 하나이며 A·B·조건 완화 제안 카드가 같은 조각을 쓴다. 조건 완화 제안 카드의 단추는 「쿠팡에서 가격 보기」, 「자세히 보기」, 「이 조건으로 추천 보기」이고 구매 단추 통계는 A·B와 같다.
- 추천 이유의 "색 표현이 넓어…" 장점은 `PHOTO_DESIGN`·`VIDEO_EDIT`가 주 용도나 부가 용도에 있을 때만 쓴다.
- A/B 차이 문구의 CPU·GPU 등급 변화는 부품 이름과 함께 "처리 속도가 한 단계 빨라요(…→…)", "그래픽 성능이 한 단계 높아요(…→…)"로 쓰고, 두 단계 이상이면 "크게"로 표현한다. 내려가면 반대 표현을 쓰고 부품 이름이 없으면 괄호를 뺀다.
- 상품 상세의 "감수할 점"은 조건과 무관한 `generalCautions`(윈도우 미포함, RAM 8GB 이하, 증설 불가, 저장 공간 256GB 이하, 밝기 300니트 미만, sRGB 95% 미만, 무게 2.0kg 이상, 스냅드래곤·맥 호환성. 기존 문구 재사용)에서 최대 6개를 쓴다.
- 조건 조정 결과가 실제로 바뀌었으면 더 비싼 제품이 되어도 바뀐 제품을 그대로 보여준다.
- 조건 하나를 양보하면 더 싸지는 제품 안내는 "영상 편집을 빼면 제품명, 877,280원까지 내려가요."처럼 제품명과 가격을 포함한다.

총구매 비용 = 판매가 + (윈도우 미포함이고 라이선스가 없으면 윈도우 구입비). 구입비 설정값이 없으면 더하지 않고 "윈도우 직접 설치 필요"를 확인되지 않은 비용으로 표시한다. 충전기 무게는 데이터가 없으므로 `carryCharger`가 켜져 있으면 확인되지 않은 정보로 알린다.

### 사양 이상 검사

화면 크기별 무게(13형 이하 0.7~1.9, 14형 0.75~2.3, 15·16형 0.95~3.6, 17형 이상 1.2~4.5kg), 배터리 20~100Wh, 밝기 150~2000니트, 존재하지 않는 CPU·내장 GPU 조합(예: Core Ultra 356H + Arc B390)을 검사한다. Arc B370·B390은 내장 GPU로 보고 가능한 CPU 조합(B370은 338H, B390은 358H·368H·388H)만 통과시킨다. 걸리면 추천에서 보류하고 관리자 품질 화면에 올린다. 도감에는 남는다.

## 6. 구매 전 검증

추천·상세·비교·도감의 구매 링크/버튼은 모두 4절 추천 자격의 1~5 조건을 만족할 때만 노출한다. 가격 확인이 만료된 상품은 구매 링크 대신 금액과 확인 날짜만 보여준다.

## 7. 조건 모델과 AI 사용 경계

### 조건 모델 (`RecommendationNeeds`)

- 조건은 `카테고리(category) + 함께 하는 일(also) + 예산(budgetWon) + 바꾼 칸(changes)` 하나로 표현한다. `category`는 `needs-template.json`의 11개 카테고리 중 하나이고, `also`는 최대 3개다.
- 완성된 템플릿은 `NeedsTemplateCatalog`의 카테고리 기본값(필수 `must`, 선호 `want`, `carry`, `os`, `asWeight`)에 사용자 변경을 덮어써 만든다. AI 응답을 검증해 합치는 `NeedsTemplateValidator`와 주소·폼의 조건이 같은 `NeedsTemplateMerger`를 쓴다. `also` 카테고리는 `must`/`want`만 더 까다로운 값(MIN은 큰 값, MAX는 작은 값)으로 합치고 `carry`, `os`, `asWeight`는 주 카테고리 값을 쓴다.
- 완성된 템플릿은 `TemplateNeedsAdapter`가 엔진 `BuyerNeeds`로 옮긴다. 용도는 카테고리 `purpose`, 함께 하는 용도는 `also`의 `purpose`다. 템플릿 `must`는 `required`, 사용자가 말한 `want`는 `preferred`, 카테고리가 정한 `want`는 `categoryPreferred`로 나누고 `asWeight`도 카테고리 값을 넘긴다.
- 사용자 `MUST`는 그 칸의 카테고리 `must`와 `want`를 모두 바꾸고, `WANT`는 `want`만 바꾼다. `set=field:OFF`는 그 칸의 조건을 모두 끈다. `carry`, `os`, `priority`, 제조사 목록처럼 MUST/WANT 구분이 의미 없는 칸은 값으로만 바꾼다.
- 주소는 `/recommends/result?category=COMMUTER&also=LIGHT_GAME&budget=1500000&set=weight:MUST:1.3&set=asTier:MUST:2&set=ram:WANT:32` 형식이다. 사용자가 말한 값과 AI 해석·예전 주소에서 온 값은 카테고리 기본값과 같아도 `set`으로 남긴다. 조건 고르기 화면에서는 이미 `set`에 있던 칸이거나 카테고리와 다르게 고른 칸만 `set`으로 남긴다.
- 예전 주소와 `GET /api/recommendations`의 `purpose`, `carry`, `os`, `maxWeight`, `minRam`, `must` 같은 매개변수는 계속 받는다. `DOCUMENT`는 `carry=DAILY`이면 `STUDENT`, 아니면 `OFFICE`이고 `os`가 `MACOS`뿐이면 `MACBOOK`, `CODING`→`DEVELOPER`, `PHOTO_DESIGN`→`PHOTO`, `VIDEO_EDIT`→`VIDEO`, `CAD_3D`→`CAD`로 바꾼다. `carry`와 `os`는 `set`으로 옮기고, 예전 `must`에 없는 제약 칸은 `WANT`로 옮긴다. 화면 주소는 303으로 새 주소로 이동하고 API는 이동 없이 답한다.
- 도감 상세와 비교 화면도 같은 조건 주소를 받아 새 조건 주소로 링크를 만든다.

### 템플릿 파일 (`needs-template.json`)

- `web-app/src/main/resources/going9/laptopgg/ai/needs-template.json`이 필드 22개, 카테고리 11개, 필드별 `label`과 선택지 `options`의 유일한 원본이다. 시작할 때 `NeedsTemplateCatalog`가 읽어 알 수 없는 필드, 범위를 벗어난 값, 잘못된 옵션을 검사하고 잘못이 있으면 기동을 실패한다.
- AI에 보내는 필드 설명과 카테고리 목록에는 `label`과 `options`를 넣지 않는다. 화면의 칸 이름·선택지 문구는 이 파일에서 가져온다.
- 화면에서 방문자에게는 `티어`, `등급` 같은 내부 용어를 쓰지 않는다. 조건 표시의 CPU는 「CPU 문서용 이상, CPU 무난한 성능 이상, CPU 빠른 성능 이상, CPU 최상급」, 그래픽은 「좋은 내장 그래픽 이상, RTX 3050급 이상, RTX 4050·5050급 이상, RTX 5060급 이상, RTX 5070급 이상, RTX 5080급 이상」처럼 쓴다. AS가 3인 제조사를 나쁘게 말하는 문구도 넣지 않는다.

### AI 호출

- AI는 문장을 카테고리와 바꿀 칸으로만 바꾸는 보조 기능이며 상품·가격·사양·순위는 AI 응답에서 가져오지 않는다. Spring AI와 OpenAI SDK 없이 JDK `HttpClient`로 `POST https://api.openai.com/v1/chat/completions`를 한 번 호출하고 `store`는 항상 `false`, `max_completion_tokens`는 800이다.
- 응답 스키마는 `category`, `also`, `budget({value,quote})`, `changes([{field,value,level,quote}])`, `unmatched`만 받는 strict JSON이며 필드·카테고리 enum은 템플릿 파일에서 만든다. 지시문은 고정 지시문 뒤에 템플릿의 필드와 카테고리를 JSON으로 붙인다.
- 서버는 인용문을 NFKC·공백 제거·소문자화해 문장에 실제로 있는지 확인하고 길이 2 미만이면 버린다. `quoteNumber` 칸과 예산은 인용문의 숫자를 확인해 숫자가 없으면 `MUST`를 `WANT`로 낮추고 `downgraded`에 남긴다(예산은 낮추지 않고 기록만 한다). TB·테라는 1024를, 기가·기가바이트는 GB로, 만원은 10000을 곱하고, 키로·킬로·킬로그램은 kg로 본다. 화면 크기는 내림해 정수로 저장·비교하며, 무게는 「초반·중반·후반·대」가 붙은 같은 1kg 구간을 인정한다. 그래픽카드 이름이 인용문에 있으면 AI가 준 값 대신 엔진 `Chips.gpuTier` 등급을 쓰고, `os`에 `WINDOWS_SELF_INSTALL`이 있으면 `WINDOWS_PREINSTALLED`도 함께 넣는다.
- AI 출력 스키마의 `level`은 `MUST`·`WANT`만 받는다. 서버는 다음 중 하나도 맞지 않으면 AI가 `MUST`로 보냈어도 짐작으로 보고 `GUESS`로 바꾼다: 인용문에 필드의 `quoteWords`가 있다, 인용문에 필드 값과 같은 숫자가 있다(단위 없어도 됨), 인용문에 필드 단위가 붙은 숫자가 있다, 문장 전체에 필드 값과 같은 숫자와 단위가 있다, `gpuTier`는 문장 전체 그래픽카드 이름의 등급이 AI 값과 같다. `ramUpgrade`, `usbC`, `charger`, `license`, `priority`, `os`의 짐작은 버린다. 카테고리에 기준이 있는 숫자 필드의 짐작은 그 `must`·`want`보다 엄격할 때만 남기고, 기준이 없는 칸의 짐작은 `GUESS`로 남긴다. 같은 인용문을 근거로 한 짐작이 서로 다른 3칸 이상이면 그 인용문의 짐작을 모두 버린다(카테고리 기준과 비교해 버리는 짐작도 센다). `asTier` 1은 인용문에 국내·대기업·삼성·엘지·lg가 있을 때만 1로 두고 아니면 2로 바꾼다. 화면 최소/최대 크기는 인용문에 사이·~·에서가 있으면 둘 다 남기고, 그 말이 없을 때만 이상·최소·부터·넘는만 있으면 최대를, 이하·까지·최대만 있으면 최소를 버린다.
- `GUESS`는 카테고리 `want`를 짐작 값으로 바꾸되 `source`는 `CATEGORY`로 두어 추천 점수에서 카테고리 선호 가중치(2)를 그대로 쓴다. 주소에는 `set=battery:GUESS:75`처럼 남고, 결과 화면에서는 사용자가 말한 조건이 아니라 「기본 조건」 안에 보인다.
- 서버 검증에서 카테고리 `must`와 같은 값의 `MUST`는 숫자 없는 quote일 때만 카테고리 값으로 두고, 카테고리 `want`와 같은 값은 `MUST`·`WANT` 모두 사용자 값으로 남긴다. `quoteNumber` 칸은 quote에 숫자가 없어도 문장 전체에 같은 숫자와 단위가 있으면 숫자가 맞는 것으로 보고, 단위 없는 숫자만 있으면 지금처럼 낮춘다. 같은 칸의 `MUST`와 `WANT` 중 `WANT`가 더 엄격하지 않으면 `WANT`를 빼며, `also`는 주 카테고리와 purpose가 같으면 뺀다.
- 문장 해석 호출은 2초 뒤 두 번째 호출을 함께 보내고 전체 9초 안에 끝낸다. 응답의 입력 원문과 응답 본문은 저장하거나 로그에 남기지 않는다. 방문자별 호출 제한, 1시간 해석 캐시, 준비 호출(AiWarmup)은 새 템플릿 방식 그대로 유지한다. 호출이 실패하거나 한도를 넘으면 재시도하지 않고 카테고리를 고르는 질문 카드로 보내 「문장을 읽지 못했어요. 쓰는 일을 골라 주세요.」를 보여 준다.
- `unmatched`는 사용자의 말이므로 주소나 로그에 남기지 않는다. 10분짜리 쿠키(`Path=/recommends`, `HttpOnly`, `SameSite=Lax`)로 넘겨 결과 화면에서 한 번 보여 준 뒤 지우고, 화면에는 반드시 이스케이프해 쓴다. 여러 개면 「「터치」, 「숫자 키패드」는 아직 반영하지 못했어요.」처럼 한 줄로 쓴다.
- 관리자 비교 창구 `POST /api/admin/laptops/interpret-preview`는 새 템플릿 결과만 돌려준다. 응답은 `template`, `templateMs`, `raw`, `dropped`, `downgraded` 모양을 유지하고, 캐시·방문자 호출 제한 없이 일일·월간 비용 한도를 적용하며 새 `needs_template` 사용량을 기록한다.

### 화면 흐름

- 홈은 예시 문장 버튼 없이 입력 칸 안내문과 카테고리 11개, 「직접 고를게요」를 보여 준다. 카테고리 시작 가격은 추천 엔진으로 그 카테고리의 기본 템플릿과 용도 판정을 포함한 후보를 뽑아 가장 낮은 총비용을 만원 단위로 올린 값이며 10분 동안 저장한다. 맞는 제품이 없으면 가격 줄을 비운다. 모든 카테고리에서 시작 가격을 예산으로 넣으면 엔진이 추천을 내는지 시험으로 확인한다. 홈과 결과 화면은 새 DB 조회를 더하지 않는다.
- 카테고리를 누르면 예산 질문 카드로 간다. 질문 카드는 카테고리(없을 때)와 예산만 묻고, 예산 보기는 시작 가격을 10만원 단위로 올린 값부터 +30, +60, +100만원과 직접 입력이다. 카테고리와 예산이 모이면 `/recommends/result`로 이동한다.
- 문장을 보내면 `POST /recommends/interpret`이 새 템플릿 방식으로 해석한다. 카테고리와 예산이 모두 있으면 결과로, 없으면 `/recommends/ask`로 간다.
- `/recommends` 조건 고르기 화면은 카테고리·예산·들고 다니기·운영체제와 휴대·성능·화면·제조사 묶음이다. 자바스크립트 없이도 제출할 수 있고, 카테고리를 바꾸면 사용자가 바꾼 칸은 두고 나머지 칸을 새 카테고리 기본값으로 바꾼다. 주소로 들어온 값이 선택지에 없으면 선택지를 더한다.
- 결과 화면 위에는 카테고리, 예산, 사용자가 바꾼 칸을 칩으로 먼저 보여 주고 나머지는 「기본 조건 N개」를 펼쳐 보여 준다. 조건을 누르면 조건 고르기의 그 칸으로 가고 ×를 누르면 그 조건을 뺀 결과 주소로 간다. 결과 없음 제안과 「조건을 바꿔 보면」도 새 조건 주소를 쓴다.
- 쿠팡 수수료 고지, 가격 확인일, 처리 중 표시, 새로고침·뒤로 가기 동작을 유지한다. 누르는 것은 높이 44px 이상(조건 표시는 40px)이고 키보드 초점과 화면 낭독용 이름을 가지며 360px 폭에서 가로로 넘치지 않는다.

## 8. 호환성

- 유지하는 주소: `/`, `/recommends`, `/laptops`, `/laptops/{id}`, `/instagram`, `/sitemap.xml`, `/robots.txt`, `/admin/laptops/**`, `/api/admin/laptops/**`(가격 갱신 배치와 랩탑봇이 사용), `/api/laptops?id=`, `/actuator/health/**`. 옛 `/check`는 id가 있으면 `/laptops/{id}`, q가 있으면 `/laptops?q=`, 나머지는 `/laptops`로 301 보낸다.
- 관리자 API의 요청·응답 JSON 필드 이름과 상태 코드는 바꾸지 않는다. 필드 추가만 허용한다.
- 다나와 레거시 테이블·컬럼은 제거했다. 레거시 컬럼을 쓰던 이전 JAR로 되돌리면 스키마 검증을 통과하지 못하므로 새 JAR로 전방 수정한다.

## 9. 검증 기준

- 예산 초과, 필수 조건 위반, 오래된 가격, 잘못된 링크, 보류 사양은 어떤 조합에서도 추천되지 않는다(무작위 조합 검사 포함).
- 대표 시나리오 20개 이상을 자동 테스트로 유지한다.
- V18 상태의 PostgreSQL에 새 마이그레이션을 적용해 기존 행 수와 가격 이력이 그대로인지 확인한다.
- UI는 모바일 360×800과 데스크톱 1440×900에서 확인한다.

## 10. 위험

| 위험 | 대응 |
|---|---|
| 앱 서버가 Java 17, 메모리 1GB | 배포 전에 Java 21 설치 또는 컨테이너 전환 승인이 필요하다. 힙 사용량을 배포 전에 측정한다 |
| 쿠팡이 2026-12-04부터 자동 접근에 사전 승인을 요구한다는 보도 | 공식 문구를 확인하지 못했다. 기존 봇과 가격 배치의 접근 방식을 소유자가 결정해야 한다 |
| 저가 상품 부족 | 추천으로 해결할 수 없다. 수요 분석이 빈 조건을 찾아 상품 발굴에 넘긴다 |
| 백업이 한 클라우드 계정에만 있음 | 암호화 외부 백업을 구현하고 저장 위치는 승인 후 연결한다 |

### 문의

문의 작성·글쓴이 답글·삭제는 합산 방문자별 10분 10회와 전역 1분 30회를 적용하며 AI 제한과 상태를 공유하지 않는다. 해시 계산·비교는 저장소 트랜잭션 밖에서 수행하고 접속 주소는 저장하지 않는다. V25는 문의와 답글 테이블 및 삭제 연쇄 외래 키를 추가한다.

## 문의의 추천 맥락과 구매 연결

- `GET /questions/new`는 noindex다. 공개 제품 최대 2개를 요청 순서로 정규화하고 `NeedsQueryService`가 유효하게 해석한 조건만 붙인다. 둘 다 없으면 문의 목록으로 보낸다. 기존 POST에서도 붙임을 다시 검증한다.
- V26은 question의 nullable `laptop_ids varchar(64)`, `result_query varchar(2000)`만 추가한다. 예전 글은 NULL을 유지한다. 유효한 붙임이 있을 때만 빈 본문을 허용하며 비밀번호·횟수 제한은 기존과 같다.
- 저장한 조건은 결과 URL의 정규 표현이며 결과 재현 링크에 그대로 쓴다. 현재 공개 상태를 다시 확인해 비공개 제품을 숨긴다. 추천 엔진과 순위는 바꾸지 않는다.
- 큐레이터 답글의 구매 링크는 비교 화면과 동일한 `advice.eligible` 판정과 nofollow sponsored noopener를 사용한다. BUY_CLICK slot `question`은 수요 집계에서 문의 답글로 표시한다.
- `my_questions` 쿠키는 숫자 ID 5개를 최신 순으로 저장한다(구분자 `-`). HttpOnly, HTTPS Secure, SameSite=Lax, Path=/, 30일이며 삭제 성공 때 ID를 제거한다. 소유권 인증에는 쓰지 않고, 비밀번호 확인을 유지한다. 쿠키가 없으면 최근 문의 DB 조회를 하지 않는다. 해당 응답은 private, no-cache다.
- 자연어 원문은 서버에 자동 저장하지 않는다. 문의 쓰기에서 sessionStorage `laptopgg.needs-text`를 빈 본문에만 채우고 게시 성공 후 삭제한다. 저장소 접근 실패는 작성을 막지 않는다.
