%% Main Analysis Script for Flight Taxiing and Ground Operations
% This script analyzes aircraft taxi time (TT) and fuel consumption (FC)
% under different uncertainty conditions and maneuver types.

clc; clear; close all;

%% 1. Configuration and Parameters
analysisConfig = struct();
analysisConfig.numGroupsToShow = 20;    % For representative group selectionmean
analysisConfig.pointsPerGroup = 50;       % Points to show per group
analysisConfig.plotFigures = false;       % Toggle figure display
analysisConfig.saveFigures = false;      % Toggle figure savi
analysisConfig.figurePath = 'figures/';  % Path to save figures

advanced_analysis = true;

%% 2. Load and Prepare Data0.8
[arrivalParams30, departureParams30, arrivalRecord30, departureRecord30] = loadDataFiles();
[maneuverDataArrival, maneuverDataDeparture] = loadManeuverDefinitions();

% Extract pilot parameters
pilotParams30 = extractPilotParameters(arrivalParams30.Params);
pilotParams30_2 = extractPilotParameters(departureParams30.Params);

%% 3. Categorize Data by Maneuver Type
% Arrival aircraft (uncertainty 10%)
arrival30 = categorizeData(arrivalRecord30.Record_augmented, maneuverDataArrival, 'Arrival');

% Arrival aircraft (uncertainty 30%)
departure30 = categorizeData(departureRecord30.Record_augmented, maneuverDataDeparture, 'Departure');


%% 4. Basic Statistical Analysis and Visualization (One scenario)
if analysisConfig.plotFigures
    % Plot maneuver lengths comparison
    plotManeuverLengths(arrival30, departure30);
    
    % Plot taxi time distributions
    plotTaxiTimeDistributions(arrival30, departure30);
    
    % Plot fuel consumption distributions
    plotFuelConsumptionDistributions(arrival30, departure30);
    
    % Plot TT vs FC relationships
    plotTTvsFCRelationships(arrival30, departure30);
end

%% 5. Advanced Analysis

if advanced_analysis
    % Compare parameter distributions between different uncertainty levels
    compare_parameter_distributions(pilotParams30, pilotParams30_2);
    
    % Analyze disturbance patterns
    analyzeDisturbancePatterns(arrival30,departure30, analysisConfig);
    
    % Compare uncertainty groups
    % compare_uncertainty_groups(pilotParams30, arrival30.straight.TT_matrix, arrival30.straight.FC_matrix, ...
    %                          pilotParams30, departure30.straight.TT_matrix, departure30.straight.FC_matrix);
    % compare_uncertainty_groups(pilotParams30, arrival30.turning.TT_matrix, arrival30.turning.FC_matrix, ...
    %                          pilotParams30, departure30.turning.TT_matrix, departure30.turning.FC_matrix);
    % compare_uncertainty_groups(pilotParams30, arrival30.holding.TT_matrix, arrival30.holding.FC_matrix, ...
    %                          pilotParams30, departure30.holding.TT_matrix, departure30.holding.FC_matrix);
end

% Analyze pilot parameters vs disturbance metrics
visualize_pilotparam_vs_disturbance(pilotParams30, arrival30.straight.TT_matrix, arrival30.straight.FC_matrix);

% 6. Representative Group Analysis
% Select and visualize representative groups
[TT_selected, FC_selected] = process_and_visualize(...
    arrival30.straight.TT_matrix, arrival30.straight.FC_matrix, analysisConfig.numGroupsToShow);

% Visualize massive disturbance patterns
visualize_massive_disturbance(TT_selected, FC_selected);


function [arrivalParams30, departureParams30, arrivalRecord30, departureRecord30] = loadDataFiles()
    % Load data files with error handling
    dataPath_arr = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/progam/FtG 1/FtG/EXP_FTG/Databases/ARR/';
    dataPath_dep = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/progam/FtG 1/FtG/EXP_FTG/Databases/DEP/';
    
    try
        arrivalParams30 = load(fullfile(dataPath_arr, 'ARR_Params_un_0.30_num_50.mat'));
        departureParams30 = load(fullfile(dataPath_dep, 'DEP_Params_un_0.30_num_50.mat'));
        arrivalRecord30 = load(fullfile(dataPath_arr, 'ARR_Record_augmented_un_0.3_num_50.mat'));
        departureRecord30 = load(fullfile(dataPath_dep, 'DEP_Record_augmented_un_0.3_num_50.mat'));
    catch e
        error('Failed to load data files: %s', e.message);
    end
