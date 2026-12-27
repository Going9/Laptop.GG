# LaptopGG 복구 안내

기준일 2026-12-25. 이 문서는 [RUNBOOK.md](RUNBOOK.md)의 백업 절을 보완해 다른 서버에서 LaptopGG를 다시 세우는 절차를 정리한다.
운영 서버에서 직접 실행하기 전에 복구 연습으로 확인한다.

## 1. 신규 서버 재구축

### 준비물

- 최신 검증 완료 덤프(`laptopgg-*.dump` 또는 암호문 `laptopgg-*.dump.gpg`)과 `.sha256`
- 오프사이트 백업용 GPG 개인키(서버가 아닌 오프라인 보관 매체)
- 저장소 접근, 도메인/DNS/Cloudflare 계정, TLS 인증서 또는 Certbot
- 새 DB의 앱 비밀번호, 관리자 자격정보, AI 사용 시 `OPENAI_API_KEY`

### 패키지와 계정

Ubuntu 24.04 기준이다. systemd/JAR 방식은 Java 21과 도구를 설치한다.

```bash
sudo apt-get update
sudo apt-get install -y openjdk-21-jre-headless postgresql-client gpg nginx certbot python3-certbot-nginx curl
```

Docker 방식은 Docker Engine과 compose plugin만 설치한다. 앱 컨테이너는 비루트 사용자로 실행되며 호스트 Java가 필요 없다.
DB 서버에는 PostgreSQL 16을 설치한다. 기존 runbook의 `postgres` 계정과, 복제 백업을 받는 웹 서버에는 `laptopgg-backup` 계정을 만든다.

### DB 생성과 복원

새 DB에는 빈 데이터베이스를 먼저 만들고 덤프를 넣지 않는다. `restore.sh`는 대상 DB가 없을 때만 새로 만들고 복원한다.
`pg_dump`가 `--no-owner --no-acl`로 백업하므로, 앱 계정으로 복원해 객체 소유자를 앱 계정으로 맞춘다.

```bash
sudo -u postgres psql -c "create role laptopgg login password '<new-password>' createdb;"
GNUPGHOME=/secure/offline-gnupg \
PGHOST=<db-host> PGPORT=5432 PGUSER=laptopgg PGPASSWORD='<new-password>' \
  ops/postgres/restore.sh /path/to/laptopgg-<timestamp>.dump.gpg laptopgg
sudo -u postgres psql -c "alter role laptopgg nocreatedb;"
```

개인키는 서버에 상주시키지 않는다. 오프라인 작업 장치에서 복호화하거나, 불가피하면 임시 `GNUPGHOME`에만 넣고 복원 직후 지운다.
새 서버에 DB를 만들기 전에 복호화한 덤프를 `ops/postgres/verify-restore.sh`로 먼저 검사한다.
복원 후 `laptop`, `laptop_offer_price_history`, `laptop_spec_evidence`, `comment`, `instagram_collection`의 존재와 행 수, 공개 상품의 `affiliate_url`, `laptop_offer_price_history` 고아 행을 확인한다.
기존에 DB가 있던 서버를 이어 쓰는 경우처럼 이름을 바꿔 복구할 때는 새 이름(예: `laptopgg_restore_20261225`)으로 복원하고 검증한 뒤 교체한다.

### 환경 파일

`ops/env/laptopgg.env.example`을 복사해 비밀번호와 DB 주소를 채운다. 파일 권한은 `0600`으로 둔다.

- systemd/JAR: `/home/ubuntu/laptopgg/laptopgg.env`, 프로필 `postgres,deploy`
- Docker: `ops/env/laptopgg.env`로 두면 `ops/docker/compose.yml`의 `env_file`이 읽는다. Compose 변수 `${POSTGRES_PASSWORD}`는 `ops/docker/.env` 또는 실행 환경에 별도로 넣는다. 앱 컨테이너는 `deploy` 프로필이 `127.0.0.1`에 바인딩하므로 `SPRING_PROFILES_ACTIVE=postgres`만 사용한다.
- 새 키: `LAPTOPGG_AI_ENABLED`, `OPENAI_API_KEY`, `LAPTOPGG_AI_MODEL`, `LAPTOPGG_AI_DAILY_LIMIT_USD`, `LAPTOPGG_AI_MONTHLY_LIMIT_USD`, `LAPTOPGG_WINDOWS_LICENSE_WON`. 키가 없거나 비어 있으면 AI는 꺼 두고 규칙 기반 해석으로 동작한다.

