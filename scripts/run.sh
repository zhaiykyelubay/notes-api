#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

mvn -q -Dmaven.test.skip=true package

export PORT="${PORT:-8080}"
exec java -cp 'target/classes:target/dependency/*' notes.NotesApp
