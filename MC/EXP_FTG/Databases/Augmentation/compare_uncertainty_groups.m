function compare_uncertainty_groups(pilotParams1, TT_perturb1, FC_perturb1, ...
                                   pilotParams2, TT_perturb2, FC_perturb2)
% Compare two groups of pilot parameters under different uncertainty coefficients
% Includes: metric distributions, statistical tests, correlations, and PCA

    % ===== Step 1: Compute variation metrics =====
    % Ensure std calculations result in 147x1 vectors
    TT_std_1 = std(TT_perturb1, 0, 2);           % 147x1 vector
    FC_std_1 = std(FC_perturb1, 0, 2);           % 147x1 vector
    range_ratio_1 = range(TT_perturb1, 2) ./ range(FC_perturb1, 2); % 147x1
    
    TT_std_2 = std(TT_perturb2, 0, 2);           % 147x1 vector
    FC_std_2 = std(FC_perturb2, 0, 2);           % 147x1 vector
    range_ratio_2 = range(TT_perturb2, 2) ./ range(FC_perturb2, 2); % 147x1

    % ===== Step 2: Boxplots for TT and FC variation =====
    figure('Name','Variation Comparison','NumberTitle','off');
    subplot(1,2,1);
    boxplot([TT_std_1; TT_std_2], [ones(size(TT_std_1)); 2*ones(size(TT_std_2))], ...
        'Labels', {'Low un', 'High un'});
    ylabel('Taxi Time Std');
    title('Taxi Time Variation');

    subplot(1,2,2);
    boxplot([FC_std_1; FC_std_2], [ones(size(FC_std_1)); 2*ones(size(FC_std_2))], ...
        'Labels', {'Low un', 'High un'});
    ylabel('Fuel Consumption Std');
    title('Fuel Consumption Variation');

    % ===== Step 3: Statistical significance tests =====
    [~, p_tt] = ttest2(TT_std_1, TT_std_2);
    [~, p_fc] = ttest2(FC_std_1, FC_std_2);

    fprintf('🔍 TT_std difference p = %.4f\n', p_tt);
    fprintf('🔍 FC_std difference p = %.4f\n', p_fc);

    % ===== Step 4: Correlation Heatmap (FIXED) =====
    % Ensure all inputs have same number of rows (147)
    % pilotParams1 must be 147x3 (Delay, Gain1, Gain2)
    % TT_std_1, FC_std_1, range_ratio_1 must be 147x1
    
    % Input Data:
    % - pilotParams1, pilotParams2: 50×3 (50 scenarios × [Delay,Gain1,Gain2])
    % - TT_std_1, TT_std_2: 147×1 (Taxi Time std per edge)
    % - FC_std_1, FC_std_2: 147×1 (Fuel Consumption std per edge)
    % - range_ratio_1, range_ratio_2: 147×1 (TT/FC range ratio per edge)
    
    % %% Step 1: Normalize parameters within each group
    % norm_params1 = zscore(pilotParams1); % 50×3
    % norm_params2 = zscore(pilotParams2); % 50×3
    % 
    % %% Step 2: Compute parameter-edge influence matrices
    % % For Group 1
    % param_weights_TT1 = TT_std_1 .* norm_params1'; % 147×3 (Edge × Parameter)
    % param_weights_FC1 = FC_std_1 .* norm_params1';
    % param_weights_ratio1 = range_ratio_1 .* norm_params1';
    % 
    % % For Group 2
    % param_weights_TT2 = TT_std_2 .* norm_params2'; % 147×3
    % param_weights_FC2 = FC_std_2 .* norm_params2';
    % param_weights_ratio2 = range_ratio_2 .* norm_params2';
    % 
    % %% Step 3: Create comparative heatmaps
    % figure('Position', [100 100 1400 900]);
    % 
    % % ------ Taxi Time Comparison ------
    % subplot(3,2,1);
    % imagesc(param_weights_TT1);
    % colorbar;
    % title('Group 1: Parameter Influence on TT Variation');
    % ylabel('Edge ID');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % subplot(3,2,2);
    % imagesc(param_weights_TT2);
    % colorbar;
    % title('Group 2: Parameter Influence on TT Variation');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % % ------ Fuel Consumption Comparison ------
    % subplot(3,2,3);
    % imagesc(param_weights_FC1);
    % colorbar;
    % title('Group 1: Parameter Influence on FC Variation');
    % ylabel('Edge ID');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % subplot(3,2,4);
    % imagesc(param_weights_FC2);
    % colorbar;
    % title('Group 2: Parameter Influence on FC Variation');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % % ------ Range Ratio Comparison ------
    % subplot(3,2,5);
    % imagesc(param_weights_ratio1);
    % colorbar;
    % title('Group 1: Parameter Influence on TT/FC Ratio');
    % ylabel('Edge ID');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % subplot(3,2,6);
    % imagesc(param_weights_ratio2);
    % colorbar;
    % title('Group 2: Parameter Influence on TT/FC Ratio');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % %% Step 4: Difference Analysis (Group 2 - Group 1)
    % figure('Position', [100 100 1000 800]);
    % 
    % % Compute differences
    % diff_TT = param_weights_TT2 - param_weights_TT1;
    % diff_FC = param_weights_FC2 - param_weights_FC1;
    % diff_ratio = param_weights_ratio2 - param_weights_ratio1;
    % 
    % % Plot differences
    % subplot(3,1,1);
    % imagesc(diff_TT);
    % colorbar;
    % title('Difference (Group 2 - Group 1): TT Variation Influence');
    % ylabel('Edge ID');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % subplot(3,1,2);
    % imagesc(diff_FC);
    % colorbar;
    % title('Difference (Group 2 - Group 1): FC Variation Influence');
    % ylabel('Edge ID');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
    % 
    % subplot(3,1,3);
    % imagesc(diff_ratio);
    % colorbar;
    % title('Difference (Group 2 - Group 1): TT/FC Ratio Influence');
    % ylabel('Edge ID');
    % set(gca, 'XTick',1:3, 'XTickLabel',{'Delay','Gain1','Gain2'});
end