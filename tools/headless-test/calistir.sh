#!/bin/sh
# Oyun mantığını Android olmadan (bilgisayarda) test eder: JDK 17+ gerekir.
set -e
cd "$(dirname "$0")/../.."
rm -rf /tmp/bf-core /tmp/bf-test && mkdir -p /tmp/bf-core /tmp/bf-test
javac -d /tmp/bf-core app/src/main/java/com/brickforge/game/core/*.java
javac -cp /tmp/bf-core -d /tmp/bf-test tools/headless-test/HeadlessTest.java
java -cp /tmp/bf-core:/tmp/bf-test HeadlessTest
