#!/bin/bash
# Проверка размеров острова на разных экранах, без телефона
set -e; cd "$(dirname "$0")"; T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
javac -encoding UTF-8 -d "$T" src/io/github/astralefae/openisle/Geo.java src/io/github/astralefae/openisle/Scene.java test/GeoTest.java
java -Dstdout.encoding=UTF-8 -cp "$T" io.github.astralefae.openisle.GeoTest
