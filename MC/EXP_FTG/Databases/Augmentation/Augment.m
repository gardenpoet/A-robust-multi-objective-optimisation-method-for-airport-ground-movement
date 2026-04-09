%% Main Analysis Script for Flight Taxiing and Ground Operations
% This script analyzes aircraft taxi time (TT) and fuel consumption (FC)
% under different uncertainty conditions and maneuver types.

clc; clear; close all;

%% 1. Configuration and Parameters
analysisConfig = struct();
analysisConfig.numGroupsToShow = 10;    % For representative group selectionmean
analysisConfig.pointsPerGroup = 60;       % Points to show per group
analysisConfig.plotFigures = false;       % Toggle figure display
analysisConfig.saveFigures = false;      % Toggle figure savi
analysisConfig.figurePath = 'figures/';  % Path to save figures

advanced_analysis = false;
augmentData = true;

%% 2. Load and Prepare Data
[arrivalParams10, arrivalParams30, arrivalRecord30, departureRecord30] = loadDataFiles();
[maneuverDataArrival, maneuverDataDeparture] = loadManeuverDefinitions();

% Analyze pilot parameters vs disturbance metrics
% visualize_pilotparam_vs_disturbance(pilotParams10, arrival10.straight.TT_matrix, arrival10.straight.FC_matrix);

