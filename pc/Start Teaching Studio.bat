@echo off
title Teaching Studio PC
cd /d "%~dp0"
rem Open as a clean app window in Microsoft Edge if available, else default browser.
where msedge >nul 2>nul
if %errorlevel%==0 (
  start "" msedge --app="file:///%CD:\=/%/Teaching-Studio.html"
) else (
  start "" "Teaching-Studio.html"
)
