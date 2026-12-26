@echo off
setlocal
cd /d "%~dp0" || exit /b 1
set "JAVA_TOOL_OPTIONS="
set "_JAVA_OPTIONS="
set "JDK_JAVA_OPTIONS="
if not "%~1"=="" goto diagnostic
start "" "runtime\bin\javaw.exe" -Xmx512m --enable-native-access=ALL-UNNAMED --add-exports java.desktop/sun.awt=ALL-UNNAMED --add-exports java.desktop/sun.java2d=ALL-UNNAMED -cp "lib\*" Lab
exit /b %errorlevel%
:diagnostic
"runtime\bin\java.exe" -Xmx512m --enable-native-access=ALL-UNNAMED --add-exports java.desktop/sun.awt=ALL-UNNAMED --add-exports java.desktop/sun.java2d=ALL-UNNAMED -cp "lib\*" Lab %*
exit /b %errorlevel%
