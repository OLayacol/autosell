@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (
  echo.
  echo ERROR: copia o toma captura de este mensaje y envialo.
) else (
  echo.
  echo LISTO. Tu mod es build\libs\autosell-rieles-1.0.0.jar
)
pause
