#!/usr/bin/env bash
set -euo pipefail
umask 077

backup_dir=${LAPTOPGG_BACKUP_DIR:-/var/backups/laptopgg}
offsite_dir=${OFFSITE_DIR:-/var/backups/laptopgg-offsite}
recipient_file=${OFFSITE_GPG_RECIPIENT_FILE:-}
rclone_remote=${OFFSITE_RCLONE_REMOTE:-}
retention_days=${OFFSITE_RETENTION_DAYS:-30}
max_age_seconds=$((26 * 3600))

if [ -z "$recipient_file" ]; then
    echo "Offsite backup is not configured; skipping."
    exit 0
fi
if [ ! -f "$recipient_file" ]; then
    echo "GPG recipient file not found: $recipient_file" >&2
    exit 1
fi
if [[ ! "$retention_days" =~ ^[0-9]+$ ]]; then
    echo "OFFSITE_RETENTION_DAYS must be a non-negative integer." >&2
    exit 1
fi

shopt -s nullglob
latest=""
latest_mtime=-1
for candidate in "$backup_dir"/laptopgg-*.dump; do
    [ -f "$candidate" ] || continue
    mtime=$(stat -c %Y -- "$candidate")
    if (( mtime > latest_mtime )) || { (( mtime == latest_mtime )) && [[ "$candidate" > "$latest" ]]; }; then
        latest=$candidate
        latest_mtime=$mtime
    fi
done
if [ -z "$latest" ]; then
    echo "No verified backup dump found in $backup_dir" >&2
    exit 1
fi
now=$(date +%s)
age=$(( now - latest_mtime ))
if (( age < 0 )); then
    age=0
fi
if (( age > max_age_seconds )); then
    echo "Latest backup is older than 26 hours: $latest (${age}s)" >&2
    exit 1
fi

install -d -m 700 "$offsite_dir"
gnupg_home=$(mktemp -d "${TMPDIR:-/tmp}/laptopgg-gnupg.XXXXXX")
staging=$(mktemp -d "$offsite_dir/.laptopgg-offsite.XXXXXX")
cleanup() {
    local status=$?
    trap - EXIT
    rm -rf -- "$staging" "$gnupg_home"
    exit "$status"
}
trap cleanup EXIT

archive_name=${latest##*/}
encrypted_name="${archive_name}.gpg"
encrypted_path="$offsite_dir/$encrypted_name"
checksum_path="$encrypted_path.sha256"

GNUPGHOME="$gnupg_home" gpg --batch --quiet --no-tty \
    --encrypt --recipient-file "$recipient_file" \
    --output "$staging/$encrypted_name" -- "$latest"
(
    cd "$staging"
    sha256sum "$encrypted_name" > "$encrypted_name.sha256"
)

mv -f -- "$staging/$encrypted_name" "$encrypted_path"
mv -f -- "$staging/$encrypted_name.sha256" "$checksum_path"

uploaded=no
if [ -n "$rclone_remote" ]; then
    remote_base=${rclone_remote%/}
    rclone copyto "$encrypted_path" "$remote_base/$encrypted_name"
    rclone copyto "$checksum_path" "$remote_base/$encrypted_name.sha256"
    uploaded=yes
fi

copies=("$offsite_dir"/laptopgg-*.dump.gpg)
if ((${#copies[@]} > 1)); then
    sorted=()
    while IFS= read -r line; do
        sorted+=("$line")
    done < <(
        for copy in "${copies[@]}"; do
            printf '%s\t%s\n' "$(stat -c %Y -- "$copy")" "$copy"
        done | sort -t $'\t' -k1,1n -k2,2
    )
    latest_copy=${sorted[-1]#*$'\t'}
    cutoff=$((retention_days * 86400))
    now=$(date +%s)
    for entry in "${sorted[@]}"; do
        copy_mtime=${entry%%$'\t'*}
        copy_path=${entry#*$'\t'}
        [ "$copy_path" = "$latest_copy" ] && continue
        if (( now - copy_mtime > cutoff )); then
            rm -f -- "$copy_path" "$copy_path.sha256"
        fi
    done
fi

echo "LAPTOPGG_OFFSITE_BACKUP_OK archive=$encrypted_path uploaded=$uploaded"