%% 3. Augment and Save New Arrival Record (Using Variability Scaling)
dep_arr = 1;
if augmentData
    %% === Step 1: Calculate targets ===
    numFiles = 50;
    uncertainty = 0.3;
    allEdgeTimes = [];
    if dep_arr==1
        edgeInfo = readmatrix('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/MAN_extra_Rav_edgeIDs.txt');  
    else
        edgeInfo = readmatrix('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/MAN_extra_Rav_nextEdges_edgeIDs.txt');  
    end
    % Identify unique edges
    [~, uniqueIdx] = unique(edgeInfo(:, end-1:end), 'rows', 'stable');
    edgeInfo_unique = edgeInfo(uniqueIdx, :);

    % First pass to compute reference/target CV statistics
    refEdgeTimes = [];
    for i = 1:numFiles
        scenarioIdx = i;
        if dep_arr==1
            filename = sprintf('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/EXP_FTG/Databases/CV_comparison/data/MAN_extra_Rav_times_triangles_un_%.1f_sc_%d.txt', uncertainty, scenarioIdx);
        else
            filename = sprintf('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/EXP_FTG/Databases/CV_comparison/data/MAN_extra_Rav_nextEdges_times_triangles_un_%.1f_sc_%d.txt', uncertainty, scenarioIdx);
        end
        fid = fopen(filename, 'r');
        if fid == -1
            error('Cannot open file: %s', filename);
        end

        data = textscan(fid, '%f %f %f');
        fclose(fid);

        edgeTimes = data{1} * 60;  % Convert to seconds
        edgeTimes_unique = edgeTimes(uniqueIdx);

        if isempty(refEdgeTimes)
            refEdgeTimes = zeros(length(edgeTimes_unique), numFiles);
        end

        refEdgeTimes(:, i) = edgeTimes_unique;
    end

    % Compute reference CV statistics
    refMeanTimes = mean(refEdgeTimes, 2);
    refStdTimes = std(refEdgeTimes, 0, 2);
    refCV = refStdTimes ./ refMeanTimes;

   % Extract the second-to-last and last columns
    prev_edge = edgeInfo_unique(:, end-1);
    curr_edge = edgeInfo_unique(:, end);
    
    % Initialize the Map
    edgeTargets = containers.Map;
    
    % Create key-value pairs
    for i = 1:length(prev_edge)
        key = sprintf('%d_%d', prev_edge(i), curr_edge(i));  % Format key as 'prev_curr'
        
        % Build a struct of statistics
        stats.mean = refMeanTimes(i);
        stats.std = refStdTimes(i);
        stats.cv  = refCV(i);
        
        edgeTargets(key) = stats;
    end

    %% === Step 2: Load original data ===
    if dep_arr == 1
        baseRecord = arrivalRecord30.Record;
    else
        baseRecord = departureRecord30.Record;
    end
    firstScenario = baseRecord("1");
    edgeKeys = keys(firstScenario);
    numEdges = length(edgeKeys);
    numOriginalScenarios = length(baseRecord);

    edgeLengths = zeros(numEdges, 1);
    TT_original = zeros(numEdges, numOriginalScenarios);
    FC_original = zeros(numEdges, numOriginalScenarios);
    Target_cv = zeros(numEdges, 1);
    Target_mean = zeros(numEdges, 1);
    for s = 1:numOriginalScenarios
        scenario = baseRecord(num2str(s));
        for e = 1:numEdges
            edgeData = scenario(edgeKeys{e});
            if s == 1
                edgeLengths(e) = str2double(edgeData{1});
                Target_cv(e) = edgeTargets(edgeKeys{e}).cv;
                Target_mean(e) = edgeTargets(edgeKeys{e}).mean;
            end
            TT_original(e, s) = edgeData{2};
            FC_original(e, s) = edgeData{3};
        end
    end

    % % Compute original CVs
    % mean_original = mean(TT_original, 2);
    % std_original = std(TT_original, 0, 2);
    % cv_original = std_original ./ mean_original;
    % 
    % % Sort original and reference CVs
    % [~, sortIdx_original] = sort(cv_original);
    % [~, sortIdx_ref] = sort(refCV);
    % 
    % for i = 1:numEdges
    %     original_idx = sortIdx_original(i);
    %     ref_idx = sortIdx_ref(i);
    % 
    %     Target_cv(original_idx) = refCV(ref_idx);
    % end

    %% === Step 3: Resampling-Based Augmentation ===
    numNewScenarios = numOriginalScenarios;
    max_speed = 15.4;       % Maximum taxi speed in m/s
    min_ff = 0.0858;        % Minimum fuel flow rate
    
    tolerance = 0.001;
    max_iter = 1000;
    step = 0.005;
    theta_step = pi/180; % Rotate by 1 degree per step
    max_rotations = 360;
    
    for e = 1:numEdges 
        edge_length = edgeLengths(e);
        min_TT = edge_length / max_speed;
        min_FC = min_TT * min_ff;
    
        TT_original_edge = TT_original(e, :)';
        FC_original_edge = FC_original(e, :)';

        desired_mean = Target_mean(e);
        % Calculate current mean of TT_original_edge
        current_mean = mean(TT_original_edge);
        
        % Calculate the adjustment needed
        adjustment = desired_mean - current_mean;
        
        % Move all values by this adjustment
        % TT_original_edge = TT_original_edge + 0.9*adjustment;
        
        desired_cv = Target_cv(e);
    
        scale_factor = 0.1;
        base_cv = std(TT_original_edge)/mean(TT_original_edge);
        
        if base_cv < 0.1
            desired_std = desired_cv * mean(TT_original_edge);
            base_std = std(TT_original_edge);
            noise_std = max(0, desired_std - base_std);  % Extra noise needed
            boundFactor = 1;  % bound to ±0.5 * std
            noise = boundedNormalNoise(size(TT_original_edge), 0, noise_std, boundFactor);
            TT_aug_edge = TT_original_edge + noise;
            
            FC_aug_edge = FC_original_edge + noise.*(mean(FC_original_edge)/mean(TT_original_edge));
        else
            TT_aug_edge = TT_original_edge;
            FC_aug_edge = FC_original_edge;
        end
        mu_TT = mean(TT_aug_edge);
        mu_FC = mean(FC_aug_edge);
        ori_TT = TT_aug_edge;
        ori_FC = FC_aug_edge;
        for iter = 1:max_iter
            num_valid = 0;
    
            for i = 1:numNewScenarios
                new_TT = mu_TT + scale_factor * (ori_TT(i) - mu_TT);
                new_FC = mu_FC + scale_factor * (ori_FC(i) - mu_FC);

                 % If violates constraints, rotate around the center until valid
                angle = 0;
                while (new_TT < min_TT || new_FC < min_FC) && angle < 2*pi
                    dx = new_TT - mu_TT;
                    dy = new_FC - mu_FC;
    
                    % Rotate the vector around (mu_TT, mu_FC)
                    new_TT = mu_TT + cos(theta_step)*dx - sin(theta_step)*dy;
                    new_FC = mu_FC + sin(theta_step)*dx + cos(theta_step)*dy;
    
                    angle = angle + theta_step;
                end
                TT_aug_edge(i) = new_TT;
                FC_aug_edge(i) = new_FC;
            end
    
            cv_generated = std(TT_aug_edge) / mean(TT_aug_edge);
            if abs(cv_generated - desired_cv) < tolerance 
                disp(iter);
                disp(cv_generated - desired_cv);
                break;
            elseif cv_generated < desired_cv
                scale_factor = scale_factor + step;
            elseif cv_generated > desired_cv
                scale_factor = scale_factor - step;
            end
            
        end
        TT_aug(e, :) = TT_aug_edge;
        FC_aug(e, :) = FC_aug_edge;
    end
   

    % Initialize counters for violations
    violating_TT = 0;
    violating_FC = 0;
    
    for e = 1:numEdges
        edge_length = edgeLengths(e);
        min_TT_physical = edge_length / max_speed;
        min_FC_physical = min_TT_physical * min_ff;
    
        % Get augmented values
        TT_vals = TT_aug(e, :);
        FC_vals = FC_aug(e, :);
    
        % Logical arrays indicating violations
        tt_violations = TT_vals < min_TT_physical;
        fc_violations = FC_vals < min_FC_physical;
    
        % Count violations
        violating_TT = violating_TT + sum(tt_violations);
        violating_FC = violating_FC + sum(fc_violations);
    
        % Optional: print detailed edge info
        if any(tt_violations) || any(fc_violations)
            fprintf('Edge %d: %d TT violations, %d FC violations\n', ...
                e, sum(tt_violations), sum(fc_violations));
        end
    end
    
    fprintf('\nTotal TT violations: %d\n', violating_TT);
    fprintf('Total FC violations: %d\n', violating_FC);

    % === Step 4: Compare mean taxiing times for matched edges ===
    % fprintf('\n--- Mean Taxiing Time Comparison (in seconds) for Matched Edges ---\n');
    % fprintf('%15s %20s %20s %20s\n', 'Edge Key', 'Reference Mean', 'Augmented Mean', 'Difference');
    
    matchedKeys = {};
    refMeanTT_matched = [];
    augMeanTT_matched = [];
    meanDiff_matched = [];
    
    for e = 1:numEdges
        key = edgeKeys{e};
        if isKey(edgeTargets, key)
            refMean = edgeTargets(key).mean;
            augMean = mean(TT_aug(e, :));
            diff = augMean - refMean;
    
            % Store for optional plotting
            matchedKeys{end+1} = key;
            refMeanTT_matched(end+1) = refMean;
            augMeanTT_matched(end+1) = augMean;
            meanDiff_matched(end+1) = diff;
    
            % Print table row
            % fprintf('%15s %20.3f %20.3f %20.3f\n', key, refMean, augMean, diff);
        end
    end
    
    % Optional: Plot differences
    figure;
    bar(meanDiff_matched);
    xticks(1:length(matchedKeys));
    xticklabels(matchedKeys);
    xtickangle(45);
    xlabel('Edge Key (prev_curr)');
    ylabel('Mean TT Difference (Aug - Ref)');
    title('Mean Taxiing Time Difference for Matched Edges');
    grid on;


    % === Step 4: Evaluate and Visualize CV Distributions ===

    % Compute CVs for TT
    cv_target_TT = std(refEdgeTimes, 0, 2) ./ mean(refEdgeTimes, 2);  % from Step 1
    cv_aug_TT = std(TT_aug, 0, 2) ./ mean(TT_aug, 2);  % from augmented data
    
    % Compute CVs for FC (just for info)
    cv_aug_FC = std(FC_aug, 0, 2) ./ mean(FC_aug, 2);
    
    % === Print Summary Statistics ===
    fprintf("Target TT CV: mean = %.4f, std = %.4f\n", mean(cv_target_TT), std(cv_target_TT));
    fprintf("Augmented TT CV: mean = %.4f, std = %.4f\n", mean(cv_aug_TT), std(cv_aug_TT));
    fprintf("Augmented FC CV: mean = %.4f, std = %.4f\n", mean(cv_aug_FC), std(cv_aug_FC));
    
    % === Plot Histograms ===
    figure;
    subplot(1,2,1);
    histogram(cv_target_TT, 'Normalization', 'probability');
    title('Target CV Distribution');
    xlabel('CV'); ylabel('Probability');
    
    subplot(1,2,2);
    histogram(cv_aug_TT, 'Normalization', 'probability');
    title('Augmented CV Distribution');
    xlabel('CV'); ylabel('Probability');
    

    % Define consistent histogram bins
    numBins = 30;
    binEdges = linspace(min([cv_target_TT; cv_aug_TT]), max([cv_target_TT; cv_aug_TT]), numBins + 1);
    
    % Get histograms (PMFs) for both
    target_hist = histcounts(cv_target_TT, binEdges, 'Normalization', 'probability');
    aug_hist = histcounts(cv_aug_TT, binEdges, 'Normalization', 'probability');
    
    % Ensure no zero values (avoid log(0)); use small epsilon where needed
    epsilon = 1e-10;
    P = target_hist + epsilon;
    Q = aug_hist + epsilon;
    
    % Normalize again just in case
    P = P / sum(P);
    Q = Q / sum(Q);
    
    % Compute KL divergence
    KL_divergence = sum(P .* log(P ./ Q));
    
    fprintf('KL Divergence between target and augmented TT CV distributions: %.6f\n', KL_divergence);
       
    %% === Step 5: Build new Record ===
    Record_augmented = containers.Map();
    for s = 1:numNewScenarios
        scenarioMap = containers.Map();
        for e = 1:numEdges
            scenarioMap(edgeKeys{e}) = {edgeLengths(e), TT_aug(e, s), FC_aug(e, s)};
        end
        Record_augmented(num2str(s)) = scenarioMap;
    end

    %% === Step 6: Save results ===
    if dep_arr==1
        output_folder = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/EXP_FTG/Databases/ARR_dataset/';
        % Create filename with uncertainty value
        filename = sprintf('ARR_Record_augmented_un_%.1f_num_%d.mat', uncertainty, numNewScenarios);
    else
        output_folder = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/EXP_FTG/Databases/DEP_dataset/';
        % Create filename with uncertainty value
        filename = sprintf('DEP_Record_augmented_un_%.1f_num_%d.mat', uncertainty, numNewScenarios);
    end
    % full_path = fullfile(output_folder, filename);
    % % Save the augmented data
    % save(full_path, 'Record_augmented');
    % % Print confirmation with matching filename
    % fprintf('✅ Augmented data saved as %s\n', filename);

    figure;
    if dep_arr==1
        subplot(1, 2, 1); plotCVDistribution(arrivalRecord30.Record, 'Original UN=30%')
        subplot(1, 2, 2); plotCVDistribution(Record_augmented, 'Augmented Data');
    else
        subplot(1, 2, 1); plotCVDistribution(departureRecord30.Record, 'Original UN=30%')
        subplot(1, 2, 2); plotCVDistribution(Record_augmented, 'Augmented Data');
    end
