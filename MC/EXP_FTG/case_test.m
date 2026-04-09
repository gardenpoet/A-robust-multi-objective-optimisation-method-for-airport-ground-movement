%% Demonstration of the following error
clc
clear vars
% close all

e = 7;
out_dir = ['C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Results/MAN-test' sprintf('e%d/',e)];
model_category = {'Model3','Model2_base','Model1PID'}; % feedforward; pii; pid
num_aircraft = 1;

% Generate pilot parameters using a log-normal random gain
pilotParams = genPilotParam_LogNormal_rdmGain(num_aircraft, 0); 

%% Load speed profile data
load("C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\Impact of Pilot Behaviour Uncertainty\FtG 1\FtG\Inputs\Speedprofiles-MAN\breakaway_dep_key2.mat")
load("C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\Impact of Pilot Behaviour Uncertainty\FtG 1\FtG\Inputs\Speedprofiles-MAN\hold_arr_key2.mat")
load("C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\Impact of Pilot Behaviour Uncertainty\FtG 1\FtG\Inputs\Speedprofiles-MAN\straight_dep_key2.mat")
load("C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\Impact of Pilot Behaviour Uncertainty\FtG 1\FtG\Inputs\Speedprofiles-MAN\turn_arr_key2.mat")

% Select a segment
seg = straight{155};
spro_sim0 = seg{3}';
spro_sim0 = clean_speed_curve(spro_sim0);

%% Extract time and speed from the speed profile
timestamps = spro_sim0(:, 1);
velocities = spro_sim0(:, 2);

% Calculate the segment length using numerical integration
segment_length = trapz(timestamps, velocities);

%% Extend the speed profile by a fixed duration
T_extension = 10;  % extend by 10 seconds
T_end = timestamps(end);
T_extended_end = T_end + T_extension;

% Create an extended time vector with the same time step
dt = timestamps(2) - timestamps(1);
t_extended = T_end+dt:dt:T_extended_end;

% Extend speed with the last known velocity
v_extended = velocities(end) * ones(size(t_extended));

% Combine original and extended speed-time data
t_total = [timestamps; t_extended'];
v_total = [velocities; v_extended'];
speed_curve_extended = [t_total, v_total];

%% Assign extended speed profile to variable for simulation
spro_sim = speed_curve_extended;
initial_speed = spro_sim(1, 2);
duration = spro_sim(end,1);

assignin('base','spro_sim',spro_sim);

%% Load Simulink model
sim_dir = '../SimulinkModels/';
model = 'Model1PID_straight';
load_system([sim_dir model]);

%% Set pilot parameters in the Simulink model
pilotParam = pilotParams(1,:);
tmp_delay = pilotParam(1);
tmp_gain1 = pilotParam(2);
tmp_gain2 = pilotParam(3);

% Set delay and gains for the Pilot block
set_param([model '/Pilot/Delay'], 'DelayTime', sprintf('%.1f', tmp_delay));
set_param([model '/Pilot/Gain1'], 'Gain', sprintf('%.6f', tmp_gain1));
set_param([model '/Pilot/Gain2'], 'Gain', sprintf('%.6f', tmp_gain2));

% Set initial condition for the aircraft integrator block
set_param([model '/Aircraft/Integrator Limited'], 'InitialCondition', sprintf('%.6f', initial_speed));

% Set simulation parameters
set_param(model, 'FixedStep', '0.05')   % fixed-step size
set_param(model, 'StopTime', '10')      % simulation stop time

%% Run the simulation
[T,~,Yreal,Yref,SPreal,DeltaX,fuelRef,fuelReal] = sim([sim_dir model], duration);

close_system(model, 0);

%% Plot actual vs reference positions
figure;
plot(T, Yreal, 'b', 'LineWidth', 2); hold on;
plot(T, Yref, 'r--', 'LineWidth', 2); hold off;
legend('Yreal', 'Yref', 'Location', 'northwest');
xlabel('Time (s)');
ylabel('Position (m)');
title('Comparison of Real and Reference positions');
grid on;

%% Plot actual vs reference speed profiles
figure;
plot(T, SPreal, 'b', 'LineWidth', 2); hold on;
plot(T, spro_sim(:,2), 'r--', 'LineWidth', 2); hold off;
legend('SPreal', 'SPref', 'Location', 'northwest');
xlabel('Time (s)');
ylabel('Velocity (m/s)');
title('Comparison of Real and Reference speed profiles');
grid on;

%% Plot fuel consumption
figure;
plot(T, fuelReal, 'b', 'LineWidth', 2); hold on;
plot(T, fuelRef, 'r--', 'LineWidth', 2); hold off;
legend('fuelReal', 'fuelRef', 'Location', 'northwest');
xlabel('Time (s)');
ylabel('Fuel consumption (kg)');
title('Comparison of Real and Reference fuels');
grid on;

%% Plot conformance error (Yref - Yreal)
figure;
plot(T, Yref - Yreal, 'b', 'LineWidth', 2);
legend('Conformance error');
xlabel('Time (s)');
ylabel('Conformance error (m)');
title('The conformance error');
grid on;

%% Plot DeltaX (difference between reference lamp position and aircraft)
figure;
plot(T, DeltaX, 'b', 'LineWidth', 2);
legend('DeltaX');
xlabel('Time (s)');
ylabel('DeltaX (m)');
title('Difference between the lit lamp position and aircraft position');
grid on;