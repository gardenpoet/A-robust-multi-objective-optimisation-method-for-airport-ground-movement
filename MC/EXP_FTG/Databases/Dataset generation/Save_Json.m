% Recursive function to convert Java HashMap to MATLAB structure

% Convert javaMap to a structure
jsonStruct = struct();
keys = javaMap.keySet().toArray();

for i = 1:length(keys)
    key = string(keys(i));
    value = javaMap.get(key);
    
    % If value is a Java nested map, convert it to JSON recursively
    if isa(value, 'java.util.HashMap')
        value = convertJavaMapToStruct(value); % Define the recursive function
    end
    % Modify key if it's not a valid MATLAB field name
    if ~isvarname(key)
        key = matlab.lang.makeValidName(key); % Convert invalid key to valid field name
    end
    jsonStruct.(char(key)) = value; % Add key-value pair to structure
end

% Save as JSON
jsonStr = jsonencode(jsonStruct);
fileID = fopen('ARR2_aug5_javaMap.json', 'w');
fprintf(fileID, '%s', jsonStr);
fclose(fileID);