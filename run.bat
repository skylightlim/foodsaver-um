@echo off
rem ============================================================
rem  FoodSaver UM - compile the Java code and start it (Windows)
rem  Double-click this file. The GUI opens in your browser.
rem  To stop it, close this window or press Ctrl+C.
rem
rem  From a terminal you can add options, for example:
rem    run.bat --reset     fresh sample data with food on sale now
rem    run.bat --console   the text menu instead of the GUI
rem    run.bat --lan       let phones on the same Wi-Fi open it
rem ============================================================
setlocal
cd /d "%~dp0"
title FoodSaver UM

if not exist "src\foodsaver\Main.java" goto notextracted

rem --- find the JDK: first on PATH, then in JAVA_HOME ---
set "JAVAC="
for /f "delims=" %%J in ('where javac 2^>nul') do if not defined JAVAC set "JAVAC=%%J"
if not defined JAVAC if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe"
if not defined JAVAC goto nojava
rem use the java.exe next to that javac, so both are the same version
for %%J in ("%JAVAC%") do set "JAVA=%%~dpJjava.exe"
if not exist "%JAVA%" set "JAVA=java"

echo Compiling the Java code...
if not exist out mkdir out
"%JAVAC%" -encoding UTF-8 -d out src\foodsaver\*.java
if errorlevel 1 goto compilefail

"%JAVA%" -cp out foodsaver.Main %*
echo.
echo FoodSaver UM has stopped.
pause
exit /b 0

:nojava
echo.
echo  Java (JDK) was not found on this computer.
echo.
echo  1. Install a JDK, for example Temurin 21 from https://adoptium.net
echo     In the installer, turn on "Add to PATH" and "Set JAVA_HOME".
echo  2. Close this window and double-click run.bat again.
echo.
echo  (NetBeans users: NetBeans has its own JDK. You can also open the
echo   project in NetBeans instead - see README.md, section NetBeans.)
echo.
pause
exit /b 1

:notextracted
echo.
echo  The FoodSaver files are not next to this run.bat.
echo.
echo  If you opened the zip by double-clicking it, extract it first:
echo  right-click the zip, choose "Extract All...", then open the
echo  FoodSaver folder inside and double-click run.bat there.
echo.
pause
exit /b 1

:compilefail
echo.
echo  Compiling failed - see the errors above.
echo  Make sure this file is in the FoodSaver folder, next to src and web.
echo.
pause
exit /b 1