end

function [maneuverDataArrival, maneuverDataDeparture] = loadManeuverDefinitions()
    % Load JSON files defining maneuver types
    jsonPath = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/progam/FtG 1/FtG/Inputs/Speedprofiles-MAN/';
    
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
        parts = strsplit(normalizedKey, '_');
        edge_name = parts{2};
        % Initialize storage for each maneuver type
        if ~isfield(categorized, maneuverType)
            categorized.(maneuverType).edges = [];
            categorized.(maneuverType).lengths = [];
            categorized.(maneuverType).TT_matrix = [];
            categorized.(maneuverType).FC_matrix = [];
        end
        
        % Store edge name
        categorized.(maneuverType).edges = [...
            categorized.(maneuverType).edges; {edge_name}];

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

function analyzeDisturbancePatterns(arrivalData30, departureData30, config)
    % Analyze disturbance patterns for different maneuver types
    maneuverTypes = {'straight', 'turning'};
    
    for i = 1:length(maneuverTypes)
        type = maneuverTypes{i};
        
        % Get edge names from arrival data
        arrivalEdgeNames = arrivalData30.(type).edges; % Assuming this contains edge names like '170'
        
        % Select the same edges in departure data (if they exist)
        [commonEdges, arrivalIdx, departureIdx] = intersect(...
            arrivalEdgeNames, ...
            departureData30.(type).edges);
        
        if isempty(commonEdges)
            warning('No common edges found for maneuver type: %s', type);
            continue;
        end
        
        % Extract data ONLY for edges that exist in both arrival & departure
        TT_arr = arrivalData30.(type).TT_matrix(arrivalIdx, :);
        FC_arr = arrivalData30.(type).FC_matrix(arrivalIdx, :);
        TT_dep = departureData30.(type).TT_matrix(departureIdx, :);
        FC_dep = departureData30.(type).FC_matrix(departureIdx, :);
        edgeLengths = arrivalData30.(type).lengths(arrivalIdx);
        
        % Select representative groups (now operating only on common edges)
        [TT_center, FC_center] = calculate_median_centers(TT_arr, FC_arr);
        selected_groups = select_uniform_groups(TT_center, FC_center, config.numGroupsToShow);
        
        % Further filter to ensure we don't exceed available edges
        selected_groups = selected_groups(selected_groups <= length(commonEdges));
        
        % Get the actual edge names of selected groups
        selectedEdgeNames = commonEdges(selected_groups);
        
        % Extract data for selected edges (consistent for both datasets)
        TT_arr_selected = TT_arr(selected_groups, :);
        FC_arr_selected = FC_arr(selected_groups, :);
        TT_dep_selected = TT_dep(selected_groups, :);
        FC_dep_selected = FC_dep(selected_groups, :);
        selectedLengths = edgeLengths(selected_groups);
        
        % Create edge labels with names and lengths
        edge_labels = arrayfun(@(i) sprintf('Edge %s (%.1fm)', ...
            selectedEdgeNames{i}, selectedLengths(i)), ...
            1:length(selected_groups), 'UniformOutput', false);
        
        % Visualize arrival data
        visualize_all_points(TT_arr_selected, FC_arr_selected, edge_labels, false);
        title(sprintf('Arrival - Taxiing Time VS. Fuel Consumption (%s)', type));
        
        % Visualize departure data (same edges)
        visualize_all_points(TT_dep_selected, FC_dep_selected, edge_labels, false);
        title(sprintf('Departure - Taxiing Time VS. Fuel Consumption (%s)', type));
    end
end

function [TT_selected, FC_selected] = process_with_preselected_groups(TT_perturb, FC_perturb, Edge_len, selected_groups)
    % Extract data for the predefined selected groups
    TT_selected = TT_perturb(selected_groups, :);
    FC_selected = FC_perturb(selected_groups, :);
