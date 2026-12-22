# 카탈로그 화면과 검색 노출

- 홈 `/`은 맞춤 추천과 서버 렌더링 모델 도감의 두 진입점을 제공한다. `/recommends`의 기존 조건 입력, POST 추천, 정렬과 페이지 이동은 그대로다. 빠른 선택은 예산·무게별 세 개로 줄였고 직접 입력 범위는 변경하지 않았다.
- `/laptops`는 현재 노출을 켰고 제휴 링크가 있는 모델만 24개씩 표시한다. 단일 모델, 홈, 추천 입력, 도감/페이지별 고정 HTTPS canonical과 한국어 제목·설명·Open Graph를 제공한다. 대표 호스트는 요청 Host 헤더가 아닌 운영 주소이다.
- `/sitemap.xml`은 공개 상세 ID와 주요 진입 페이지만 포함한다. 실 수정일을 확인할 수 없는 lastmod는 추정하지 않는다. 비공개 경로의 X-Robots-Tag는 로그인 보호를 대체하지 않는다. POST 결과·오류·관리자 HTML에는 noindex를 지정했다.
- 상품 JSON-LD는 보이는 상품명, 설명, 존재하는 이미지와 확인한 가격을 사용한다. 쿠팡 직접 구매 링크, 확인일, 가격이 모두 있는 경우에만 Offer를 넣는다. 재고·평점·배송·보증·판매자 정보는 생성하지 않는다. 가격은 확인 당시 값이며 구매 전 실제 판매 페이지를 확인해야 한다.
- Search Central의 [Product snippets](https://developers.google.com/search/docs/appearance/structured-data/product-snippet), [sitemaps](https://developers.google.com/search/docs/crawling-indexing/sitemaps/overview) 기준을 적용했다. 검색 지표 상승, 색인 및 리치 결과 노출을 보장하지 않는다.
- [OpenSEO](https://openseo.so/)에서 따뜻한 중립 배경, 넓은 여백, 잉크색 주 행동 버튼, 선형 분리를 참고했다. 문구, 사진, 로고, 리뷰 수치는 가져오지 않았다. 자체 폰트와 기존 Thymeleaf를 유지한다.
- 관리 목록은 기본적으로 활성 상품, 필요할 때만 미연결 상품을 포함한 전체 검색이다. 데스크톱 표를 작은 화면에서는 가격·상태 레이블이 붙은 상품 행으로 바꾼다. 상품 사진이 없거나 로드에 실패하면 자체 '이미지 준비 중'을 보이며, 관리자의 URL 입력은 저장 전 미리 볼 수 있다.
- 사진만 바꿀 때 `PATCH /api/admin/laptops/{id}/image`에 기존 관리자 Bearer 인증과 `{"imageUrl":"https://..."}`를 사용한다. 승인된 HTTPS 이미지 주소만 사용한다. 전체 상품 PUT과 달리 가격 확인 일시, 노출 상태, 기존 사양과 파트너스 URL을 바꾸지 않는다. DB 마이그레이션은 없다.
