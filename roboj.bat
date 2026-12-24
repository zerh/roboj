@echo off
set "RJ=java"
if defined JAVA_HOME set "RJ=%JAVA_HOME%\bin\java"
if not exist "%~dp0roboj.jar" (
  pushd "%~dp0"
  "%RJ%" tools\Build.java
  popd
)
"%RJ%" -jar "%~dp0roboj.jar" %*
if errorlevel 1 echo If it does not open, check that you have JDK 21 or later: https://adoptium.net
