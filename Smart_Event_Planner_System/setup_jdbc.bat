@echo off
cd /d "%~dp0"
if not exist lib mkdir lib
set BASE=https://repo1.maven.org/maven2
call :get sqlite-jdbc-3.46.1.3.jar org/xerial/sqlite-jdbc/3.46.1.3 || exit /b 1
call :get slf4j-api-2.0.13.jar org/slf4j/slf4j-api/2.0.13 || exit /b 1
call :get slf4j-nop-2.0.13.jar org/slf4j/slf4j-nop/2.0.13 || exit /b 1
echo [SUCCESS] JDBC libraries are in the lib folder.
exit /b 0

:get
if exist "lib\%1" exit /b 0
echo Downloading %1 ...
curl -fL -o "lib\%1.part" "%BASE%/%2/%1"
if errorlevel 1 (del "lib\%1.part" 2>nul & echo [ERROR] Download failed: %1 & exit /b 1)
move /y "lib\%1.part" "lib\%1" >nul
exit /b 0
