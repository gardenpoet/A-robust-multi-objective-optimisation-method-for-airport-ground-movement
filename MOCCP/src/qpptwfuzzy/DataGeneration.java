package qpptwfuzzy;
import java.io.*;
import java.util.*;

public class DataGeneration {
    public static void main(String[] args) {
        // 设置提取数据的系数，比如 0.5 表示提取一半的数据
        double samplingFactor = 0.5;

        // 随机提取数据
        List<String> sampledData = sampleData("DenseData_FromPublicForFuzzy/MANC_1day_1.0_GM.txt", samplingFactor);

        // 将提取的数据写入新文件
        writeDataToFile(sampledData, "DenseData_FromPublicForFuzzy/MANC_1day_0.5_GM.txt");
    }

    // 从文件中读取原始数据
    private static List<String> readDataFromFile(String filename) {
        List<String> data = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(filename))) {
            String line;
            while ((line = br.readLine()) != null) {
                data.add(line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return data;
    }

    // 随机提取数据
    private static List<String> sampleData(String filename, double samplingFactor) {
        List<String> sampledData = new ArrayList<>();
        Random rand = new Random();
        try {
			BufferedReader in = new BufferedReader(new FileReader(filename));
			
			int stage = -1; // stage 0=nodes,1=edges,2=aircraft
			int count = 0;
			String line;
			
			fileLoop:
			while ((line = in.readLine()) != null) {
				//System.out.println(line);
				boolean flag = false;
				if (line.startsWith("%SECTION%")) {
					if (line.contains("Nodes")) {
						stage = 0;
					} else if (line.contains("Edges")) {
						stage = 1;
					} else if (line.contains("Aircraft")) { // this is done elsewhere at the moment
						stage = 2;
					} else {
						stage = -1; // ignore other data
					}
				} else if (line.startsWith("%FIELDS%")) {
					String[] headings = line.split(";");
					for (int i = 0; i < headings.length; i++) {
					}
				} else if (line.startsWith("%DESCRIPTION%")) {
					/*do nothing?*/
				} else if (line.startsWith("%")) {
					/*do nothing?*/
				} else { // a data line
					
//					if ((stage == 2)&&(rand.nextDouble() < samplingFactor)) {
//						flag = true;
					if (stage == 2) {
						count++;
						flag = false;
					}
			}if (!flag) {
		        sampledData.add(line);
		    }
			if (count>0) {
				break;
			}
   }in.close();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}return sampledData;
    }

    // 将数据写入文件
    private static void writeDataToFile(List<String> data, String filename) {
        try (PrintWriter writer = new PrintWriter(filename)) {
            for (String entry : data) {
                writer.println(entry);
            }
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }
    }
}
