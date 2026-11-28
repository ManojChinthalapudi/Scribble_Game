@echo off
setlocal EnableExtensions

echo [1/3] Building React app...
cd /d "%~dp0frontend"
if not exist "node_modules" call npm install --no-audit --no-fund
if errorlevel 1 goto fail
call npm run build
if errorlevel 1 goto fail

echo [2/3] Finding Java home...
for /f "delims=" %%J in ('powershell -NoProfile -Command "(Get-Item (Get-Command java).Source).Directory.Parent.FullName"') do set "JAVA_HOME=%%J"
if not defined JAVA_HOME (
  echo Java 17+ is required but was not found.
  goto fail
)

echo [3/3] Building and starting the server...
cd /d "%~dp0backend"
call .\mvnw.cmd -q -DskipTests package
if errorlevel 1 goto fail
java -jar target\scribble-server-1.0.0.jar
exit /b 0

:fail
echo Startup failed.
exit /b 1
