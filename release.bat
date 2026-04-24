@echo off
setlocal enabledelayedexpansion

echo Starting release build process...

REM 1. Delete existing jar file
if exist "release\wordAIClient-0.0.1-SNAPSHOT.jar" (
    echo Deleting existing jar file...
    del /q "release\wordAIClient-0.0.1-SNAPSHOT.jar"
)

REM 2. Delete existing ai.properties
if exist "release\config\ai.properties" (
    echo Deleting existing ai.properties...
    del /q "release\config\ai.properties"
)

REM 3. Copy jar from target directory
if exist "target\wordAIClient-0.0.1-SNAPSHOT.jar" (
    echo Copying jar file from target...
    copy "target\wordAIClient-0.0.1-SNAPSHOT.jar" "release\" >nul
) else (
    echo ERROR: wordAIClient-0.0.1-SNAPSHOT.jar not found in target directory!
    echo Please run 'mvn clean package' first.
    pause
    exit /b 1
)

REM 4. Create config directory if not exists and copy ai.properties
if not exist "release\config" (
    mkdir "release\config"
)
if exist "config\ai.properties" (
    echo Copying ai.properties to release/config...
    copy "config\ai.properties" "release\config\" >nul
) else (
    echo ERROR: config/ai.properties not found!
    pause
    exit /b 1
)

REM 5. Set release version
set "version=V1.1"
set "zipname=release_!version!.zip"

echo Creating release package: !zipname!
powershell -Command "Compress-Archive -Path 'release' -DestinationPath '!zipname!' -Force"

echo Release package created successfully: !zipname!
pause