end


%% Helper Functions (Local to main script)

function noise = boundedNormalNoise(sz, mu, sigma, boundFactor)
    % sz: size of output noise
    % mu: mean of the normal distribution (often 0)
    % sigma: standard deviation
    % boundFactor: how many stds to truncate at (e.g., 0.5 means ±0.5*sigma)
    
    lower = mu - boundFactor * sigma;
    upper = mu + boundFactor * sigma;

    noise = zeros(sz);  % preallocate
    for i = 1:numel(noise)
        while true
            val = mu + sigma * randn();
            if val >= lower && val <= upper
                noise(i) = val;
                break;
            end
        end
    end
end


function plotEdgeDistributions(original, augmented, edgeNames, numEdgesToShow)
    % Plot comparison of original vs augmented distributions
    numEdgesToShow = min(numEdgesToShow, size(original, 1));
    
    figure('Position', [100 100 1200 800]);
    for e = 1:numEdgesToShow
        subplot(numEdgesToShow, 2, 2*e-1);
        histogram(original(e, :), 'Normalization', 'pdf');
        title(sprintf('Original: %s', edgeNames{e}));
        xlabel('Taxi Time');
        ylabel('Density');
        
        subplot(numEdgesToShow, 2, 2*e);
        histogram(augmented(e, :), 'Normalization', 'pdf');
        title(sprintf('Augmented: %s', edgeNames{e}));
        xlabel('Taxi Time');
        ylabel('Density');
    end
