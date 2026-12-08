@echo off
REM Scenario 1 - two simultaneous incidents (FIRE + MEDICAL)
cd /d "%~dp0"
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
javac -nowarn -cp lib\jade.jar -d bin @sources.txt
if errorlevel 1 exit /b 1
java -cp "bin;lib\jade.jar" jade.Boot -gui "dispatcher:sruu.agents.DispatcherAgent;logger:sruu.agents.LoggerAgent;traffic:sruu.agents.TrafficControllerAgent;coordinator:sruu.agents.MedicalCoordinatorAgent;hospitalNord:sruu.agents.HospitalAgent(Nord,10,9,5);hospitalSud:sruu.agents.HospitalAgent(Sud,1,10,5);ambulance1:sruu.agents.AmbulanceAgent(6,6);ambulance2:sruu.agents.AmbulanceAgent(11,1);firefighter1:sruu.agents.FirefighterAgent(1,1);firefighter2:sruu.agents.FirefighterAgent(10,10);police1:sruu.agents.PoliceAgent(6,10);police2:sruu.agents.PoliceAgent(0,5);bcu1:sruu.agents.BCUAgent(0,11);sensor1:sruu.agents.SensorAgent(2,8,FIRE-3-4000);sensor2:sruu.agents.SensorAgent(9,3,MEDICAL-4-4000)"
