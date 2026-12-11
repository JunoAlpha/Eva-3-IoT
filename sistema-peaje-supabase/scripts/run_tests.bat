@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run_tests.ps1"
if %ERRORLEVEL% NEQ 0 (
    echo [FALLO] Revise la salida anterior.
    pause
    exit /b %ERRORLEVEL%
)
pause
