$msg = Read-Host "Commit message (what did you change?)"
if ([string]::IsNullOrWhiteSpace($msg)) {
    Write-Host "Aborted: commit message cannot be empty." -ForegroundColor Yellow
    exit 1
}

git add .
git commit -m $msg
git push all main

Write-Host "Done! Committed and pushed to DreamHost + GitHub." -ForegroundColor Green