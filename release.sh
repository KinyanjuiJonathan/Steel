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
CODE=$(sed -n 's/.*versionCode="\([0-9]*\)".*/\1/p' AndroidManifest.xml)
SHA=$(sha256sum docs/Steel.apk | cut -d' ' -f1)
# Phones with Steel read this file to find and check the new version.
python3 -c 'import datetime, json, sys; a = sys.argv; print(json.dumps({"version": a[1], "code": int(a[3]), "sha256": a[4], "date": str(datetime.date.today()), "notes": a[2]}, indent=1))' "$V" "${1:-}" "$CODE" "$SHA" > docs/version.json
git add docs/Steel.apk docs/version.json
git commit -m "Release Steel $V"
git push origin HEAD:main
