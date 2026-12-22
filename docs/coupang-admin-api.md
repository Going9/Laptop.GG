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
| DELETE `/{id}` | 추천 노출 중단 (204). 행, 링크, 댓글 등은 삭제하지 않음 |

**같은 제품명이더라도 CPU·RAM·SSD·OS 옵션이 다른 상품은 같은 ID에 연결하지 않는다.** 먼저 검색한 후 정확히 일치하는 옵션은 PATCH, 없으면 POST한다. 파트너스에서 직접 생성한 `https://link.coupang.com/…`만 허용하며 외부 상품 페이지를 서버에서 다운로드하지 않는다. 아래 링크는 형식 예시일 뿐 실제 제휴 링크가 아니다.

POST 또는 PUT:
```json
{
  "name": "제품명 및 모델번호",
  "affiliateUrl": "https://link.coupang.com/a/EXAMPLE",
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

PATCH:
```json
{"affiliateUrl":"https://link.coupang.com/a/EXAMPLE","price":1150000,"recommendationReason":"메모리 16GB 구성의 확인 가격입니다."}
```

PATCH는 링크·가격·추천 이유를 한꺼번에 교체한다(추천 이유를 생략하면 비움). 저장 시점은 **가격을 확인한 시점**으로 기록되고 추천 점수가 갱신된다. 재고·가격을 직접 확인하지 않고 날짜만 연장하지 않는다. 비활성 상품에 PUT 또는 PATCH하면 추천 후보로 다시 활성화된다. 활성 상태가 모든 검색 결과에 노출된다는 뜻은 아니다. 기존 추천 필터(20만원 초과, 가격 확인 기간, 사용자의 예산·무게·화면·용도 조건 등)도 충족해야 한다. 아직 제휴 링크가 없는 과거 상품은 단계적 전환 설정에 따라 계속 보일 수 있다.

오류: 인증 누락·잘못된 토큰 401, 입력 오류 400, 없는 ID 404, 다른 상품과 파트너스 링크 중복 409. 오류가 나면 응답 상태를 확인하고 성공한 것으로 기록하지 않는다.
