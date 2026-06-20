#!/usr/bin/env pwsh
# build-and-deploy.ps1
# =====================
# Builds the VitaSort module and copies the .omod to the local modules
# directory that is volume-mounted into the OpenMRS Docker container.
#
# Usage: .\build-and-deploy.ps1

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Definition

Write-Host ""
Write-Host "=== VitaSort Build & Deploy ===" -ForegroundColor Cyan
Write-Host ""

# 1. Set Maven path (uses the bundled Maven or system Maven if available)
$BundledMaven = Join-Path $ScriptDir "maven\apache-maven-3.9.16\bin\mvn.cmd"
if (Test-Path $BundledMaven) {
    $MvnCmd = $BundledMaven
    Write-Host "Using bundled Maven: $MvnCmd" -ForegroundColor Green
} else {
    $MvnCmd = "mvn"
    Write-Host "Using system Maven" -ForegroundColor Green
}

# 2. Build the module
Write-Host ""
Write-Host "Building VitaSort module..." -ForegroundColor Yellow
$ModuleDir = Join-Path $ScriptDir "vitasort"
& $MvnCmd clean install -f "$ModuleDir\pom.xml"
if ($LASTEXITCODE -ne 0) {
    Write-Host "BUILD FAILED" -ForegroundColor Red
    exit 1
}

# 3. Rename .jar -> .omod
$JarFile = Join-Path $ModuleDir "omod\target\vitasort-1.0.0-SNAPSHOT.jar"
$OmodFile = Join-Path $ModuleDir "omod\target\vitasort-1.0.0-SNAPSHOT.omod"
if (Test-Path $JarFile) {
    Copy-Item $JarFile $OmodFile -Force
    Write-Host "OMOD created: $OmodFile" -ForegroundColor Green
}

# 4. Copy to the Docker volume-mounted modules directory
$ModulesDir = Join-Path $ScriptDir "openmrs-instance\modules"
New-Item -ItemType Directory -Force -Path $ModulesDir | Out-Null
Copy-Item $OmodFile $ModulesDir -Force
Write-Host "OMOD deployed to: $ModulesDir" -ForegroundColor Green

Write-Host ""
Write-Host "=== Next steps ===" -ForegroundColor Cyan
Write-Host "1. If OpenMRS is already running:    docker compose -f openmrs-instance\docker-compose.yml restart backend"
Write-Host "2. Or install via admin UI:          http://localhost/openmrs/admin/modules/module.list"
Write-Host "3. After module starts, set property: queue.sortWeightGenerator = vitaSortWeightGenerator"
Write-Host ""
