# 쿠팡 추천 상품 관리 API

관리자 화면: `/admin/laptops` · JSON API 기본 경로: `/api/admin/laptops`

API는 HTTPS에서 서버의 `LAPTOPGG_ADMIN_API_TOKEN`(32자 이상)과 일치하는 `Authorization: Bearer <token>` 헤더를 사용한다. 브라우저 사용자에게 이 토큰을 배포하지 않는다. 쓰기 요청의 Content-Type은 `application/json`이다. 토큰이 없거나 다르면 401, 입력 오류 400, 없는 ID 404, 다른 상품과 파트너스 링크 중복 409, 사양 이상으로 저장할 수 없는 요청 400이다. 응답 상태를 확인하고 실패를 성공으로 기록하지 않는다.

| 메서드·경로 (기본 경로 기준) | 동작 |
| --- | --- |
| GET `?q=그램` | 제품명 부분 일치, 최신 ID부터 최대 50개. 기존/공개/중단 상품 포함 |
| GET `/{id}` | 사양, 링크, 가격, 노출 여부(active), 판매 상태(offerStatus) 확인 |
| GET `/{id}/specs` | 추가 사양과 사양 근거 목록 조회 |
| PUT `/{id}/specs` | 보낸 사양 필드만 갱신하고 근거를 추가·교체. 사양 이상이면 400 |
| PUT `/{id}/offer-status` | 판매 상태(`offerStatus`)와 메모만 변경. `offerStatusAt` 기록 |
| GET `/quality` | 공개 상품의 품질 문제 목록과 코드별 건수 |
| GET `/insight/demand?days=14` | 기간별 수요·전환·결과 없음·상품 활동 집계 |
| POST (기본 경로) | 새 모델·옵션을 등록하고 추천 가능 상태로 전환 (201) |
| PATCH `/{id}/offer` | 기존 모델의 사양·이미지를 유지하고 제휴 링크, 가격, 원본 주소, 추천 이유를 등록/교체 (200) |
| PUT `/{id}` | 기존 상품의 편집 가능 필드를 전체 교체하고 노출 재개 (200) |
| PUT `/{id}/source` | 원본 주소만 저장. 가격, 가격 확인일, 노출 상태, 파트너 링크는 유지 |
| PATCH `/{id}/image` | 이미지 주소만 교체. 가격 확인일, 노출 상태, 사양, 파트너 링크는 유지 |
| PUT `/{id}/display-color` | 색역·색 정확도 및 출처만 교체. 가격 확인일이나 노출 상태를 변경하지 않음 |
| DELETE `/{id}` | 추천 노출 중단 (204). 행, 링크, 댓글 등은 삭제하지 않음. 제휴 링크가 없는 상품에는 400 |

같은 제품명이더라도 CPU·RAM·SSD·OS 옵션이 다른 상품은 같은 ID에 연결하지 않는다. 먼저 검색한 후 정확히 일치하는 옵션은 PATCH, 없으면 POST한다. 파트너스에서 직접 생성한 `https://link.coupang.com/…`만 허용하며 외부 상품 페이지를 서버에서 다운로드하지 않는다. 아래 링크는 형식 예시일 뿐 실제 제휴 링크가 아니다.

POST 또는 PUT:

```json
{
  "name": "제품명 및 모델번호",
  "manufacturer": "SAMSUNG",
  "affiliateUrl": "https://link.coupang.com/a/EXAMPLE",
  "sourceProductUrl": "https://www.coupang.com/vp/products/123?itemId=456&vendorItemId=789",
  "price": 1190000,
  "cpu": "Core Ultra 5 125H",
  "graphicsType": "Intel Arc",
  "ramSize": 16,
  "storageCapacity": 512,
  "weight": 1.35,
  "screenSize": 14,
  "os": "Windows 11 Home",
  "recommendationReason": "1.35kg으로 매일 휴대하기 좋은 16GB 구성입니다."
}
```

필수: `name`, `affiliateUrl`, `price`(확인한 원화 가격, 양의 정수). 나머지는 선택 사항. 램·저장공간은 GB, 무게는 kg, 화면은 앱이 사용하는 정수 인치 분류다. 선택 항목 `imageUrl`에는 사용 권한이 확인된 HTTPS 이미지 주소(최대 255자)를 넣는다. 이미지 미입력 시 기본 이미지를 사용한다. PUT에서 빠진 선택 필드는 지워지므로 가격이나 링크만 갱신할 때는 PATCH를 쓴다.

