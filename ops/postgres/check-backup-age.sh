#!/usr/bin/env bash
set -euo pipefail
umask 077

backup_dir=${LAPTOPGG_BACKUP_DIR:-/var/backups/laptopgg}
max_age_seconds=$((26 * 3600))

if [ ! -d "$backup_dir" ]; then
    echo "Backup age check failed: backup directory not found: $backup_dir" >&2
    exit 1
fi

shopt -s nullglob
latest=""
latest_mtime=-1
for archive in "$backup_dir"/laptopgg-*.dump; do
    [ -f "$archive" ] || continue
    mtime=$(stat -c %Y -- "$archive")
    if (( mtime > latest_mtime )) || { (( mtime == latest_mtime )) && [[ "$archive" > "$latest" ]]; }; then
        latest=$archive
        latest_mtime=$mtime
    fi
done

if [ -z "$latest" ]; then
    echo "Backup age check failed: no verified backups found in $backup_dir" >&2
    exit 1
fi

now=$(date +%s)
age=$(( now - latest_mtime ))
if (( age < 0 )); then
    age=0
fi
if (( age >= max_age_seconds )); then
    echo "Backup age check failed: latest backup is ${age}s old (limit ${max_age_seconds}s): $latest" >&2
    exit 1
fi

echo "LAPTOPGG_BACKUP_AGE_OK archive=$latest age_seconds=$age"
