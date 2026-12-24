@echo off
cd /d "%~dp0"
set /p "SPRING_DATASOURCE_PASSWORD=Enter MySQL password: "
set /p "ADMIN_PASSWORD=Choose admin password: "
"%USERPROFILE%\apache-maven-3.9.9\bin\mvn.cmd" spring-boot:run
pause
