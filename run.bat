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
if "%1"=="--console" (
    echo Starting Console Interface...
    java -cp "bin;lib\*" com.mall.Main %*
) else if "%1"=="--check" (
    echo Running Automated Verification Tests...
    java -cp "bin;lib\*" com.mall.util.SelfCheck
) else (
    echo Starting Desktop Swing Interface...
    echo [Tips: 'run.bat --console' for terminal CLI | 'run.bat --check' for SelfCheck]
    java -cp "bin;lib\*" com.mall.ui.gui.GuiMain %*
)
