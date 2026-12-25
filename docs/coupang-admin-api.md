# 쿠팡 추천 상품 관리 API

관리자 화면: `/admin/laptops` · JSON API 기본 경로: `/api/admin/laptops`

API는 HTTPS에서 서버의 `LAPTOPGG_ADMIN_API_TOKEN`과 일치하는 `Authorization: Bearer <token>` 헤더를 사용한다. 브라우저 사용자에게 이 토큰을 배포하지 않는다. 쓰기 요청의 Content-Type은 `application/json`이다.

| 메서드·경로 (기본 경로 기준) | 동작 |
| --- | --- |
| GET `?q=그램` | 제품명 부분 일치, 최신 ID부터 최대 50개. 기존/공개/중단 상품 포함 |
| GET `/{id}` | 사양, 링크, 가격, 노출 여부(active) 확인 |
| POST (기본 경로) | 새 모델·옵션을 등록하고 추천 가능 상태로 전환 (201) |
| PATCH `/{id}/offer` | 기존 모델의 사양·이미지를 유지하고 제휴 링크, 가격, 추천 이유만 등록/교체 (200) |
| PUT `/{id}` | 기존 상품의 편집 가능 필드를 전체 교체하고 노출 재개 (200) |
| PUT `/{id}/source` | 원본 주소만 저장. 가격, 가격 확인일, 노출 상태, 파트너 링크는 유지 |
| PUT `/{id}/display-color` | 색역·색 정확도 및 출처만 교체. 가격 확인일이나 노출 상태를 변경하지 않음 |
| DELETE `/{id}` | 추천 노출 중단 (204). 행, 링크, 댓글 등은 삭제하지 않음 |

**같은 제품명이더라도 CPU·RAM·SSD·OS 옵션이 다른 상품은 같은 ID에 연결하지 않는다.** 먼저 검색한 후 정확히 일치하는 옵션은 PATCH, 없으면 POST한다. 파트너스에서 직접 생성한 `https://link.coupang.com/…`만 허용하며 외부 상품 페이지를 서버에서 다운로드하지 않는다. 아래 링크는 형식 예시일 뿐 실제 제휴 링크가 아니다.

POST 또는 PUT:
```json
{
  "name": "제품명 및 모델번호",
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

**원본 주소와 제휴 주소는 다른 값이다.** 선택 필드 `sourceProductUrl`에는 구매자가 본 동일 판매자·옵션의 쿠팡 원본 상품 주소를 넣는다. 원본 주소는 관리자에게만 보이며, 공개 구매 링크는 계속 `affiliateUrl`을 사용한다. 모바일 상품 주소는 표준 주소로 통일하고 상품·옵션·판매자 옵션 ID 이외의 쿼리는 제거한다. 상품 번호만 있는 URL도 저장은 되지만 옵션 또는 판매처를 추측하지 않는다. 단축 주소·검색 주소는 원본으로 사용할 수 없다.

기존 상품의 원본 주소만 보완할 때는 `PUT /api/admin/laptops/{id}/source`에 `{"sourceProductUrl":"https://www.coupang.com/vp/products/123?itemId=456&vendorItemId=789"}`를 보낸다. 링크를 열지 않고 검증·저장한다. 미확인 원본은 비워 두며, 변경된 파트너 링크에는 기존 원본을 자동으로 이어 붙이지 않는다. 전체 편집 PUT/폼에서 원본을 비우면 삭제된다. 가격과 제휴 링크를 바꾸지 않은 전체 편집은 가격 확인일을 갱신하지 않는다. 가격을 재확인한 경우에만 offer PATCH를 사용한다.

PATCH:
```json
{"affiliateUrl":"https://link.coupang.com/a/EXAMPLE","price":1150000,"recommendationReason":"메모리 16GB 구성의 확인 가격입니다."}
```

PATCH는 링크·가격·추천 이유를 한꺼번에 교체한다(추천 이유를 생략하면 비움). 추천 이유는 관리자 화면에만 표시된다. 저장 시점은 **가격을 확인한 시점**으로 기록되고 추천 점수가 갱신된다. POST·PUT·PATCH에서 가격이나 제휴 링크가 바뀌면 같은 트랜잭션에서 `laptop_offer_price_history`에 한 줄을 남기고, 둘 다 같으면 이력은 추가하지 않는다. 호출자가 이력을 따로 보내지 않는다. 재고·가격을 직접 확인하지 않고 날짜만 연장하지 않는다. 비활성 상품에 일반 상품 PUT 또는 offer PATCH를 하면 추천 후보로 다시 활성화된다. 활성 상태가 모든 검색 결과에 노출된다는 뜻은 아니다. 기존 추천 필터(20만원 초과, 가격 확인 기간, 사용자의 예산·무게·화면·용도 조건 등)도 충족해야 한다. 아직 제휴 링크가 없는 과거 상품은 단계적 전환 설정에 따라 계속 보일 수 있다.

오류: 인증 누락·잘못된 토큰 401, 입력 오류 400, 없는 ID 404, 다른 상품과 파트너스 링크 중복 409. 오류가 나면 응답 상태를 확인하고 성공한 것으로 기록하지 않는다.


### 화면 색 사양

생성/가격 수정과 분리된 `PUT /api/admin/laptops/{id}/display-color` 및 관리자 상품 상세 → **화면 색 사양 수정**을 사용한다. 이 경로는 가격 확인일·노출 여부·제휴 링크·추천 점수를 갱신하지 않는다. 일반 상품 PUT/offer/image는 색 사양을 보존한다.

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
