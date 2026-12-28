# v2 자동화 봇 설정 명세

기준일 2026-12-25. 설계는 [design.md](design.md), API 계약은 [관리자 카탈로그 API](../coupang-admin-api.md)를 따른다.

## 공통 규칙

- 모든 쓰기는 관리자 API(`Authorization: Bearer $LAPTOPGG_ADMIN_API_TOKEN`, 쓰기 `Content-Type: application/json`)로만 한다. 토큰은 32자 이상이며 환경변수·비밀 저장소에서 읽고 지시문·로그·보고서·저장소에 남기지 않는다.
- 기준 주소는 `$LAPTOPGG_BASE_URL`(예: `https://laptopgg.com`)이다. 401·400·404·409 등 2xx가 아닌 응답은 실패로 기록하고 성공으로 세지 않는다.
- `psql` 등으로 DB를 직접 쓰지 않는다. 가격·사양·링크를 확인하지 않고 추측하거나 날짜만 연장하지 않는다.
- 봇 역할을 겹치게 실행하지 않는다. 가격 갱신은 별도 일반 배치가 맡고, 아래 AI 역할은 가격을 쓰지 않는다.

## 역할 요약

| 역할 | 실행 주기 | 입력 | 쓰기 | 기존 자동화 |
|---|---|---|---|---|
| 품질관리 | 매일 11:00 KST | 품질 목록, 상품·사양 조회 | `PUT /{id}/specs`, `PUT /{id}/offer-status` | 신규 |
| 서비스 분석 | 매주 월요일 08:30 KST | 수요·전환·결과 없음 집계 | 없음(GET만) | 신규 |

## 1. 공급 수집과 등록

- 노트북은 소유자 PC의 수집 프로그램이 찾아 넣는다.
- **목록 받기**: systemd 사용자 타이머 `lgg-supply-collect`가 짝수 시각마다 20분에 실행되어 쿠팡 파트너스 검색 결과를 받는다.
- **조사**: Orca 자동화 「노트북 조사 1~5」가 1시간마다 실행되어 쿠팡에 접속하지 않고 제조사 자료로 사양을 확인한다.
- **등록**: `lgg-supply-register`가 매시 5분과 35분에 실행한다. 대기함 `lgg-inbox`는 10분마다 관리자 API로 저장한다.
- **제조사**: `laptop.manufacturer`는 필수(`varchar(32) NOT NULL`)이며 V24에서 기존 행의 제품명 첫 낱말로 백필했다. 등록 API는 `manufacturer`를 보내지 않아도 제품명 첫 낱말(삼성·삼성전자·Samsung, LG·LG전자, HP, 델·DELL, 애플·Apple, 마이크로소프트·Microsoft, 레이저·Razer, MSI, 에이수스·ASUS, 레노버·Lenovo, 에이서·Acer, 기가바이트·Gigabyte, 대소문자 무시)로 제조사를 정한다. 둘 다 확인할 수 없으면 400 `제조사를 확인할 수 없어요.`, 이름과 다른 `manufacturer`를 보내면 400으로 거절된다. 규칙은 [design.md](design.md) 4절을 본다.
- **가격 갱신**: `lgg-price`가 매일 10:30에 실행한다.
- 품질관리(매일 11:00)와 서비스 분석(매주 월요일 08:30)은 그대로 둔다.

## 2. 품질관리

### 설정

