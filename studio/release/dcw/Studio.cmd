@echo off
setlocal DisableDelayedExpansion
set "CP=%~dp0lib\studio.jar;%~dp0lib\core.jar"
set "JAVA=%~dp0runtime\bin\java.exe"
set "MAIN=org.gastronomica.studio.Studio"
if /i "%~1"=="--verify" goto verify
if /i "%~1"=="--verify-dcw" goto verifydcw
if /i "%~1"=="--arrange" goto arrange
if /i "%~1"=="--demo" goto demo
if not "%~1"=="" goto usage
if not exist "%~dp0runtime\bin\javaw.exe" goto console
start "" "%~dp0runtime\bin\javaw.exe" -Xmx1024m -cp "%CP%" %MAIN%
exit /b %ERRORLEVEL%
:console
"%JAVA%" -Xmx1024m -cp "%CP%" %MAIN%
exit /b %ERRORLEVEL%
:demo
"%JAVA%" -Xmx1024m -cp "%CP%" %MAIN% --demo
exit /b %ERRORLEVEL%
:arrange
if "%~2"=="" goto usage
"%JAVA%" -Xmx1024m -cp "%CP%" %MAIN% --arrange "%~f2"
exit /b %ERRORLEVEL%
:verify
if "%~2"=="" goto usage
"%JAVA%" -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% --verify "%~f2"
exit /b %ERRORLEVEL%
:verifydcw
if "%~2"=="" goto usage
"%JAVA%" -Xmx1024m -Djava.awt.headless=true -cp "%CP%" %MAIN% --verify-dcw "%~f2"
exit /b %ERRORLEVEL%
:usage
echo Use Studio.cmd or add --demo, --arrange FILE, --verify FILE or --verify-dcw FILE.
exit /b 2
