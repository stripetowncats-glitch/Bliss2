@echo off
setlocal EnableExtensions
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install Java 21 or newer, then run this file again.
  echo Download: https://adoptium.net/temurin/releases/?version=21
  pause
  exit /b 1
)

if not exist "libs" mkdir "libs"
if not exist "libs\BlissGems-5.2.6.jar" (
  echo Downloading the official BlissGems 5.2.6 jar for API compilation...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest -Uri 'https://cdn.modrinth.com/data/IJrTrG5E/versions/ELpkereU/BlissGems-5.2.6.jar' -OutFile 'libs/BlissGems-5.2.6.jar'"
  if errorlevel 1 (
    echo Download failed. Copy BlissGems-5.2.6.jar from your server's plugins folder into libs and run this again.
    pause
    exit /b 1
  )
)

set MAVEN_DIR=.tools\apache-maven-3.9.9
if not exist "%MAVEN_DIR%\bin\mvn.cmd" (
  echo Downloading Apache Maven 3.9.9...
  if not exist ".tools" mkdir ".tools"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest -Uri 'https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip' -OutFile '.tools/apache-maven-3.9.9-bin.zip'; Expand-Archive -Path '.tools/apache-maven-3.9.9-bin.zip' -DestinationPath '.tools' -Force"
  if errorlevel 1 (
    echo Maven download failed. Install Apache Maven 3.9+ and add it to PATH, then run build.bat again.
    pause
    exit /b 1
  )
)

echo Building VoidGem addon. First build needs internet access for Paper API dependencies.
call "%MAVEN_DIR%\bin\mvn.cmd" -U clean package
if errorlevel 1 (
  echo Build failed. Check Java 21, internet access, and the BlissGems jar in libs.
  pause
  exit /b 1
)

echo.
echo SUCCESS: target\VoidGem-Addon-1.0.0.jar
echo Copy that JAR into your server's plugins folder beside BlissGems.
pause
