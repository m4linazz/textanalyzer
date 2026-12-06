@echo off
chcp 65001 >nul
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
    echo Для запуска установите Java 17 или новее и добавьте её в PATH.
    pause
    exit /b 1
)
java -jar "TextTopicAnalyzer.jar"
if errorlevel 1 pause
