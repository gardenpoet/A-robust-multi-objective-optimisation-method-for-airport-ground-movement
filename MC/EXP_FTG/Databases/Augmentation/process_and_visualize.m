function [TT_selected, FC_selected] = process_and_visualize(TT_perturb, FC_perturb, Edge_len, num_groups_to_show)
% PROCESS_AND_VISUALIZE Main function to process and visualize taxi time and fuel consumption data
% Inputs:
%   TT_perturb - Matrix of taxi time perturbations (edges × scenarios)
%   FC_perturb - Matrix of fuel consumption perturbations (edges × scenarios)
%   Edge_len - Vector of edge lengths (in meters)
%   num_groups_to_show - Number of representative groups to select
% Outputs:
%   TT_selected, FC_selected - Selected representative groups

    % Calculate median centers for each edge
    TT_center = median(TT_perturb, 2);
    FC_center = median(FC_perturb, 2);
    
    % Select representative groups uniformly distributed in feature space
    selected_groups = select_uniform_groups(TT_center, FC_center, num_groups_to_show);
    
    % Visualize selection quality metrics
    visualize_selection_quality(TT_center, FC_center, selected_groups);
    
    % Extract selected groups' data
    TT_selected = TT_perturb(selected_groups, :);
    FC_selected = FC_perturb(selected_groups, :);
    
    % Create legend labels with edge length information
    edge_labels = arrayfun(@(i) sprintf('Edge %d (%.1fm)', selected_groups(i), Edge_len(selected_groups(i))), ...
        1:num_groups_to_show, 'UniformOutput', false);
    
    % Visualize final selected points without median points
    visualize_all_points(TT_selected, FC_selected, edge_labels, false);
    title(sprintf('Taxiing Time VS. Fuel Consumption'));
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
    origin_threshold = 0.3;  % ignore points with normalized dist < 0.1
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


function visualize_selection_quality(TT_center, FC_center, selected_groups)
% VISUALIZE_SELECTION_QUALITY Plots selection quality metrics

    figure('Position', [100 100 1200 500]);
    
    % Original distribution with selected groups highlighted
    subplot(1,2,1);
    scatter(TT_center, FC_center, 10, [0.7 0.7 0.7], 'filled');
    hold on;
    scatter(TT_center(selected_groups), FC_center(selected_groups), 40, 'r', 'filled');
    title(sprintf('Original edges (%d groups)\nSelected: %d', length(TT_center), length(selected_groups)));
    xlabel('Taxi Time'); ylabel('Fuel Consumption');
    legend('All groups', 'Selected groups', 'Location', 'northeast');
    
    % Nearest neighbor distance distribution
    subplot(1,2,2);
    [~, D] = knnsearch([TT_center(selected_groups), FC_center(selected_groups)], ...
                      [TT_center, FC_center], 'K', 1);
    histogram(D, 20);
    title('Nearest Neighbor Distance Distribution');
    xlabel('Distance to nearest selected group');
    ylabel('Frequency');
    grid on;
    
    % Add distance statistics
    annotation('textbox', [0.4 0.15 0.15 0.1], 'String', ...
              {sprintf('Mean distance: %.3f', mean(D)), ...
               sprintf('Std dev: %.3f', std(D))}, ...
              'BackgroundColor', 'w');
end

function visualize_all_points(TT_perturb, FC_perturb, edge_labels, show_centers)
% VISUALIZE_ALL_POINTS Enhanced visualization of edge performance metrics
%
%   Inputs:
%       TT_perturb: N×K matrix of taxi time perturbations (seconds)
%       FC_perturb: N×K matrix of fuel consumption perturbations (kg)
%       edge_labels: Cell array of edge labels (e.g., {'RWY-1 (250m)', ...})
%       show_centers: Boolean to display median centers

    [N, K] = size(TT_perturb);

    % Create figure
    fig = figure('Units', 'normalized', 'Position', [0.1 0.1 0.8 0.8], ...
                 'Color', 'w', 'Name', 'Edge Performance Analysis');
    ax = axes('Parent', fig);
    hold(ax, 'on');

    % Define 5 distinct colors (can customize this palette)
    color_palette = lines(5);  % lines is good for distinct colors

    % Define 4 distinguishable marker styles
    marker_styles = {'o', 's', 'd', '^'};  % circle, square, diamond, triangle

    % Plot settings
    marker_size = 40;
    center_size = 12;
    alpha_value = 0.7;
    line_width = 1.8;

    % Plot all edge points
    for i = 1:N
        color_idx = mod(i-1, length(color_palette)) + 1;
        marker_idx = mod(floor((i-1) / length(color_palette)), length(marker_styles)) + 1;

        % Main scatter plot
        scatter(ax, TT_perturb(i,:), FC_perturb(i,:), marker_size, ...
                'Marker', marker_styles{marker_idx}, ...
                'MarkerFaceColor', color_palette(color_idx,:), ...
                'MarkerEdgeColor', 'none', ...
                'MarkerFaceAlpha', alpha_value, ...
                'DisplayName', edge_labels{i});

        % Center markers (median)
        if show_centers
            center_TT = median(TT_perturb(i,:));
            center_FC = median(FC_perturb(i,:));
            plot(ax, center_TT, center_FC, ...
                 marker_styles{marker_idx}, ...
                 'MarkerSize', center_size, ...
                 'Color', color_palette(color_idx,:) * 0.6, ...
                 'MarkerFaceColor', color_palette(color_idx,:), ...
                 'LineWidth', line_width, ...
                 'HandleVisibility', 'off');
        end
    end

    % Professional axis formatting
    set(ax, 'FontName', 'Arial', 'FontSize', 12, ...
            'GridAlpha', 0.3, 'MinorGridAlpha', 0.1, ...
            'XMinorGrid', 'on', 'YMinorGrid', 'on');

    % Axis labels with units
    xlabel(ax, 'Taxi Time (s)', ...
           'FontWeight', 'bold', 'FontSize', 14);
    ylabel(ax, 'Fuel Consumption (kg)', ...
           'FontWeight', 'bold', 'FontSize', 14);

    % Dynamic title
    title(ax, {sprintf('Edge Performance Distribution (N=%d edges, K=%d scenarios)', N, K); ...
               'Color + Marker distinguish edge types'}, ...
          'FontSize', 15, 'FontWeight', 'normal');

    % Enhanced legend
    lg = legend(ax, 'Location', 'bestoutside', ...
                'FontSize', 10, 'Box', 'off', ...
                'NumColumns', 1);

    % Consistent axis limits
    buffer = 0.08;
    xlim(ax, [min(TT_perturb(:))*(1-buffer), max(TT_perturb(:))*(1+buffer)]);
    ylim(ax, [min(FC_perturb(:))*(1-buffer), max(FC_perturb(:))*(1+buffer)]);

    % Reference lines at origin (optional)
    plot(ax, [0 0], ylim, 'k--', 'LineWidth', 1, 'HandleVisibility', 'off');
    plot(ax, xlim, [0 0], 'k--', 'LineWidth', 1, 'HandleVisibility', 'off');

    hold(ax, 'off');