오프사이트/알림 설정은 `ops/env/offsite.env.example`과 `ops/env/alert.env.example`을 `/etc/laptopgg/`에 복사한다.
`offsite.env`는 `postgres`로 실행되므로 `0640 root:postgres`로, `alert.env`는 `0600 root`(또는 `0640 root:postgres`)로 둔다.
설치 순서: 공개키와 `rclone.conf`를 `/etc/laptopgg/`에 배치 → 설정 파일 설치 → `ops/systemd/` 유닛 설치 → `systemctl daemon-reload` → `systemctl enable --now laptopgg-backup.timer laptopgg-offsite-backup.timer laptopgg-backup-age.timer` → `systemctl start laptopgg-offsite-backup.service`로 1회 확인.
원격 저장소의 오래된 파일은 `offsite-backup.sh`가 지우지 않으므로 저장소의 수명 주기 규칙으로 관리한다.

### 앱 실행

systemd 방식은 [RUNBOOK.md](RUNBOOK.md)의 Web App Setup을 따라 release JAR symlink와 `laptopgg.service`를 설치한다.
Java 21이 필요하다.

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now laptopgg
curl -fsS http://127.0.0.1:8080/actuator/health/readiness
```

Docker 방식은 저장소 루트에서 이미지를 만들고 올린다. 이미 만든 JAR를 쓸 때는 빌드 컨텍스트 안의 경로를 `JAR_FILE`로 넘겨 `runtime-jar` target을 쓴다.

```bash
docker build -f ops/docker/Dockerfile -t laptopgg-web:local .
# 또는 미리 만든 JAR 사용:
# docker build --target runtime-jar --build-arg JAR_FILE=web-app/build/libs/web-app-0.0.1-SNAPSHOT.jar \
#   -f ops/docker/Dockerfile -t laptopgg-web:local .
POSTGRES_PASSWORD='<new-password>' docker compose -f ops/docker/compose.yml up -d
curl -fsS http://127.0.0.1:8080/actuator/health/readiness
```

개발용 DB 포트를 열 때만 `-f ops/docker/compose.dev.yml`을 덧붙인다. 이 덮어쓰기는 DB 포트를 `127.0.0.1:5432`에만 노출한다.
운영에서는 기본 compose를 쓰고 DB 포트를 외부에 열지 않는다. DB는 이름 있는 볼륨에 저장되며 앱은 읽기 전용 루트와 `/tmp` tmpfs로 실행된다.

### Nginx, TLS, DNS 전환

1. [RUNBOOK.md](RUNBOOK.md)의 Nginx Setup대로 설정 파일과 snippet을 복사한다.
2. 새 서버에서 `nginx -t`를 통과시키고, Certbot으로 인증서를 발급하거나 기존 인증서를 옮긴 뒤 `reload`한다.
3. DNS TTL을 미리 낮춘다. 새 서버에서 `Host: laptopgg.com`으로 로컬 요청과 readiness를 확인하고, `/actuator/*`가 공개되지 않는지 확인한다.
4. Cloudflare/DNS의 A·AAAA 레코드를 새 서버로 돌린다. 기존 서버는 최소한 검증과 백업이 끝날 때까지 유지한다. 문제가 있으면 DNS를 되돌린다.
5. 공개 화면(`/`, `/laptops`, `/recommends`, `/instagram`, `/sitemap.xml`)과 로그를 확인한 뒤 기존 서버를 정리한다.

## 2. DB 복구

1. 장애 시각과 마지막 정상 시점을 확인한다. 쓰기가 계속되면 먼저 앱을 멈추거나 DB를 읽기 전용으로 막아 덮어쓰기를 피한다.
2. 백업 최신 시각을 확인한다.

```bash
LAPTOPGG_BACKUP_DIR=/var/backups/laptopgg ops/postgres/check-backup-age.sh
```

3. 로컬 백업이나 오프사이트 암호문과 `.sha256`를 복구 장치로 복사하고 `sha256sum -c`로 확인한다. 오프사이트 암호문은 오프라인 개인키로만 복호화한다.
4. 복호화한 덤프(또는 `.dump.gpg`)를 `ops/postgres/verify-restore.sh`로 검사해 `LAPTOPGG_RESTORE_VERIFIED`를 확인한다.
5. 빈 이름의 새 DB에 `ops/postgres/restore.sh <archive> <new-db>`로 복원한다. 대상 DB가 이미 있으면 스크립트가 거절한다.
6. 새 DB를 임시 앱이나 psql로 확인한다. 특히 Flyway 실패 행, 핵심 테이블, 상품 수, 공개 상품 수, 공개 상품의 빈 `affiliate_url`, 가격 이력 고아 행을 본다.
7. 앱 중지 후 DB 이름/연결 설정을 전환하고 앱을 켠다. readiness와 주요 화면을 확인하기 전에는 이전 DB를 지우지 않는다.

장애 원인이 디스크 손상이면 기존 DB 데이터 디렉터리를 새로 만들지 말고 새 서버/새 볼륨에 복원한다.
암호문과 `.sha256`가 둘 다 없으면 로컬 복제본(`/var/backups/laptopgg-replica`)과 다른 보관본을 확인한다.

## 3. 앱 롤백

스키마는 자동으로 되돌리지 않는다. Flyway 마이그레이션은 추가만 하므로 이전 JAR는 새 컬럼·테이블이 남아 있는 DB에서도 동작한다는 전제로 롤백한다.
다만 이전 JAR가 새 스키마의 미래 마이그레이션을 검증하는 방식이나 새로 등록된 데이터를 해석하지 못할 수 있으므로, 롤백 전에 확인한다.

1. 현재 release와 이전 release를 확인한다.

```bash
cd /home/ubuntu/laptopgg
readlink -f app.jar
ls -lt releases | head
```

2. 가능하면 복구 연습 DB에서 이전 JAR를 먼저 띄워 Flyway 검증, JPA `ddl-auto=validate`, readiness가 통과하는지 확인한다.
3. 운영에서 롤백할 때는 symlink를 이전 JAR로 바꾸고 `laptopgg`를 재시작한 뒤 readiness와 주요 화면을 확인한다.
4. 로그에 Flyway 검증 오류나 스키마 검증 오류가 나오면 즉시 새 JAR로 되돌리고, 스키마를 손으로 고치지 말고 전방 수정(fix-forward) 배포를 준비한다.
5. Docker 방식도 같은 원칙이다. 새 이미지는 이전 JAR를 넣은 이미지로 교체하고, DB 볼륨은 되돌리지 않는다.
6. 이전 JAR가 만든 데이터나 새 컬럼을 무시해도 되는지 [design.md](../docs/v2/design.md)의 호환성 절과 실제 화면으로 확인한다. 확인 결과와 사용한 이미지/JAR 해시를 기록한다.

## 4. 서버 접근을 잃었을 때

1. 클라우드 콘솔과 계정 복구 절차로 인스턴스·볼륨·방화벽 상태를 확인한다. 침해가 의심되면 기존 서버의 쓰기와 접근을 먼저 차단한다.
2. DNS/Cloudflare, 이메일, 인증서, SSH 키를 다른 관리자 경로로 확보한다.
3. 비밀정보(DB 비밀번호, 관리자 토큰, `OPENAI_API_KEY`, `ALERT_WEBHOOK_URL`)는 저장소가 아니라 별도 비밀 금고나 오프라인 기록에서 복구한다.
4. 새 서버를 만들고 이 문서의 1절로 DB와 앱을 세운다. 백업은 오프사이트에서 받아 `.sha256`를 확인하고 오프라인 개인키로 복호화한다.
5. readiness와 주요 화면을 확인한 뒤 DNS를 새 서버로 돌린다. 기존 서버나 유출 의심 자격정보가 있으면 DB 비밀번호, SSH 키, 웹훅, 관리자 토큰을 교체한다.
6. 복구 타임라인, 사용한 백업 시각/해시, 잃은 데이터 구간, 후속 조치를 남긴다.

## 5. 개인키 분실 위험

오프사이트 백업은 공개키로만 암호화하므로 서버에는 공개키 파일만 둔다. 개인키는 서버, 저장소, 클라우드 백업과 분리된 오프라인 매체 최소 두 곳에 암호 구문을 걸어 보관한다.
개인키를 잃으면 오프사이트 암호문은 복구할 수 없다. 같은 클라우드 계정의 복제본이 남아 있어도 계정/리전 전체 손실에는 대응하지 못한다.

- 지문과 공개키 파일을 기록하고, 복구 연습 때 실제 복호화를 확인한다.
- 개인키를 교체할 때는 새 키 쌍을 만들고 공개키 파일(`OFFSITE_GPG_RECIPIENT_FILE`)을 갱신한다. 기존 암호문은 이전 개인키가 있어야 열 수 있으므로 이전 키를 보관 기간만큼 유지한다.
- 개인키가 유출되면 새 키로 교체하고 기존 암호문을 폐기·재암호화한다.

## 6. 복구 연습 체크리스트

- [ ] 오프사이트에서 최신 `.dump.gpg`와 `.sha256`를 내려받아 `sha256sum -c`로 확인했다.
- [ ] 오프라인 개인키로 임시 `GNUPGHOME`에서 복호화하고 원본 덤프와 같음을 확인했다.
- [ ] `ops/postgres/verify-restore.sh`가 `LAPTOPGG_RESTORE_VERIFIED`를 출력했다.
- [ ] `ops/postgres/restore.sh`로 새 DB에 복원했고, 기존 DB 이름으로는 거절되는지 확인했다.
- [ ] 복원 DB로 앱을 띄워 readiness와 주요 화면을 확인했다.
- [ ] 이전 JAR 롤백을 연습 DB에서 확인하고 Flyway/JPA 검증 결과를 기록했다.
- [ ] `check-backup-age.sh`, `laptopgg-backup.timer`, `laptopgg-offsite-backup.timer`, `laptopgg-backup-age.timer` 상태를 확인했다.
- [ ] 알림 서비스가 실패를 통보하는지 `notify.sh`와 `OnFailure` 설정을 확인했다.
- [ ] 복구에 걸린 시간, 사용한 백업 시각/해시, 누락 데이터 구간, 개선점을 기록하고 임시 복호문·임시 `GNUPGHOME`을 삭제했다.

## 7. 실제로 검증한 것과 하지 않은 것

로컬에서 검증한 것:

- 모든 셸 스크립트 `bash -n` 통과
- `ops/tests/test_offsite.py` 9개 통과: 실제 gpg 임시 키 암호화·복호화, 오래된 덤프 거절, 보관 기간 삭제와 최신본 보존, 설정 없음/원격 미설정 시 무전송, 알림 JSON과 curl 설정 stdin 전달·URL 비노출, `check-backup-age.sh` 성공·실패, 기존 DB 복원 거절
- 기존 `tests/ops/test_backup.py` 3개 통과(`backup.sh` 동작과 `LAPTOPGG_BACKUP_VERIFIED` 문구 유지)
- `ops/postgres/verify-restore.sh`를 로컬 `postgres:16` Docker 컨테이너와 합성 덤프로 실행: 평문 덤프 3회 연속, `.dump.gpg` 3회 연속 모두 `LAPTOPGG_RESTORE_VERIFIED`와 0 코드, 실행 후 검증 컨테이너 잔여물 없음
- `ops/postgres/restore.sh`를 로컬 `postgres:16` Docker 컨테이너에서 합성 덤프로 실행: 빈 DB 복원 성공, 기존 DB 대상 거절 확인
- `ops/docker/compose.yml`과 `compose.dev.yml`을 임시 환경 파일로 `docker compose config` 검증(컨테이너 기동은 하지 않음)

검증하지 않은 것:

- 운영 서버 접속, 운영 백업/복제본의 실제 복원, 실제 오프사이트 GPG 키와 rclone 원격 업로드
- `docker/Dockerfile` 이미지 빌드와 컨테이너 앱 기동(Gradle 의존성/네트워크가 필요한 빌드는 실행하지 않음)
- `verify-restore.sh`의 복원 도중 오류·타임아웃 시 컨테이너 정리 경로(성공 경로의 평문·암호문만 반복 실행)
- systemd 유닛·타이머 설치와 실제 `OnFailure` 알림 동작
- Nginx·TLS·DNS 전환과 신규 서버 처음부터 끝까지의 전체 재구축
- 실제 운영 데이터에서 이전 JAR가 최신 스키마로 기동하는지 확인

운영 적용 전에 복구 연습 체크리스트를 실제 키와 격리된 새 서버/DB에서 한 번 수행한다.
