#!/usr/bin/env sh
# FoodSaver UM - compile the Java code and start it (macOS / Linux).
# Options go straight to Java, for example:
#   ./run.sh --reset     fresh sample data with food on sale now
#   ./run.sh --console   the text menu instead of the GUI
#   ./run.sh --lan       let phones on the same Wi-Fi open it
set -e
cd "$(dirname "$0")"
if ! command -v javac >/dev/null 2>&1; then
  echo "Java (JDK) was not found. Install a JDK, for example Temurin 21 from https://adoptium.net"
  exit 1
fi
mkdir -p out
echo "Compiling the Java code..."
javac -encoding UTF-8 -d out src/foodsaver/*.java
exec java -cp out foodsaver.Main "$@"
