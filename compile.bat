@echo off
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -d out ^
  src\com\hospital\model\*.java ^
  src\com\hospital\protocol\*.java ^
  src\com\hospital\storage\*.java ^
  src\com\hospital\server\*.java ^
  src\com\hospital\client\*.java ^
  test\com\hospital\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
echo Compilation successful! Output in out\
