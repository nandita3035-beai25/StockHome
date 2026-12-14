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
) else (
    echo Starting the web server. Open http://localhost:8085 in your browser.
    echo Tip: 'run.bat --check' runs the SelfCheck tests.
    java -cp "bin;lib\*" com.mall.Main %*
)
