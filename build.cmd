@echo off
cd /d "%~dp0"
call mvn clean package dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/package-input
if errorlevel 1 goto fail
copy /Y target\musicsync-0.1.0.jar target\package-input\
if errorlevel 1 goto fail
if exist dist\MusicSync rmdir /s /q dist\MusicSync
jpackage --type app-image --name MusicSync --input target/package-input --main-jar musicsync-0.1.0.jar --main-class musicsync.Launcher --dest dist --app-version 0.1.0 --add-modules java.desktop,java.logging,java.prefs,java.xml,jdk.unsupported
if errorlevel 1 goto fail
echo Application: dist\MusicSync\MusicSync.exe
pause
exit /b 0
:fail
echo Echec de compilation ou packaging.
pause
exit /b 1
