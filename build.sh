#!/bin/sh
# Needs a JDK from 9 on. The program itself runs on Java 8 and later.
set -e
cd "$(dirname "$0")"
rm -rf build
mkdir -p build/main build/test
javac --release 8 -Xlint:all,-options,-serial -Werror -d build/main src/modmedic/*.java
javac --release 8 -Xlint:-options -cp build/main -d build/test test/modmedic/*.java
java -cp build/main:build/test modmedic.Tests
printf 'Main-Class: modmedic.Main\n' > build/manifest
jar cfm modmedic.jar build/manifest -C build/main .
