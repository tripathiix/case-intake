@echo off
rem Windows version of replay.sh. Rebuilds out/ from fixtures/, documents/ and the catalog. No API key, no network.
rem   .\replay.cmd                       committed catalog
rem   .\replay.cmd path\to\catalog.json  another catalog: recorded values are re-checked against it
setlocal
set "ROOT=%~dp0"
set "ROOT=%ROOT:~0,-1%"
if "%~1"=="" (set "CATALOG=%ROOT%\catalog\field_catalog.json") else (set "CATALOG=%~f1")

cd /d "%ROOT%\backend"
call .\mvnw.cmd -q -DskipTests package
if errorlevel 1 exit /b 1
java -jar target\case-intake-0.0.1-SNAPSHOT.jar --mode=replay "--caseintake.catalog=%CATALOG%" "--caseintake.documents=%ROOT%\documents" "--caseintake.fixtures=%ROOT%\fixtures" "--caseintake.out=%ROOT%\out"
if errorlevel 1 exit /b 1
echo out/ rebuilt from fixtures/ with catalog %CATALOG%