end

function [TT_center, FC_center] = calculate_median_centers(TT_perturb, FC_perturb)
    % Calculate median centers for each edge
    TT_center = median(TT_perturb, 2);
    FC_center = median(FC_perturb, 2);
end

function edge_labels = create_edge_labels(selected_groups, Edge_len)
    % Create consistent edge labels
    edge_labels = arrayfun(@(i) sprintf('Edge %d (%.1fm)', selected_groups(i), Edge_len(selected_groups(i))), ...
        1:length(selected_groups), 'UniformOutput', false);
end

function selected_groups = select_uniform_groups(TT_center, FC_center, num_groups_to_show)
% SELECT_UNIFORM_GROUPS Selects spatially uniform representative groups
% Uses Halton sequence sampling with farthest point supplementation
% Avoids selecting points close to the origin (0,0)

    % Input validation
    validateattributes(TT_center, {'numeric'}, {'column'});
    validateattributes(FC_center, {'numeric'}, {'column'});
    validateattributes(num_groups_to_show, {'numeric'}, {'scalar','positive','integer'});

    % Prepare normalized data [0,1] range
    data = [TT_center, FC_center];
    N = size(data, 1);
    num_groups_to_show = min(num_groups_to_show, N);
    data_min = min(data, [], 1);
    data_max = max(data, [], 1);
    data_norm = (data - data_min) ./ (data_max - data_min + eps);  % add eps to avoid division by zero

    % Filter out points near the origin (avoid selection bias)
    dist_to_origin = sqrt(sum(data_norm.^2, 2));
    origin_threshold = 0.5;  % ignore points with normalized dist < 0.1
    valid_indices = find(dist_to_origin > origin_threshold);
    
    if length(valid_indices) < num_groups_to_show
        warning('Not enough valid points away from origin, reducing group count.');
        num_groups_to_show = length(valid_indices);
    end
    
    data_filtered = data_norm(valid_indices, :);
    
    % Halton sequence for initial spread
    if num_groups_to_show > 1
        halton_pts = haltonset(2, 'Skip', 1000);
        sample_pts = net(halton_pts, num_groups_to_show);
        D = pdist2(data_filtered, sample_pts);
        [~, initial_selection] = min(D, [], 1);
        selected_idx = unique(initial_selection(:));
    else
        % Closest to centroid
        centroid = mean(data_filtered, 1);
        [~, selected_idx] = min(sum((data_filtered - centroid).^2, 2));
    end
    
    selected_groups = valid_indices(selected_idx(:));

    % Supplement with farthest points if needed
    while length(selected_groups) < num_groups_to_show
        remaining = setdiff(valid_indices, selected_groups(:));
        D = pdist2(data_norm(remaining, :), data_norm(selected_groups, :));
        [~, farthest_idx] = max(min(D, [], 2));
        selected_groups(end+1,1) = remaining(farthest_idx); %#ok<AGROW>
    end
    
    % Limit to requested group count
    selected_groups = selected_groups(1:num_groups_to_show);
end

