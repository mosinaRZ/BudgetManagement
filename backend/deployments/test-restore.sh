#!/bin/bash
# End-to-end check: back up, copy "off-site" (a local rclone path), restore, compare.
# Needs mongodump, mongorestore, mongoimport, mongoexport, age, age-keygen, rclone and a
# DISPOSABLE MongoDB:  MONGO_URI='mongodb://127.0.0.1:27017/?replicaSet=rs0' ./test-restore.sh
set -euo pipefail
: "${MONGO_URI:?MONGO_URI is required (use a disposable instance)}"
here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir "$work/local" "$work/offsite"
db="backup_test_$$"
age-keygen -o "$work/key.txt" 2>/dev/null
recipient="$(age-keygen -y "$work/key.txt")"

for i in $(seq 1 200); do echo "{\"_id\":$i,\"v\":\"secret-marker-$i\"}"; done > "$work/seed.json"
mongoimport --quiet --uri="$MONGO_URI" --db="$db" --collection=c --drop --file="$work/seed.json"

MONGO_DB_NAME="$db" BACKUP_AGE_RECIPIENT="$recipient" BACKUP_REMOTE="$work/offsite" \
  BACKUP_DIR="$work/local" BACKUP_ONCE=true bash "$here/backup.sh"
file="$(ls "$work"/offsite/*.age)"

if gzip -t "$file" 2>/dev/null || grep -aq 'secret-marker' "$file"; then
  echo "FAIL: the off-site file is not encrypted" >&2; exit 1
fi
age-keygen -o "$work/other.txt" 2>/dev/null
if bash "$here/restore.sh" "$file" "$work/other.txt" 2>/dev/null; then
  echo "FAIL: restored with the wrong key" >&2; exit 1
fi
head -c -1 "$file" > "$work/damaged.age"
if bash "$here/restore.sh" "$work/damaged.age" "$work/key.txt" 2>/dev/null; then
  echo "FAIL: restored a damaged file" >&2; exit 1
fi

bash "$here/restore.sh" "$file" "$work/key.txt" --quiet --nsFrom="$db.*" --nsTo="${db}_restored.*"
export_of() { mongoexport --quiet --uri="$MONGO_URI" --db="$1" --collection=c --sort='{"_id":1}'; }
diff <(export_of "$db") <(export_of "${db}_restored")
[[ "$(export_of "${db}_restored" | wc -l)" -eq 200 ]]

# A dump that dies half way must report failure and leave no file (the pipefail guarantee).
mkdir "$work/bin"
printf '#!/bin/sh\necho partial-output\nexit 1\n' > "$work/bin/mongodump"
chmod +x "$work/bin/mongodump"
if PATH="$work/bin:$PATH" MONGO_DB_NAME="$db" BACKUP_AGE_RECIPIENT="$recipient" \
  BACKUP_REMOTE="$work/offsite" BACKUP_DIR="$work/local" BACKUP_ONCE=true bash "$here/backup.sh" 2>/dev/null; then
  echo "FAIL: a failed dump was reported as success" >&2; exit 1
fi
[[ "$(ls -A "$work/local" | grep -c part || true)" -eq 0 ]]
[[ "$(ls "$work"/offsite | wc -l)" -eq 1 ]]
echo "restore test passed"
