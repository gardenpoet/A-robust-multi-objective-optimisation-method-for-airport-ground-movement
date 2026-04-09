numFiles = 50;
uncertainty = 0.4;
allEdgeTimes = [];
edgeInfo = readmatrix('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/PHD Project/Impact of Pilot Behaviour Uncertainty/FtG 1/FtG/Inputs/Speedprofiles-MAN/MAN_extra_Rav_edgeIDs.txt');  

% Identify unique edges using the last two columns (assumed to be cols 2 and 3)
[~, uniqueIdx] = unique(edgeInfo(:, end-1:end), 'rows', 'stable');
edgeInfo_unique = edgeInfo(uniqueIdx, :);  % Optional: Keep unique edge info

for i = 1:numFiles
    scenarioIdx = i;
    filename = sprintf('MAN_extra_Rav_times_triangles_un_%.1f_sc_%d.txt', uncertainty, scenarioIdx);

    fid = fopen(filename, 'r');
    if fid == -1
        error('Cannot open file: %s', filename);
    end

    data = textscan(fid, '%f %f %f');
    fclose(fid);

    edgeTimes = data{1} * 60;  % Convert from minutes to seconds

    % Keep only times for unique edges
    edgeTimes_unique = edgeTimes(uniqueIdx);

    if isempty(allEdgeTimes)
        allEdgeTimes = zeros(length(edgeTimes_unique), numFiles);
    end

    allEdgeTimes(:, i) = edgeTimes_unique;
end

% Compute coefficient of variation (CV) for each unique edge
meanTimes = mean(allEdgeTimes, 2);
stdTimes = std(allEdgeTimes, 0, 2);
cv = stdTimes ./ meanTimes;

% Plot histogram of CV distribution
figure;
histogram(cv, 30);
xlabel('CV (Coefficient of Variation)');
ylabel('Number of Unique Edges');
title(sprintf('Distribution of Taxiing Time CV across Unique Edges (Uncertainty = %.1f)', uncertainty));
grid on;