`manufacturer`는 선택 항목이다. 생략하면 `name`의 첫 낱말에서 제조사를 찾고(삼성·삼성전자·Samsung, LG·LG전자, HP, 델·DELL, 애플·Apple, 마이크로소프트·Microsoft, 레이저·Razer, MSI, 에이수스·ASUS, 레노버·Lenovo, 에이서·Acer, 기가바이트·Gigabyte, 대소문자 무시), 둘 다 확인할 수 없으면 400과 `제조사를 확인할 수 없어요.`를 돌려준다. 보낸 값이 이름에서 찾은 제조사와 다르면 400으로 거절한다. 이름을 바꾸면 제조사를 다시 정한다. 응답에는 `manufacturer` 값(예: `SAMSUNG`)이 포함된다. 기존 등록 프로그램처럼 `manufacturer`를 보내지 않아도 등록된다.

**원본 주소와 제휴 주소는 다른 값이다.** `sourceProductUrl`에는 구매자가 본 동일 판매자·옵션의 쿠팡 원본 상품 주소를 넣는다. 원본 주소는 관리자에게만 보이며, 공개 구매 링크는 `affiliateUrl`을 사용한다. 모바일 상품 주소는 표준 주소로 통일하고 상품·옵션·판매자 옵션 ID 이외의 쿼리는 제거한다. 상품 번호만 있는 URL도 저장은 되지만 옵션 또는 판매처를 추측하지 않는다. 단축 주소·검색 주소는 원본으로 사용할 수 없다.

기존 상품의 원본 주소만 보완할 때는 `PUT /api/admin/laptops/{id}/source`에 `{"sourceProductUrl":"https://www.coupang.com/vp/products/123?itemId=456&vendorItemId=789"}`를 보낸다. 링크를 열지 않고 검증·저장한다. 미확인 원본은 비워 두며, 변경된 파트너 링크에는 기존 원본을 자동으로 이어 붙이지 않는다. 전체 편집 PUT/폼에서 원본을 비우면 삭제된다. 가격과 제휴 링크를 바꾸지 않은 전체 편집은 가격 확인일을 갱신하지 않는다. 가격을 재확인한 경우에만 offer PATCH를 사용한다.

PATCH:

```json
{"affiliateUrl":"https://link.coupang.com/a/EXAMPLE","price":1150000,"recommendationReason":"메모리 16GB 구성의 확인 가격입니다."}
```

PATCH는 링크·가격·추천 이유를 교체한다(추천 이유를 생략하면 비움). `sourceProductUrl`을 보내면 그 값으로 바꾸고, 같은 파트너 링크인데 생략하면 기존 원본을 유지하며 링크가 바뀌면 자동으로 이어 붙이지 않는다. 추천 이유는 관리자 화면에만 표시된다. 저장 시점은 **가격을 확인한 시점**으로 기록된다. POST·PUT·PATCH에서 가격이나 제휴 링크가 바뀌면 같은 트랜잭션에서 `laptop_offer_price_history`에 한 줄을 남기고, 둘 다 같으면 이력은 추가하지 않는다. 호출자가 이력을 따로 보내지 않는다. 재고·가격을 직접 확인하지 않고 날짜만 연장하지 않는다. 비활성 상품에 일반 상품 PUT 또는 offer PATCH를 하면 추천 후보로 다시 활성화된다. offer PATCH는 판매 상태가 `SOLD_OUT`·`MISMATCH`이면 `AVAILABLE`로 되돌리지만 `HELD`는 유지한다.

구매 링크 노출은 추천 자격과 같다. 상세·비교·도감·추천과 구매 전 검증의 구매 링크/버튼은 활성(`affiliateActive`), 유효한 `link.coupang.com` 파트너 링크, `offerStatus = AVAILABLE`, 48시간 이내 가격 확인, 원본 주소의 `itemId`·`vendorItemId` 옵션 식별, 사양 이상 검사 통과를 모두 만족할 때만 노출한다. 가격 확인이 만료된 상품은 금액과 확인 날짜만 보여주고 구매 링크는 숨긴다("최근에 확인한 가격이 없어 다시 확인하는 중이에요."). 활성 상태만으로 추천되거나 구매 링크가 노출되지 않는다.

## 사양(`specs`)과 근거

`GET /api/admin/laptops/{id}/specs` 응답과 `PUT` 요청은 같은 필드를 쓴다. PUT은 **보낸 키만** 바꾸고 보내지 않은 필드는 유지한다. 명시적으로 `null`을 보내면 그 값을 비우고 그 필드의 근거 행도 삭제한다. 저장 전에 추천 엔진의 사양 이상 검사를 다시 돌리며, 걸리면 400으로 거절하고 아무것도 저장하지 않는다.

