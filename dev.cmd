@echo off
rem Runs the Gradle wrapper with this machine's paths. See DEVELOPMENT.md.
setlocal
if exist "%~dp0dev.local.cmd" call "%~dp0dev.local.cmd"
call "%~dp0gradlew.bat" -p "%~dp0." %*
exit /b %ERRORLEVEL%
