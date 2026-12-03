@echo off
rem Starts FoodSaver UM with fresh sample data, so there is food on sale now.
rem Everything added since (stalls, students, listings...) is replaced.
rem Same as:  run.bat --reset
call "%~dp0run.bat" --reset %*
