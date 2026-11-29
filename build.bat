@echo off
rem ======================================================================
rem  Compile NoelMod sans Gradle ni Internet, avec le JDK 25 et les jars
rem  deja presents dans ..\ServMinecraft (serveur Fabric lance une fois).
rem  Resultat : build\noelmod-1.0.0.jar, copie dans ..\ServMinecraft\mods
rem ======================================================================
setlocal
cd /d "%~dp0"
set SERV=..\ServMinecraft
for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-25*") do set "JDK=%%D"
if not defined JDK ( echo JDK 25 introuvable & pause & exit /b 1 )

powershell -NoProfile -Command "$j = @(Get-ChildItem '%SERV%\versions','%SERV%\libraries','%SERV%\.fabric\processedMods' -Recurse -Filter *.jar | %% FullName) + @(Get-ChildItem '%SERV%\mods' -Filter 'fabric-api-*.jar' | %% FullName); [IO.File]::WriteAllText('cp.txt', ($j -join ';'))"
set /p CP=<cp.txt
del cp.txt

if exist build rmdir /s /q build
mkdir build\classes
dir /s /b src\main\java\*.java > sources.txt
"%JDK%\bin\javac" --release 21 -encoding UTF-8 -proc:none -cp "%CP%" -d build\classes @sources.txt
if errorlevel 1 ( del sources.txt & echo ECHEC DE COMPILATION & pause & exit /b 1 )
del sources.txt
xcopy /e /y /q src\main\resources build\classes\ >nul
"%JDK%\bin\jar" --create --file build\noelmod-1.0.0.jar -C build\classes .
copy /y build\noelmod-1.0.0.jar "%SERV%\mods\" >nul
echo OK : build\noelmod-1.0.0.jar copie dans %SERV%\mods
pause
