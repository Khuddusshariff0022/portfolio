#!/usr/bin/env bash
# Hayaath Palace POS — one-click local run (macOS and Linux).
#
#   ./run-local.sh           build if needed, start, open the browser
#   ./run-local.sh --dev     also start the React dev server with live reload (http://localhost:5173)
#   ./run-local.sh --rebuild force a fresh build
#   ./run-local.sh --reset   start with an empty database (menu, tables and sample staff are loaded again)
#   PORT=9090 ./run-local.sh use another port
#   OWN_TOOLS=1 ./run-local.sh  ignore Java/Node on this computer, always use the ones in .tools
#
# Java 21 and Node 20 are used from your computer if you have them.
# If not, they are downloaded once into hayaath-pos/.tools (nothing is installed system-wide, no sudo).
# Maven is used from your computer if you have it, otherwise downloaded into .tools as well.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
TOOLS="$ROOT/.tools"
PORT="${PORT:-8080}"
JDK_VERSION="21.0.5+11"            # Eclipse Temurin
NODE_VERSION="20.18.1"
MAVEN_VERSION="3.9.9"
DEV=0; REBUILD=0; RESET=0
for a in "$@"; do
  case "$a" in
    --dev) DEV=1 ;; --rebuild) REBUILD=1 ;; --reset) RESET=1 ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "Unknown option: $a (try --help)"; exit 1 ;;
  esac
done

say()  { printf '\033[1;32m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m!!\033[0m %s\n' "$*"; }
die()  { printf '\033[1;31mxx\033[0m %s\n' "$*" >&2; exit 1; }

command -v curl >/dev/null || die "curl is needed. Install it (Ubuntu: sudo apt install curl) and run again."
command -v tar  >/dev/null || die "tar is needed."

case "$(uname -s)" in
  Darwin) OS=mac;   NODE_OS=darwin ;;
  Linux)  OS=linux; NODE_OS=linux ;;
  *) die "This script is for macOS and Linux. On Windows use build.bat and start-counter.bat." ;;
esac
case "$(uname -m)" in
  x86_64|amd64)  ARCH=x64;     NODE_ARCH=x64 ;;
  arm64|aarch64) ARCH=aarch64; NODE_ARCH=arm64 ;;
  *) die "Unsupported processor: $(uname -m)" ;;
esac

sha256() { if command -v sha256sum >/dev/null; then sha256sum "$1" | cut -d' ' -f1; else shasum -a 256 "$1" | cut -d' ' -f1; fi; }

# ---------------- Java 21 ----------------
java_major() { "$1" -version 2>&1 | grep -Eo 'version "[0-9]+' | grep -Eo '[0-9]+$' || echo 0; }
JAVA=""
OWN_TOOLS="${OWN_TOOLS:-0}"
if [ -x "$TOOLS/jdk/bin/java" ]; then JAVA="$TOOLS/jdk/bin/java"
elif [ "$OWN_TOOLS" = 1 ]; then :
elif [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] && [ "$(java_major "$JAVA_HOME/bin/java")" -ge 21 ]; then JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null && [ "$(java_major java)" -ge 21 ]; then JAVA="$(command -v java)"
fi
if [ -z "$JAVA" ]; then
  say "Java 21 not found. Downloading Eclipse Temurin $JDK_VERSION into .tools (one time, about 200 MB)…"
  mkdir -p "$TOOLS"
  FILE="OpenJDK21U-jdk_${ARCH}_${OS}_hotspot_${JDK_VERSION/+/_}.tar.gz"
  URL="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-${JDK_VERSION/+/%2B}/$FILE"
  curl -fL --progress-bar -o "$TOOLS/$FILE" "$URL" || die "Download failed: $URL"
  WANT="$(curl -fsL "$URL.sha256.txt" | cut -d' ' -f1)"
  [ -n "$WANT" ] && [ "$WANT" = "$(sha256 "$TOOLS/$FILE")" ] || die "Java download is damaged (checksum mismatch). Delete .tools and try again."
  rm -rf "$TOOLS/jdk" "$TOOLS/jdk-unpack" && mkdir -p "$TOOLS/jdk-unpack"
  tar -xzf "$TOOLS/$FILE" -C "$TOOLS/jdk-unpack" && rm -f "$TOOLS/$FILE"
  HOME_DIR="$(find "$TOOLS/jdk-unpack" -maxdepth 3 -type f -path '*/bin/java' | head -1 | xargs dirname | xargs dirname)"
  mv "$HOME_DIR" "$TOOLS/jdk" && rm -rf "$TOOLS/jdk-unpack"
  JAVA="$TOOLS/jdk/bin/java"
