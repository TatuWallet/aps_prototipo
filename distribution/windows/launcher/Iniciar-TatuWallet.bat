@echo off
setlocal
set "entry=%~dp0start-tatuwallet.ps1"
if exist "%~dp0TATUWALLET-APP-IMAGE.txt" set "entry=%~dp0launcher\start-tatuwallet.ps1"
if exist "%~dp0TATUWALLET-PORTABLE.txt" set "entry=%~dp0launcher\start-tatuwallet.ps1"
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoLogo -NoProfile -File "%entry%" -Mode Graphical %*
exit /b %errorlevel%
