@echo off
chcp 65001 > nul
cd /d "%~dp0"
if not exist "ScenarioManager.jar" (
    if not exist "bin" mkdir bin
    javac --release 17 -encoding UTF-8 -d bin src\*.java
    jar cfe ScenarioManager.jar App -C bin .
)
java -Dfile.encoding=UTF-8 -jar ScenarioManager.jar
pause