fi
export JAVA_HOME="$(cd "$(dirname "$JAVA")/.." && pwd)"
export PATH="$JAVA_HOME/bin:$PATH"
say "Java: $("$JAVA" -version 2>&1 | grep -m1 version)"

# ---------------- Node 20 (only to build the screens) ----------------
node_major() { node -v 2>/dev/null | sed 's/^v//' | cut -d. -f1 || echo 0; }
if [ -x "$TOOLS/node/bin/node" ]; then export PATH="$TOOLS/node/bin:$PATH"; fi
if [ "$OWN_TOOLS" = 1 ] && [ ! -x "$TOOLS/node/bin/node" ] || ! command -v node >/dev/null || [ "$(node_major)" -lt 18 ]; then
  say "Node 18+ not found. Downloading Node $NODE_VERSION into .tools (one time, about 45 MB)…"
  mkdir -p "$TOOLS"
  FILE="node-v${NODE_VERSION}-${NODE_OS}-${NODE_ARCH}.tar.gz"
  curl -fL --progress-bar -o "$TOOLS/$FILE" "https://nodejs.org/dist/v${NODE_VERSION}/$FILE" || die "Node download failed"
  WANT="$(curl -fsL "https://nodejs.org/dist/v${NODE_VERSION}/SHASUMS256.txt" | grep " $FILE\$" | cut -d' ' -f1)"
  [ -n "$WANT" ] && [ "$WANT" = "$(sha256 "$TOOLS/$FILE")" ] || die "Node download is damaged (checksum mismatch). Delete .tools and try again."
  rm -rf "$TOOLS/node" && tar -xzf "$TOOLS/$FILE" -C "$TOOLS" && mv "$TOOLS/node-v${NODE_VERSION}-${NODE_OS}-${NODE_ARCH}" "$TOOLS/node" && rm -f "$TOOLS/$FILE"
  export PATH="$TOOLS/node/bin:$PATH"
fi
say "Node: $(node -v)"

# ---------------- Maven (only to build the server) ----------------
if [ -x "$TOOLS/maven/bin/mvn" ]; then MVN="$TOOLS/maven/bin/mvn"
elif [ "$OWN_TOOLS" != 1 ] && command -v mvn >/dev/null; then MVN="$(command -v mvn)"
else MVN=""; fi
ensure_maven() {
  [ -n "$MVN" ] && return 0
  say "Maven not found. Downloading Maven $MAVEN_VERSION into .tools (one time, about 9 MB)…"
  mkdir -p "$TOOLS"
  local file="apache-maven-${MAVEN_VERSION}-bin.tar.gz"
  local url="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MAVEN_VERSION}/$file"
  curl -fL --progress-bar -o "$TOOLS/$file" "$url" || die "Maven download failed"
  local want; want="$(curl -fsL "$url.sha512" | cut -d' ' -f1)"
  local got; if command -v sha512sum >/dev/null; then got="$(sha512sum "$TOOLS/$file" | cut -d' ' -f1)"; else got="$(shasum -a 512 "$TOOLS/$file" | cut -d' ' -f1)"; fi
  [ -n "$want" ] && [ "$want" = "$got" ] || die "Maven download is damaged (checksum mismatch). Delete .tools and try again."
  rm -rf "$TOOLS/maven" && tar -xzf "$TOOLS/$file" -C "$TOOLS" && mv "$TOOLS/apache-maven-${MAVEN_VERSION}" "$TOOLS/maven" && rm -f "$TOOLS/$file"
  MVN="$TOOLS/maven/bin/mvn"
}

