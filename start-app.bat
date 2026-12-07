@echo off
cd /d "%~dp0"
if not exist out call compile.bat
if %errorlevel% neq 0 exit /b %errorlevel%
start "Hospital TCP Server (Port 5000)" /min cmd /k "cd /d "%~dp0" && java -cp out com.hospital.server.HospitalServer"
timeout /t 1 /nobreak >nul
java -cp out com.hospital.client.HospitalClient
