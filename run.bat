@echo off
title StockHome - Smart Inventory Demand Predictor
echo ============================================================
echo   STOCKHOME - MULTI-BUSINESS INVENTORY DEMAND PREDICTOR
echo ============================================================

call "%~dp0compile.bat"
if %ERRORLEVEL% NEQ 0 (
    pause
    exit /b %ERRORLEVEL%
)

echo.
if "%1"=="--check" (
    echo Running Automated Verification Tests...
    java -cp "bin;lib\*" com.mall.util.SelfCheck
    pause
) else if not exist "%~dp0db.properties" (
    echo [INFO] db.properties not found — running SelfCheck tests and launching frontend preview...
    java -cp "bin;lib\*" com.mall.util.SelfCheck
    echo.
    echo Starting StockHome Frontend Studio on http://localhost:8085 ^(Press Ctrl+C to stop^)...
    start /b cmd /c "timeout /t 3 /nobreak >nul & start http://localhost:8085"
    java -m jdk.httpserver -b 0.0.0.0 -p 8085 -d "%~dp0webapp"
    if %ERRORLEVEL% NEQ 0 pause
) else (
    echo Starting the web server. Open http://localhost:8085 in your browser.
    echo Tip: 'run.bat --check' runs the SelfCheck tests.
    start /b cmd /c "timeout /t 3 /nobreak >nul & start http://localhost:8085"
    java -cp "bin;lib\*" com.mall.Main %*
    if %ERRORLEVEL% NEQ 0 pause
)