function visualize_all_points(TT_perturb, FC_perturb, edge_labels, show_centers)
% VISUALIZE_ALL_POINTS Enhanced visualization with 4×5 unique style combinations
%
%   Inputs:
%       TT_perturb: N×K matrix of taxi time perturbations (seconds)
%       FC_perturb: N×K matrix of fuel consumption perturbations (kg)
%       edge_labels: Cell array of edge labels (e.g., {'RWY-1 (250m)', ...})
%       show_centers: Boolean to display median centers

    [N, K] = size(TT_perturb);

    % Create figure
    fig = figure('Units', 'normalized', 'Position', [0.1 0.1 0.75 0.7], ...
                 'Color', 'w', 'Name', 'Edge Performance Analysis');
    ax = axes('Parent', fig);
    hold(ax, 'on');
    grid(ax, 'on');
    box(ax, 'on');

    % ===== 5 Colors × 4 Markers = 20 Unique Combinations =====
   colors = [
        0.00 0.45 0.74   % Blue
        0.85 0.33 0.10   % Orange
        0.93 0.69 0.13   % Yellow
        0.49 0.18 0.56   % Purple
        0.47 0.67 0.19   % Green
        ]; 

    
    markers = {'o', 's', '^', 'd'}; % Circle, Square, Triangle, Diamond
    
    % Generate all possible style combinations
    [color_idx, marker_idx] = ndgrid(1:size(colors,1), 1:length(markers));
    style_combos = [color_idx(:), marker_idx(:)]; % 20×2 matrix
    
    % Assign styles (repeats if N > 20)
    combo_idx = mod(0:N-1, size(style_combos,1)) + 1;
    % ========================================================

    % Plot settings
    marker_size = 80;
    center_size = 14;
    alpha_value = 0.8;
    line_width = 1.5;

    % Axis limits with origin
    x_min = min(0, min(TT_perturb(:)));
    x_max = max(0, max(TT_perturb(:)));
    y_min = min(0, min(FC_perturb(:)));
    y_max = max(0, max(FC_perturb(:)));
    
    % Add 10% buffer
    xlim([x_min*1.1-sign(x_min)*0.1*abs(x_min), x_max*1.1+0.1*abs(x_max)]);
    ylim([y_min*1.1-sign(y_min)*0.1*abs(y_min), y_max*1.1+0.1*abs(y_max)]);

    % Plot all edges with unique styles
    for i = 1:N
        c_idx = style_combos(combo_idx(i),1);
        m_idx = style_combos(combo_idx(i),2);
        h(i) = plot(NaN, NaN, ...
        markers{m_idx}, ...
        'MarkerSize', marker_size/3.5, ... % Adjust this factor experimentally
        'MarkerFaceColor', colors(c_idx,:), ...
        'MarkerEdgeColor', colors(c_idx,:)*0.6, ...
        'LineWidth', line_width, ...
        'DisplayName', edge_labels{i});
        % Main scatter plot
        scatter(TT_perturb(i,:), FC_perturb(i,:), marker_size, ...
                'Marker', markers{m_idx}, ...
                'MarkerFaceColor', colors(c_idx,:), ...
                'MarkerEdgeColor',  colors(c_idx,:)*0.6, ...
                'MarkerFaceAlpha', alpha_value, ...
                'LineWidth', line_width-0.5, ...
                'DisplayName', edge_labels{i});

        % Median centers
        if show_centers
            center_TT = median(TT_perturb(i,:));
            center_FC = median(FC_perturb(i,:));
            plot(center_TT, center_FC, ...
                 markers{m_idx}, ...
                 'MarkerSize', center_size, ...
                 'Color', colors(c_idx,:)*0.4, ...
                 'MarkerFaceColor', colors(c_idx,:), ...
                 'LineWidth', line_width, ...
                 'HandleVisibility', 'off');
        end
    end

    % Bold origin lines (with HandleVisibility off to exclude from legend)
    plot([0 0], ylim, 'k-', 'LineWidth', 1.2, 'HandleVisibility', 'off');
    plot(xlim, [0 0], 'k-', 'LineWidth', 1.2, 'HandleVisibility', 'off');

    % Formatting
    set(ax, 'FontName', 'Arial', 'FontSize', 24, ...
            'GridColor', [0.86 0.86 0.86], 'GridAlpha', 0.4, ...
            'XMinorGrid', 'on', 'YMinorGrid', 'on');
    
    xlabel('Taxiing Time (s)', 'FontWeight', 'bold', 'FontSize', 24);
    ylabel('Fuel Consumption (kg)', 'FontWeight', 'bold');
    set(gca, 'FontSize', 24);
    title(sprintf('Edge Performance (N=%d edges)', N), 'FontSize', 24);
    
    legend(h, edge_labels, 'Location', 'bestoutside', 'FontSize', 16, 'Box', 'off');

    % % Smart legend
    % legend('Location', 'bestoutside', ...
    %        'NumColumns', 1, ...
    %        'FontSize', 24, 'Box', 'off');
    
    hold(ax, 'off');
end
