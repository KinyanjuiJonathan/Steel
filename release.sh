#!/bin/bash
# Publishes the version in AndroidManifest.xml: ./release.sh "What changed"
# Needs steel.keystore in this folder. Without that same key, phones refuse the update.
set -e
cd "$(dirname "$0")"
[ -f steel.keystore ] || { echo "steel.keystore is missing"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Commit your changes first"; exit 1; }
V=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
./test.sh
./build.sh
cp out/Steel.apk docs/Steel.apk
python3 -c 'import datetime, json, sys; print(json.dumps({"version": sys.argv[1], "date": str(datetime.date.today()), "notes": sys.argv[2]}, indent=1))' "$V" "${1:-}" > docs/version.json
git add docs/Steel.apk docs/version.json
git commit -m "Release Steel $V"
git push origin HEAD:main
