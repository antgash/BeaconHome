@echo off
setlocal
cd /d "%~dp0"
set "ADB=%~dp0platform-tools\adb.exe"
if not exist "%ADB%" ( echo ADB is missing. Run get-adb.bat first. & pause & exit /b 1 )
if not exist config.bat ( echo No config yet - running setup-config.bat first. & call setup-config.bat )
set "IP="
call config.bat >nul 2>&1
if "%IP%"=="" ( echo config.bat has no device address. Run setup-config.bat to fix it. & pause & exit /b 1 )
set "B=%~dp0backup"
if not exist "%B%" mkdir "%B%"
"%ADB%" connect %IP% >nul 2>&1
"%ADB%" -s %IP% get-state >nul 2>&1 || ( echo Can't reach the device at %IP%. & echo - Is it on and on the same Wi-Fi? & echo - Android 11+ / Google TV ^(Mi Box S 2nd gen, Chromecast^): run pair-device.bat first. & echo - Otherwise run find-device.bat, then setup-config.bat. & pause & exit /b 1 )
echo Installing beacon...
if not exist BeaconHome.apk ( echo Put BeaconHome.apk next to this file first. & pause & exit /b 1 )
"%ADB%" -s %IP% install -r -g BeaconHome.apk || ( pause & exit /b 1 )
set "P=com.beacon.home"
"%ADB%" -s %IP% shell pm grant %P% android.permission.READ_EXTERNAL_STORAGE >nul 2>&1
"%ADB%" -s %IP% shell pm grant %P% com.android.providers.tv.permission.READ_EPG_DATA >nul 2>&1
"%ADB%" -s %IP% shell pm grant %P% android.permission.READ_TV_LISTINGS >nul 2>&1
"%ADB%" -s %IP% shell pm grant %P% android.permission.DUMP >nul 2>&1
"%ADB%" -s %IP% shell appops set %P% GET_USAGE_STATS allow >nul 2>&1
"%ADB%" -s %IP% shell appops set %P% SYSTEM_ALERT_WINDOW allow >nul 2>&1
rem -- remember what the Home button and home screen were before (only the first time) --
if not exist "%B%\home.txt" "%ADB%" -s %IP% shell "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1" > "%B%\home.txt"
if not exist "%B%\a11y-services.txt" "%ADB%" -s %IP% shell settings get secure enabled_accessibility_services > "%B%\a11y-services.txt"
if not exist "%B%\a11y-enabled.txt" "%ADB%" -s %IP% shell settings get secure accessibility_enabled > "%B%\a11y-enabled.txt"
rem -- make beacon the home screen; a tiny helper sends the remote's Home button to it --
rem -- Android 13+: let beacon's Home-button helper stay on (it was a "restricted setting") --
"%ADB%" -s %IP% shell appops set com.beacon.home ACCESS_RESTRICTED_SETTINGS allow >nul 2>&1
rem -- Google TV (onn, Chromecast): its own home and setup app keep the Home button, so switch them off --
"%ADB%" -s %IP% shell pm disable-user --user 0 com.google.android.apps.tv.launcherx >nul 2>&1
"%ADB%" -s %IP% shell pm disable-user --user 0 com.google.android.tungsten.setupwraith >nul 2>&1
"%ADB%" -s %IP% shell pm disable-user --user 0 com.google.android.tvlauncher >nul 2>&1
"%ADB%" -s %IP% shell cmd package set-home-activity %P%/com.beacon.home.HomeActivity
"%ADB%" -s %IP% shell settings put secure enabled_accessibility_services %P%/com.beacon.home.HomeButtonService
"%ADB%" -s %IP% shell settings put secure accessibility_enabled 1
rem -- hand over your settings (kept only on the device) --
set "X="
if not "%NAME%"=="" set X=%X% --es name "%NAME%"
if not "%TMDB_KEY%"=="" set X=%X% --es tmdb "%TMDB_KEY%"
if not "%LIVETV%"=="" set X=%X% --es livetv "%LIVETV%"
"%ADB%" -s %IP% shell am start -n %P%/com.beacon.home.HomeActivity %X% >nul
echo Done. Press Home on the remote.
echo To go back to the original home screen any time, run use-original-home.bat.
pause
