@echo off
rem Startet den Fahrtkosten-Tracker ueber das mitgelieferte, signierte Java.
rem So blockiert Windows 11 (Smart App Control) die App nicht.
start "" "%~dp0runtime\bin\javaw.exe" -cp "%~dp0app\*" de.pendler.desktop.PendlerApp
