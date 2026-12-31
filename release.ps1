param(
    [Parameter(Mandatory=$true)]
    [string]$VersionTag
)

Write-Host "1. Generating version.json..." -ForegroundColor Cyan
.\gradlew generateVersionJson

Write-Host "2. Building release APK..." -ForegroundColor Cyan
.\gradlew assembleRelease

Write-Host "3. Committing version.json, tagging $VersionTag, and pushing..." -ForegroundColor Cyan
git add version.json app/build.gradle.kts
git commit -m "Release $VersionTag"
git tag $VersionTag
git push all main --tags

Write-Host "Done! Upload app\build\outputs\apk\release\app-release.apk and version.json to DreamHost." -ForegroundColor Green