@echo off
cd /d "%~dp0"
rem Teaching Studio PC launcher with auto-update (v2.1)
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
 "$ErrorActionPreference='SilentlyContinue';" ^
 "try{ $feed=Invoke-RestMethod 'https://raw.githubusercontent.com/Thetechfluencer/teaching-studio-android/main/pc/version.json' -TimeoutSec 8;" ^
 " $cur='0'; if(Test-Path 'version.txt'){$cur=(Get-Content 'version.txt' -Raw).Trim()};" ^
 " if([version]$feed.version -gt [version]$cur){" ^
 "   Invoke-WebRequest $feed.htmlUrl -OutFile 'Teaching-Studio.new.html' -TimeoutSec 30;" ^
 "   $hash=(Get-FileHash 'Teaching-Studio.new.html' -Algorithm SHA256).Hash.ToLower();" ^
 "   if($hash -eq $feed.sha256){ Copy-Item 'Teaching-Studio.html' 'Teaching-Studio.backup.html' -Force;" ^
 "     Move-Item 'Teaching-Studio.new.html' 'Teaching-Studio.html' -Force;" ^
 "     Set-Content 'version.txt' $feed.version; Write-Host ('Updated to v'+$feed.version) }" ^
 "   else { Remove-Item 'Teaching-Studio.new.html' -Force } } }catch{}"
start "" msedge --app="file:///%~dp0Teaching-Studio.html" --start-maximized 2>nul || start "" "%~dp0Teaching-Studio.html"