# ---------------- build ----------------
JAR="$ROOT/backend/target/hayaath-pos-1.0.0.jar"
needs_build() {
  [ "$REBUILD" = 1 ] && return 0
  [ -f "$JAR" ] || return 0
  [ -n "$(find "$ROOT/frontend/src" "$ROOT/frontend/index.html" "$ROOT/frontend/package.json" "$ROOT/backend/src" "$ROOT/backend/pom.xml" -newer "$JAR" -type f 2>/dev/null | grep -v '/resources/static/' | head -1)" ]
}
if needs_build; then
  say "Building the screens (React)…"
  ( cd "$ROOT/frontend" && { [ -d node_modules ] || npm ci --no-audit --no-fund; } && npm run build )
  ensure_maven
  say "Building the server (Spring Boot). The first build downloads its libraries, a few minutes…"
  ( cd "$ROOT/backend" && "$MVN" -q -B -DskipTests package )
  [ -f "$JAR" ] || die "Build did not produce $JAR"
else
  say "Build is up to date (use --rebuild to force)."
fi

# ---------------- run ----------------
if (exec 3<>"/dev/tcp/127.0.0.1/$PORT") 2>/dev/null; then
  die "Port $PORT is already in use (is the POS already running?). Stop it, or run: PORT=9090 ./run-local.sh"
fi
mkdir -p "$ROOT/data"
if [ "$RESET" = 1 ]; then warn "Starting with an empty database (old one kept as data-backup-*)"; [ -n "$(ls -A "$ROOT/data")" ] && mv "$ROOT/data" "$ROOT/data-backup-$(date +%Y%m%d-%H%M%S)"; mkdir -p "$ROOT/data"; fi

PIDS=()
cleanup() { echo; say "Stopping…"; for p in ${PIDS[@]+"${PIDS[@]}"}; do kill "$p" 2>/dev/null || true; done; wait 2>/dev/null || true; }
trap cleanup EXIT INT TERM

say "Starting the POS on port $PORT (database: $ROOT/data)…"
( cd "$ROOT" && exec "$JAVA" -jar "$JAR" --server.port="$PORT" ) > "$ROOT/data/pos.log" 2>&1 &
PIDS+=($!)
for i in $(seq 1 90); do
  curl -s -o /dev/null "http://localhost:$PORT/login" && break
  kill -0 "${PIDS[0]}" 2>/dev/null || { tail -30 "$ROOT/data/pos.log"; die "The server stopped. Log above (full log: data/pos.log)."; }
  sleep 1
done
curl -s -o /dev/null "http://localhost:$PORT/login" || die "The server did not start in 90 s. See data/pos.log"

URL="http://localhost:$PORT"
if [ "$DEV" = 1 ]; then
  [ "$PORT" = 8080 ] || warn "Dev server talks to port 8080; run --dev without PORT."
  say "Starting the React dev server with live reload…"
  ( cd "$ROOT/frontend" && { [ -d node_modules ] || npm ci --no-audit --no-fund; } && exec ./node_modules/.bin/vite --host ) > "$ROOT/data/vite.log" 2>&1 &
  PIDS+=($!)
  for i in $(seq 1 30); do curl -s -o /dev/null http://localhost:5173 && break; sleep 1; done
  URL="http://localhost:5173"
fi

IP="$( (ipconfig getifaddr en0 || ipconfig getifaddr en1 || hostname -I | awk '{print $1}') 2>/dev/null | head -1 || true)"
cat <<INFO

  ┌──────────────────────────────────────────────────────────────┐
    Hayaath Palace POS is running
    Counter (this computer):  $URL
    Phones on the same Wi-Fi: http://${IP:-<this-computer-IP>}:$PORT/captain
    Kitchen screen:           $URL/kitchen

    PINs  Owner 1111 · Cashier 2222 · Captain 3333 / 4444
    Log:  data/pos.log      Stop: press Ctrl+C
  └──────────────────────────────────────────────────────────────┘

INFO
if command -v open >/dev/null; then open "$URL/login"; elif command -v xdg-open >/dev/null; then xdg-open "$URL/login" >/dev/null 2>&1 || true; fi

wait "${PIDS[0]}"
