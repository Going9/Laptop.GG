# 쿠팡 파트너스 상품 운영

v2 기준일 2026-12-25. 설계는 [v2/design.md](v2/design.md), API는 [관리자 카탈로그 API](coupang-admin-api.md), 화면 기준은 [UI 기준](ui-design.md)을 본다.

노트북은 이름이 아니라 **동일한 세부 구성(CPU·RAM·SSD·OS)** 단위로 관리한다. 쿠팡 파트너스 콘솔에서 만든 HTTPS `link.coupang.com` 링크와 실제로 확인한 가격을 입력한다. 링크를 서버에서 열어 수집하거나 자동 생성하지 않는다.

- 브라우저: `/admin/laptops`. 기본 사용자 이름은 `laptopgg`이며 `LAPTOPGG_ADMIN_USERNAME`·`LAPTOPGG_ADMIN_PASSWORD_HASH`(BCrypt)로 인증한다. 목록에서 상품명을 누르면 상세 화면을 연다.
- API: [관리자 카탈로그 API 사용법](coupang-admin-api.md). 브라우저 인증과 별도의 `LAPTOPGG_ADMIN_API_TOKEN` Bearer 토큰을 쓴다.
- 신규 상품은 `POST /api/admin/laptops`로 등록한 뒤 `PUT /api/admin/laptops/{id}/specs`로 근거와 함께 사양을 채운다.

## 등록과 노출 원칙

- `manufacturer`는 등록·수정 시 선택이며, 생략하면 제품명 첫 낱말에서 제조사를 찾는다. 둘 다 확인할 수 없으면 400 `제조사를 확인할 수 없어요.`, 이름과 다른 값을 보내면 400이다. 이름을 바꾸면 제조사도 다시 정한다. 지원 표기와 enum 값·표시 이름·AS 등급 기준은 [v2/design.md](v2/design.md) 4절을 본다.
- `price`는 마지막으로 확인한 원화 가격, `sourceProductUrl`은 `itemId`와 `vendorItemId`가 있는 쿠팡 원본 주소여야 한다.
- 구매 링크는 상세·비교·도감·추천과 구매 전 검증 모두 활성 + 유효한 파트너 링크 + `offerStatus = AVAILABLE` + 48시간 이내 가격 확인 + 옵션 식별 + 사양 이상 검사 통과를 모두 만족할 때만 노출한다. 가격 확인이 만료되면 금액과 확인 날짜만 보여주고 구매 링크는 숨긴다.
- 가격을 확인하지 않고 날짜만 연장하지 않는다. 확인에 실패하면 기존 가격과 `priceCheckedAt`을 유지하며, 48시간이 지나면 추천에서 제외된다.
- `LAPTOPGG_AFFILIATE_ONLY` 기본값은 `true`다. 공개 도감·추천 쿼리는 활성·제휴 링크 상품만 읽고, 상세·댓글의 공개 확인도 이 설정을 따른다. `false`로 두면 상세 직접 조회의 제한만 완화된다.

## 배포와 전환

1. 운영 환경 파일(`ops/env/laptopgg.env.example`, `ops/systemd/laptopgg.service` 참조)에 `LAPTOPGG_ADMIN_PASSWORD_HASH`, `LAPTOPGG_ADMIN_API_TOKEN`(32자 이상)을 설정한다. 둘은 서로 다른 인증 수단이며, 누락된 수단은 접근을 허용하지 않는다. 실제 비밀은 적정 권한 파일에만 두고 Git, 로그, 명령 인수, 메시지에 남기지 않는다. 외부 접속은 HTTPS만 사용한다.
2. 배포 전후 절차는 [v2 출시 안내](v2/release.md)와 [운영 Runbook](../ops/RUNBOOK.md)을 따른다. Flyway 마이그레이션은 추가만 하며 기존 표·컬럼·행을 삭제하지 않는다. 다나와 레거시 정리는 별도 마이그레이션으로 처리한다.
3. 다나와 크롤러와 관련 레거시 코드·DB는 제거했다.
4. 실제 상품을 공개하기 전에 쿠팡 파트너스 활동 페이지 등록과 제휴 고지를 확인한다. 상세 화면에는 수수료 안내, 구매 링크, 가격 확인일이 렌더링된다. 재고와 실제 결제 가격은 판매 페이지에서 확인한다.
5. 자동화 봇과 가격 배치 운영은 [v2 자동화 명세](v2/automation.md)를 본다. 쿠팡 자동 접근 승인이나 공식 API가 확인되기 전에는 가격 갱신 방식을 소유자가 결정해야 한다.
