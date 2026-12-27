@echo off
setlocal
cd /d "%~dp0" || exit /b 1
set "CHECK=Verification"
if exist "%CHECK%" (
    echo Verification already exists. Move that folder before repeating the test.
    pause
    exit /b 1
)
mkdir "%CHECK%" || exit /b 1
echo Rendering the reference scenes. Please leave this window open.
call Lab.cmd --gallery "%CHECK%" > "%CHECK%\gallery.log" 2>&1
if errorlevel 1 goto failed
echo Opening a temporary Lab window to check playback and the inspector.
call Lab.cmd --window-test "%CHECK%" > "%CHECK%\window.log" 2>&1
if errorlevel 1 goto failed
type "%CHECK%\window.log"
echo Checking wok controls, fields and replay in a temporary research window.
call Lab.cmd --wok-test "%CHECK%\wok" > "%CHECK%\wok.log" 2>&1
if errorlevel 1 goto failed
type "%CHECK%\wok.log"
echo Checking the Lasagne panel, CLI inputs and replay off screen.
call Lab.cmd --layers-check > "%CHECK%\lasagne.log" 2>&1
if errorlevel 1 goto failed
type "%CHECK%\lasagne.log"
echo The captures are in Verification. Opening Lab for interactive checks.
call Lab.cmd
exit /b 0
:failed
echo Verification failed. Please retain the logs in Verification.
pause
exit /b 1
