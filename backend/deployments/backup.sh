#!/bin/bash
# Encrypted MongoDB dumps with an off-site copy. The server holds only the PUBLIC key: it can
# write backups but cannot read them. Keep the private key somewhere else.
#   BACKUP_AGE_RECIPIENT  age1... public key (required)
#   BACKUP_REMOTE         rclone destination, e.g. offsite:cidna-backups (required)
#   BACKUP_ALLOW_LOCAL_ONLY=true  run without an off-site copy (not for production)
#   BACKUP_ONCE=true      one backup, then exit with its result
set -euo pipefail
umask 077

: "${MONGO_URI:?MONGO_URI is required}"
: "${MONGO_DB_NAME:?MONGO_DB_NAME is required}"
: "${BACKUP_AGE_RECIPIENT:?BACKUP_AGE_RECIPIENT is required: unencrypted backups are not written}"
REMOTE="${BACKUP_REMOTE:-}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
INTERVAL="${BACKUP_INTERVAL_SECONDS:-86400}"
DIR="${BACKUP_DIR:-/backups}"

if [[ -z "$REMOTE" && "${BACKUP_ALLOW_LOCAL_ONLY:-false}" != "true" ]]; then
  echo "BACKUP_REMOTE is required (a backup on the same server is lost with it)." >&2
  exit 1
fi

backup_once() {
  local name part
  name="cidna-$(date -u +%Y%m%dT%H%M%SZ).archive.gz.age"
  part="$DIR/.$name.part"
  # pipefail: a failed dump must not leave a valid-looking encrypted file behind.
  if ! mongodump --uri="$MONGO_URI" --db="$MONGO_DB_NAME" --archive --gzip --quiet \
      | age --encrypt --recipient "$BACKUP_AGE_RECIPIENT" --output "$part"; then
    rm -f "$part"
    echo "backup FAILED: $name (dump or encryption)" >&2
    return 1
  fi
  mv "$part" "$DIR/$name"
  if [[ -n "$REMOTE" ]]; then
    # copyto verifies size/checksum where the remote supports it.
    if ! rclone copyto "$DIR/$name" "$REMOTE/$name"; then
      echo "backup FAILED: $name was not copied off-site" >&2
      return 1
    fi
    rclone delete "$REMOTE" --min-age "${RETENTION_DAYS}d" --include 'cidna-*.archive.gz.age' \
      || echo "warning: could not prune old off-site backups" >&2
  fi
  find "$DIR" -name 'cidna-*.archive.gz.age' -mtime "+$RETENTION_DAYS" -delete
  touch "$DIR/.last-success"
  echo "backup ok: $name"
}

if [[ "${BACKUP_ONCE:-false}" == "true" ]]; then
  backup_once
  exit
fi
while true; do
  # Retry sooner after a failure; the healthcheck turns unhealthy when successes stop.
  if backup_once; then sleep "$INTERVAL"; else sleep 3600; fi
done
