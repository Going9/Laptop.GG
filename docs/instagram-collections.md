# 인스타 프로필 링크

프로필 고정 주소: `https://laptopgg.com/instagram`. 게시물 하나를 바로 가리킬 땐 주소 뒤에 `#design-2027`처럼 게시물 키(slug)를 붙인다.

글 발행 후 **관리 API**로 제목·게시일·인스타 사진/캐러셀의 코드·상품 ID를 입력한다. 가격, 상품명, 사진은 복사하지 않고 공개 카탈로그에서 동적으로 읽는다. 현재 공개 중인 상품만 연결하며, 카드에 가격과 확인일이 있으면 함께 표시하고 공개가 중단된 상품은 번호만 남기고 "현재 공개되지 않습니다."로 안내한다.

`Authorization: Bearer <LAPTOPGG_ADMIN_API_TOKEN>` + JSON. 토큰은 브라우저 코드나 Git에 저장하지 않는다. 인증·오류 형식은 [관리자 카탈로그 API](coupang-admin-api.md)와 같다.

- GET `/api/admin/laptops/collections/instagram`: 목록을 최신 게시일(`postedOn`) 내림차순, 같은 날짜는 slug 오름차순으로 조회한다.
- PUT `/api/admin/laptops/collections/instagram/{slug}`: 새 글을 등록하거나 같은 키의 글을 교체한다.
- DELETE 같은 URL: 인스타 모음에서만 글을 제거한다. 노트북·가격·제휴 링크는 변경하지 않는다.

```json
{"title":"디자인과 노트북, 맥북 꼭 사야 함?", "postCode":"DhPmLhEkhoM", "postedOn":"2026-12-22", "productIds":[4955,1284,8626]}
```

- `slug`: 영문 소문자·숫자·하이픈, 64자 이하(`[a-z0-9]+(?:-[a-z0-9]+)*`). 삭제 후 다시 추가하지 않는 한 공유한 앵커를 유지하도록 키는 바꾸지 않는다.
- `title`: 공백이 아닌 120자 이하. `postCode`: 영문·숫자·`_`·`-` 4~64자. `postedOn`: `YYYY-MM-DD`.
- `productIds`: 인스타 카드의 번호 순서대로 중복 없이 1~12개. 비공개/없는 ID가 하나라도 있으면 400으로 거절한다.
- 저장 후 비로그인 상태에서 해당 앵커, 카드 번호, 제품 상세 링크를 확인한다. 제휴 링크는 확인 목적으로 클릭하지 않는다.
