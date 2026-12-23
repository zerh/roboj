@echo off
set "RJ=java"
if defined JAVA_HOME set "RJ=%JAVA_HOME%\bin\java"
if not exist "%~dp0roboj.jar" (
  pushd "%~dp0"
  "%RJ%" tools\Build.java
  popd
)
"%RJ%" -jar "%~dp0roboj.jar" %*
if errorlevel 1 echo Si no abre, revisa que tengas el JDK 25: https://adoptium.net
