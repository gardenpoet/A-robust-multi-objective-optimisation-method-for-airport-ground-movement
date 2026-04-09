clc
clear vars
% close all
% Particle Swarm Optimization (PSO) to Optimize PID Controller Parameters

% Read the JSON file
load("C:\Users\exy064\Downloads\FtG 1\FtG\Inputs\Speedprofiles-MAN\turn_arr_0.0025.mat")
Length_timestamp = 0;
Length_segment = 0;
for j = 1:length(turn)
    spro_sim = turn{j}';
    if iscell(spro_sim)
        continue
    else
        Length_timestamp = Length_timestamp + size(spro_sim, 1);
        if size(spro_sim, 1) > 1
            time = spro_sim(:, 1);  % First column is time
            velocity = spro_sim(:, 2);  % Second column is velocity
            % Calculate the total path length using the trapezoidal rule
            segment_length = trapz(time, velocity);
            Length_segment = Length_segment + segment_length;
        end
    end
end
Avg_timestamp = Length_timestamp/length(turn);
Avg_length = Length_segment/length(turn);

% PSO parameters
maxIterations = 30; % Maximum number of iterations
w_max = 0.9;        % Maximum inertia weight
w_min = 0.4;        % Minimum inertia weight
c1 = 1.5;            % Cognitive learning factor
c2 = 1.5;            % Social learning factor

% Particle bounds (range of PID parameters)
lb = [0, 0, 0, 10];   % Lower bounds for Kp, Ki, Kd, Kf
ub = [2, 0.1, 3, 20]; % Upper bounds for Kp, Ki, Kd, Kf

% Initialize particles
% Define the number of particles and the dimensionality of the problem
numParticles = 30;  % Number of particles
numDimensions = 4;  % Number of dimensions for the problem

% Initialize particle struct array
% Preallocate the struct array for particles
particles = repmat(struct('position', [], 'velocity', [], 'pBest', [], 'pBestError', []), numParticles, 1);

% Randomly initialize particle positions and velocities
for i = 1:numParticles
    % Randomly initialize each particle's position
    particles(i).position = lb + rand(1, numDimensions) .* (ub - lb);
    
    % Initialize each particle's velocity to zero
    particles(i).velocity = zeros(1, numDimensions);
    
    % Initialize personal best position and error
    particles(i).pBest = particles(i).position;  % Personal best position starts as the current position
    particles(i).pBestError = inf;  % Personal best error is initialized to infinity
end

% Find the initial global best solution
pBestErrorArray = [particles.pBestError];  % Extract all personal best errors from particles
[gBestError, idx] = min(pBestErrorArray);  % Find the global best error
gBest = particles(idx).pBest;              % Get the global best position corresponding to the best error
% PSO main loop
% Initialize a variable to track no improvement iterations
noImprovementCount = 0;
% Initialize arrays to store gBest and corresponding fitness values
gBestArray = [];
gBestErrorArray = [];
for iter = 1:maxIterations
    disp('iter_num:')
    disp(iter)
    % Update inertia weight adaptively
    w = w_max - ((iter / maxIterations) * (w_max - w_min));
    % numWorkers = 12;
    % parpool('local', numWorkers);
    % if isempty(gcp('nocreate'))
    % parpool('local', numWorkers);  % If there is no parallel pool, start it
    % end
    % Parallel loop for evaluating fitness and updating personal bests
    for i = 1:numParticles
        disp('Particle_num:')
        disp(i)
        tic;
        % Evaluate the fitness of the current particle's position
        fitness = objectiveFunction(particles(i).position, turn);
        elapsedTime = toc;  
        fprintf('fitness calculation time: %.4f s\n', elapsedTime);
        % Update the particle's personal best position if the fitness improves
        if fitness < particles(i).pBestError
            particles(i).pBest = particles(i).position;  % Update personal best position
            particles(i).pBestError = fitness;  % Update personal best error
        end
    end
    
    % Update the global best position
    pBestErrorArray = [particles.pBestError];  % Extract personal best errors
    [currentBestError, idx] = min(pBestErrorArray);  % Find the best personal best error
    if currentBestError < gBestError
        gBest = particles(idx).pBest;  % Update the global best position
        gBestError = currentBestError;  % Update the global best error
        % Reset noImprovementCount since we found a better solution
        noImprovementCount = 0;
    else
        % Increment the no improvement counter
        noImprovementCount = noImprovementCount + 1;
    end
    
    % Store gBest and gBestError for this iteration
    gBestArray = [gBestArray; gBest];  % Append gBest (best particle position)
    gBestErrorArray = [gBestErrorArray; gBestError];  % Append gBestError (fitness)

    % Check if no improvement for 3 consecutive iterations
    if noImprovementCount >= 3
        disp('Stopping early due to no improvement in 3 consecutive iterations.');
        break;
    end
    
    % Loop to update particle velocities and positions
    for i = 1:numParticles
        % Update the velocity of the particle
        particles(i).velocity = w * particles(i).velocity + ...
                                c1 * rand * (particles(i).pBest - particles(i).position) + ...
                                c2 * rand * (gBest - particles(i).position);
        
        % Update the particle's position
        particles(i).position = particles(i).position + particles(i).velocity;
    
        % Boundary check to ensure particles stay within the parameter limits
        particles(i).position = max(particles(i).position, lb);  % Ensure the position is above the lower bound
        particles(i).position = min(particles(i).position, ub);  % Ensure the position is below the upper bound
    end

    % Display iteration information
    fprintf('Iteration %d, Best Fitness: %.4f\n', iter, gBestError);
