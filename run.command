#!/bin/bash
cd "$(dirname "$0")" || exit 1
if [ ! -f "ScenarioManager.jar" ]; then
    mkdir -p bin
    javac --release 17 -encoding UTF-8 -d bin src/*.java
    jar cfe ScenarioManager.jar App -C bin .
fi
java -Dfile.encoding=UTF-8 -jar ScenarioManager.jar