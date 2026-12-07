@echo off
cd /d "%~dp0"
if not exist "lib\sqlite-jdbc-*.jar" call setup_jdbc.bat
if not exist "lib\slf4j-api-*.jar" call setup_jdbc.bat
if not exist "lib\sqlite-jdbc-*.jar" (echo [ERROR] JDBC driver is missing. See README.md. & pause & exit /b 1)
call compile.bat
if errorlevel 1 (pause & exit /b 1)
java -cp "out;lib\*" Main
pause
