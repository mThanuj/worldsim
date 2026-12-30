@echo off
rem Starts the WorldSim server with the Java runtime that came in this folder. Options: see --help.
"%~dp0runtime\bin\java.exe" -cp "%~dp0lib\*" worldsim.server.ServerMain %*
