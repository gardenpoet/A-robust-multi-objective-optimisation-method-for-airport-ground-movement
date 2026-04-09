jsonText1 = fileread('C:/Users/exy064/Downloads/FtG 1/FtG/Inputs/Speedprofiles-MAN/segmentDict_DEP_withSP2.json');
% jsonText2 = fileread('C:/Users/exy064/Downloads/FtG 1/FtG/Inputs/Speedprofiles-MAN/segmentDict_DEP_withSP_0.0025.json');
data1 = jsondecode(jsonText1);
% data2 = jsondecode(jsonText2);
straight = {};
breakaway = {};
hold = {};
turn = {};
% Get field names
fields = fieldnames(data1);  % Get all field names of the structure 
% Loop through each field and print its value
for i = 1:length(fields) 
    fieldName = fields{i};
    fieldValue = data1.(fieldName);  % Access the data using dynamic field names
    index = 1;
    if iscell(fieldValue)
        segs = fieldValue{1};
        if length(segs) == 1
            seg = segs{1};
            indicator = seg{end};
            spro_sim = {fieldName, index, seg{end-1}};
            if strcmp(indicator, 'breakaway')
                breakaway{end+1} = spro_sim;
            elseif strcmp(indicator, 'hold')
                hold{end+1} = spro_sim;
            elseif strcmp(indicator, 'turn')
                turn{end+1} = spro_sim;
            elseif strcmp(indicator, 'straight')
                straight{end+1} = spro_sim;
            else
                dd = 1;
            end
        else
            spro_sims = {};
            lengths = cellfun(@numel, segs);
            [sortedLengths, indices] = sort(lengths); 
            sortedsegs = segs(indices);
            for j = 1:length(sortedsegs)-1
                seg1 = sortedsegs{j};
                if ~ischar(seg1{end})
                    continue
                end
                covered = false;
                for k = j+1:length(sortedsegs)
                    seg2 = sortedsegs{k};
                    if checkCellCoverage(seg2, seg1)
                        covered = true;
                    end
                    break
                end
                if ~covered
                    spro_sims{end+1} = {sortedsegs{j}{end}, fieldName, j, seg1{end-1}};
                end
            end
            indicator = sortedsegs{end}{end};
            spro_sims{end+1} = {indicator, fieldName, length(sortedsegs), sortedsegs{end}{end-1}};
            for m = 1:length(spro_sims)
                indicator = spro_sims{m}{1};
                spro_sim = spro_sims{m}(2:end);
                if strcmp(indicator, 'breakaway')
                    breakaway{end+1} = spro_sim;
                elseif strcmp(indicator, 'hold')
                    hold{end+1} = spro_sim;
                elseif strcmp(indicator, 'turn')
                    turn{end+1} = spro_sim;
                elseif strcmp(indicator, 'straight')
                    straight{end+1} = spro_sim;
                end
            end
        end
    end
end

% save('breakaway_dep_key2.mat', 'breakaway');
% save('hold_dep_key2.mat', 'hold');
% save('turn_dep_key2.mat', 'turn');
% save('straight_dep_key2.mat', 'straight');
       
                
