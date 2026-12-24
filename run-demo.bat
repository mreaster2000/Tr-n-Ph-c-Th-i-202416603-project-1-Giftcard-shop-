@echo off
:: One-click DEMO: in-memory H2 database, seeded gift cards, coupons, wallet & QR payment. No MySQL needed.
cd /d "%~dp0backend"
echo Starting Gift Card Shop DEMO (H2 in-memory) on http://localhost:5432 ...
echo   Storefront: http://localhost:5432/site.html
echo   Catalog:    http://localhost:5432/Catalog.html
echo   Wallet:     http://localhost:5432/Wallet.html
echo   Swagger UI: http://localhost:5432/swagger-ui.html
echo   Accounts:   user@giftcard.com / user123   ^|   admin@giftcard.com / admin123
echo   Promos:     WELCOME10 (-10%%), GAMER50K (-50k), FLASH15 (-15%%)
start "" cmd /c "timeout /t 25 >nul && start http://localhost:5432/site.html"
call mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=demo
if errorlevel 1 (
    echo.
    echo [ERROR] Demo backend exited with an error. Check the log above.
    pause
)
