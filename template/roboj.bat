@echo off
rem Runs the RoboJ installed on this machine or, if there is none, the copy that comes with the project.
cd /d "%~dp0"
set "RJ=%USERPROFILE%\.roboj"
if defined ROBOJ_HOME set "RJ=%ROBOJ_HOME%"
if exist "%RJ%\bin\roboj.cmd" ("%RJ%\bin\roboj.cmd" %*)
set "RJ=java"
if defined JAVA_HOME set "RJ=%JAVA_HOME%\bin\java"
"%RJ%" -jar lib\roboj.jar %*
