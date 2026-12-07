@echo off
cd /d "%~dp0"
where javac >nul 2>nul || (echo [ERROR] javac not found. Install JDK 17 or later and add its bin folder to PATH. & exit /b 1)
if not exist out mkdir out
javac -encoding UTF-8 -d out src\*.java
if errorlevel 1 (echo [ERROR] Compilation failed. & exit /b 1)
echo [SUCCESS] Compiled into the out folder.
