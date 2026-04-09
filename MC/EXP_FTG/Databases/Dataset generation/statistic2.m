% demonstration of the following error
clear vars
% close all

tic;  % Start timer
scenario_num = 60;
num = scenario_num;
un = 0;   % uncertainty level.
arr_dep = 1;  % 1 for arrival aircraft, 0 for departure aircraft
indicator = 1; % 1 for straight segment, 2 for turn segment, 3 for hold segment, 4 for breakaway segment.

e = 5;
out_dir = ['C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Results/MAN-test' sprintf('e%d/',e)];
model_category = {'Model3','Model2_base','Model1PID'};%feed forward; pii; pid
if arr_dep == 1
    jsonText1 = fileread('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/segmentDict_ARR_withSP2.json');
    data_input = jsondecode(jsonText1);
    % Read data from the file
    data = readmatrix('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/MAN_extra_Rav_edgeIDs.txt');  
else
    jsonText2 = fileread('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/segmentDict_DEP_withSP2.json');
    data_input = jsondecode(jsonText2);
    % Read data from the file
    data = readmatrix('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/MAN_extra_Rav_nextEdges_edgeIDs.txt'); 
end

Params = containers.Map();
Record = containers.Map();


% Extract the second-to-last and last columns
prev_edge = data(:, end-1);  % Second-to-last column
curr_edge = data(:, end);    % Last column

% Create a Map container
edgeMap = containers.Map;

% Use each row's (prev_edge, curr_edge) pair as the Map key and initialize with empty values
for i = 1:length(prev_edge)
    % Create a composite key by combining the previous and current edge values
    key = prev_edge(i) + "_" + curr_edge(i);  % Key format: "prevEdge_currEdge"
   
    % Initialize the value as empty; values can be added later
    edgeMap(key) = [0, 0, 0];
end


for i=1:scenario_num
    num_aircraft = 1;
    pilotPar = [];
    record = containers.Map(keys(edgeMap), values(edgeMap));
    for j = 1:3
        if j == 1 && arr_dep ==1
            load("C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/straight_arr_key2.mat")
            seg_set = straight;
        elseif j == 1 && arr_dep ==0
            load("C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/straight_dep_key2.mat")
            seg_set = straight;
        
        elseif j == 2 && arr_dep ==1
            load("C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/turn_arr_key2.mat")
            seg_set = turn;
        elseif j == 2 && arr_dep ==0
            load("C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/turn_dep_key2.mat")
            seg_set = turn;
         
        elseif j == 3 && arr_dep ==1
            load("C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/hold_arr_key2.mat")
            seg_set = hold;
        elseif j == 3 && arr_dep ==0
            load("C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/breakaway_dep_key2.mat")
            seg_set = breakaway;
        end
        [pilotPar, record] = SSI2(un, pilotPar, data_input, record, seg_set, j, arr_dep);
    end
    Record(num2str(i)) = containers.Map(keys(record), values(record));
    Params(num2str(i)) = pilotPar;
end
clear data_input;
if arr_dep == 1
    filename1 = sprintf('ARR_Params_un_%.2f_num_%d.mat', un, num); % Format 'un' to two decimal places
    filename2 = sprintf('ARR_Record_un_%.2f_num_%d.mat', un, num); % Format 'un' to two decimal places
else
    filename1 = sprintf('DEP_Params_un_%.2f_num_%d.mat', un, num); % Format 'un' to two decimal places
    filename2 = sprintf('DEP_Record_un_%.2f_num_%d.mat', un, num); % Format 'un' to two decimal places
end
save(filename1, 'Params');
save(filename2, 'Record');
elapsedTime = toc;  % Stop timer and store time in seconds
disp(['Elapsed time: ', num2str(elapsedTime), ' seconds']);



