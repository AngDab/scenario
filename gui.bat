@echo off
cd /d "%~dp0"
chcp 65001 >nul
java --module-path lib --add-modules javafx.controls -Dfile.encoding=UTF-8 -jar ScenarioManager.jar --gui
if errorlevel 1 pause

