#!/usr/bin/env bash
# Builds the React app into the server, then the server jar: backend/target/hayaath-pos-1.0.0.jar
set -euo pipefail
cd "$(dirname "$0")/frontend"
npm ci || npm install
npm run build
cd ../backend
mvn -B -DskipTests package
echo "Done: backend/target/hayaath-pos-1.0.0.jar"
