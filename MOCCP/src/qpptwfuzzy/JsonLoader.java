
package qpptwfuzzy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;

public class JsonLoader {
    public static void main(String[] args) {
        // JSON 文件的路径
        String jsonFilePath = "DjavaMap.json";
        
        // 使用 Jackson 的 ObjectMapper 来读取 JSON 文件
        ObjectMapper objectMapper = new ObjectMapper();
        
        try {
            // 将 JSON 解析为 Java 的 HashMap
            HashMap<String, Object> javaMap = objectMapper.readValue(new File(jsonFilePath), HashMap.class);
            
            // 打印解析后的 HashMap
            System.out.println("Parsed HashMap: " + javaMap);
            // 利用 key 获取 value
            String key = "x1"; // 替换为实际的 key
            Object value = javaMap.get(key);
            Class arrclass1 = value.getClass();
            String arrType1 = arrclass1.getSimpleName();
            System.out.println(arrType1);
            // 如果有嵌套结构，可以递归处理
            if (value instanceof HashMap) {
                HashMap<String, Object> nestedMap = (HashMap<String, Object>) value;
                System.out.println("Nested Map: " + nestedMap.get("x264_267"));
                Class arrclass = nestedMap.get("x264_267").getClass();
                String arrType = arrclass.getSimpleName();
                System.out.println(arrType);
            }
            Object nestedMap = javaMap.get("nestedMap");
            if (nestedMap instanceof HashMap) {
                System.out.println("Nested Map: " + nestedMap);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}

