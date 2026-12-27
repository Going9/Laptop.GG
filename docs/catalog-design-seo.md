# 카탈로그 화면과 검색 노출

v2 기준일 2026-12-25. 공통 UI 기준은 [ui-design.md](ui-design.md), 추천·판매 옵션 규칙은 [v2/design.md](v2/design.md)를 본다.

## 공개 화면

- 홈 `/`은 문장으로 조건을 정리하는 입력(`POST /recommends/interpret`, 500자 제한), 직접 조건을 고르는 `/recommends` 링크, 도감 검색(`/laptops?q=`), 최근 확인 상품 4개를 보여준다. 문장은 저장하지 않는다.
- `/recommends`는 GET 조건 폼, `/recommends/result`는 GET 결과 화면이다. 기존 `POST /recommends`는 쿼리를 보존해 `/recommends/result`로 303 리다이렉트한다. 결과·오류 화면은 noindex다.
- `/laptops`는 공개 상품(`affiliateActive = true`, `affiliateUrl` 있음)을 24개씩 보여준다. 도감 카테고리, 이름 검색(`q`), `newest`/`price`/`weight` 정렬, 페이지 이동을 지원한다. 공개 상품이 없으면 빈 상태를 표시한다.
- 옛 `/check`는 id가 있으면 `/laptops/{id}`, q가 있으면 `/laptops?q=`, 나머지는 `/laptops`로 301 보낸다. `POST /check/interpret`는 없다.
- `/laptops/{id}`는 공개 상품 상세다. 이미지·제품명·가격·주요 행동을 먼저 보여주고, 가격 변동은 서버가 만든 계단형 SVG와 접을 수 있는 변동 내역 표로 함께 제공한다. 사양 근거와 관리자용 색 정확도·메모는 공개하지 않는다. 색역은 확인된 값만 표시한다.
- `/compare?ids=`는 공개 상품 2~3개를 비교하며 noindex다. `/instagram`은 게시물별 상품을 공개 카탈로그에서 동적으로 읽는다.
- 고정 주소 `/sitemap.xml`, `/robots.txt`, `/api/*`, `/actuator/health/**`를 유지한다. `/api/laptops?id=`, `/api/recommends`, `/api/recommendations`, `/api/comments`는 기존 계약을 유지한다.

## 검색 노출

- canonical·Open Graph·제목·설명의 기준 호스트는 요청 Host가 아니라 `https://laptopgg.com`이다. 도감·홈·추천 입력·상세·인스타 화면에 화면별 제목·설명·canonical을 둔다.
- 상품 JSON-LD는 보이는 상품명·설명·존재하는 HTTPS 이미지·가격을 사용한다. `affiliateUrl`, 48시간 이내 가격 확인 플래그, 확인일, 양의 가격이 모두 있을 때만 `Product`와 `Offer`를 함께 넣는다. 하나라도 맞지 않으면(가격이 오래됨, 구매할 수 없음, 가격 없음) JSON-LD를 아예 내보내지 않고 제목·설명·canonical·Open Graph만 둔다. `offers`·`review`·`aggregateRating`이 없는 `Product`를 만들거나 재고·평점·배송·보증·판매자 정보·오래된 가격을 지어내지 않는다. 가격은 확인 당시 값이며 구매 전 판매 페이지 확인이 필요하다.
- `/sitemap.xml`은 `/`, `/recommends`, `/laptops`, `/instagram`과 공개 상세 ID만 포함한다. 확인할 수 없는 `lastmod`는 넣지 않는다.
- `/robots.txt`는 `/admin/`, `/api/`, `/actuator/`를 막고 sitemap을 알린다. `/admin/`, `/api/`, `/recommends/result`, `/compare`에는 `X-Robots-Tag: noindex, nofollow`를 보내고 결과·관리 HTML에도 noindex를 둔다. 이 헤더는 로그인 보호를 대체하지 않는다.
- Search Central의 [Product snippets](https://developers.google.com/search/docs/appearance/structured-data/product-snippet), [sitemaps](https://developers.google.com/search/docs/crawling-indexing/sitemaps/overview) 기준을 적용했다. 검색 지표 상승, 색인 및 리치 결과 노출을 보장하지 않는다.
- 자체 호스팅 Pretendard와 일반 CSS/JavaScript를 쓰며 외부 폰트·이미지에 의존하지 않는다. CSS·JS·폰트 URL은 Spring content resource chain의 내용 해시 URL을 사용한다.

## 관리 화면

- `/admin/laptops`는 기본으로 활성 상품을 보여주고 `scope=all`로 미연결 상품까지 검색한다(최대 50개). 데스크톱 표는 749px 이하에서 `data-label`이 붙은 카드형 행으로 바뀐다.
- 상품 상세·편집은 이름, 링크, 원본 주소, 가격, 사양, 이미지, 추천 이유를 다루고, 화면 색 사양은 별도 화면에서 편집한다. 사진이 없거나 실패하면 공통 대체 이미지를 쓴다.
- 사진만 바꿀 때 `PATCH /api/admin/laptops/{id}/image`에 관리자 Bearer 인증과 `{"imageUrl":"https://..."}`를 보낸다. 승인된 HTTPS 이미지 주소만 허용하며 가격 확인일, 노출 상태, 사양, 파트너스 링크는 바꾸지 않는다.
- 사양 근거·판매 상태·품질 목록·수요 집계는 [관리자 카탈로그 API](coupang-admin-api.md)로 다룬다.
