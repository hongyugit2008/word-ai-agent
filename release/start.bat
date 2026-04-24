@echo off
setlocal enabledelayedexpansion

REM Check for administrator privileges
net session >nul 2>&1
if %errorlevel% neq 0 (
    echo Need administrator privileges to install JDK, restarting as admin...
    powershell -Command "Start-Process cmd -ArgumentList '/c cd /d %~dp0 && %~nx0' -Verb RunAs"
    exit /b
)

REM 1. Check if Java is installed
where java >nul 2>nul
if %errorlevel%==0 (
    echo Java detected, starting service...
    goto RUN_JAR
)

REM 2. Java not installed, extract JDK to C:\Program Files\Java\jdk-1.8
echo Java not detected, preparing to extract JDK...
set "JDK_DIR=C:\Program Files\Java"
set "JDK_HOME=%JDK_DIR%\jdk-1.8"

if not exist "C:\Program Files\Java" (
    mkdir "C:\Program Files\Java"
)

REM Extract jdk-1.8.zip (ensure jdk-1.8.zip is in the same directory as this script)
powershell -Command "Expand-Archive -Path 'jdk-1.8.zip' -DestinationPath '%JDK_DIR%' -Force"

REM Set system environment variable JAVA_HOME
setx JAVA_HOME "%JDK_HOME%" /M

REM Set Path2 variable, append JDK paths
setx Path "%JDK_HOME%\bin;%JDK_HOME%\jre\bin;%Path%" /M

echo JDK extracted and environment variables configured. Please restart command prompt and run this script again.
pause
exit /b

:RUN_JAR
REM 3. Check if jar is already running and kill it
tasklist /fi "imagename eq java.exe" | findstr "wordAIClient" >nul
if %errorlevel%==0 (
    echo Existing wordAIClient process found, killing it...
    for /f "tokens=2" %%i in ('tasklist /fi "imagename eq java.exe" /fo table ^| findstr "wordAIClient"') do (
        taskkill /pid %%i /f >nul 2>&1
    )
    timeout /t 3 /nobreak >nul
)

REM Alternative method: kill by command line pattern
wmic process where "commandline like '%%wordAIClient-0.0.1-SNAPSHOT.jar%%'" delete >nul 2>&1

REM 4. Run jar in background
echo Starting wordAI service...
start /b cmd /c "java -jar wordAIClient-0.0.1-SNAPSHOT.jar > log.txt 2>&1"

REM Wait for service to start
timeout /t 5 /nobreak >nul

REM 5. Open browser
start "" "http://127.0.0.1:8090/api/"

exit /b
