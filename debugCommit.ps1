$msg = Read-Host "Commit message (what did you change?)"
if ([string]::IsNullOrWhiteSpace($msg)) {
    Write-Host "Aborted: commit message cannot be empty." -ForegroundColor Yellow
    exit 1
}

git add .
git commit -m $msg
git push dreamhost main
git subtree push --prefix=app/src/main/java java-public main

Write-Host "Done! Pushed full private repo to DreamHost + Java mirror to GitHub." -ForegroundColor Green