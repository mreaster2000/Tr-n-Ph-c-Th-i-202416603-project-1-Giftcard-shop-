@echo off
:: One-click DEMO: in-memory database, seeded gift cards, mock payment. No MySQL needed.
cd /d "%~dp0backend"
echo Starting Gift Card Shop DEMO on http://localhost:5432 ...
echo   Shop:    http://localhost:5432/site.html
echo   Swagger: http://localhost:5432/swagger-ui.html
echo   Accounts: user@giftcard.com / user123   admin@giftcard.com / admin123
start "" cmd /c "timeout /t 25 >nul && start http://localhost:5432/site.html"
call mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=demo
