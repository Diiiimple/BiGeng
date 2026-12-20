@echo off
setlocal

set "JAVA_HOME=D:\Tool\PyCharm Community Edition 2024.3.1.1\jbr"
set "PATH=%JAVA_HOME%\bin;%PATH%"

cd /d "%~dp0"
set "GRADLE=.tools\gradle-9.0.0\bin\gradle.bat"

echo ============================================
echo   Building Bigeng plugin...
echo ============================================
echo.

"%GRADLE%" --no-daemon buildPlugin

echo.
echo ============================================
echo   Done. Output: build\distributions\
echo ============================================
endlocal
pause
