% MATLAB code to convert Map to Java HashMap

% Record_un_0.10_num_50.mat is a containers.Map object in MATLAB
keys = Record_augmented.keys(); % Get all keys
values = Record_augmented.values(); % Get all values

% Create a Java HashMap for the top level
javaMap = java.util.HashMap();

% Iterate over the top-level Map
for i = 1:length(keys)
    if i==1
        ddd = 1;
    end
    key = keys{i};
    nestedMap = values{i}; % Each value is itself a Map (containers.Map)
    
    % Convert key to a Java-compatible type
    if ischar(key)
        key = java.lang.String(key);
    end
    
    % Check if the value is a Map (nested Map in this case)
    if isa(nestedMap, 'containers.Map')
        % Convert the nested containers.Map to a Java HashMap recursively
        javaNestedMap = java.util.HashMap();
        nestedKeys = nestedMap.keys();
        nestedValues = nestedMap.values();
        
        % Iterate over the nested Map
        for j = 1:length(nestedKeys)
            nestedKey = nestedKeys{j};
            nestedValue = nestedValues{j};
            
            % Convert nested keys to Java-compatible types
            if ischar(nestedKey)
                nestedKey = java.lang.String(nestedKey);
            end
            
            % Check if the nestedValue is a numeric array
           if iscell(nestedValue) && isequal(size(nestedValue), [1, 3])
                % Convert numeric array to Java ArrayList
                javaArrayList = java.util.ArrayList();
                for k = 1:length(nestedValue)
                    val = nestedValue(k);
                    vall = val{1};
                    valll = java.lang.Double.valueOf(vall);
                    javaArrayList.add(valll);
                end
                nestedValue = javaArrayList; % Replace with Java ArrayList
                
            elseif isnumeric(nestedValue)
                % If it's a single numeric value
                javaArrayList = java.util.ArrayList();
                for k = 1:length(nestedValue)
                    val = nestedValue(k);
                    vall = val;
                    valll = java.lang.Double.valueOf(vall);
                    javaArrayList.add(valll);
                end
                nestedValue = javaArrayList; % Replace with Java ArrayList
            elseif ischar(nestedValue)
                % If it's a string
                nestedValue = java.lang.String(nestedValue);
            end
            
            % Add nested key-value pair to the nested Java HashMap
            javaNestedMap.put(nestedKey, nestedValue);
        end
        
        % Add the converted nested Java HashMap to the top-level Java Map
        javaMap.put(key, javaNestedMap);
        dd = 1 ;
    end
end

dd = 1;

% Now javaMap is a Java HashMap with nested HashMaps and ArrayLists