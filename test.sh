#!/bin/bash
# Проверка размеров острова на разных экранах, без телефона
set -e; cd "$(dirname "$0")"; T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
javac -encoding UTF-8 -d "$T" src/local/island/Geo.java src/local/island/Scene.java test/GeoTest.java
java -Dstdout.encoding=UTF-8 -cp "$T" local.island.GeoTest
