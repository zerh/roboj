@echo off
cd /d "%~dp0"
set "RJ=java"
if defined JAVA_HOME set "RJ=%JAVA_HOME%\bin\java"
"%RJ%" -jar lib\roboj.jar %*
