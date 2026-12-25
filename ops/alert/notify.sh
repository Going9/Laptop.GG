#!/usr/bin/env bash
set -euo pipefail
umask 077

if [ "$#" -ne 2 ]; then
    echo "Usage: $0 <title> <message>" >&2
    exit 2
fi
title=$1
message=$2
webhook_url=${ALERT_WEBHOOK_URL:-}

if [ -z "$webhook_url" ]; then
    logger -t laptopgg-alert -- "$title: $message"
    exit 0
fi

payload=$(python3 -c 'import json, sys; print(json.dumps({"text": sys.argv[1], "content": sys.argv[1]}, ensure_ascii=False))' "$title: $message")
escaped_url=${webhook_url//\\/\\\\}
escaped_url=${escaped_url//\"/\\\"}
if ! printf 'url = "%s"\n' "$escaped_url" | curl --config - -fsS --max-time 10 -X POST -H 'Content-Type: application/json' --data "$payload" >/dev/null 2>&1; then
    logger -t laptopgg-alert -- "Webhook delivery failed: $title: $message"
    echo "LaptopGG alert webhook delivery failed." >&2
    exit 1
fi
