@echo off
dir /s /b src\main\java\*.java > target\sources.txt
"C:\Program Files\Java\jdk-17\bin\javac.exe" -encoding UTF-8 -cp "target/classes;target/dependency/*" -d target/classes @target/sources.txt
if %ERRORLEVEL% EQU 0 (
    echo BUILD SUCCESSFUL
) else (
    echo BUILD FAILED with %ERRORLEVEL%
)
