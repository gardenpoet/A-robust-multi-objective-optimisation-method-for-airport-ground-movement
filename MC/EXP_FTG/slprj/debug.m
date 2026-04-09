keys = {};
for i = 1:length(aa)
    element = aa{i};
    if iscell(element) && isequal(size(element), [1, 3])
        continue
    else
        keys{end+1} = bb{i};
    end
end
% for j = 1:length(turn)          
%     element = turn{j};
%     if contains(element{1}, 'x142')
%         dd = 1;
%     end
% end