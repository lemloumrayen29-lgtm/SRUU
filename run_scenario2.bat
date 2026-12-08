@echo off
REM Scenario 2 - resource conflict: pre-emption, abort and dynamic re-assignment
cd /d "%~dp0"
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
javac -nowarn -cp lib\jade.jar -d bin @sources.txt
if errorlevel 1 exit /b 1
java -cp "bin;lib\jade.jar" jade.Boot -gui "dispatcher:sruu.agents.DispatcherAgent;logger:sruu.agents.LoggerAgent;traffic:sruu.agents.TrafficControllerAgent;coordinator:sruu.agents.MedicalCoordinatorAgent;hospitalNord:sruu.agents.HospitalAgent(Nord,10,9,5);ambulance1:sruu.agents.AmbulanceAgent(6,6);firefighter1:sruu.agents.FirefighterAgent(1,1);firefighter2:sruu.agents.FirefighterAgent(10,10,14000);police1:sruu.agents.PoliceAgent(6,10);sensor1:sruu.agents.SensorAgent(3,3,FIRE-2-3000);sensor2:sruu.agents.SensorAgent(2,5,FIRE-5-8000)"