end

% Display the optimized PID parameters
Kp_opt = gBest(1);
Ki_opt = gBest(2);
Kd_opt = gBest(3);
kf_opt = gBest(4);
fprintf('Optimized PID parameters: Kp = %.4f, Ki = %.4f, Kd = %.4f, Kf = %.4f\n', Kp_opt, Ki_opt, Kd_opt, kf_opt);

% Plot the best fitness (gBestError) over iterations
figure;
plot(1:length(gBestErrorArray), gBestErrorArray, '-o');
xlabel('Iteration');
ylabel('Best Fitness (gBestError)');
title('Optimization Progress: Best Fitness Over Iterations');
grid on;

% Optionally, display the recorded gBest and gBestError values for each iteration
disp('Global Best Positions at Each Iteration:')
disp(gBestArray)
disp('Global Best Errors at Each Iteration:')
disp(gBestErrorArray)

% Objective function definition
function fitness = objectiveFunction(particle, turn)
    fitness = 0;
    num_aircraft = 1;
    pilotParams = genPilotParam_LogNormal_rdmGain(num_aircraft);
    pilotParam = pilotParams(1,:);
    tmp_delay = pilotParam(1);
    tmp_gain1 = pilotParam(2);
    tmp_gain2 = pilotParam(3);
    model_category = {'Model1PID_straight','Model1PID_breakaway','Model1PID_holding', 'Model1PID_turn'};%feed forward; pii; pid
    model = model_category{4};
    sim_dir = '../SimulinkModels/';
    load_system([sim_dir model]);
    % set parameters for the pilot model
    blockname = [model '/Pilot/Delay'];
    set_param(blockname,'DelayTime',sprintf('%.1f',tmp_delay));
    blockname = [model '/Pilot/Gain1'];
    set_param(blockname,'Gain',sprintf('%.6f',tmp_gain1));
    blockname = [model '/Pilot/Gain2'];
    set_param(blockname,'Gain',sprintf('%.6f',tmp_gain2));
    % Get the current particle's PID parameters
    Kp = particle(1);
    Ki = particle(2);
    Kd = particle(3);
    Kf = particle(4);
    % set parameters for the PID model
    blockname = [model '/PIDController'];
    set_param(blockname,'P',sprintf('%.1f',Kp));
    set_param(blockname,'I',sprintf('%.1f',Ki));
    set_param(blockname,'D',sprintf('%.1f',Kd));
    set_param(blockname,'N',sprintf('%.1f',Kf));
    set_param(model, 'SimulationMode', 'accelerator');
    % Extract timestamp and speed
    % Iterate through the velocity profile for each segment
    for j = 1:length(turn)
        spro_sim = turn{j}';
        if iscell(spro_sim)
            continue
        end
        % set the initial speed for the aircraft dynamics
        initial_speed = spro_sim(1, 2);
        blockname = [model '/Aircraft/Integrator Limited'];
        set_param(blockname,'InitialCondition',sprintf('%.6f',initial_speed));
        duration = spro_sim(end,1);
        assignin('base','spro_sim',spro_sim);
        [T,~,Yreal,Yref,SPreal,DeltaX,fuelRef,fuelReal] = sim([sim_dir model],duration);
        % Evaluate the performance metric (here, Integral Absolute Error, IAE
        fitness = fitness + sum(Yref-Yreal);  % Calculate IAE (Integral Absolute Error)
    end
    close_system(model,0);
end