end

function plotCVDistribution(Record, titleSuffix)
    % Compute and plot coefficient of variation (CV) for TT and FC
    edgeKeys = keys(Record("1"));
    numEdges = length(edgeKeys);
    numScenarios = length(Record);
    
    TT_matrix = zeros(numEdges, numScenarios);
    FC_matrix = zeros(numEdges, numScenarios);
    
    for s = 1:numScenarios
        scenario = Record(num2str(s));
        for e = 1:numEdges
            data = scenario(edgeKeys{e});
            TT_matrix(e, s) = data{2};
            FC_matrix(e, s) = data{3};
        end
    end

    mu_TT = mean(TT_matrix, 2);
    std_TT = std(TT_matrix, 0, 2);
    cv_TT = std_TT ./ mu_TT;

    mu_FC = mean(FC_matrix, 2);
    std_FC = std(FC_matrix, 0, 2);
    cv_FC = std_FC ./ mu_FC;

    % Plot histogram
    figure('Name', ['CV Distribution ' titleSuffix]);
    
    subplot(1, 2, 1);
    histogram(cv_TT, 20, 'FaceColor', [0.2 0.5 0.9]);
    title(['TT CVs ' titleSuffix]);
    xlabel('Coefficient of Variation (TT)');
    ylabel('Number of edges');
    grid on;

    subplot(1, 2, 2);
    histogram(cv_FC, 20, 'FaceColor', [0.9 0.5 0.2]);
    title(['FC CVs ' titleSuffix]);
    xlabel('Coefficient of Variation (FC)');
    ylabel('Number of edegs');
    grid on;

    % Optional: Return values
    fprintf('Mean CV (TT): %.3f\n', mean(cv_TT));
    fprintf('Mean CV (FC): %.3f\n', mean(cv_FC));
