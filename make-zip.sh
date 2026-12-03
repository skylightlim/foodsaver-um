#!/usr/bin/env bash
# Builds the zip to share with the team or hand in:
#   ./make-zip.sh          ->  dist/FoodSaver.zip
#   ./make-zip.sh G07      ->  dist/G07_T4_FoodSaver.zip   (GroupNo_TrackNo_ProjectName, as the brief asks)
#
# Inside: the Java source, the built GUI (web/), the GUI source (frontend/, without node_modules),
# fresh sample data in data/ written by Java itself, the docs and the run scripts.
# Never inside: config.txt (your API key), out/, node_modules/, reports/, ai_log.txt.
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
NAME="FoodSaver"
if [ $# -ge 1 ]; then NAME="$1_T4_FoodSaver"; fi
OUT="$ROOT/dist/$NAME.zip"

command -v javac >/dev/null || { echo "javac not found: install a JDK first."; exit 1; }
command -v zip >/dev/null || { echo "zip not found: install it first."; exit 1; }
[ -f web/index.html ] || { echo "web/index.html is missing: build the GUI first (cd frontend && npm run build)."; exit 1; }

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
DEST="$STAGE/FoodSaver"
mkdir -p "$DEST"

# the project files
cp -r src web .github "$DEST"/
for f in README.md WHATS-NEW.md DESIGN.md PRODUCT.md config.example.txt .gitignore .gitattributes \
         run.bat run-with-fresh-data.bat run.sh make-zip.sh; do
  [ -e "$f" ] && cp "$f" "$DEST"/
done
mkdir -p "$DEST/frontend"
tar -C frontend --exclude=node_modules --exclude=dist -cf - . | tar -C "$DEST/frontend" -xf -

# fresh sample data, written by the Java program (the brief wants the data .txt files in the zip)
javac -encoding UTF-8 -d "$STAGE/classes" src/foodsaver/*.java 2>&1 | grep -v '^Note:' || true
(cd "$DEST" && java -cp "$STAGE/classes" foodsaver.Main --reset-only)

# safety checks
if find "$DEST" -name config.txt | grep -q .; then echo "config.txt ended up in the zip - stopping."; exit 1; fi
[ -f "$DEST/data/users.txt" ] || { echo "Java did not write data/ - stopping."; exit 1; }

mkdir -p "$ROOT/dist"
rm -f "$OUT"
(cd "$STAGE" && zip -qr -X "$OUT" FoodSaver)
echo "Made $OUT ($(du -h "$OUT" | cut -f1))"
