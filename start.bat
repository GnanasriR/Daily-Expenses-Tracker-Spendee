@echo off
setlocal EnableExtensions
cd /d "%~dp0"

set "BACKEND_PORT=9090"
set "FRONTEND_PORT=5174"

echo ============================================
echo   Starting FinBuddy (MySQL + Java + React)
echo ============================================
echo.

REM 1. Ensure MySQL80 service is running
netstat -ano | findstr /R /C:":3306 .*LISTENING" >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    echo [OK] MySQL is already listening on port 3306.
) else (
    echo [..] Starting MySQL80 service...
    net start MySQL80 >nul 2>&1
    if errorlevel 1 (
        sc query MySQL80 | findstr /C:"RUNNING" >nul 2>&1
        if errorlevel 1 (
            echo [WARN] Could not start MySQL80 automatically.
            echo        If MySQL is stopped, right-click start.bat and choose "Run as administrator".
        ) else (
            echo [OK] MySQL80 service is already running.
        )
    ) else (
        echo [OK] MySQL80 service started.
    )
)

REM 2. Verify Java is available
where java >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Java was not found in PATH. Please install Java 21+ and retry.
    pause
    exit /b 1
)

REM 3. Verify npm.cmd is available
where npm.cmd >nul 2>&1
if errorlevel 1 (
    echo [ERROR] npm.cmd was not found in PATH. Please install Node.js and retry.
    pause
    exit /b 1
)

REM 4. Build the backend JAR if it does not exist yet
if not exist "target\spendee-1.0.0.jar" (
    echo [..] Building target\spendee-1.0.0.jar with Maven...
    where mvn >nul 2>&1
    if errorlevel 1 (
        echo [ERROR] Maven was not found in PATH and target\spendee-1.0.0.jar does not exist.
        pause
        exit /b 1
    )
    call mvn -DskipTests package
    if errorlevel 1 (
        echo [ERROR] Maven build failed.
        pause
        exit /b 1
    )
)

REM 5. Install React dependencies if node_modules does not exist yet
if not exist "frontend\node_modules" (
    echo [..] Installing React frontend dependencies...
    call npm.cmd --prefix frontend install
    if errorlevel 1 (
        echo [ERROR] npm install failed in frontend\.
        pause
        exit /b 1
    )
)

REM 6. Start Spring Boot backend on port %BACKEND_PORT% if not already listening
netstat -ano | findstr /R /C:":%BACKEND_PORT% .*LISTENING" >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    echo [OK] Backend is already listening on port %BACKEND_PORT%.
) else (
    echo [..] Starting Spring Boot backend on http://localhost:%BACKEND_PORT% ...
    start "FinBuddy Backend (%BACKEND_PORT%)" cmd /k java -jar "target\spendee-1.0.0.jar" --server.port=%BACKEND_PORT%
)

REM 7. Start React (Vite) dev server on port %FRONTEND_PORT% if not already listening
netstat -ano | findstr /R /C:":%FRONTEND_PORT% .*LISTENING" >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    echo [OK] React frontend is already listening on port %FRONTEND_PORT%.
) else (
    echo [..] Starting React frontend on http://localhost:%FRONTEND_PORT% ...
    start "FinBuddy React (%FRONTEND_PORT%)" cmd /k npm.cmd --prefix frontend run dev
)

REM 8. Wait until both servers respond, then open the React app in browser
echo.
echo [..] Waiting for backend (%BACKEND_PORT%) and React (%FRONTEND_PORT%)...
powershell -NoProfile -Command "for ($i=0; $i -lt 40; $i++) { $b=$false; $f=$false; try { $null = Invoke-WebRequest -Uri 'http://localhost:%BACKEND_PORT%/index' -UseBasicParsing -TimeoutSec 2; $b=$true } catch {}; try { $null = Invoke-WebRequest -Uri 'http://localhost:%FRONTEND_PORT%/' -UseBasicParsing -TimeoutSec 2; $f=$true } catch {}; if ($b -and $f) { break }; Start-Sleep -Seconds 1 }; Start-Process 'http://localhost:%FRONTEND_PORT%'"

echo.
echo ============================================
echo   FinBuddy is ready!
echo   React App : http://localhost:%FRONTEND_PORT%
echo   Backend   : http://localhost:%BACKEND_PORT%
echo ============================================
echo.
echo Close the two service windows to stop the servers.
pause
endlocal
