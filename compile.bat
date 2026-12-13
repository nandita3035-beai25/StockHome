@echo off
title StockHome - Compile Java Project
echo ============================================================
echo   STOCKHOME - COMPILING JAVA APPLICATION (CONSOLE + SWING)
echo ============================================================

if not exist bin mkdir bin
if not exist lib mkdir lib

javac -cp "lib\*" -d bin src\com\mall\*.java src\com\mall\exceptions\*.java src\com\mall\model\*.java src\com\mall\service\*.java src\com\mall\ui\*.java src\com\mall\ui\gui\*.java src\com\mall\util\*.java

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo [ERROR] Compilation failed. Verify JDK 8+ is installed and in PATH.
    exit /b %ERRORLEVEL%
)

echo Compilation successful! Output in bin\
