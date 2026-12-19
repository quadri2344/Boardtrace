#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
mkdir -p .github/workflows
sed -e 's|gradle :app:assembleDebug|gradle -p boardtrace-ai :app:assembleDebug|' \
    -e 's|path: app/build/|path: boardtrace-ai/app/build/|' \
    boardtrace-ai/.github/workflows/android-build.yml > .github/workflows/boardtrace-ai.yml
echo "BoardTrace AI workflow added."
