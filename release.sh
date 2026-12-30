#!/bin/bash
# Publishes the version in AndroidManifest.xml: ./release.sh "What changed"
# Needs steel.keystore in this folder. Without that same key, phones refuse the update.
set -e
cd "$(dirname "$0")"
[ -f steel.keystore ] || { echo "steel.keystore is missing"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Commit your changes first"; exit 1; }
V=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
./test.sh && ./build.sh
git push origin HEAD:main
gh release create "v$V" out/Steel.apk --repo KinyanjuiJonathan/Steel --target "$(git rev-parse HEAD)" --title "Steel $V" --notes "${1:-Steel $V}"