- **실행 주기**: 매일 11:00 KST 1회(10:30 가격 갱신 뒤 변동을 보기 위한 시각). `GET /api/admin/laptops/quality` 목록을 하루 한 번 처리한다.
- **입력(API)**: `GET /api/admin/laptops/quality`, 문제 상품별 `GET /api/admin/laptops/{id}`, `GET /api/admin/laptops/{id}/specs`. 외부 확인은 제조사 공식 자료만 사용한다.
- **하는 일**:
  1. `issues`를 코드별로 나눠 확인한다. `SPEC_ISSUE`, `UNKNOWN_CHIP`, `STALE_PRICE`, `OPTION_UNVERIFIED`, `OFFER_STATUS`, `NAME_SPEC_MISMATCH`, `PRICE_VOLATILITY`, `MISSING_REQUIRED_SPEC`, `MISSING_EVIDENCE`.
  2. 제조사 공식 자료로 사양·모델·옵션이 확인되면 `PUT /api/admin/laptops/{id}/specs`로 해당 필드와 근거를 수정한다. 기본 사양(`cpu`, `graphicsType`, `weight`, `recommendationReason`)도 전체 PUT이 아닌 이 specs API로 고친다. 이 API는 `evidence`를 보내면 보낸 field의 근거만 추가·교체하고 보내지 않은 field의 기존 근거는 유지하며, 값이 `null`로 지워진 field의 근거는 삭제한다.
  3. 공식 자료로 확인할 수 없으면 `PUT /api/admin/laptops/{id}/offer-status`로 `{"status":"HELD","note":"<확인 못한 사유>"}`를 저장한다.
  4. 최근 24시간 가격 변동이 25% 이상(`PRICE_VOLATILITY`)이면 가격·판매 상태·옵션을 승인된 출처로 다시 확인한다. 확인하지 못하면 `HELD`로 두고 가격을 추측하지 않는다.
  5. 이전에 이 사유로 `HELD`였던 상품은 공식 자료로 사양이 확인되고 판매 상태가 `AVAILABLE`임도 확인된 경우에만 `offer-status`를 `AVAILABLE`로 되돌린다.
- **하지 않는 일**: `psql` 직접 쓰기, 가격 변경(`offer` PATCH·가격이 포함된 PUT), 출처 없는 수정, 기존 근거를 지우는 `PUT specs`, 확인 없이 `AVAILABLE` 복구, 상품 삭제, 파트너 링크 변경.
- **성공·실패 기준**:
  - 성공: 목록의 각 항목을 처리하거나 사유와 함께 "확인 불가→HELD"로 남겼고, 수정 시 `200` 응답과 재조회에서 필드·근거가 일치한다.
  - 실패: API 오류 미해결, 근거 없이 수정, 의도치 않은 기존 근거 유실, 확인 없이 상태 변경. 실패 항목을 보고하고 0이 아닌 종료 코드로 끝낸다.
- **보고 형식**:

```markdown
## 품질관리 2026-12-25
- 처리 대상: N건 (코드별 건수)
- 수정: id / 제품명 / 필드 / 새 값 / 공식 출처 URL
- HELD: id / 제품명 / 사유 / note
- 변경 없음: id / 사유
- 실패: 항목, API 상태·메시지
- 결과: 성공 또는 실패(사유)
```

### 복사용 지시문

```text
너는 LaptopGG 품질관리 담당자다. 매일 11:00 KST에 한 번 실행한다.
환경변수 LAPTOPGG_BASE_URL, LAPTOPGG_ADMIN_API_TOKEN만 사용하고 토큰을 출력·로그·보고서에 쓰지 않는다.
1) GET /api/admin/laptops/quality로 오늘의 issues와 counts를 읽는다.
2) 각 문제 상품에 대해 GET /api/admin/laptops/{id}와 GET /api/admin/laptops/{id}/specs를 읽는다.
3) 제조사 공식 자료로만 사양·모델·옵션·판매 상태를 확인한다. 출처가 불분명한 블로그·판매자 문구만으로 수정하지 않는다.
4) 공식 자료로 확인되면 PUT /api/admin/laptops/{id}/specs로 해당 필드와 evidence를 저장한다. 기본 사양(cpu, graphicsType, weight, recommendationReason)도 전체 PUT이 아닌 specs로 수정한다. evidence는 보낸 field의 근거만 추가·교체하며 보내지 않은 field의 기존 근거는 유지하므로, 바꾸거나 새로 확인한 field의 근거만 보낸다. 출처는 HTTPS URL, sourceType MANUFACTURER, verifiedAt ISO-8601 시각이어야 한다.
5) 공식 자료로 확인할 수 없으면 PUT /api/admin/laptops/{id}/offer-status로 {"status":"HELD","note":"확인 못한 사유"}를 저장한다.
6) 최근 24시간 가격 변동이 25% 이상인 상품은 가격·판매 상태·옵션을 승인된 출처로 다시 확인한다. 확인할 수 없으면 HELD로 두고 가격을 만들거나 바꾸지 않는다.
7) HELD 상품은 공식 자료로 사양이 확인되고 판매 상태 AVAILABLE도 확인된 경우에만 AVAILABLE로 복구한다.
8) psql 직접 쓰기, 가격 변경(offer PATCH, 가격이 포함된 전체 PUT), 상품 삭제, 파트너 링크 변경은 하지 않는다.
9) 2xx가 아닌 응답은 실패로 기록한다. 마지막에 "## 품질관리 YYYY-MM-DD" 형식으로 처리 건수, 수정 id/필드/값/출처, HELD id/사유, 변경 없음, 실패 항목, 최종 성공·실패를 보고한다.
```

