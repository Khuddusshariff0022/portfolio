@echo off
rem Builds the React app into the server, then the server jar: backend\target\hayaath-pos-1.0.0.jar
cd /d "%~dp0frontend"
call npm install || exit /b 1
call npm run build || exit /b 1
cd /d "%~dp0backend"
call mvn -B -DskipTests package || exit /b 1
echo Done: backend\target\hayaath-pos-1.0.0.jar
