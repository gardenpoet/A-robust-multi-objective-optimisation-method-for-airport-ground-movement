function compare_parameter_distributions(pilotParams1, pilotParams2)
    % COMPARE_PARAMETER_DISTRIBUTIONS Visualizes parameter distributions
    % Inputs:
    %   pilotParams1: 50×3 matrix (un=0.1 case)
    %   pilotParams2: 50×3 matrix (un=0.3 case)
    
    % Extract parameters
    param_names = {'Delay', 'Gain1', 'Gain2'};
    
    % Create figure
    figure('Position', [100 100 1200 800], 'Name', 'Parameter Distribution Comparison');
    
    % Plot each parameter distribution
    for p = 1:3
        subplot(2,3,p); % First row for un=0.1
        
        % Plot un=0.1 distribution
        h1 = histogram(pilotParams1(:,p), 'Normalization', 'pdf', 'FaceColor', [0 0.447 0.741]);
        hold on;
        
        % Add theoretical distribution if available
        if p == 1 % Delay follows lognormal
            x = linspace(min(pilotParams1(:,1)), max(pilotParams1(:,1)), 100);
            mu = log(5.29);
            sigma = 0.2*(1+2*0.1);
            pdf = lognpdf(x, mu, sigma);
            h2 = plot(x, pdf, 'r-', 'LineWidth', 2);
        end
        title(sprintf('un=0.1: %s Distribution', param_names{p}));
        xlabel(param_names{p});
        ylabel('Probability Density');
        grid on;
        
        % Add optimized legend only for Delay plot
        if p == 1
            legend([h1, h2], {'Empirical', 'Theoretical'}, ...
                   'Location', 'northeast', 'FontSize', 9, 'Box', 'off');
        end
        
        subplot(2,3,p+3); % Second row for un=0.3
        
        % Plot un=0.3 distribution
        h3 = histogram(pilotParams2(:,p), 'Normalization', 'pdf', 'FaceColor', [0.85 0.325 0.098]);
        hold on;
        
        if p == 1 % Delay follows lognormal
            x = linspace(min(pilotParams2(:,1)), max(pilotParams2(:,1)), 100);
            sigma = 0.2*(1+2*0.3);
            pdf = lognpdf(x, mu, sigma);
            h4 = plot(x, pdf, 'b-', 'LineWidth', 2);
        end
        title(sprintf('un=0.3: %s Distribution', param_names{p}));
        xlabel(param_names{p});
        ylabel('Probability Density');
        grid on;
        
        % Add optimized legend only for Delay plot
        if p == 1
            legend([h3, h4], {'Empirical', 'Theoretical'}, ...
                   'Location', 'northeast', 'FontSize', 9, 'Box', 'off');
        end
    end
    
    % Add super title
    sgtitle('Comparison of Parameter Distributions for Different Uncertainty Levels', 'FontSize', 14);
    
    % Additional statistical comparison
    fprintf('\n=== Parameter Spread Comparison ===\n');
    fprintf('Parameter\t un=0.1 std\t un=0.3 std\t Ratio (0.3/0.1)\n');
    fprintf('------------------------------------------------\n');
    for p = 1:3
        std1 = std(pilotParams1(:,p));
        std2 = std(pilotParams2(:,p));
        fprintf('%s\t\t %.4f\t\t %.4f\t\t %.2f\n', ...
                param_names{p}, std1, std2, std2/std1);
    end
end