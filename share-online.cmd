@echo off
setlocal EnableExtensions

set "ROOT=%~dp0"
set "TOOLS=%ROOT%tools"
set "CLOUDFLARED=%TOOLS%\cloudflared.exe"

curl.exe -s -o NUL --max-time 3 http://localhost:8080/api/health
if errorlevel 1 (
  echo The game server is not running.
  echo Start play.cmd first, then run this script in another window.
  exit /b 1
)

if not exist "%CLOUDFLARED%" (
  if not exist "%TOOLS%" mkdir "%TOOLS%"
  echo Downloading cloudflared - one time only...
  curl.exe -L --fail --retry 3 -o "%CLOUDFLARED%" https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe
  if errorlevel 1 (
    echo Download failed. Install cloudflared manually and put cloudflared.exe in the tools folder.
    exit /b 1
  )
)

echo.
echo Starting a public tunnel for Scribble Party...
echo.
echo 1. Wait for a line like: https://random-name.trycloudflare.com
echo 2. Open that public URL in your browser, then create or join your room.
echo 3. Click "Share on WhatsApp" in the game - the invite link will be public.
echo 4. Press Ctrl+C here to stop sharing when you are done.
echo.
"%CLOUDFLARED%" tunnel --url http://localhost:8080
