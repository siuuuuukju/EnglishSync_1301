@echo off
cd /d "%~dp0"
if not exist lib\sqlite-jdbc-3.53.4.0.jar (
  echo Run build.bat first. Internet is needed to prepare the libraries once.
  pause
  exit /b 1
)
java -jar EnglishSync.jar
if errorlevel 1 pause
