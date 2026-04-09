function isCovered = checkCellCoverage(cellLong, cellShort)
    % 步骤1: 截断两个 cell 的最后三个元素
    trimmedLong = cellLong(1:end-3);
    trimmedShort = cellShort(1:end-3);
    
    % 步骤2: 检查较短 cell 的每个元素是否在较长 cell 中存在
    isCovered = true;
    for i = 1:numel(trimmedShort)
        found = false;
        if ~isequal(trimmedShort{i}(1:6), trimmedLong{i}(1:6))
            found = true;
            break;
        end
    end
    if found
        isCovered = false;
        return;
end

