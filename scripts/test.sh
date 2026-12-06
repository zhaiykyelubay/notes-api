#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

mvn -q -DskipTests clean package
java -cp 'target/test-classes:target/classes:target/dependency/*' notes.NotesAppTest