end


function [arrivalParams30, departureParams30, arrivalRecord30, departureRecord30] = loadDataFiles()
    % Load data files with error handling
    dataPath_arr = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/EXP_FTG/Databases/ARR/';
    dataPath_dep = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/EXP_FTG/Databases/DEP/';
    
    try
        arrivalParams30 = load(fullfile(dataPath_arr, 'ARR_Params_un_0.30_num_60.mat'));
        departureParams30 = load(fullfile(dataPath_dep, 'DEP_Params_un_0.30_num_60.mat'));
        arrivalRecord30 = load(fullfile(dataPath_arr, 'ARR_Record_un_0.30_num_60.mat'));
        departureRecord30 = load(fullfile(dataPath_dep, 'DEP_Record_un_0.30_num_60.mat'));
    catch e
        error('Failed to load data files: %s', e.message);
    end
end

function [maneuverDataArrival, maneuverDataDeparture] = loadManeuverDefinitions()
    % Load JSON files defining maneuver types
    jsonPath = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/';
    
    try
        jsonText1 = fileread(fullfile(jsonPath, 'edgesGroup1.json'));
        jsonText2 = fileread(fullfile(jsonPath, 'edgesGroup2.json'));
        maneuverDataArrival = jsondecode(jsonText1);
        maneuverDataDeparture = jsondecode(jsonText2);
    catch e
        error('Failed to load maneuver definitions: %s', e.message);
    end