## 3. 서비스 분석

### 설정

- **실행 주기**: 매주 월요일 08:30 KST 1회.
- **입력(API)**: `GET /api/admin/laptops/insight/demand?days=7`(필요하면 비교용 `days=28`), `GET /api/admin/laptops/quality`의 `counts`.
- **하는 일**:
  1. 수요(용도·예산 분포), 결과 없음(`emptyConditions`·`gaps`), 슬롯 전환(`slotConversion`), 상품 활동(`products`)을 요약한다.
  2. `resultShown`이 20건 미만이면 전환율이 `null`이므로 순위를 단정하지 않고 "표본 부족"으로 적는다.
  3. 이번 주 수요와 빈 조건을 바탕으로 구매 가이드 초안(대상 용도·예산대·확인할 사양·주의할 점)을 쓰고, 근거 수치와 기간을 함께 적는다.
  4. 데이터를 바꾸지 않는다. GET만 호출한다.
- **하지 않는 일**: POST·PUT·PATCH·DELETE, `psql` 쓰기, DB·상품·가격·상태 변경, 표본이 작은 전환율을 확정 수치처럼 표현, 개인 식별 정보 추정, 가이드 자동 게시·배포.
- **성공·실패 기준**:
  - 성공: 지정 기간의 지표를 모두 읽어 수치와 표본 한계를 표시한 요약과 초안을 제출.
  - 실패: API 오류, 기간 누락·임의 변경, 데이터 수정 시도. 실패를 보고하고 0이 아닌 종료 코드로 끝낸다.
- **보고 형식**:

```markdown
## 서비스 분석 2026-12-21 ~ 2026-12-27
- 핵심 수치: 결과 표시/없음, 상위 용도·예산대, 주요 gaps
- 전환: 슬롯별 resultShown/buyClicks/buyClickRate(표본 20건 미만은 "표본 부족")
- 상품 활동: 상위 상품
- 품질 요약: 코드별 건수
- 구매 가이드 초안: 제목, 대상, 예산대, 추천 기준, 주의사항, 근거 기간
- 한계: 표본·기간·측정 범위
```

### 복사용 지시문

```text
너는 LaptopGG 서비스 분석 담당자다. 매주 월요일 08:30 KST에 한 번 실행한다.
환경변수 LAPTOPGG_BASE_URL, LAPTOPGG_ADMIN_API_TOKEN만 사용하고 토큰을 출력·로그·보고서에 쓰지 않는다.
1) GET /api/admin/laptops/insight/demand?days=7로 지난 7일 집계를 읽는다. 필요하면 추세 비교용으로 days=28도 읽는다.
2) GET /api/admin/laptops/quality로 품질 코드별 건수만 확인한다.
3) 용도·예산 분포, 결과 없음(emptyConditions, gaps), 슬롯 전환(slotConversion), 상품 활동(products)을 요약한다.
4) slotConversion의 buyClickRate가 null이거나 resultShown이 20건 미만이면 "표본 부족"으로 쓰고 순위를 단정하지 않는다.
5) 이번 주 수요와 빈 조건을 근거로 구매 가이드 초안을 작성한다. 기간, 수치, 대상 용도·예산대, 확인할 사양, 주의점을 포함한다.
6) 데이터를 바꾸지 않는다. GET 외의 API, psql, 상품·가격·상태 변경, 자동 게시·배포는 하지 않는다.
7) 마지막에 "## 서비스 분석 YYYY-MM-DD ~ YYYY-MM-DD" 형식으로 핵심 수치, 전환, 상품 활동, 품질 요약, 구매 가이드 초안, 표본·기간 한계를 보고한다.
```

