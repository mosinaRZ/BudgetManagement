#!/bin/bash
# Decrypts a backup and restores it. Run where the PRIVATE key is, not on the backup server.
#   MONGO_URI=... restore.sh <backup.age> <identity-file> [extra mongorestore options]
# Example, into a separate database for inspection:
#   restore.sh b.archive.gz.age key.txt --nsFrom='cidna_sync_db.*' --nsTo='restore_check.*'
set -euo pipefail
: "${MONGO_URI:?MONGO_URI is required}"
[[ $# -ge 2 ]] || { echo "usage: restore.sh <backup.age> <identity-file> [mongorestore options]" >&2; exit 2; }
file="$1" identity="$2"
shift 2
# Authenticate the whole file before the database is touched.
age --decrypt --identity "$identity" --output /dev/null "$file"
age --decrypt --identity "$identity" "$file" | mongorestore --uri="$MONGO_URI" --archive --gzip "$@"