end

function visualize_representative_points(TT_perturb, FC_perturb, useMedian, points_per_group)
% VISUALIZE_REPRESENTATIVE_POINTS Visualizes selected representative points

    % Parameter handling
    if nargin < 3
        useMedian = false;
    end
    if nargin < 4
        points_per_group = 5;
    end
    [N, K] = size(TT_perturb);

    % Create figure with improved legend positioning
    figure('Units','normalized','Position',[0.1 0.1 1.2 0.8]);
    hold on;
    colors = lines(N);
    group_stats = struct();
    
    % Visualization parameters
    point_size = 8;
    line_alpha = 0.2;
    point_alpha = 0.5;
    
    % Process each group
    for i = 1:N
        % Select representative points using boxplot method
        [selected_idx, ~] = select_boxplot_points(TT_perturb(i,:), FC_perturb(i,:), points_per_group);
        TT = TT_perturb(i,selected_idx)';
        FC = FC_perturb(i,selected_idx)';
        
        % Plot connections and points
        plot(TT, FC, 'Color', [colors(i,:) line_alpha], 'LineWidth', 0.8);
        scatter(TT, FC, point_size, colors(i,:), 'filled', 'MarkerFaceAlpha', point_alpha);
        
        % Calculate perturbation metrics
        group_stats(i).TT_std = std(TT_perturb(i,:));
        group_stats(i).FC_std = std(FC_perturb(i,:));
        group_stats(i).TT_IQR = iqr(TT_perturb(i,:));
        group_stats(i).FC_IQR = iqr(FC_perturb(i,:));
        group_stats(i).RangeRatio = range(TT_perturb(i,:))/range(FC_perturb(i,:));
    end
    
    % Figure formatting
    xlabel('Taxi Time (s)'); 
    ylabel('Fuel Consumption (kg)');
    title('Representative Points with Group-wise Trends');
    grid on; 
    box on;
    
    % Add compact legend in best location
    legend(cellstr(num2str((1:N)')), 'Location', 'bestoutside', 'FontSize', 6);
end

function [selected_idx, stats] = select_boxplot_points(TT, FC, n_points)
% SELECT_BOXPLOT_POINTS Selects representative points using boxplot method

    % Calculate quartiles
    q = quantile(TT, [0.25 0.5 0.75]);
    iqr_val = q(3) - q(1);
    
    % Define target positions (lower whisker, Q1, median, Q3, upper whisker)
    targets = [max(min(TT), q(1)-0.5*iqr_val), ... % Lower bound
               q(1), ...                          % Q1
               q(2), ...                          % Median
               q(3), ...                          % Q3
               min(max(TT), q(3)+0.5*iqr_val)];   % Upper bound
    
    % Select nearest actual data points to targets
    selected_idx = [];
    for i = 1:min(n_points, length(targets))
        [~, idx] = min(abs(TT - targets(i)));
        selected_idx = unique([selected_idx, idx]);
    end
    
    % Supplement with farthest points if needed
    if length(selected_idx) < n_points
        remaining = setdiff(1:length(TT), selected_idx);
        if ~isempty(remaining)
            D = pdist2([TT(remaining)', FC(remaining)'], ...
                       [TT(selected_idx)', FC(selected_idx)']);
            min_dist = min(D, [], 2);
            [~, sort_idx] = sort(min_dist, 'descend');
            needed = min(n_points-length(selected_idx), length(remaining));
            selected_idx = [selected_idx, remaining(sort_idx(1:needed))];
        end
    end
    
    % Return statistics
    stats.quartiles = q;
    stats.iqr = iqr_val;
    stats.targets = targets;
end