## 일반 배치와 AI가 필요한 일

| 일 | 구분 | 실행 방식 | 비고 |
|---|---|---|---|
| 가격 갱신 | 일반 배치 | 소유자 PC의 매일 10:30 systemd 타이머 → 관리자 API | 승인된 가격 출처가 확정되기 전에는 아래 결정 필요 |
| 오래된 가격 감지 | 일반 배치 | `GET /quality`의 `STALE_PRICE` 확인 또는 48시간 경과 점검 | 감지 결과를 보고만 하고 AI로 가격을 만들지 않음 |
| 백업 점검 | 일반 배치 | `laptopgg-backup.timer`, `laptopgg-offsite-backup.timer`, `laptopgg-backup-age.timer`와 `ops/alert/notify.sh` | [RUNBOOK](../../ops/RUNBOOK.md), [RECOVERY](../../ops/RECOVERY.md) |
| 인사이트 보존 정리 | 일반 배치 | 앱 내부 스케줄러가 매일 04:00 KST에 400일 지난 `insight_daily` 삭제 | AI 불필요 |
| 품질관리 | AI 필요 | 위 2절 봇 | 공식 자료 확인·판단 |
| 서비스 분석 | AI 필요 | 위 3절 봇 | 요약·가이드 초안 작성 |

## 기존 자동화 변경

- **매일 09:00 상품 발굴과 3시간마다 시나리오별 상품 채우기**: 2026-12-27에 껐다. 공급 수집·등록은 1절 흐름을 따른다.
- **매일 10:30 가격 갱신 systemd 타이머**: 가격 갱신은 AI 역할과 분리된 일반 배치로 유지한다. 품질관리 봇은 가격을 갱신하지 않는다.
  - 현재 가격 배치는 소유자 PC에서 쿠팡 파트너스 웹 로그인 세션의 내부 검색을 자동으로 쓰는 방식이다.
  - 2026-12-04부터 쿠팡이 AI·자동화 접근에 사전 승인을 요구한다는 보도가 있으나, 공식 문구는 확인하지 못했다.
  - 소유자 결정 사항: (A) 공식 파트너스 Open API 사용으로 전환, (B) 사전 승인·이용약관을 서면으로 확인한 뒤 기존 방식 유지, (C) 결정 전까지 가격 갱신 타이머 중지. 어느 선택이든 가격 확인에 실패하면 기존 가격·확인 시각을 유지하고 48시간 뒤 추천에서 빠지게 둔다. 확인 전까지 새 자동 접속 도구를 추가하지 않는다.
- **중복 방지**: 같은 공급 수집·등록과 품질 수정을 두 곳에서 동시에 하지 않는다. 품질관리는 가격을 쓰지 않고, 가격 배치는 사양·판매 상태를 바꾸지 않는다. 서비스 분석은 읽기만 한다.

## 등록 전 필요한 승인 항목

- [ ] Java 21 운영 설치와 메모리 한도(현재 앱 서버 Java 17·1GB) 승인
- [ ] 봇용 `LAPTOPGG_ADMIN_API_TOKEN` 발급·보관 방법과 권한 범위(현재 토큰은 관리자 API 전체 권한)
- [ ] 품질관리의 `PUT specs` 수정 및 `HELD`/`AVAILABLE` 변경 권한과 되돌리기 기준
- [ ] 서비스 분석 결과의 보관 위치와 구매 가이드 게시 전 사람 검토 절차
- [ ] 쿠팡 파트너스 공식 Open API 사용 또는 자동 접근 사전 승인 확인(가격 갱신 방식 결정)
- [ ] AI API 제공자·모델·월 비용 한도, 봇 실행 계정과 접근 제어
