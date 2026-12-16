@echo off
rem Windows version of start.sh, for PowerShell, cmd or the VS Code terminal:  .\start.cmd
rem Starts the backend (serving the committed out/ and documents/) and the review UI. No API key needed.
rem Then open http://localhost:5173. Ctrl+C stops both.
setlocal
cd /d "%~dp0"
if "%BACKEND_PORT%"=="" set "BACKEND_PORT=8787"

echo Building backend...
pushd backend
call .\mvnw.cmd -q -DskipTests package
if errorlevel 1 (
  echo Backend build failed. Java 21 must be on PATH or in JAVA_HOME.
  popd
  exit /b 1
)

echo Starting backend on http://localhost:%BACKEND_PORT% ...
start "case-intake backend" /b java -jar target\case-intake-0.0.1-SNAPSHOT.jar
popd

cd ui
if not exist node_modules (
  call npm ci
  if errorlevel 1 exit /b 1
)
echo Starting UI on http://localhost:5173 ...
call npm run dev
