package misc;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;

import org.apache.tools.ant.DirectoryScanner;

import SBUtils.ArrayTools;
import SBUtils.FileTools;

public class AggregateSimulatorDetails {
	public static void main(String[] args) {
		// take the _SimulatorDetail and SimulatorSummary files for various runs, and output a new allSummaries.txt
		// also aggregate numWaits, minLength and routeLengths for the new output
		String directory = "C:\\sb\\AirportOperations\\FuzzyExperiments\\MANFuzzyReruns\\";
		boolean crisp = true;
		String density = "1.3"; // "1.0"  "1.3"
		String detailFilePattern = "*1day_"+density+"*"+(crisp?"crisp":"fuzzy")+"*SimulatorDetail.txt";
		String summaryFilePattern = "*1day_"+density+"*"+(crisp?"crisp":"fuzzy")+"*SimulatorSummary.txt";
		String outputFile = "all-1day"+density+""+(crisp?"crisp":"fuzzy")+"-summary.txt";
		int numSims = 30; // hardcoded for simplicity
		
		String[] detailFiles = getFiles(directory, detailFilePattern, null);
		String[] summaryFiles = getFiles(directory, summaryFilePattern, null);
		
		if (detailFiles.length != summaryFiles.length) {
			System.err.println("File count mismatch!");
		}
		
		//SBUtils.FileTools.parseColumnIDString(idString, colNames)
		
		try {
			PrintStream out = new PrintStream(new FileOutputStream(directory + outputFile));
			// original was rpt	membershipUncertainty	SimtotalTaxiTimeMeasured	SimTotalVariationOnRoutedTime	SimTotalVariationOnMinimumTime	SimTotalVariationOnRoutedTimeAdjustedForSpeed	SimTotalVariationOnUnimpededTime	SimTotalDelayOverRoutedTime	SimTotalDelayOverMinimumTime	SimTotalDelayOverRoutedTimeAdjustedForSpeed	SimTotalDelayOverUnimpededTime	SimTotalSpeedupOverRoutedTime	SimTotalSpeedupOverMinimumTime	SimTotalSpeedupOverRoutedTimeAdjustedForSpeed	SimTotalSpeedupOverUnimpededTime	CountDelayedOverRouted	CountDelayOverRoutedMorethan10s	CountDelayedOverRoutedAdjustedForSpeed	CountDelayOverRoutedMorethan10sAdjustedForSpeed	CountDelayedOverUnimpeded	CountDelayOverUnimpededMorethan10s	CountSpedupOverRouted	CountSpedupOverRoutedAdjustedForSpeed	CountSpedupOverUnimpeded	CountACNotStarting	CountACNotCompleting	SimTotalWaits	Config
			out.println("rpt	membershipUncertainty	SimtotalTaxiTimeMeasured	SimTotalVariationOnRoutedTime	SimTotalVariationOnMinimumTime	SimTotalVariationOnRoutedTimeAdjustedForSpeed	SimTotalVariationOnUnimpededTime	SimTotalDelayOverRoutedTime	SimTotalDelayOverMinimumTime	SimTotalDelayOverRoutedTimeAdjustedForSpeed	SimTotalDelayOverUnimpededTime	SimTotalSpeedupOverRoutedTime	SimTotalSpeedupOverMinimumTime	SimTotalSpeedupOverRoutedTimeAdjustedForSpeed	SimTotalSpeedupOverUnimpededTime	CountDelayedOverRouted	CountDelayOverRoutedMorethan10s	CountDelayedOverRoutedAdjustedForSpeed	CountDelayOverRoutedMorethan10sAdjustedForSpeed	CountDelayedOverUnimpeded	CountDelayOverUnimpededMorethan10s	CountSpedupOverRouted	CountSpedupOverRoutedAdjustedForSpeed	CountSpedupOverUnimpeded	CountACNotStarting	CountACNotCompleting	simTotalWaits 	simCountAircraftWaiting	simTotalLength	simTotalMinLength	simTotalVariationOnLength	simCountAircraftLongerRoutes	Config	TrafficDensity");
			
			for (int fileNum = 0; fileNum < detailFiles.length; fileNum++) {
				BufferedReader inDetail = new BufferedReader(new FileReader(directory + detailFiles[fileNum]));
				BufferedReader inSummary = new BufferedReader(new FileReader(directory + summaryFiles[fileNum]));
			
				String[] headerDetail = inDetail.readLine().split("\t");
				String[] headerSummary = inSummary.readLine().split("\t");
				int[] colsNeededDetail = FileTools.parseColumnIDString("Sim,routeLength,minRouteLength,waitCount", headerDetail);
				int[] colsNeededSummary = FileTools.parseColumnIDString("rpt,SimTotalWaits", headerSummary);
				
				int[] simTotalNumWaits = new int[numSims];
				int[] simCountAircraftWaiting = new int[numSims];
				double[] simTotalLength = new double[numSims];
				double[] simTotalMinLength = new double[numSims];
				double[] simTotalVariationOnLength = new double[numSims];
				int[] simCountAircraftLongerRoutes = new int[numSims];
				
				String line;
				while ((line = inDetail.readLine()) != null) {
					String[] strCols = line.split("\t");
					
					int sim = Integer.parseInt(strCols[colsNeededDetail[0]]);
					double routeLength = Double.parseDouble(strCols[colsNeededDetail[1]]);
					double minRouteLength = Double.parseDouble(strCols[colsNeededDetail[2]]);
					int waitCount = Integer.parseInt(strCols[colsNeededDetail[3]]);
					
					simTotalNumWaits[sim] += waitCount; // how many waits/stops were there over all aircraft?
					simCountAircraftWaiting[sim] += (waitCount > 0) ? 1 : 0; // how many aircraft had to wait at all?
					simTotalLength[sim] += routeLength;
					simTotalMinLength[sim] += minRouteLength;
					simTotalVariationOnLength[sim] += (routeLength - minRouteLength);
					simCountAircraftLongerRoutes[sim] += (routeLength > minRouteLength ? 1 : 0);
				}
				
				inDetail.close();
				
				
				while ((line = inSummary.readLine()) != null) {
					String[] strCols = line.split("\t");
					int sim = Integer.parseInt(strCols[colsNeededSummary[0]]);
					
					// replace original bad value for waits with all the new data
					strCols[colsNeededSummary[1]] = simTotalNumWaits[sim] + "\t" + simCountAircraftWaiting[sim] + "\t" + simTotalLength[sim] + "\t" + simTotalMinLength[sim] + "\t" + simTotalVariationOnLength[sim] + "\t" + simCountAircraftLongerRoutes[sim];
					
					out.println(ArrayTools.toString(strCols, "\t") + "\t" + density);
				}
				
				inSummary.close();
			}
			
			out.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	
	
	private static String[] getFiles(String rootDir, String pattern, String[] excludes) {
		DirectoryScanner scanner = new DirectoryScanner();
		scanner.setIncludes(new String[]{pattern});
		scanner.setExcludes(excludes);
		// check folder exists before proceeding
		if (new File(rootDir).exists()) {
			scanner.setBasedir(rootDir);
			scanner.setCaseSensitive(false);
			scanner.scan();
			String[] files = scanner.getIncludedFiles();
			return files;
		} else {
			System.err.println("Problem scanning directory: " + rootDir);
			System.exit(1);
			return null;
		}
	}
}
