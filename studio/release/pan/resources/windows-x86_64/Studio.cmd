@echo off
setlocal DisableDelayedExpansion
set "CP=%~dp0lib\studio.jar;%~dp0lib\core.jar"
set "JAVA=%~dp0runtime\bin\java.exe"
set "MATH=-XX:+UnlockDiagnosticVMOptions -XX:DisableIntrinsic=_dexp,_dlog,_dpow"
set "MAIN=org.gastronomica.studio.Studio"
if "%~1"=="" goto start
if /i "%~1"=="--verify" goto record
if /i "%~1"=="--verify-dcw" goto record
if /i "%~1"=="--verify-pan" goto record
if /i "%~1"=="--verify-lipid" goto record
if /i "%~1"=="--arrange" goto arrange
if /i "%~1"=="--demo" goto demo
if /i "%~1"=="--hob" goto pan
if /i "%~1"=="--calculate-pan" goto calculate
if /i "%~1"=="--film" goto film
goto usage
:start
start "" "%~dp0runtime\bin\javaw.exe" %MATH% -Xmx1024m -cp "%CP%" %MAIN%
exit /b %ERRORLEVEL%
:demo
"%JAVA%" %MATH% -Xmx1024m -cp "%CP%" %MAIN% --demo
exit /b %ERRORLEVEL%
:pan
"%JAVA%" %MATH% -Xmx1024m -cp "%CP%" %MAIN% --hob
exit /b %ERRORLEVEL%
:arrange
if "%~2"=="" goto usage
"%JAVA%" %MATH% -Xmx1024m -cp "%CP%" %MAIN% --arrange "%~f2"
exit /b %ERRORLEVEL%
:record
if "%~2"=="" goto usage
"%JAVA%" %MATH% -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% "%~1" "%~f2"
exit /b %ERRORLEVEL%
:calculate
if "%~3"=="" goto usage
if "%~4"=="" goto simple
if "%~5"=="" goto usage
if not "%~6"=="" goto usage
"%JAVA%" %MATH% -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% --calculate-pan "%~f2" "%~f3" "%~f4" "%~5"
exit /b %ERRORLEVEL%
:simple
"%JAVA%" %MATH% -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% --calculate-pan "%~f2" "%~f3"
exit /b %ERRORLEVEL%
:film
if "%~2"=="" goto usage
if "%~3"=="--map" goto map
if "%~5"=="" goto usage
"%JAVA%" %MATH% -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% --film "%~f2" "%~3" "%~4" "%~f5"
exit /b %ERRORLEVEL%
:map
"%JAVA%" %MATH% -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% --film "%~f2" --map
exit /b %ERRORLEVEL%
:usage
echo Use Studio.cmd or add --hob, --demo, --arrange FILE, --verify FILE, --verify-dcw FILE, --verify-pan FILE, --calculate-pan PLAN OUTPUT [HISTORY SECOND], --film FILE --map or --film FILE WIDTH FRAME OUTPUT.png
exit /b 2