| 필드 | 형식 |
|---|---|
| `cpuManufacturer` | 문자열 255자 이하 |
| `cpu` | 문자열 255자 이하 |
| `resolution` | 문자열 255자 이하 |
| `brightness` | 정수 150~2000 (니트) |
| `refreshRate` | 정수 1~1000 (Hz) |
| `ramType` | 문자열 255자 이하 |
| `ramReplaceable` | boolean |
| `tgp` | 정수 0~1000 (W) |
| `graphicsType` | 문자열 255자 이하 |
| `thunderboltCount`, `usbCCount`, `usbACount` | 정수 0~20 |
| `sdCard` | 문자열 255자 이하 |
| `supportsPdCharging` | boolean |
| `batteryCapacity` | 숫자 20~100 (Wh) |
| `weight` | 숫자 0.1~20 (kg) |
| `storageSlotCount` | 정수 0~20 (저장 슬롯 수, 기본 SSD 자리 포함) |
| `modelFamily` | 문자열 128자 이하 |
| `recommendationReason` | 문자열 1000자 이하 |
| `evidence` | 근거 객체의 배열 |

응답에는 위 필드와 함께 `id`, `offerStatus`, `offerStatusNote`, `offerStatusAt`, `evidence`가 포함된다.

```json
{
  "cpuManufacturer": "인텔",
  "resolution": "1920x1200",
  "brightness": 300,
  "refreshRate": 120,
  "ramType": "LPDDR5X",
  "ramReplaceable": false,
  "tgp": 0,
  "batteryCapacity": 60.0,
  "modelFamily": "FAMILY-14",
  "evidence": [
    {
      "field": "resolution",
      "value": "1920x1200",
      "sourceType": "MANUFACTURER",
      "sourceUrl": "https://example.com/spec",
      "verifiedAt": "2026-12-20T03:00:00Z"
    }
  ]
}
```

- `evidence`를 보내면 보낸 `field`의 근거만 추가·교체한다. 보내지 않은 필드의 기존 근거는 그대로 유지된다. 같은 `field`를 두 번 보내면 400이다. 값이 `null`로 지워진 필드의 근거는 `evidence`를 함께 보내든 생략하든 삭제된다.
- 근거 항목: `field`(필수, 40자 이하), `value`(255자 이하), `sourceType`(`MANUFACTURER`, `RETAILER`, `REVIEW` 중 하나), `sourceUrl`(필수, HTTPS, 2048자 이하, 사용자 정보 없음), `verifiedAt`(필수, ISO-8601 시각).
- 이 PUT은 판매 상태와 가격 확인일을 바꾸지 않는다. 판매 상태는 아래 전용 경로로 바꾼다.

## 판매 상태(`offer-status`)

`PUT /api/admin/laptops/{id}/offer-status`:

```json
{"status": "HELD", "note": "제조사 공식 자료에서 무게 확인 불가"}
```

- `status`: `AVAILABLE`, `SOLD_OUT`, `MISMATCH`, `HELD` 중 하나(대소문자 무시). 그 밖의 값은 400.
- `note`: 선택, 500자 이하. 공백만 보내면 `null`로 저장된다.
- 상태와 메모를 저장하고 `offerStatusAt`을 현재 시각으로 갱신한다. 가격, 가격 확인일, 링크, 사양, 노출 여부는 바꾸지 않는다.
- 추천·구매 링크 자격에서는 `AVAILABLE`만 통과한다. 품질 목록의 `OFFER_STATUS` 코드는 `AVAILABLE`이 아닌 공개 상품을 표시한다.

## 품질 목록(`quality`)

`GET /api/admin/laptops/quality`는 노출 중(`affiliateActive = true`, `affiliateUrl` 있음) 상품만 검사해 다음 형태로 돌려준다.

```json
{
  "issues": [{"code": "STALE_PRICE", "laptopId": 123, "name": "제품명", "description": "..."}],
  "counts": {"SPEC_ISSUE": 0, "UNKNOWN_CHIP": 0, "STALE_PRICE": 1, "OPTION_UNVERIFIED": 0,
             "OFFER_STATUS": 0, "NAME_SPEC_MISMATCH": 0, "PRICE_VOLATILITY": 0,
             "MISSING_REQUIRED_SPEC": 0, "MISSING_EVIDENCE": 0},
  "total": 1
}
```

