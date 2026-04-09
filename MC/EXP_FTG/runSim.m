% call the simulink model and get the position-time profile
function [T,Yreal,Yref,SPreal,DeltaX,fuelRef,fuelReal] = runSim(model,initialspeed,spro,pilotParam)
duration = sum(spro(2,:))+30;
stepsize = 0.05;
timestamps = 0:stepsize:duration;
spro_sim = genInput(initialspeed,spro,timestamps);
assignin('base','spro_sim',spro_sim);
sim_dir = '../SimulinkModels/';

load_system([sim_dir model]);
% valid = getSimulinkBlockHandle([sim_dir model '/Pilot'],true)>0;
% hd = getSimulinkBlockHandle([sim_dir model '/Pilot/Delay'],true);
% [tmp_delay,tmp_gain1,tmp_gain2] = genPilotParam();
tmp_delay = pilotParam(1);
tmp_gain1 = pilotParam(2);
tmp_gain2 = pilotParam(3);
% tmp_delay = 5.4*rand+2.07;
% assignin('base','tmp',tmp);
blockname = [model '/Pilot/Delay'];
set_param(blockname,'DelayTime',sprintf('%.1f',tmp_delay));
blockname = [model '/Pilot/Gain1'];
set_param(blockname,'Gain',sprintf('%.6f',tmp_gain1));
blockname = [model '/Pilot/Gain2'];
set_param(blockname,'Gain',sprintf('%.6f',tmp_gain2));
% delay = get_param(blockname, 'DelayTime');
[T,~,Yreal,Yref,SPreal,DeltaX,fuelRef,fuelReal] = sim([sim_dir model],duration);
close_system(model,0);
%T = simout.get('tout');
%YDateset = simout.get('yout');
%Yreal = YDateset.get(1).Values.Data;
%Yref = YDateset.get(2).Values.Data;