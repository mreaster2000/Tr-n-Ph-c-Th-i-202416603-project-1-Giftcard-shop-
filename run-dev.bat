@echo off
:: DEV: uses your local MySQL (see backend\src\main\resources\application-local.properties.example)
cd /d "%~dp0backend"
echo Starting Gift Card Shop (MySQL) on http://localhost:5432 ...
start "" cmd /c "timeout /t 30 >nul && start http://localhost:5432/site.html"
call mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
