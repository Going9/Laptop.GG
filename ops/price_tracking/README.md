# 가격 판독 오프라인 검증

Actions → **Selenium price fixtures (offline)** → Run workflow. 결과는 `selenium-price-fixtures` JSON artifact로 받는다. 로컬은 Chrome, 호환 ChromeDriver, Python과 `selenium==4.35.0` 설치 후 `python ops/price_tracking/check.py`를 실행한다.

두 개의 독립적인 헤드리스 브라우저에서 합성 HTML만 읽는다. JSON-LD의 단일 Product/Offer가 등록된 원본 상품·옵션·판매자 URL과 일치하고, 재고가 있는 원화 정수 가격일 때만 후보를 낸다. 가격이 없거나 애매하면 후보는 null이다. 실제 쿠팡 페이지가 이 형식을 제공하는지는 검증하지 않았다.

예약 실행·실제 상품 방문·제휴 링크 클릭·운영 DB 쓰기는 없다. 이 보고서의 합성 가격을 운영 업데이트에 사용하지 않는다. 향후 공급처가 승인한 데이터 소스를 연결하면 실물 표본으로 옵션·일반가(쿠폰/회원가 제외)를 검증한 뒤에만 가격 갱신을 활성화한다. 실패 시 기존 가격 및 확인 시각을 유지한다.