end

function paramsMatrix = extractPilotParameters(paramsMap)
    % Convert map of pilot parameters to matrix
    keysList = keys(paramsMap);
    N = length(keysList);
    paramsMatrix = zeros(N, 3);
    
    for i = 1:N
        paramsMatrix(i, :) = paramsMap(keysList{i});
    end
end

function categorized = categorizeData(recordData, maneuverData, aircraftType)
    % Categorize data by maneuver type
    categorized = struct();
    keys = fieldnames(maneuverData);
    
    for i = 1:length(keys)
        key = keys{i};
        value = maneuverData.(key);
        maneuverType = value{2};
        normalizedKey = normalizeKey(key);
        
        % Initialize storage for each maneuver type
        if ~isfield(categorized, maneuverType)
            categorized.(maneuverType).lengths = [];
            categorized.(maneuverType).TT_matrix = [];
            categorized.(maneuverType).FC_matrix = [];
        end
        
        % Store maneuver length
        categorized.(maneuverType).lengths = [...
            categorized.(maneuverType).lengths; str2double(value{1})];
        
        % Process record data
        [ttVector, fcVector] = processRecordData(recordData, normalizedKey);
        
        % Store results
        categorized.(maneuverType).TT_matrix = [categorized.(maneuverType).TT_matrix; ttVector];
        categorized.(maneuverType).FC_matrix = [categorized.(maneuverType).FC_matrix; fcVector];
    end
end

function normalizedKey = normalizeKey(originalKey)
    % Standardize key formatting
    keyWithoutPrefix = originalKey(2:end);
    
    if startsWith(keyWithoutPrefix, '_')
        lastUnderscore = find(keyWithoutPrefix == '_', 1, 'last');
        normalizedKey = ['-1_', keyWithoutPrefix(lastUnderscore+1:end)];
    else
        lastUnderscore = find(keyWithoutPrefix == '_', 1, 'last');
        normalizedKey = [keyWithoutPrefix(1:lastUnderscore-1), '_', keyWithoutPrefix(lastUnderscore+1:end)];
    end
end

function [ttVector, fcVector] = processRecordData(recordData, key)
    % Extract TT and FC data from record
    numRecords = length(recordData);
    ttVector = [];
    fcVector = [];
    
    for j = 1:numRecords
        record = recordData(num2str(j));
        if isKey(record, key)
            data = record(key);
            tt = data{2};
            fc = data{3};
            ttVector = [ttVector, tt];
            fcVector = [fcVector, fc];
        end
    end
    
end

function plotManeuverLengths(arrival10, departure30)
    % Plot comparison of maneuver lengths
    figure('Name', 'Maneuver Lengths Comparison');
    
    % Arrival lengths
    subplot(1, 2, 1);
    hold on;
    boxplot([arrival10.straight.lengths, arrival10.turning.lengths, arrival10.holding.lengths], ...
        'Labels', {'Straight', 'Turning', 'Holding'});
    title('Arrival Aircraft Maneuver Lengths');
    ylabel('Length (units)');
    grid on;
    
    % Departure lengths
    subplot(1, 2, 2);
    boxplot([departure30.straight.lengths, departure30.turning.lengths, departure30.breakaway.lengths], ...
        'Labels', {'Straight', 'Turning', 'Breakaway'});
    title('Departure Aircraft Maneuver Lengths');
    ylabel('Length (units)');
    grid on;
end

