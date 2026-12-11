$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectRoot = Split-Path -Parent $ScriptDir

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " QA & Seguridad Supabase - Sistema de Peaje Autonomo" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

Push-Location $ProjectRoot
try {
    Write-Host "`n[1/2] Escaneo estatico SAST, sintaxis y secretos..." -ForegroundColor Yellow
    node scripts/lint_check.mjs
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "`n[2/2] Ejecutando pruebas SQL/RLS y cumplimiento ISO/NIST..." -ForegroundColor Yellow
    node --test tests/*.test.js
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "`nTODAS LAS PRUEBAS SUPABASE PASARON EXITOSAMENTE" -ForegroundColor Green
}
finally {
    Pop-Location
}
