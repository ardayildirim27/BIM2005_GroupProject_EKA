@echo off
setlocal enabledelayedexpansion
set "SCRIPT_DIR=%~dp0"
set "PROPS_FILE=%SCRIPT_DIR%.mvn\wrapper\maven-wrapper.properties"

if not exist "%PROPS_FILE%" (
    echo Error: Cannot find %PROPS_FILE% 1>&2
    exit /b 1
)

for /f "usebackq tokens=1,* delims==" %%a in ("%PROPS_FILE%") do (
    if "%%a"=="distributionUrl" set "DIST_URL=%%b"
)

where mvn >nul 2>nul
if %ERRORLEVEL%==0 (
    mvn %*
    exit /b %ERRORLEVEL%
)

set "M2_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.9"
set "MVN_CMD=%M2_DIR%\apache-maven-3.9.9\bin\mvn.cmd"
if not exist "%MVN_CMD%" (
    mkdir "%M2_DIR%" 2>nul
    powershell -NoProfile -Command "Invoke-WebRequest -Uri '%DIST_URL%' -OutFile '%M2_DIR%\maven.zip'; Expand-Archive -Path '%M2_DIR%\maven.zip' -DestinationPath '%M2_DIR%' -Force; Remove-Item '%M2_DIR%\maven.zip'"
)
"%MVN_CMD%" %*
exit /b %ERRORLEVEL%
