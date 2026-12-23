@echo off
rem Simplified Maven Wrapper: downloads Maven once into %USERPROFILE%\.m2\wrapper and reuses it.
rem Usage: mvnw test   or   mvnw compile exec:java
setlocal
set "MAVEN_VERSION=3.9.11"
set "WRAPPER_HOME=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MAVEN_HOME=%WRAPPER_HOME%\apache-maven-%MAVEN_VERSION%"
if exist "%MAVEN_HOME%\bin\mvn.cmd" goto run
echo Downloading Apache Maven %MAVEN_VERSION% ...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $d=$env:WRAPPER_HOME; New-Item -ItemType Directory -Force $d | Out-Null; $z=Join-Path $d 'maven.zip'; Invoke-WebRequest -UseBasicParsing ('https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/' + $env:MAVEN_VERSION + '/apache-maven-' + $env:MAVEN_VERSION + '-bin.zip') -OutFile $z; Expand-Archive -Force $z $d; Remove-Item $z"
if errorlevel 1 (
  echo Failed to download Maven. Check your internet connection or install Maven manually.
  exit /b 1
)
:run
call "%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
