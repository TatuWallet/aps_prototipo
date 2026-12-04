@echo off
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoLogo -NoProfile -File "%~dp0start-tatuwallet.ps1" -Mode Graphical %*
exit /b %errorlevel%
