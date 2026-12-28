#!/usr/bin/env bash
# Builds the mod for every Minecraft target in versions/ and copies the jars to build/release/.
# Gradle needs Java 25 (set JAVA_HOME if it is not the default).
set -euo pipefail
cd "$(dirname "$0")"

rm -rf build/release
mkdir -p build/release

for file in versions/*.properties; do
    target="$(basename "$file" .properties)"
    echo "=== Building for Minecraft ${target}"
    # Drop the jar of the previous target first
    rm -rf build/libs
    ./gradlew build -Pmc="${target}"
    find build/libs -name '*.jar' ! -name '*-sources.jar' -exec cp {} build/release/ \;
done

echo "=== Jars:"
ls -1 build/release
