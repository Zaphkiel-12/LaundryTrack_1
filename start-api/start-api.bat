@echo off
setlocal
title LaundryTrack API

cd /d "C:\xampp\htdocs\LaundryTrack_1\laundrytrack-api"

if errorlevel 1 (
    echo ERROR: Cannot find LaundryTrack API folder.
    pause
    exit /b 1
)

if not exist ".env" (
    echo ERROR: .env file is missing.
    pause
    exit /b 1
)

if not exist "package.json" (
    echo ERROR: package.json is missing.
    pause
    exit /b 1
)

if not exist "node_modules\swagger-ui-express" (
    echo Installing dependencies...
    call npm install
)

node src\server.js

echo.
echo LaundryTrack API has stopped.
pause
