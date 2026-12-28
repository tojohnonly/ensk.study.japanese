@echo off
cd /d "%~dp0"
java -jar "%~dp0target\ensk-study-japanese-1.0-SNAPSHOT-jar-with-dependencies.jar"
if errorlevel 1 pause
