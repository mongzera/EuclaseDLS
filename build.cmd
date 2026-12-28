@echo off
setlocal
rem Run build.cmd [-Offline] [-JarOnly] from any directory.
powershell.exe -NoProfile -File "%~dp0package-windows.ps1" %*
exit /b %ERRORLEVEL%
