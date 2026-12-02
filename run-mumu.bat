@echo off
setlocal

set "SDK_ADB=C:\Users\firll\AppData\Local\Android\Sdk\platform-tools\adb.exe"
set "MUMU_ADDR=127.0.0.1:16384"

if exist "C:\Program Files\Java\jdk-17\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-17"
) else if exist "C:\Program Files\Android\Android Studio2\jbr\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Android\Android Studio2\jbr"
)

echo [1/3] Menghubungkan ADB ke MuMu Player (%MUMU_ADDR%)...
"%SDK_ADB%" connect %MUMU_ADDR%

echo [2/3] Build dan Install WAHANA POS ke MuMu Player...
call "%~dp0gradlew.bat" installDebug
if errorlevel 1 (
    echo.
    echo [GAGAL] Build atau install gagal. Pastikan MuMu Player sudah menyala.
    exit /b 1
)

echo [3/3] Membuka aplikasi WAHANA POS di MuMu Player...
"%SDK_ADB%" -s %MUMU_ADDR% shell am start --activity-clear-task -n com.example.demoerp/.SplashActivity

echo.
echo [SELESAI] WAHANA POS sudah berjalan di MuMu Player!
endlocal
