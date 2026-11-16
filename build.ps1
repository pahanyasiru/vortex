$files = Get-ChildItem -Recurse -Filter *.java src/main/java | ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' }
[System.IO.File]::WriteAllLines((Join-Path (Get-Location) 'target/sources.txt'), $files)
& 'C:\Program Files\Java\jdk-17\bin\javac.exe' -encoding UTF-8 -cp 'target/classes;target/dependency/*' -d target/classes '@target/sources.txt'
if ($LASTEXITCODE -eq 0) {
    Write-Host "BUILD SUCCESSFUL"
} else {
    Write-Host "BUILD FAILED: $LASTEXITCODE"
}