function plotTaxiTimeDistributions(arrival10,  departure30)
    % Plot taxi time distributions for all maneuver types
    figure('Name', 'Taxi Time Distributions');
    
    % Arrival distributions
    subplot(1,2,1);
    hold on;
    boxplot([arrival10.straight.TT; arrival10.turning.TT; arrival10.holding.TT], ...
           [ones(size(arrival10.straight.TT)); 2*ones(size(arrival10.turning.TT)); 3*ones(size(arrival10.holding.TT))], ...
           'Labels', {'Straight', 'Turning', 'Holding'});
    title('Arrival Taxi Times');
    ylabel('Taxi Time (s)');
    grid on;
    
    % Departure distributions
    subplot(1,2,2);
    boxplot([departure30.straight.TT; departure30.turning.TT; departure30.breakaway.TT], ...
           [ones(size(departure30.straight.TT)); 2*ones(size(departure30.turning.TT)); 3*ones(size(departure30.breakaway.TT))], ...
           'Labels', {'Straight', 'Turning', 'Breakaway'});
    title('Departure Taxi Times');
    ylabel('Taxi Time (s)');
    grid on;
end

function plotFuelConsumptionDistributions(arrival10, departure30)
    % Plot fuel consumption distributions for all maneuver types
    figure('Name', 'Fuel Consumption Distributions');
    
    % Arrival distributions
    subplot(1,2,1);
    hold on;
    boxplot([arrival10.straight.FC; arrival10.turning.FC; arrival10.holding.FC], ...
           [ones(size(arrival10.straight.FC)); 2*ones(size(arrival10.turning.FC)); 3*ones(size(arrival10.holding.FC))], ...
           'Labels', {'Straight', 'Turning', 'Holding'});
    title('Arrival Fuel Consumption');
    ylabel('Fuel (kg)');
    grid on;
    
    % Departure distributions
    subplot(1,2,2);
    boxplot([departure30.straight.FC; departure30.turning.FC; departure30.breakaway.FC], ...
           [ones(size(departure30.straight.FC)); 2*ones(size(departure30.turning.FC)); 3*ones(size(departure30.breakaway.FC))], ...
           'Labels', {'Straight', 'Turning', 'Breakaway'});
    title('Departure Fuel Consumption');
    ylabel('Fuel (kg)');
    grid on;
end

function plotTTvsFCRelationships(arrival10, arrival30)
    % Plot TT vs FC relationships for all maneuver types
    maneuverTypes = {'straight', 'turning', 'holding'};
    
    figure('Name', 'TT vs FC Relationships');
    for i = 1:length(maneuverTypes)
        subplot(2,2,i);
        type = maneuverTypes{i};
        
        % Plot for uncertainty 10%
        scatter(arrival10.(type).TT, arrival10.(type).FC, 'b', 'filled');
        hold on;
        
        % Plot for uncertainty 30%
        scatter(arrival30.(type).TT, arrival30.(type).FC, 'r', 'filled');
        
        xlabel('Taxi Time (s)');
        ylabel('Fuel Consumption (kg)');
        title([upper(type(1)) type(2:end) ' Maneuver']);
        legend('un=0.10', 'un=0.30', 'Location', 'best');
        grid on;
    end
end

function analyzeDisturbancePatterns(arrivalData, arrivalData30, config)
    % Analyze disturbance patterns for different maneuver types
    maneuverTypes = {'straight', 'turning', 'holding'};
    
    for i = 1:length(maneuverTypes)
        type = maneuverTypes{i};
        
        % Select representative groups
        [TT_selected, FC_selected] = process_and_visualize(...
            arrivalData.(type).TT_matrix, arrivalData.(type).FC_matrix, arrivalData.(type).lengths, config.numGroupsToShow);
        
        % Visualize massive disturbance
        visualize_massive_disturbance(arrivalData.(type).TT_matrix, arrivalData.(type).FC_matrix, arrivalData.(type).lengths);
        
        % Compare with higher uncertainty group
        if ~isempty(arrivalData30)
            [TT_selected, FC_selected] = process_and_visualize(...
            arrivalData30.(type).TT_matrix, arrivalData30.(type).FC_matrix, arrivalData30.(type).lengths, config.numGroupsToShow);
            visualize_massive_disturbance(arrivalData30.(type).TT_matrix, arrivalData30.(type).FC_matrix, arrivalData30.(type).lengths);
        end
    end
end