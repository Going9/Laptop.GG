#!/usr/bin/env bash
set -euo pipefail
umask 077

if [ "$#" -ne 2 ]; then
    echo "Usage: $0 <archive.dump|archive.dump.gpg> <target-db>" >&2
    exit 2
fi
archive=$1
target_db=$2

if [ ! -f "$archive" ]; then
    echo "Archive not found: $archive" >&2
    exit 1
fi
if [[ ! "$target_db" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]]; then
    echo "Invalid target database name: $target_db" >&2
    exit 1
fi

decrypted=""
created=0
cleanup() {
    local status=$?
    trap - EXIT
    if [ -n "$decrypted" ]; then
        rm -f -- "$decrypted"
    fi
    if [ "$created" -eq 1 ]; then
        dropdb --if-exists "$target_db" || true
    fi
    exit "$status"
}
trap cleanup EXIT

input=$archive
if [[ "$archive" == *.gpg ]]; then
    decrypted=$(mktemp "${TMPDIR:-/tmp}/laptopgg-restore.XXXXXX")
    gpg --batch --quiet --no-tty --decrypt --output "$decrypted" -- "$archive"
    input=$decrypted
fi

exists=$(psql --no-psqlrc --set=ON_ERROR_STOP=1 --dbname=postgres --tuples-only --no-align \
    --command="select 1 from pg_database where datname = '$target_db';")
if [ -n "$exists" ]; then
    echo "Target database already exists: $target_db" >&2
    exit 1
fi

createdb --template=template0 -- "$target_db"
created=1
pg_restore --exit-on-error --no-owner --no-acl --dbname="$target_db" "$input"
created=0
echo "LAPTOPGG_RESTORE_COMPLETE database=$target_db archive=$archive"
