package misc;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import bak.pcj.list.DoubleArrayList;
import bak.pcj.list.DoubleList;
import SBUtils.ArrayTools;

public class AggregateSimOutput {

	/**
	 * this is written for two things:
	 * 1. get stdev in delays
	 * 2. get variation on min time adjusted for speed
	 */
	public static void main(String[] args) {
		String dataPath = "C:\\sb\\AirportOperations\\";
		String[] names = {"output_etcog_005.txt", "output_etcog_01.txt", "output_etcog_015.txt", "output_etcog_02.txt", "output_etcog_025.txt", "output_etcog_03.txt", "output_etcog_04.txt"};
		
		for (String name : names) {
			try {
				DoubleList variationsOnMinAdjustedForSpeed = new DoubleArrayList();
				double currentTotalVariationOnMinAdjustedForSpeed = 0;
				DoubleList variationsOnMin = new DoubleArrayList();
				double currentTotalVariationOnMin = 0;
				int acCount = 0;
				
				BufferedReader in = new BufferedReader(new FileReader(dataPath + name));
				
				String line;
				boolean started = false;
				boolean finished = false;
				while (!finished && (line = in.readLine()) != null) {
					if (line.startsWith("Simulation repeat number:0")) {
						started = true;
					} else if (started) {
						// finished?
						if (line.contains("-----------sim results:varied times------------")) {
							variationsOnMinAdjustedForSpeed.add(currentTotalVariationOnMinAdjustedForSpeed);
							variationsOnMin.add(currentTotalVariationOnMin);
							finished = true;
						} else if (line.startsWith("Simulation repeat number:")) {
							// skip header lines, and update data lists
							variationsOnMinAdjustedForSpeed.add(currentTotalVariationOnMinAdjustedForSpeed);
							variationsOnMin.add(currentTotalVariationOnMin);
							acCount = 0;
							currentTotalVariationOnMinAdjustedForSpeed = 0;
							currentTotalVariationOnMin = 0;
						} else {
							// read data
							// cols are:
							// ACID	speedCoeff	start	end	time	minTime	variationOnMin	routedTime	variationOnRouted	routedTimeAdjustedForSpeed	variationOnRTAdjustedForSpeed
							String[] cols = line.split("\t");
							double speedCoeff = Double.parseDouble(cols[1]);
							double time = Double.parseDouble(cols[4]);
							double minTime = Double.parseDouble(cols[5]);
							double minTimeAdjustedForSpeed = minTime * speedCoeff;
							double variationOnMinAdjustedForSpeed = time - minTimeAdjustedForSpeed;
							//double variationOnMin = time - minTime;
							double variationOnMin = Double.parseDouble(cols[6]);

							currentTotalVariationOnMinAdjustedForSpeed += variationOnMinAdjustedForSpeed;
							currentTotalVariationOnMin += variationOnMin;
							
							acCount++;
						}
					}
				}
				
				in.close();
				
				System.out.println(name + "\t" + ArrayTools.mean(variationsOnMinAdjustedForSpeed.toArray()) + "\t" + ArrayTools.std(variationsOnMinAdjustedForSpeed.toArray()) + "\t" + ArrayTools.mean(variationsOnMin.toArray()) + "\t" + ArrayTools.std(variationsOnMin.toArray()));
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
	}

}
