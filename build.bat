@echo off
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo JDK 17 or later is required. Set JAVA_HOME and PATH, or use IntelliJ.
  pause
  exit /b 1
)
java tools\Prepare.java
if errorlevel 1 goto failed
if exist out rmdir /s /q out
mkdir out
javac --release 17 -encoding UTF-8 -d out src\*.java
if errorlevel 1 goto failed
jar cfm EnglishSync.jar MANIFEST.MF -C out .
if errorlevel 1 goto failed
echo Build complete. Keep EnglishSync.jar, lib, textbooks.csv and textbook_data together.
pause
exit /b 0
:failed
echo Preparation failed. Read the error above. Do not present until the local test succeeds.
pause
exit /b 1
