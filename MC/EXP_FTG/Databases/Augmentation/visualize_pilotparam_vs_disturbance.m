function visualize_pilotparam_vs_disturbance(pilotParams, TT_perturb, FC_perturb)
% VISUALIZE_PILOTPARAM_VS_DISTURBANCE Analyzes relationship between pilot parameters 
% and edge-wise disturbance metrics
%
% Inputs:
% - pilotParams: N×3 matrix [delay, gain1, gain2] for N scenarios
% - TT_perturb: m×N matrix (m edges × N scenarios) of taxi time perturbations
% - FC_perturb: m×N matrix (m edges × N scenarios) of fuel consumption perturbations

    % Validate inputs
    if size(pilotParams,2) ~= 3
        error('pilotParams should be N×3 matrix: [delay, gain1, gain2]');
    end
    num_scenarios = size(pilotParams,1);
    if size(TT_perturb,2) ~= num_scenarios || size(FC_perturb,2) ~= num_scenarios
        error('Perturbation matrices must have N columns matching pilotParams rows');
    end

    % ===== 1. Calculate edge-wise disturbance metrics =====
    % Each metric will be m×1 (one value per edge across all scenarios)
    TT_std = std(TT_perturb, 0, 2);     % m×1 vector
    FC_std = std(FC_perturb, 0, 2);     % m×1 vector
    range_ratio = (max(TT_perturb,[],2) - min(TT_perturb,[],2)) ./ ...
                 (max(FC_perturb,[],2) - min(FC_perturb,[],2)); % m×1 vector

    % ===== 2. Parameter Sensitivity Analysis =====
    % For each edge, correlate its perturbations with parameters
    param_names = {'Delay', 'Gain1', 'Gain2'};
    num_edges = size(TT_perturb,1);
    
    % Initialize correlation matrices
    R_TT = zeros(num_edges, 3); % Edge × Parameter correlations for TT
    R_FC = zeros(num_edges, 3); % Edge × Parameter correlations for FC
    
    for e = 1:num_edges
        R_TT(e,:) = corr(pilotParams, TT_perturb(e,:)');
        R_FC(e,:) = corr(pilotParams, FC_perturb(e,:)');
    end

    % ===== 3. Visualization =====
    % Create a figure for parameter sensitivity
    figure('Name','Parameter Sensitivity by Edge','Position',[100 100 1200 500]);
    
    % Taxi Time sensitivity
    subplot(1,2,1);
    imagesc(R_TT);
    colorbar;
    caxis([-1 1]);
    colormap(parula);
    title('Correlation: Parameters vs TT Perturbations');
    xlabel('Parameters');
    ylabel('Edge ID');
    xticks(1:3);
    xticklabels(param_names);
    
    % Fuel Consumption sensitivity
    subplot(1,2,2);
    imagesc(R_FC);
    colorbar;
    caxis([-1 1]);
    colormap(parula);
    title('Correlation: Parameters vs FC Perturbations');
    xlabel('Parameters');
    xticks(1:3);
    xticklabels(param_names);

    % ===== 4. Disturbance Metric Distributions =====
    figure('Name','Disturbance Metric Distributions','Position',[100 100 1000 400]);
    
    subplot(1,3,1);
    histogram(TT_std, 20);
    title('TT Standard Deviation');
    xlabel('Seconds');
    ylabel('Number of Edges');
    grid on;
    
    subplot(1,3,2);
    histogram(FC_std, 20);
    title('FC Standard Deviation');
    xlabel('Fuel Units');
    grid on;
    
    subplot(1,3,3);
    histogram(range_ratio, 20);
    title('TT/FC Range Ratio');
    grid on;

    % ===== 5. Statistical Summary =====
    fprintf('\n===== Edge-Wise Analysis Summary =====\n');
    fprintf('Taxi Time Std: Mean = %.2f, Median = %.2f\n', mean(TT_std), median(TT_std));
    fprintf('Fuel Consumption Std: Mean = %.2f, Median = %.2f\n', mean(FC_std), median(FC_std));
    fprintf('Range Ratio: Mean = %.2f, Median = %.2f\n\n', mean(range_ratio), median(range_ratio));
    
    fprintf('Strongest parameter correlations (absolute values):\n');
    fprintf('TT: Delay=%.2f, Gain1=%.2f, Gain2=%.2f\n', ...
        mean(abs(R_TT(:,1))), mean(abs(R_TT(:,2))), mean(abs(R_TT(:,3))));
    fprintf('FC: Delay=%.2f, Gain1=%.2f, Gain2=%.2f\n', ...
        mean(abs(R_FC(:,1))), mean(abs(R_FC(:,2))), mean(abs(R_FC(:,3))));
end