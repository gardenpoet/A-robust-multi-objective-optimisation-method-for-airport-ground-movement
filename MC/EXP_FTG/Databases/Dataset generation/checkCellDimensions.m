function result = checkCellDimensions(inputCell, inputCell2)
% CHECKCELLDIMENSIONS 检测cell数组中每个元素是否是1x3的cell
%   result = checkCellDimensions(inputCell) 返回与inputCell同大小的逻辑数组
%   其中result(i)为true表示inputCell{i}是1x3的cell

% 输入验证
if ~iscell(inputCell)
    error('输入必须是cell数组');
end

% 初始化结果数组
result = false(size(inputCell));

% 遍历检测每个元素
for i = 1:numel(inputCell)
    % 检查是否是cell且尺寸为1x3
    result(i) = iscell(inputCell{i}) && isequal(size(inputCell{i}), [1 3]);
    if result(i) == false
        disp(inputCell2{i})
    end
end
disp(size(inputCell));
disp(sum(result));
end
