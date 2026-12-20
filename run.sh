#!/usr/bin/env bash
# Usage: ./run.sh [demo|test]   (requires JDK 17+, no Maven needed)
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/main out/test
javac -d out/main $(find src/main -name '*.java')
javac -cp out/main -d out/test src/test/java/com/library/LibraryTests.java
case "${1:-demo}" in
  demo) java -cp out/main com.library.LibraryApp ;;
  test) java -cp out/main:out/test com.library.LibraryTests ;;
  *) echo "usage: $0 [demo|test]"; exit 1 ;;
esac
