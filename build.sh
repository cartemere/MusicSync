#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")"

mvn clean package dependency:copy-dependencies \
  -DincludeScope=runtime \
  -DoutputDirectory=target/package-input

rm -rf target/package-app-input target/package-modules
mkdir -p target/package-app-input target/package-modules

cp target/musicsync-0.1.0.jar target/package-app-input/
find target/package-input -maxdepth 1 -type f \
  \( -name 'javafx-*-mac*.jar' -o -name 'atlantafx-base-*.jar' \) \
  -exec cp {} target/package-modules/ \;

rm -rf dist/MusicSync.app

jpackage \
  --type app-image \
  --name MusicSync \
  --input target/package-app-input \
  --module-path target/package-modules \
  --main-jar musicsync-0.1.0.jar \
  --main-class musicsync.Launcher \
  --dest dist \
  --app-version 0.1.0 \
  --add-modules java.desktop,java.logging,java.prefs,java.xml,jdk.unsupported,javafx.base,javafx.graphics,javafx.controls,atlantafx.base

echo "Application: dist/MusicSync.app"
