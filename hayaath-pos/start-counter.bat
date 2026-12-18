@echo off
rem Run this on the cash-counter computer. Keep the window open while the restaurant is working.
cd /d "%~dp0"
if not exist data mkdir data
echo Hayaath Palace POS is starting...
echo Counter:  http://localhost:8080
echo Captains: http://THIS-COMPUTER-IP:8080  (find the IP with: ipconfig)
java -jar backend\target\hayaath-pos-1.0.0.jar
pause
