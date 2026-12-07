@echo off
cd /d "%~dp0"
call compile.bat
if %errorlevel% neq 0 exit /b %errorlevel%
java -cp out com.hospital.HospitalSystemTest
