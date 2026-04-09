function [pilotPar, record] = SSI2(un, pilotPar, data, record, seg_set, indicator, arr_dep)
%   for building simulation data for each edge
    sim_dir = 'C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\Impact of Pilot Behaviour Uncertainty\FtG 1\FtG/SimulinkModels/';
    if indicator == 1
        model = 'Model1PID_straight';
    elseif indicator == 2
        model = 'Model1PID_turn';
    elseif indicator == 3 && arr_dep ==1
        model = 'Model1PID_holding';
    elseif indicator == 3 && arr_dep ==0 
        model = 'Model1PID_breakaway';
    end
    load_system([sim_dir model]);
    for j=1:length(seg_set)
        key = seg_set{j}{1};
        if strcmpi(key, 'x238x631xNone')
            dddd = 1;
        end
        index = seg_set{j}{2};
        segment = data.(key){1};
        segs = segment{index};
        edges = {};
        edges_len = {};
        for k=1:length(segs)
            seg = segs{k};
            if ~iscell(seg)
                break
            end
            edges = [edges; seg{1}];
            edges_len = [edges_len; seg{5}];
        end
        spro_sim0 = seg_set{j}{3}';
        if iscell(spro_sim0)
            continue
        end
        if length(spro_sim0(:, 1)) <=1
            continue
        end
        num_aircraft = 1;
        pilotParams = genPilotParam_LogNormal_rdmGain(num_aircraft, un); 
        pilotParam = pilotParams(1,:);
        pilotPar = [pilotPar; pilotParams];
        tmp_delay = pilotParam(1);
        tmp_gain1 = pilotParam(2);
        tmp_gain2 = pilotParam(3);
        if indicator == 1 || indicator == 2 || (indicator == 3 && arr_dep ==0)
            blockname = [model '/Pilot/Delay'];
            set_param(blockname,'DelayTime',sprintf('%.1f',tmp_delay));
        end
        blockname = [model '/Pilot/Gain1'];
        set_param(blockname,'Gain',sprintf('%.6f',tmp_gain1));
        blockname = [model '/Pilot/Gain2'];
        set_param(blockname,'Gain',sprintf('%.6f',tmp_gain2));
        spro_sim0 = clean_speed_curve(spro_sim0);
        % Extract timestamp and speed
        timestamps = spro_sim0(:, 1);
        velocities = spro_sim0(:, 2);
        
        % Calculate the segment length
        segment_length = trapz(timestamps, velocities);
    
        % Define the extension time, for example, extend by 10 seconds
        T_extension = 10;  
        T_end = timestamps(end);  % Get the end time of the original curve
        T_extended_end = T_end + T_extension;  % New extended end time
        
        % Define the extended time sequence, using the same time step as the original
        dt = timestamps(2) - timestamps(1);  % Get the time step
        t_extended = T_end+dt:dt:T_extended_end;  % Create the extended time sequence
        
        % Set the speed to 0 for the extended portion
        v_extended = zeros(size(t_extended));  % Extended part with speed = 0
        v_extended(:) = velocities(end);
        
        % Concatenate the original time and speed with the extended part
        t_total = [timestamps; t_extended'];  % Concatenate the time sequences
        v_total = [velocities; v_extended'];  % Concatenate the speed values
        
        % The extended speed curve will be a new matrix with time and speed
        speed_curve_extended = [t_total, v_total];
    
        % Start simulation
        spro_sim = speed_curve_extended;
        initial_speed = spro_sim(1, 2);
        duration = spro_sim(end,1);
        assignin('base','spro_sim',spro_sim);
        % set the initial speed for the aircraft dynamics
        blockname = [model '/Aircraft/Integrator Limited'];
        set_param(blockname,'InitialCondition',sprintf('%.6f',initial_speed));
        % Set the fixed-step size (e.g., 0.01 seconds)
        set_param(model, 'FixedStep', '0.05')
        set_param(model, 'StopTime', '20');  % set the simulation terminal
        % delay = get_param(blockname, 'DelayTime');
        if indicator == 1 || indicator == 2 || (indicator == 3 && arr_dep ==0)
            [T,~,Yreal,Yref,SPreal,DeltaX,fuelRef,fuelReal] = sim([sim_dir model],duration);
        else
            [T,~,Yreal,Yref,SPreal,fuelRef,fuelReal] = sim([sim_dir model],duration);
        end
        if indicator == 1 || indicator == 2 || (indicator == 3 && arr_dep ==1)
            % minus the fuel consumption from an initial speed.
            idx = find(fuelReal ~= 0, 1, 'first');
            if ~isempty(idx) && fuelReal(idx)>5
                fuelReal(idx:end) = fuelReal(idx:end) - fuelReal(idx); 
            end
        end
        position_taxi = cumtrapz(T(:, 1), SPreal(:, 1));
        % Initialize variables
        current_position = 0;           % Current cumulative distance
        current_tt = 0;
        current_fc = 0;
        num_edges = length(edges_len); % Number of edges
        % Find end timestamp for each segment
        for n = 1:num_edges
            % Set the target distance for the current segment
            target_position = current_position + str2double(edges_len{n});
            target_curr_edge = edges{n};
            % Find the first timestamp where cumulative distance exceeds or meets target
            for m = 1:length(position_taxi)
                if position_taxi(m) >= target_position
                    if n==1
                        
                        % Get all keys from the Map
                        all_keys = keys(record);

                        % Loop through all keys and update those that contain the target current edge
                        for i = 1:length(all_keys)
                            key = all_keys{i};  % Get the current key as a string
                            % Split the key string to get the current edge part
                            key_parts = split(key, '_');
                            curr_edge_in_key = key_parts{2};  % Convert the current edge part to a number
                            
                            if strcmpi(curr_edge_in_key, target_curr_edge)
                                % Update the value associated with this key
                                a = record(key);
                                % if strcmp(key, "119_136")
                                %     disp('Output:');
                                %     fprintf('Scenario: %d, Time: %.2f, Fuel: %.2f\n', scenario_num, T(m) - current_tt, fuelReal(m) - current_fc);
                                %     ddd = 1;
                                % end
                                if isequal(a, [0, 0, 0]) && isequal(size(a), [1, 3])
                                    record(key) = [edges_len(n), T(m)-current_tt, fuelReal(m)-current_fc];
                                else
                                    continue
                                end
                            end
                        end
                    else
                        previous_edge = edges{n-1};
                        key = previous_edge + "_" + target_curr_edge;
                        if any(strcmp(keys(record), key))
                            record(key) = [edges_len(n), T(m)-current_tt, fuelReal(m)-current_fc];
                        end
                    end
                    if strcmpi(key, '700_699')
                        ddddd = 1;
                        disp([edges_len(n), T(m)-current_tt, fuelReal(m)-current_fc]);
                        disp(m);
                        disp(m-(T(m)-current_tt)/0.05);
                        idx = int32((m-(T(m)-current_tt)/0.05));
                        if ~(islogical(idx) || (isnumeric(idx) && all(idx > 0) && all(mod(idx,1)==0)))
                            dd = 1;
                        end
                        disp(SPreal(int((m-(T(m)-current_tt)/0.05))));
                        disp(SPreal(m));
                    end
                    current_position = position_taxi(m); % Update current cumulative distance
                    current_tt = T(m);
                    current_fc = fuelReal(m);
                    break; % Exit inner loop to proceed to the next segment
                end
            end
        end
    end
end