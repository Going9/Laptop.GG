#!/usr/bin/env bash
set -euo pipefail
umask 077

if [ "$#" -ne 1 ]; then
    echo "Usage: $0 <archive.dump|archive.dump.gpg>" >&2
    exit 2
fi
archive=$1
if [ ! -f "$archive" ]; then
    echo "Archive not found: $archive" >&2
    exit 1
fi

tmp_dir=$(mktemp -d "${TMPDIR:-/tmp}/laptopgg-verify.XXXXXX")
container="laptopgg-verify-$$-${RANDOM}"
cleanup() {
    local status=$?
    trap - EXIT
    docker rm -f "$container" >/dev/null 2>&1 || true
    rm -rf -- "$tmp_dir"
    exit "$status"
}
trap cleanup EXIT

input=$archive
if [[ "$archive" == *.gpg ]]; then
    input="$tmp_dir/archive.dump"
    gpg --batch --quiet --no-tty --decrypt --output "$input" -- "$archive"
fi

if ! docker info >/dev/null 2>&1; then
    echo "Docker daemon is not accessible." >&2
    exit 1
fi

docker run --detach --name "$container" --network none \
    --env POSTGRES_PASSWORD=laptopgg_verify \
    --env POSTGRES_DB=laptopgg_verify \
    postgres:16 >/dev/null

ready=0
for _ in $(seq 1 60); do
    if docker exec -u postgres "$container" pg_isready -q -h 127.0.0.1 -U postgres -d laptopgg_verify >/dev/null 2>&1; then
        ready=1
        break
    fi
    sleep 1
done
if [ "$ready" -ne 1 ]; then
    echo "PostgreSQL verification container did not become ready." >&2
    exit 1
fi

if ! docker exec -i -u postgres "$container" \
    pg_restore --exit-on-error --no-owner --no-acl --dbname=laptopgg_verify < "$input"; then
    echo "LAPTOPGG_RESTORE_VERIFICATION_FAILED reason=pg_restore_failed" >&2
    exit 1
fi

run_psql() {
    docker exec -u postgres "$container" \
        psql --no-psqlrc --set=ON_ERROR_STOP=1 --tuples-only --no-align \
        --dbname=laptopgg_verify --command="$1"
}

if ! missing=$(run_psql "select string_agg(t, ',') from (values ('laptop'), ('laptop_offer_price_history'), ('laptop_price_history'), ('comment'), ('instagram_collection')) as v(t) where to_regclass('public.' || t) is null;"); then
    echo "LAPTOPGG_RESTORE_VERIFICATION_FAILED reason=schema_query_failed" >&2
    exit 1
fi
if [ -n "$missing" ]; then
    echo "LAPTOPGG_RESTORE_VERIFICATION_FAILED reason=missing_tables tables=$missing" >&2
    exit 1
fi

if ! metrics=$(run_psql "select (select count(*) from flyway_schema_history where success = false), (select count(*) from laptop), (select count(*) from laptop where affiliate_active), (select count(*) from laptop where affiliate_active and (affiliate_url is null or btrim(affiliate_url) = '')), (select count(*) from laptop_price_history h where not exists (select 1 from laptop l where l.id = h.laptop_id)) + (select count(*) from laptop_offer_price_history h where not exists (select 1 from laptop l where l.id = h.laptop_id));"); then
    echo "LAPTOPGG_RESTORE_VERIFICATION_FAILED reason=metrics_query_failed" >&2
    exit 1
fi

IFS='|' read -r failed_migrations laptops public_laptops empty_affiliate_links orphan_price_rows <<<"$metrics"
for value in "$failed_migrations" "$laptops" "$public_laptops" "$empty_affiliate_links" "$orphan_price_rows"; do
    if [[ ! "$value" =~ ^[0-9]+$ ]]; then
        echo "LAPTOPGG_RESTORE_VERIFICATION_FAILED reason=unexpected_metrics" >&2
        exit 1
    fi
done

failure=""
if (( failed_migrations != 0 )); then
    failure="failed_migrations=$failed_migrations"
elif (( laptops <= 0 )); then
    failure="laptops=$laptops"
elif (( public_laptops <= 0 )); then
    failure="public_laptops=$public_laptops"
elif (( empty_affiliate_links != 0 )); then
    failure="empty_affiliate_links=$empty_affiliate_links"
elif (( orphan_price_rows != 0 )); then
    failure="orphan_price_rows=$orphan_price_rows"
fi
if [ -n "$failure" ]; then
    echo "LAPTOPGG_RESTORE_VERIFICATION_FAILED reason=$failure" >&2
    exit 1
fi

echo "LAPTOPGG_RESTORE_VERIFIED laptops=$laptops public_laptops=$public_laptops failed_migrations=$failed_migrations orphan_price_rows=$orphan_price_rows"
