$gradlePath = "app\build.gradle.kts"
$apkPath = "app\build\outputs\apk\release\app-release.apk"
$remoteDest = "rjklawiter@vps25500.dreamhostps.com:/home/rjklawiter/ourecipes.bluemoondesignvt.com/"
$content = Get-Content $gradlePath -Raw

# 1. Read current versionCode and bump by 1
if ($content -match 'versionCode\s*=\s*(\d+)') {
    $oldCode = [int]$matches[1]
    $newCode = $oldCode + 1
} else {
    Write-Error "Could not find versionCode in $gradlePath"
    exit 1
}

# 2. Read current versionName (e.g. "1.158 Shelburne Food Shelf") and bump number by 0.001
if ($content -match 'versionName\s*=\s*"(\d+\.\d+)(.*)"') {
    $oldVerNum = $matches[1]
    $suffix = $matches[2]
    $newVerNum = ([double]$oldVerNum + 0.001).ToString("0.000", [System.Globalization.CultureInfo]::InvariantCulture)
    $newName = "$newVerNum$suffix"
    $newTag = "v$newVerNum"
} else {
    Write-Error "Could not find versionName in $gradlePath"
    exit 1
}

Write-Host "Bumping: code $oldCode -> $newCode | name $oldVerNum -> $newVerNum" -ForegroundColor Cyan
$note = Read-Host "Release note for $newTag (leave blank to use recent git commits)"

# 3. Update app/build.gradle.kts
$content = $content -replace "versionCode\s*=\s*$oldCode", "versionCode = $newCode"
$content = $content -replace 'versionName\s*=\s*"\d+\.\d+([^"]*)"', "versionName = `"$newName`""
Set-Content -Path $gradlePath -Value $content -NoNewline

# 4. Commit so Gradle's git log picks up this release note
git add $gradlePath
$commitMsg = if ([string]::IsNullOrWhiteSpace($note)) { "Release $newTag" } else { "$note" }
git commit -m $commitMsg

# 5. Generate version.json & build signed release APK
Write-Host "Generating version.json..." -ForegroundColor Cyan
.\gradlew generateVersionJson

Write-Host "Building signed release APK..." -ForegroundColor Cyan
.\gradlew assembleRelease
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle build failed. Aborting release."
    exit 1
}

# 6. Commit updated version.json, tag, and push both remotes
git add version.json
git commit --amend --no-edit
git tag $newTag
git push all main --tags

# 7. Upload APK first, then version.json so users never see an update before the APK finishes uploading
Write-Host "Uploading app-release.apk to DreamHost..." -ForegroundColor Cyan
scp $apkPath $remoteDest
if ($LASTEXITCODE -ne 0) {
    Write-Error "APK upload failed. Check your SSH connection to DreamHost."
    exit 1
}

Write-Host "Uploading version.json to DreamHost..." -ForegroundColor Cyan
scp version.json $remoteDest
if ($LASTEXITCODE -eq 0) {
    Write-Host "Release $newTag is LIVE on DreamHost!" -ForegroundColor Green
} else {
    Write-Error "version.json upload failed. Check your SSH connection to DreamHost."
    exit 1
}