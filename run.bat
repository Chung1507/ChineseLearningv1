@echo off
setlocal
cd /d "%~dp0" || exit /b 1
if /i "%~1"=="backend" goto :backend
if /i "%~1"=="frontend" goto :frontend

curl.exe --fail --silent --max-time 2 http://127.0.0.1:8080/actuator/health >nul
if errorlevel 1 (
    start "ChineseLearning Backend" cmd.exe /d /k call "%~f0" backend || goto :failed
) else (
    echo Backend is already running.
)

curl.exe --fail --silent --max-time 2 http://127.0.0.1:5173/@vite/client >nul
if errorlevel 1 (
    start "ChineseLearning Frontend" cmd.exe /d /k call "%~f0" frontend || goto :failed
) else (
    echo Frontend is already running.
)

echo Waiting for the application to be ready...
powershell.exe -NoProfile -Command "$deadline = (Get-Date).AddSeconds(90); do { try { $health = Invoke-RestMethod 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 2; $frontend = Invoke-WebRequest 'http://127.0.0.1:5173/@vite/client' -UseBasicParsing -TimeoutSec 2; if ($health.status -eq 'UP' -and $frontend.StatusCode -eq 200) { exit 0 } } catch {}; Start-Sleep -Seconds 1 } while ((Get-Date) -lt $deadline); exit 1"
if errorlevel 1 (
    echo The application did not become ready within 90 seconds. Check the Backend and Frontend windows.
    goto :failed
)
start "" "http://127.0.0.1:5173" || goto :failed
exit /b 0

:backend
where java.exe >nul 2>&1 || goto :missing_java
call :prepare_database || exit /b 1
set "SPRING_PROFILES_ACTIVE=local"
cd backend || exit /b 1
call mvnw.cmd spring-boot:run
exit /b %errorlevel%

:frontend
where npm.cmd >nul 2>&1 || goto :missing_npm
cd frontend || exit /b 1
if not exist "node_modules\.bin\vite.cmd" (
    call npm.cmd ci || exit /b 1
)
call npm.cmd run dev
exit /b %errorlevel%

:prepare_database
if defined DB_URL exit /b 0
if exist ".env" (
    docker compose up -d --wait db || exit /b 1
    if not defined SPRING_DATASOURCE_PASSWORD set "SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD:${POSTGRES_PASSWORD}}"
    exit /b 0
)
powershell.exe -NoProfile -Command "if (Get-NetTCPConnection -LocalPort 5432 -State Listen -ErrorAction SilentlyContinue) { exit 0 } else { exit 1 }"
if not errorlevel 1 exit /b 0
echo Start local PostgreSQL or create .env from .env.example and start Docker Desktop.
exit /b 1

:missing_java
echo Java is required. Install JDK 21 and make sure java.exe is on PATH.
exit /b 1

:missing_npm
echo npm is required. Install Node.js and make sure npm.cmd is on PATH.
exit /b 1

:failed
echo Startup failed. See the message above.
pause
exit /b 1
