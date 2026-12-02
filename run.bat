@echo off
cd /d "%~dp0"
if not exist target\face-attendance.jar call mvn -q package -DskipTests
java -jar target\face-attendance.jar
