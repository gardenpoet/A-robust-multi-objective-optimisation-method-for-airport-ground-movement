function visualize_massive_disturbance(TT_perturb, FC_perturb,  Edge_len)
% Designed for large-scale group data analysis (700+ groups)
% Updated version with better statistics placement
    [N, K] = size(TT_perturb);  % N = edges, K = scenarios

    % ===== 1. Calculate disturbance metrics =====
    disp('Calculating disturbance metrics...');
    TT_mean = mean(TT_perturb, 2);
    FC_mean = mean(FC_perturb, 2);
    TT_std = std(TT_perturb, 0, 2);
    FC_std = std(FC_perturb, 0, 2);
    TT_CV = TT_std ./ TT_mean;
    FC_CV = FC_std ./ FC_mean;
    range_ratio = TT_CV ./ FC_CV;

    % ===== 2. Create figure with 2 subplots =====
    figure('Units','normalized','Position',[0.15 0.3 0.7 0.4]);

    % ---- Subplot 1: Scatter Plot with Top 5 Outliers ----
    subplot(1, 2, 1);
    hold on;
    sc = scatter(TT_CV, FC_CV, 25, range_ratio, 'filled');
    sc.MarkerEdgeAlpha = 0.3;
    sc.MarkerFaceAlpha = 0.6;
    colormap(jet); c = colorbar;
    c.Label.String = 'TT/FC Range Ratio';
    [~, top5] = maxk(range_ratio, 5);
    scatter(TT_CV(top5), FC_CV(top5), 50, 'rx', 'LineWidth', 1.5);
    xlabel('Taxiing Time CV'); ylabel('Fuel consumption CV');
    title('Scatter: CV Relationship'); grid on; box on;

    % ---- Subplot 2: Histograms of CVs ----
    subplot(1, 2, 2);
    hold on;
    histogram(TT_CV, 'Normalization','pdf', 'FaceAlpha', 0.6, 'FaceColor', [0.2 0.4 0.8]);
    histogram(FC_CV, 'Normalization','pdf', 'FaceAlpha', 0.6, 'FaceColor', [0.8 0.2 0.2]);
    legend('TT CV', 'FC CV', 'Location','best');
    xlabel('CV Value'); ylabel('PDF');
    title('Histogram of CV Distributions'); grid on; box on;

    % ===== 3. Add bottom-aligned statistics =====
    stats_text = sprintf(['\\fontsize{9}\\bfTT CV:\\color{blue}%.3f±%.3f\\color{black} • ' ...
                     'FC CV:\\color{red}%.3f±%.3f\\color{black} • ' ...
                     'Ratio>2:\\color{green}%d\\color{black}(%.1f%%)'], ...
    mean(TT_CV), std(TT_CV), mean(FC_CV), std(FC_CV), ...
    sum(range_ratio > 2), 100*sum(range_ratio > 2)/N);
    
    % Create properly positioned annotation
    annotation('textbox', [0.35 0.01 0.3 0.04], ...  % [x,y,width,height]
    'String', stats_text, ...
    'Interpreter', 'tex', ...
    'HorizontalAlignment', 'center', ...
    'VerticalAlignment', 'bottom', ...
    'EdgeColor', 'none', ...
    'BackgroundColor', [1 1 1 0.7], ...  % Semi-transparent white
    'Margin', 2, ...
    'FontSize', 8);
    
    % Alternative: Right-aligned annotation that won't overlap
    % annotation('textbox', [0.7 0.8 0.25 0.15], ...  % Positioned at top right
    %           'String', stats, ...
    %           'BackgroundColor', 'w', ...
    %           'EdgeColor', 'k', ...
    %           'FontSize', 8, ...
    %           'VerticalAlignment', 'top');

    % ===== 4. Edge Length Analysis (if provided) =====
    if exist('Edge_len','var') && ~isempty(Edge_len)
        fprintf('\n📐 Analyzing 3D relationships...\n');
        Edge_len = Edge_len(:);  % Ensure column
    
        % Recalculate correlations (optional)
        corr_tt = corr(Edge_len, TT_CV);
        corr_fc = corr(Edge_len, FC_CV);
        corr_ratio = corr(Edge_len, range_ratio);
        fprintf('  EdgeLen vs TT_CV:        %.3f\n', corr_tt);
        fprintf('  EdgeLen vs FC_CV:        %.3f\n', corr_fc);
        fprintf('  EdgeLen vs Range Ratio:  %.3f\n', corr_ratio);
    
        % ===== Create 3D scatter plots =====
        figure('Name','3D Scatter: Edge Length & Disturbances','NumberTitle','off', ...
               'Units','normalized','Position',[0.2 0.2 0.65 0.5]);
    
        % --- 1: TT_CV vs FC_CV vs Edge Length ---
        scatter3(Edge_len, TT_CV, FC_CV, 25, range_ratio, 'filled');
        xlabel('Edge Length'); ylabel('TT CV'); zlabel('FC CV');
        title('3D: TT CV vs FC CV vs Edge Length');
        colorbar; colormap(jet); grid on; box on;
        view(135, 30);
    end

end
