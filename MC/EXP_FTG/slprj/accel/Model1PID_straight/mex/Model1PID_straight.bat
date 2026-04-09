@echo off
set MATLAB=C:\Program Files\MATLAB\R2023b
"%MATLAB%\bin\win64\gmake" -f Model1PID_straight.mk  OPTS="-DTID01EQ=1"
