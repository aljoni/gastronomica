@echo off
setlocal DisableDelayedExpansion
cd /d "%~dp0"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
set "D=%TEMP%\Gastronomica-%RANDOM%-%RANDOM%"
mkdir "%D%" || exit /b 1
javac --release 21 -encoding UTF-8 -d "%D%" source\*.java lab\*.java || exit /b 1
java -Xmx1g -cp "%D%" org.gastronomica.research.HobLab
if errorlevel 1 pause
