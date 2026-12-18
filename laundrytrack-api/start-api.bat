@echo off
setlocal
cd /d "%~dp0"
echo ========================================
echo       LaundryTrack API Launcher
echo ========================================
where node >nul 2>nul
if errorlevel 1 (
  echo ERROR: Node.js is not installed. Install Node.js 18 or newer first.
  pause
  exit /b 1
)
if not exist ".env" (
  echo ERROR: .env file is missing.
  echo Copy .env.example to .env and configure your MySQL settings.
  pause
  exit /b 1
)
if not exist "node_modules" (
  echo Installing API dependencies...
  call npm install
  if errorlevel 1 (
    echo ERROR: npm install failed.
    pause
    exit /b 1
  )
)
echo Preparing default admin account...
call npm run seed:admin
if errorlevel 1 (
  echo ERROR: Could not prepare admin account. Check MySQL and .env settings.
  pause
  exit /b 1
)
echo Starting LaundryTrack API...
call npm start
pause
