# betaRelease.ps1
# Builds the signed side-by-side Beta APK and uploads it to DreamHost
# without bumping versionCode/versionName or modifying version.json.

$ErrorActionPreference = "Stop"

Write-Host "Building signed Beta APK..." -ForegroundColor Cyan
.\gradlew.bat :app:assembleBeta
if ($LASTEXITCODE -ne 0) {
    Write-Host "Beta build failed!" -ForegroundColor Red
    exit $LASTEXITCODE
}

$apkPath = "app\build\outputs\apk\beta\app-beta.apk"
if (-not (Test-Path $apkPath)) {
    Write-Host "Could not find $apkPath" -ForegroundColor Red
    exit 1
}

Write-Host "Uploading app-beta.apk to DreamHost..." -ForegroundColor Cyan
scp $apkPath rjklawiter@vps25500.dreamhostps.com:/home/rjklawiter/ourecipes.bluemoondesignvt.com/app-beta.apk
if ($LASTEXITCODE -ne 0) {
    Write-Host "SCP upload failed!" -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host "Beta APK is LIVE at https://ourecipes.bluemoondesignvt.com/app-beta.apk" -ForegroundColor Green