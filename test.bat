@echo off
cd /d "%~dp0"
if not exist test-out mkdir test-out
javac --release 17 -encoding UTF-8 -d test-out src\*.java tests\SelfTest.java
if errorlevel 1 goto end
java -cp "test-out;lib/*" SelfTest --db
:end
pause
