function cleaned_curve = clean_speed_curve(speed_curve)
    % Input: m x 2 matrix, where the first column represents time stamps
    % and the second column represents speeds.
    % Output: A cleaned matrix where, in case of non-increasing time stamps,
    %         the latter row is kept.
    
    % Initialize cleaned curve with the first row
    cleaned_curve = speed_curve(1, :);
    
    % Loop through the rest of the speed_curve
    for i = 2:size(speed_curve, 1)
        % If the current time stamp is greater than or equal to the previous one, keep it
        if speed_curve(i, 1) - speed_curve(i-1, 1) > 0.00249
            cleaned_curve = [cleaned_curve; speed_curve(i, :)];
        else
            % Replace the last kept row with the current row (keep the latter in non-increasing case)
            cleaned_curve(end, :) = speed_curve(i, :);
        end
    end
end