| 코드 | 기준 |
|---|---|
| `SPEC_ISSUE` | 무게·배터리·밝기·CPU/내장 GPU 조합 등 사양 이상 검사에 걸림 |
| `UNKNOWN_CHIP` | CPU 또는 GPU 값이 있는데 칩 등급을 인식하지 못함 |
| `STALE_PRICE` | 가격이 없거나 0 이하이거나 `priceCheckedAt`이 48시간(설정값)을 넘김 |
| `OPTION_UNVERIFIED` | `sourceProductUrl`에서 `itemId`·`vendorItemId`를 확인할 수 없음 |
| `OFFER_STATUS` | `offerStatus`가 `AVAILABLE`이 아님 |
| `NAME_SPEC_MISMATCH` | 상품명의 `(숫자GB/숫자GB)` 표기와 RAM·저장 공간 값이 다름 |
| `PRICE_VOLATILITY` | 최근 24시간 가격 이력과 현재 가격의 최저~최고 차이가 25% 이상 |
| `MISSING_REQUIRED_SPEC` | CPU, GPU, RAM, 저장 공간, 화면 크기, 무게, 운영체제 중 비어 있음 |
| `MISSING_EVIDENCE` | 제조사·해상도·밝기·주사율·RAM 종류·교체 가능·TGP·포트·SD·PD 충전·배터리·저장 슬롯 수(기본 SSD 자리 포함)·모델 계열 값이 있는데 근거 행이 없음 |

`total`은 `issues` 개수와 같다.

## 수요·전환 집계(`insight/demand`)

`GET /api/admin/laptops/insight/demand?days=14` — `days`는 생략 시 14, 1~180만 허용(범위 밖 400). 응답 필드:

- `days`, `from`, `to`(한국 날짜 기준 기간)
- `emptyConditions`: 결과가 없었던 조건 `purpose`, `budgetBand`, `budgetUpperWon`, `carry`, `os`, `count` 상위 20개
- `gaps`: `emptyConditions`와 같은 내용에 `priority`(= `count`)를 붙인 목록. 우선순위 내림차순
- `purposeDistribution`, `budgetDistribution`: 결과 표시·결과 없음 이벤트의 용도·예산대 분포
- `slotConversion`: `slot`, `resultShown`, `buyClicks`, `buyClickRate`, `sampleSize`. `resultShown`이 20건 미만이면 `buyClickRate`는 `null`
- `products`: 상품별 `laptopId`, `detailViews`, `buyClicks`

집계는 `insight_daily`의 일별 합계만 읽는다. IP·쿠키·계정·입력 문장·User-Agent는 저장하지 않으며, 이 API는 데이터를 변경하지 않는다. 집계 보존 기간은 400일이다. 공개 이벤트 수집은 `POST /api/events`(인증 없음, 쓰기 이벤트와 슬롯만 허용)이며 별도다.

## 화면 색 사양

생성/가격 수정과 분리된 `PUT /api/admin/laptops/{id}/display-color` 및 관리자 상품 상세 → **화면 색 사양 수정**을 사용한다. 이 경로는 가격 확인일·노출 여부·제휴 링크를 갱신하지 않는다. 일반 상품 PUT/offer/image는 색 사양을 보존한다.

```json
{
  "colorGamut": "sRGB 100%, DCI-P3 ≥95%",
  "gamutSourceUrl": "https://example.com/exact-sku-panel",
  "deltaE": 2,
  "deltaEQualifier": "LT",
  "deltaEMethod": "공장 보정 시 평균 ΔE2000",
  "accuracySourceUrl": "https://example.com/exact-sku-color-report",
  "evidenceNote": "예시 데이터. 실제 저장 전 모델·패널 옵션을 대조합니다."
}
```

두 지표는 독립적이다. 공개 자료가 없는 값은 null로 둔다. 색역은 원문 표준/비율/조건(typical, coverage, volume 등)을 그대로 보존하고 다른 색 공간으로 환산하지 않는다. 비율 없는 P3 지원을 100%로 쓰지 않는다. 측정 수치 없는 인증 또는 보정 안내는 ΔE 값이 아니다. ΔE를 저장할 때 LT(미만), LE(이하), EQ(측정값) 및 별도 근거 URL이 필요하다. 공식 또는 SKU·패널이 확인된 자료의 HTTPS URL만 저장한다. 공개 상세 화면과 공개 API에는 색역만 나가고, ΔE·출처 URL·메모는 관리자에게만 보인다.

이 전용 PUT은 **해당 상품의 색 정보 전체를 교체**하므로 수정 전 GET으로 기존 displayColor를 확인하고 보존할 항목도 보낸다. 확인하지 않은 상품은 업데이트하지 않는다. 미확인 값을 0으로 채우지 않는다.

인스타그램 모음 관리 API는 [인스타 프로필 링크](instagram-collections.md)를 본다.
