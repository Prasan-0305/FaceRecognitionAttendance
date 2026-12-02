#!/bin/sh
# Builds (first time only) and starts the app.
cd "$(dirname "$0")" || exit 1
[ -f target/face-attendance.jar ] || mvn -q package -DskipTests || exit 1
exec java -jar target/face-attendance.jar
