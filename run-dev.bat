@echo off
:: DEV: uses your local MySQL (see backend\src\main\resources\application-local.properties.example)
cd /d "%~dp0backend"

if not exist "src\main\resources\application-local.properties" (
    echo ========================================================================
    echo [SETUP NEEDED] Missing backend\src\main\resources\application-local.properties
    echo.
    echo Copy application-local.properties.example to application-local.properties
    echo and put your local MySQL username and password inside it first.
    echo Or double-click run-demo.bat for zero-setup H2 classroom demo mode.
    echo ========================================================================
    pause
    exit /b 1
)

echo Starting Gift Card Shop (MySQL DEV mode) on http://localhost:5432 ...
echo   Storefront: http://localhost:5432/site.html
echo   Catalog:    http://localhost:5432/Catalog.html
echo   Swagger UI: http://localhost:5432/swagger-ui.html
echo   Accounts:   user@giftcard.com / user123   ^|   admin@giftcard.com / admin123
echo   Promos:     WELCOME10 (-10%%), GAMER50K (-50k), FLASH15 (-15%%)
start "" cmd /c "timeout /t 30 >nul && start http://localhost:5432/site.html"
call mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
if errorlevel 1 (
    echo.
    echo [ERROR] Backend stopped with an error. Check the log above (MySQL service running? Correct password in application-local.properties?).
    pause
)
