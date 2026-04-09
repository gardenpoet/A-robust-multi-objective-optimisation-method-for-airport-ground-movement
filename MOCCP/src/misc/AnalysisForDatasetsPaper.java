package misc;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import uk.me.jstott.jcoord.LatLng;
import SBUtils.ArrayTools;
import SBUtils.Maths;
import autotaxiways.AutoTaxiways;
import autotaxiways.GroundMovementWriter;
import autotaxiways.GroundMovementWriter.Aircraft.Type;
import autotaxiways.GroundMovementWriter.Edge;
import autotaxiways.GroundMovementWriter.Node;
import bak.pcj.list.DoubleArrayList;
import bak.pcj.list.DoubleList;
import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.KmlFactory;
import de.micromata.opengis.kml.v_2_2_0.LineString;
import de.micromata.opengis.kml.v_2_2_0.Style;

public class AnalysisForDatasetsPaper {
	private static boolean debug = false;
	private static boolean writeKML = false;
	
	// constants for detecting straights/turns
//	private static final double ST_WINDOWLENGTH_M = 75;
//	private static final double ST_ENDLENGTH_M = 75;
//	private static final double ST_MAX_ANGLE_DEG = 45;
	private static final double ST_WINDOWLENGTH_M = 100;
	private static final double ST_ENDLENGTH_M = 100;
	private static final double ST_MAX_ANGLE_DEG = 30;
	
	private static final double IGNORE_SPEEDS_OVER = 50;//Double.POSITIVE_INFINITY;
	
	public static void main(String[] args) {
		// inputs:
		boolean countingRWCrossingsMAN = false;
		boolean countingRWCrossingsZUR = false;
		boolean rawFileHasHeader = true;
		boolean cleanedFileHasHeader = true;
		//String inTimesFile = "C:\\sb\\AirportOperations\\SnappedMAN\\MAN_GM_Snapped_EdgeTaxiTimes.txt";
		
		// MAN
		countingRWCrossingsMAN = true;
		// String gmFile = "C:\\sb\\AirportOperations\\SnappedMAN\\MAN_GM_SnappedwithFlights.txt";
		String rawFile = "I:\\Data\\ManchesterAirport\\Processed\\FR24-MAN-20131105_090000-20131112_085900-00000001.txt";
		String cleanedFile = "I:\\Data\\ManchesterAirport\\Processed\\FR24-MAN-20131105_090000-20131112_085900-00000001_cleaned.txt";
		String kMLFile = "I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedSnapped.kml";
		String gmFile = "I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedwithFlights.txt";
		String inTimesFile = "I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_Snapped_EdgeTaxiTimes.txt";
		String outTimesFile = "MAN_StraightsAndTurnsTimes.txt";
		
//		// EDI
//		String rawFile = "I:\\Data\\EDI\\FR24-EDI-20140627_000000-20140718_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\EDI\\Processed\\FR24-EDI-20140627_000000-20140718_000000-00000001_cleaned.txt";
//		String kMLFile = "I:\\Data\\EDI\\Processed\\EDI_20140627-20140718_Snapped.kml";
//		String gmFile = "I:\\Data\\EDI\\Processed\\EDI_20140627-20140718_withFlights.txt";
//		String inTimesFile = "I:\\Data\\EDI\\Processed\\EDI_20140627-20140718_EdgeTaxiTimes.txt";
//		String outTimesFile = "EDI_StraightsAndTurnsTimes.txt";
		
//		// MEL
//		String rawFile = "I:\\Data\\MEL\\FR24-MEL-20150127_000000-20150211_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\MEL\\FR24-MEL-20150127_000000-20150211_000000-00000001_cleaned.txt";
//		String kMLFile = "I:\\Data\\MEL\\MEL_20150127-20140210_Snapped.kml";
//		String gmFile = "I:\\Data\\MEL\\MEL_20150127-20140210_withFlights.txt";
//		String inTimesFile = "I:\\Data\\MEL\\MEL_20150127-20140210_EdgeTaxiTimes.txt";
//		String outTimesFile = "MEL_StraightsAndTurnsTimes.txt";

//		// STR
//		String rawFile = "I:\\Data\\STR\\FR24-STR-20140714_000000-20140804_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\STR\\FR24-STR-20140714_000000-20140804_000000-00000001_cleaned.txt";
//		String kMLFile = "I:\\Data\\STR\\STR_20140714-20140804_Snapped.kml";
//		String gmFile = "I:\\Data\\STR\\STR_20140714-20140804_withFlights.txt";
//		String inTimesFile = "I:\\Data\\STR\\STR_20140714-20140804_EdgeTaxiTimes.txt";
//		String outTimesFile = "STR_StraightsAndTurnsTimes.txt";

//		// SVO
//		String rawFile = "I:\\Data\\SVO\\FR24-SVO-20140714_000000-20140804_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\SVO\\FR24withHeader_cleaned.txt";
//		String kMLFile = null;//"I:\\Data\\SVO\\STR_20140714-20140804_Snapped.kml";
//		String gmFile = "I:\\Data\\SVO\\SVO_20140714-20140804_withFlights.txt";
//		String inTimesFile = "I:\\Data\\SVO\\SVO_20140714-20140804_EdgeTaxiTimes.txt";
//		String outTimesFile = "SVO_StraightsAndTurnsTimes.txt";
		
		// ZRH
//		countingRWCrossingsZUR = true;
//		String kMLFile = "I:\\Data\\ZRH\\ZRH_GM_2014092420000-2014102000_Snapped.kml";
//		String gmFile = "I:\\Data\\ZRH\\ZRH_GM_2014092420000-2014102000_withFlights.txt";
//		String inTimesFile = "I:\\Data\\ZRH\\ZRH_GM_2014092420000-2014102000_EdgeTaxiTimes.txt";
//		String outTimesFile = "ZRH_StraightsAndTurnsTimes.txt";
//		String rawFile = "I:\\Data\\ZRH\\FR24-ZRH-20140925_000000-20141016_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\ZRH\\FR24-ZRH-20140925_000000-20141016_000000-00000001_cleaned.txt";
//		String kMLFile = "I:\\Data\\ZRH\\ZRH_GM_2014092420000-2014102000_Snapped.kml";
//		String gmFile = "I:\\Data\\ZRH\\ZRH_GM_2014092420000-2014102000_withFlights.txt";
//		String inTimesFile = "I:\\Data\\ZRH\\ZRH_GM_2014092420000-2014102000_EdgeTaxiTimes.txt";
//		String outTimesFile = "ZRH_StraightsAndTurnsTimes.txt";

//		// ZRH: using this one in paper
//		String rawFile = "I:\\Data\\ZRH\\FR24-ZRH-20140824_000000-20140926_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\ZRH\\FR24-ZRH-20140824_000000-20140926_000000-00000001_cleaned.txt";
//		String kMLFile = "I:\\Data\\ZRH\\ZRH_20140824-20140925_Snapped.kml";
//		String gmFile = "I:\\Data\\ZRH\\ZRH_20140824-20140925_withFlights.txt";
//		String inTimesFile = "I:\\Data\\ZRH\\ZRH_20140824-20140925_EdgeTaxiTimes.txt";
//		String outTimesFile = "ZRH_StraightsAndTurnsTimes.txt";

		// ZRH: using this one in paper
//		String rawFile = "I:\\Data\\MEL\\FR24-MEL-20150127_000000-20150211_000000-00000001.txt";
//		String cleanedFile = "I:\\Data\\MEL\\FR24-MEL-20150127_000000-20150211_000000-00000001_cleaned.txt";
//		String kMLFile = "I:\\Data\\MEL\\MEL_20150127-20140210_Snapped.kml";
//		String gmFile = "I:\\Data\\MEL\\MEL_20150127-20140210_withFlights.txt";
//		String inTimesFile = "I:\\Data\\MEL\\MEL_20150127-20140210_EdgeTaxiTimes.txt";
//		String outTimesFile = "MEL_StraightsAndTurnsTimes.txt";

		// CGN
//		String rawFile = "C:\\sb\\AirportOperations\\CGN\\FR24-CGN-20140523_000000-20140913_000000-00000001.txt";
//		String cleanedFile = "C:\\sb\\AirportOperations\\CGN\\FR24-CGN-20140523_000000-20140913_000000-00000001_cleaned.txt";
//		String kMLFile = "C:\\sb\\AirportOperations\\CGN\\CGN_Snapped.kml";
////		String gmFile = "I:\\Data\\CGN\\CGN_GM_2014052221-2014080321_withFlights.txt";
////		String inTimesFile = "I:\\Data\\CGN\\CGN_GM_2014052221-2014080321_EdgeTaxiTimes.txt";
//		String outTimesFile = "CGN_StraightsAndTurnsTimes.txt";
//		String gmFile = "C:\\sb\\AirportOperations\\CGN\\CGN_withFlights.txt";
//		String inTimesFile = "C:\\sb\\AirportOperations\\CGN\\CGN_EdgeTaxiTimes.txt";
		
		
		
		// count aircraft at each stage
		// number in raw data
		// 1767
		
		// number in cleaned data (how many dropped)
		// 1760 (so 7 dropped - which ones)
		// open file, look for missing ids
		int countRaw = 0;
		int countPostCleaning = 0;
		int countWithFlightNumber = 0;
		try {
			BufferedReader inCleaned = new BufferedReader(new FileReader(cleanedFile));
			BufferedReader inRaw = new BufferedReader(new FileReader(rawFile));
			
			if (rawFileHasHeader) {
				inRaw.readLine();
			}
			if (cleanedFileHasHeader) {
				inCleaned.readLine();
			}
			
			String lineRaw, lineCleaned;
			while ((lineCleaned = inCleaned.readLine()) != null) {
				countPostCleaning++;
				countRaw++;
				while (((lineRaw = inRaw.readLine()) != null) && (!lineRaw.split("\t")[0].equals(lineCleaned.split("\t")[0]))) {
					countRaw++;
					//System.out.println(lineRaw);
				}
				
				// get the second column - it has the flight number
				//System.out.println(lineCleaned);
				String s = lineCleaned.substring(lineCleaned.indexOf("\t") + 1);
				s = s.substring(0, s.indexOf("\t"));
				if (!(s.equals("null") || s.isEmpty() || s.contains("FLIGHT"))) {
					//System.out.println("|"+s+"|");
					countWithFlightNumber++;
				}
			}

			System.out.println("Raw:" + countRaw);
			System.out.println("After cleaning:" + countPostCleaning + "(" + (countPostCleaning-countRaw) + ")");
			System.out.println("Count with flight number:" + countWithFlightNumber);
			
			inRaw.close();
			inCleaned.close();
		} catch (IOException e) {e.printStackTrace();}
		
		// number in snapped data (how many added, how many dropped)
		if (kMLFile != null) {
			try {
				int countSnapped = 0;
				int countSnappedPostSplit = 0;
				int countOriginal = 0;
				int countAll = 0;
				int countSplitStage1 = 0; // additional tracks due to split at stage 1 (loading)
				int countSplitStage2 = 0; // additional tracks due to split at stage 2 (post processing after snaps)
				BufferedReader inKML = new BufferedReader(new FileReader(kMLFile));
				String line;
				while ((line = inKML.readLine()) != null) {
					if (line.contains("name")) {
						// strip leading whitespace and <name>
						line = line.replaceFirst("\\s+<name>", "");
						
						// split on tabs
						String[] s = line.split("\t");
						
						if (s[0].startsWith("FP")) {
							countAll++;
							if (s[0].matches(".*-[1-9]$")) { // only count 1-9 as additions
								countSplitStage1++;
							} else { // anything that's unsplit, or is first in a split set, is an original track
								countOriginal++;
							}
						} else if (s[0].startsWith("Snapped")) {
							if (!line.startsWith("SnappedA")) { // only count snapped tracks B onwards as additions
								countSplitStage2++;
							} else {
								countSnapped++;
							}
							countSnappedPostSplit++;
						}
					}
				} // end of loop over file
	
				System.out.println("Original (minus <10 point tracks):" + countOriginal + " (" + (countOriginal-countPostCleaning) + ")");
				System.out.println("SplitStage1:" + countSplitStage1);
				System.out.println("SplitStage2:" + countSplitStage2);
				System.out.println("Attempted to snap:" + countAll);
				System.out.println("SnappedPreSplit:" + countSnapped);
				System.out.println("SnappedPostSplit:" + countSnappedPostSplit + "(+" + (countSnappedPostSplit-countSnapped) + ")");
				
				inKML.close();
			} catch (IOException e) {e.printStackTrace();}
		} // end of check for kml file
		
		// taxi times
		System.out.println("=========== taxi times ===============");
		GroundMovementWriter gmw = new GroundMovementWriter(gmFile);

		DoubleList totalDistanceArrivals = new DoubleArrayList();
		DoubleList totalDistanceDepartures = new DoubleArrayList();
		DoubleList totalDistanceOthers = new DoubleArrayList();
		DoubleList totalTimeArrivals = new DoubleArrayList();
		DoubleList totalTimeDepartures = new DoubleArrayList();
		DoubleList totalTimeOthers = new DoubleArrayList();
		
//		for (GroundMovementWriter.Aircraft a : gmw.getAircraft()) {
//			
//			if ((gmw.getNodeWithID(a.getStartNode()).getSpecification() == Specification.gate) && (gmw.getNodeWithID(a.getEndNode()).getSpecification() == Specification.gate)) {
//				
//			} else {
//				System.out.println(a.getSeqNo() + "\t" + ((a.getEndTime()[1] - a.getStartTime()[1])) / (60*1000.0));
//			}
//		}
		
		for (GroundMovementWriter.Aircraft a : gmw.getAircraft()) {
			double distance = 0;
			for (int i : a.getRouteIDs()) {
				GroundMovementWriter.Route r = gmw.getRoute(i);
				for (int eid : r.getPath()) {
					GroundMovementWriter.Edge e = gmw.getEdgeWithID(eid);
					distance += e.getLength(); 
				}
			}
			double time = a.getEndTime()[1] - a.getStartTime()[1];
			if (a.getType() == Type.arrival) {
				totalDistanceArrivals.add(distance);
				totalTimeArrivals.add(time);
			} else if (a.getType() == Type.departure) {
				totalDistanceDepartures.add(distance);
				totalTimeDepartures.add(time);
			} else {
				totalDistanceOthers.add(distance);
				totalTimeOthers.add(time);
			}
		}
		System.out.println("Avg time deps:" + (ArrayTools.mean(totalTimeDepartures.toArray()) / 1000.0));
		System.out.println("Avg time arrs:" + (ArrayTools.mean(totalTimeArrivals.toArray()) / 1000.0));
		System.out.println("Avg time arrs:" + (ArrayTools.mean(totalTimeOthers.toArray()) / 1000.0));
		System.out.println("Avg distance deps:" + ArrayTools.mean(totalDistanceDepartures.toArray()));
		System.out.println("Avg distance arrs:" + ArrayTools.mean(totalDistanceArrivals.toArray()));
		System.out.println("Avg distance arrs:" + ArrayTools.mean(totalDistanceOthers.toArray()));
		double totalDep = 0;
		double totalArr = 0;
		double totalOth = 0;
		for (int i = 0; i < totalDistanceDepartures.size(); i++) {
			totalDep += (1000 * totalDistanceDepartures.get(i) / totalTimeDepartures.get(i));
		}
		for (int i = 0; i < totalDistanceArrivals.size(); i++) {
			totalArr += (1000 * totalDistanceArrivals.get(i) / totalTimeArrivals.get(i));
		}
		for (int i = 0; i < totalDistanceOthers.size(); i++) {
			totalOth += (1000 * totalDistanceOthers.get(i) / totalTimeOthers.get(i));
		}
		
		System.out.println("Avg spd deps:" + (totalDep / totalDistanceDepartures.size()));
		System.out.println("Avg spd arrs:" + (totalArr / totalDistanceArrivals.size()));
		System.out.println("Avg spd others:" + (totalOth / totalDistanceOthers.size()));
		System.out.println("=========== end of taxi times ===============");
		
		List<String> allStraights = new ArrayList<>();
		List<String> allTurns = new ArrayList<>();
		
		// now, taxi speeds on edges
		// follow route, looking at angle turned over last n metres
		// if angle turned is less the A count as a straight
		// if angle turned is more than A, count as a curve
		// report average over straights and average over curves
		// for now, a curve is any sequence of edges where we turn more than 45deg in 200m or equiv
		try {
			// first read edge angles - unused - now calc directly from GM file
//			BufferedReader inAngles = new BufferedReader(new FileReader("ZRH_EdgeAngles.txt"));
//			Map<String,Double> edgeAngles = new TreeMap<String,Double>(); // keys are edge1;edge2
//			inAngles.readLine(); // skip header
//			String line;
//			while ((line = inAngles.readLine()) != null) {
//				String[] cols = line.split(";");
//				edgeAngles.put(cols[1] + ";" + cols[2], Double.parseDouble(cols[7]));
//			}
//			inAngles.close();
			
			// now parse routes
			BufferedReader inTimes = new BufferedReader(new FileReader(inTimesFile));
			PrintStream outTimes = new PrintStream(new FileOutputStream(outTimesFile));
			double totalDistance = 0;
			double totalTime = 0;
			double totalDistanceStraights = 0;
			double totalTimeStraights = 0;
			double totalDistanceTurns = 0;
			double totalTimeTurns = 0;
			double totalSpeedStraights = 0;
			double totalSpeedTurns = 0;
			List<Double> allSpeedsStraights = new ArrayList<Double>();
			List<Double> allSpeedsTurns = new ArrayList<Double>();
			int countStraights = 0;
			int countTurns = 0;
			int countAllIncluded = 0;
			
			double distanceStraightsThisAircraft = 0;
			double distanceTurnsThisAircraft = 0;
			double timeStraightsThisAircraft = 0;
			double timeTurnsThisAircraft = 0;
			
			int countEdgesIgnoredDueToSpeed = 0;
			int countEdgesIgnoredDueToBadTime = 0;
			int countEdgesIncluded = 0;
			
			// for MAN analysis
			// node 74-185
			// node 47-91
			// node 48-60
			// node 53-52
			// node 51-52
			long timeThisAircraftLeftNode74 = 0;
			long timeThisAircraftLeftNode85 = 0;
			long timeThisAircraftLeftNode47 = 0;
			long timeThisAircraftLeftNode91 = 0;
			long timeThisAircraftLeftNode48 = 0;
			long timeThisAircraftLeftNode60 = 0;
			long timeThisAircraftLeftNode53 = 0;
			long timeThisAircraftLeftNode51 = 0;
			long timeThisAircraftLeftNode52 = 0;
			DoubleList totalTime74To85 = new DoubleArrayList();
			DoubleList totalTime85To74 = new DoubleArrayList();
			DoubleList totalTime47To91 = new DoubleArrayList();
			DoubleList totalTime91To47 = new DoubleArrayList();
			DoubleList totalTime48To60 = new DoubleArrayList();
			DoubleList totalTime60To48 = new DoubleArrayList();
			DoubleList totalTime53To52 = new DoubleArrayList();
			DoubleList totalTime52To53 = new DoubleArrayList();
			DoubleList totalTime51To52 = new DoubleArrayList();
			DoubleList totalTime52To51 = new DoubleArrayList();
			
			// for ZRH analysis
			// node 352-39 - south across runway, west crossing
			// node 355-356 - south across runway, east crossing
			long timeThisAircraftLeftNode352 = 0;
			long timeThisAircraftLeftNode39 = 0;
			long timeThisAircraftLeftNode355 = 0;
			long timeThisAircraftLeftNode356 = 0;
			DoubleList totalTime352To39 = new DoubleArrayList();
			DoubleList totalTime39To352 = new DoubleArrayList();
			DoubleList totalTime355To356 = new DoubleArrayList();
			DoubleList totalTime356To355 = new DoubleArrayList();
						
			List<EdgeDetails> currentACRoute = new ArrayList<EdgeDetails>();
			List<EdgeDetails> currentRun = new ArrayList<EdgeDetails>();
			List<List<EdgeDetails>> currentACstraights = new ArrayList<List<EdgeDetails>>();
			List<List<EdgeDetails>> currentACturns = new ArrayList<List<EdgeDetails>>();

			String prevAircraftID = ""; // essentially a unique ID for the route
			boolean pastFirst = false;
			int counter = 0; // how many have we written to KML? this makes sure we don't write out all ACs
			inTimes.readLine(); // skip header
			String line2;
			boolean done = false; // do this so we get the last line too
			fileLoop:
			while (!done) {
				boolean localDebug = false;
				EdgeDetails ed = null;
				String aircraftID = null;
				String[] cols = null;
				
				// try to read an edge
				line2 = inTimes.readLine();

				if (line2 == null) {
					done = true;
				} else {
					cols = line2.split("\t");
					
					// create new edge details, if we have time data
					double time = Double.parseDouble(cols[9]);
					if (!Double.isNaN(time) && (time > 0)) {
						int edgeID = Integer.parseInt(cols[5]);
						double length = Double.parseDouble(cols[8]);
						
						// check it's not a silly speed. if it is, then skip this edge
						boolean ignored = false;
						if (length / time > IGNORE_SPEEDS_OVER) {
							countEdgesIgnoredDueToSpeed++;
							//continue fileLoop;
							ignored = true;
						}
						
						double angle;
						if (currentRun.isEmpty()) {
							angle = 0;
						} else {
							angle = angle(gmw, currentRun.get(currentRun.size() - 1).edgeID, edgeID);//edgeAngles.get(currentRun.get(currentRun.size() - 1).edgeID + ";" + edgeID);
						}
						
						ed = new EdgeDetails(edgeID, length, time, angle, ignored);
						//System.out.println(length + "\t" + time);
						if (!ignored) {
							countEdgesIncluded++;
							totalDistance += length;
							totalTime += time;
						}
					} else {
						countEdgesIgnoredDueToBadTime++;
						continue fileLoop; // try next edge instead (currently this implies skipping the last route. so be it.)
					}
					
					aircraftID = cols[0];
					localDebug = (aircraftID.equals("6"));
				}
				
				// either at end of an aircraft's route, or if adding a new edge causes route to change from being a curve to a straight, chop up as appropriate and add to totals for straights/curves
				if ((line2 == null) || !prevAircraftID.equals(aircraftID)) { // first: at end of an aircraft's route (either no more lines to read, or current AC ID is different to previous one)
					if (subRoutesAreStraight(currentRun)) {
						for(EdgeDetails ed2 : currentRun) {
							if (!ed2.ignored) {
								printOutTime(outTimes, ed2, prevAircraftID, true); // print previous AC's id, as that's the one that's just finished
								totalDistanceStraights += ed2.length;
								totalTimeStraights += ed2.time;
								distanceStraightsThisAircraft += ed2.length;
								timeStraightsThisAircraft += ed2.time;
								countStraights++;
								countAllIncluded++;
							}
						}
						currentACstraights.add(currentRun);
					} else {
						for(EdgeDetails ed2 : currentRun) {
							if (!ed2.ignored) {
								printOutTime(outTimes, ed2, prevAircraftID, false);
								totalDistanceTurns += ed2.length;
								totalTimeTurns += ed2.time;
								distanceTurnsThisAircraft += ed2.length;
								timeTurnsThisAircraft += ed2.time;
								countTurns++;
								countAllIncluded++;
							}
						}
						currentACturns.add(currentRun);
					}
					
					if (!currentACRoute.isEmpty() && (counter++ < 10)) {
						if (writeKML) debugRouteToKML("StraightsAndTurnsFor" + prevAircraftID + "-" + ST_MAX_ANGLE_DEG, gmw, currentACRoute, currentACstraights, currentACturns);
						//if (debug) System.out.println("Straights:" + (totalSpeedStraights / countStraights));
						//if (debug) System.out.println("Turns:" + (totalSpeedTurns / countTurns));
						//if (debug) System.out.println("Distances: " + totalDistanceStraights + " str, " + totalDistanceTurns + " turns");
						
						//if (counter == 4) System.exit(0);
					}
					
					
					//currentRun.clear();
					currentRun = new ArrayList<EdgeDetails>();
					currentRun.add(ed);
					currentACRoute.clear();
					currentACRoute.add(ed);
					if (pastFirst) { // don't output if we've yet to process an AC
						System.out.println(prevAircraftID + "\t" + distanceStraightsThisAircraft + "\t" + timeStraightsThisAircraft + "\t" + distanceTurnsThisAircraft + "\t" + timeTurnsThisAircraft + "\t" + (distanceStraightsThisAircraft/timeStraightsThisAircraft) + "\t" + (distanceTurnsThisAircraft/timeTurnsThisAircraft));
					} else {
						pastFirst = true;
					}
					distanceTurnsThisAircraft = 0;
					timeTurnsThisAircraft = 0;
					distanceStraightsThisAircraft = 0;
					timeStraightsThisAircraft = 0;
					
					// MAN
					timeThisAircraftLeftNode74 = 0;
					timeThisAircraftLeftNode85 = 0;
					timeThisAircraftLeftNode47 = 0;
					timeThisAircraftLeftNode91 = 0;
					timeThisAircraftLeftNode48 = 0;
					timeThisAircraftLeftNode60 = 0;
					timeThisAircraftLeftNode53 = 0;
					timeThisAircraftLeftNode51 = 0;
					timeThisAircraftLeftNode52 = 0;
					
					// ZRH
					timeThisAircraftLeftNode352 = 0;
					timeThisAircraftLeftNode39 = 0;
					timeThisAircraftLeftNode355 = 0;
					timeThisAircraftLeftNode356 = 0;
					
					currentACstraights.clear();
					currentACturns.clear();
					
					prevAircraftID = aircraftID;
				} else { // we're still on the same aircraft as last iteration; adding new edge might cause route to change: see if it does, and split if needed
					if (localDebug) System.out.println("Adding edge " + ed);
					currentRun.add(ed);
					Integer division = windowPointToDivideRoute(currentRun, localDebug);
					if (localDebug) System.out.println("A:" + division);
					if (division != null) {
						if (subRoutesAreStraight(currentRun.subList(0, division))) {
							for(EdgeDetails ed2 : currentRun.subList(0, division)) {
								if (!ed2.ignored) {
									printOutTime(outTimes, ed2, aircraftID, true);
									totalDistanceStraights += ed2.length;
									totalTimeStraights += ed2.time;
									totalSpeedStraights += (ed2.length / ed2.time);
									allSpeedsStraights.add(ed2.length / ed2.time);
									distanceStraightsThisAircraft += ed2.length;
									timeStraightsThisAircraft += ed2.time;
									countStraights++;
									countAllIncluded++;
								}
							}
							currentACstraights.add(new ArrayList<EdgeDetails>(currentRun.subList(0, division)));
						} else {
							for(EdgeDetails ed2 : currentRun.subList(0, division)) {
								if (!ed2.ignored) {
									printOutTime(outTimes, ed2, aircraftID, false);
									totalDistanceTurns += ed2.length;
									totalTimeTurns += ed2.time;
									totalSpeedTurns += (ed2.length / ed2.time);
									allSpeedsTurns.add(ed2.length / ed2.time);
									distanceTurnsThisAircraft += ed2.length;
									timeTurnsThisAircraft += ed2.time;
									countTurns++;
									countAllIncluded++;
								}
							}
							currentACturns.add(new ArrayList<EdgeDetails>(currentRun.subList(0, division)));
						}
						
						// now remove the necessary part of current run
						for (int i = 0; i < division; i++) {
							currentRun.remove(0);
						}
					}
					
					currentACRoute.add(ed);
					
					if (countingRWCrossingsMAN) {
						// is this edge (all south-east across runway) 
						// node 74-185
						// node 47-91
						// node 48-60
						// node 53-52
						// node 51-52
						// col 10 is edgeInTime, 11 is edgeOutTime,  12 is startNode, 13 is endNode
						int startNode = Integer.parseInt(cols[12]);
						int endNode = Integer.parseInt(cols[13]);
						if (startNode == 74) {
							timeThisAircraftLeftNode74 = Long.parseLong(cols[10]);
						} else if (startNode == 85) {
							timeThisAircraftLeftNode85 = Long.parseLong(cols[10]);
						} else if (startNode == 47) {
							timeThisAircraftLeftNode47 = Long.parseLong(cols[10]);
						} else if (startNode == 91) {
							timeThisAircraftLeftNode91 = Long.parseLong(cols[10]);
						} else if (startNode == 48) {
							timeThisAircraftLeftNode48 = Long.parseLong(cols[10]);
						} else if (startNode == 60) {
							timeThisAircraftLeftNode60 = Long.parseLong(cols[10]);
						} else if (startNode == 53) {
							timeThisAircraftLeftNode53 = Long.parseLong(cols[10]);
						} else if (startNode == 51) {
							timeThisAircraftLeftNode51 = Long.parseLong(cols[10]);
						} else if (startNode == 52) {
							timeThisAircraftLeftNode52 = Long.parseLong(cols[10]);
						}
						if (endNode == 74) {
							timeThisAircraftLeftNode74 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode85 > 0) {
								totalTime85To74.add(timeThisAircraftLeftNode74 - timeThisAircraftLeftNode85);
							}
						} else if (endNode == 85) {
							timeThisAircraftLeftNode85 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode74 > 0) {
								totalTime74To85.add(timeThisAircraftLeftNode85 - timeThisAircraftLeftNode74);
							}
						} else if (endNode == 47) {
							timeThisAircraftLeftNode47 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode91 > 0) {
								totalTime91To47.add(timeThisAircraftLeftNode47 - timeThisAircraftLeftNode91);
							}
						} else if (endNode == 91) {
							timeThisAircraftLeftNode91 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode47 > 0) {
								totalTime47To91.add(timeThisAircraftLeftNode91 - timeThisAircraftLeftNode47);
							}
						} else if (endNode == 48) {
							timeThisAircraftLeftNode48 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode60 > 0) {
								totalTime60To48.add(timeThisAircraftLeftNode48 - timeThisAircraftLeftNode60);
							}
						} else if (endNode == 60) {
							timeThisAircraftLeftNode60 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode48 > 0) {
								totalTime48To60.add(timeThisAircraftLeftNode60 - timeThisAircraftLeftNode48);
							}
						} else if (endNode == 53) {
							timeThisAircraftLeftNode53 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode52 > 0) {
								totalTime52To53.add(timeThisAircraftLeftNode53 - timeThisAircraftLeftNode52);
							}
						} else if (endNode == 51) {
							timeThisAircraftLeftNode51 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode52 > 0) {
								totalTime52To51.add(timeThisAircraftLeftNode51 - timeThisAircraftLeftNode52);
							}
						} else if (endNode == 52) {
							timeThisAircraftLeftNode52 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode53 > 0) {
								totalTime53To52.add(timeThisAircraftLeftNode52 - timeThisAircraftLeftNode53);
							} else if (timeThisAircraftLeftNode51 > 0) {
								totalTime52To51.add(timeThisAircraftLeftNode52 - timeThisAircraftLeftNode51);
							}
						}
					} // counting MAN crossings
					
					if (countingRWCrossingsZUR) {
						// is this edge 
						// node 352-39 - south across runway, west crossing (J)
						// node 355-356 - south across runway, east crossing (K)
						// col 10 is edgeInTime, 11 is edgeOutTime,  12 is startNode, 13 is endNode
						int startNode = Integer.parseInt(cols[12]);
						int endNode = Integer.parseInt(cols[13]);
						if (startNode == 352) {
							timeThisAircraftLeftNode352 = Long.parseLong(cols[10]);
						} else if (startNode == 39) {
							timeThisAircraftLeftNode39 = Long.parseLong(cols[10]);
						} else if (startNode == 355) {
							timeThisAircraftLeftNode355 = Long.parseLong(cols[10]);
						} else if (startNode == 356) {
							timeThisAircraftLeftNode356 = Long.parseLong(cols[10]);
						}
						if (endNode == 352) {
							timeThisAircraftLeftNode352 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode39 > 0) {
								//System.out.println("352 to 39");
								totalTime352To39.add(timeThisAircraftLeftNode352 - timeThisAircraftLeftNode39);
							}
						} else if (endNode == 39) {
							timeThisAircraftLeftNode39 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode352 > 0) {
								//System.out.println("39 to 352");
								totalTime39To352.add(timeThisAircraftLeftNode39 - timeThisAircraftLeftNode352);
							}
						} else if (endNode == 355) {
							timeThisAircraftLeftNode355 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode356 > 0) {
								//System.out.println("355 to 356");
								totalTime355To356.add(timeThisAircraftLeftNode355 - timeThisAircraftLeftNode356);
							}
						} else if (endNode == 356) {
							timeThisAircraftLeftNode356 = Long.parseLong(cols[10]);
							if (timeThisAircraftLeftNode355 > 0) {
								//System.out.println("356 to 355");
								totalTime356To355.add(timeThisAircraftLeftNode356 - timeThisAircraftLeftNode355);
							}
						}
					} // counting ZUR crossings
				} // end of route or segment
			} // end of loop over in times files 
			inTimes.close();
			outTimes.close();

//			System.out.println("All:" + (totalDistance / totalTime));
//			System.out.println("Straights:" + (totalDistanceStraights / totalTimeStraights));
//			System.out.println("Turns:" + (totalDistanceTurns / totalTimeTurns));
			System.out.println("Type\tDistance\tTime\tCount\tSpeed");
//			System.out.println("Straights:" + (totalSpeedStraights / countStraights));
//			System.out.println("Turns:" + (totalSpeedTurns / countTurns));
			
			double[] dblAllSpeedsStraights = new double[allSpeedsStraights.size()];
			for (int i = 0; i < dblAllSpeedsStraights.length; i++) {
				dblAllSpeedsStraights[i] = allSpeedsStraights.get(i).doubleValue();
			}
			double[] dblAllSpeedsTurns = new double[allSpeedsTurns.size()];
			for (int i = 0; i < dblAllSpeedsTurns.length; i++) {
				dblAllSpeedsTurns[i] = allSpeedsTurns.get(i).doubleValue();
			}
			
			System.out.println("All:\t" + totalDistance + "\t" + totalTime + "\t" + countEdgesIncluded);
			System.out.println("Straights\t" + totalDistanceStraights + "\t" + totalTimeStraights + "\t" + countStraights + "\t" + (totalDistanceStraights / totalTimeStraights) + "\t" + (totalSpeedStraights / countStraights) + "\t" + ArrayTools.std(dblAllSpeedsStraights));
			System.out.println("Turns\t" + totalDistanceTurns + "\t" + totalTimeTurns + "\t" + countTurns + "\t" + (totalDistanceTurns / totalTimeTurns) + "\t" + (totalSpeedTurns / countTurns) + "\t" + ArrayTools.std(dblAllSpeedsTurns));
			//System.out.println("Distances:" + totalDistanceStraights + " str, " + totalDistanceTurns + " turns");

			System.out.println("Included " + countEdgesIncluded);
			System.out.println("Ignored " + countEdgesIgnoredDueToSpeed + " edges due to excessive speed");
			System.out.println("Ignored " + countEdgesIgnoredDueToBadTime + " edges due to bad times");
			
			// for presentation
			System.out.println("For copy + paste:");
			System.out.println("MSOffice: " + ST_MAX_ANGLE_DEG + " deg / " + ST_WINDOWLENGTH_M + "m\t" + Math.round(totalDistanceTurns) + "\t" + Math.round(totalDistanceStraights) + "\t" + Maths.roundDouble(ArrayTools.mean(dblAllSpeedsTurns),2) + " (" + Maths.roundDouble(ArrayTools.std(dblAllSpeedsTurns),2) + ")\t" + Maths.roundDouble(ArrayTools.mean(dblAllSpeedsStraights),2) + " (" + Maths.roundDouble(ArrayTools.std(dblAllSpeedsStraights),2) + ")");
			System.out.println("LaTeX: " + ST_MAX_ANGLE_DEG + " deg / " + ST_WINDOWLENGTH_M + "m & " + Math.round(totalDistanceTurns) + " & " + Math.round(totalDistanceStraights) + " & " + Maths.roundDouble(ArrayTools.mean(dblAllSpeedsTurns),2) + " (" + Maths.roundDouble(ArrayTools.std(dblAllSpeedsTurns),2) + ") & " + Maths.roundDouble(ArrayTools.mean(dblAllSpeedsStraights),2) + " (" + Maths.roundDouble(ArrayTools.std(dblAllSpeedsStraights),2) + ")");
			
			// RW crossings
			if (countingRWCrossingsMAN) {
				// node 74-85
				// node 47-91
				// node 48-60
				// node 53-52
				// node 51-52
				System.out.println("Nodes\tCount\tAvgTime\tStdDevTime\tMaxTime");
				System.out.println("74-85\t" + totalTime74To85.size() + "\t" + ArrayTools.mean(totalTime74To85.toArray()) + "\t" + ArrayTools.std(totalTime74To85.toArray()) + "\t" + ArrayTools.max(totalTime74To85.toArray()));
				System.out.println("47-91\t" + totalTime47To91.size() + "\t" + ArrayTools.mean(totalTime47To91.toArray()) + "\t" + ArrayTools.std(totalTime47To91.toArray()) + "\t" + ArrayTools.max(totalTime47To91.toArray()));
				System.out.println("48-60\t" + totalTime48To60.size() + "\t" + ArrayTools.mean(totalTime48To60.toArray()) + "\t" + ArrayTools.std(totalTime48To60.toArray()) + "\t" + ArrayTools.max(totalTime48To60.toArray()));
				System.out.println("53-52\t" + totalTime53To52.size() + "\t" + ArrayTools.mean(totalTime53To52.toArray()) + "\t" + ArrayTools.std(totalTime53To52.toArray()) + "\t" + ArrayTools.max(totalTime53To52.toArray()));
				System.out.println("51-52\t" + totalTime51To52.size() + "\t" + ArrayTools.mean(totalTime51To52.toArray()) + "\t" + ArrayTools.std(totalTime51To52.toArray()) + "\t" + ArrayTools.max(totalTime51To52.toArray()));
				
				System.out.println("85-74\t" + totalTime85To74.size() + "\t" + ArrayTools.mean(totalTime85To74.toArray()) + "\t" + ArrayTools.std(totalTime85To74.toArray()) + "\t" + ArrayTools.max(totalTime85To74.toArray()));
				System.out.println("91-47\t" + totalTime91To47.size() + "\t" + ArrayTools.mean(totalTime91To47.toArray()) + "\t" + ArrayTools.std(totalTime91To47.toArray()) + "\t" + ArrayTools.max(totalTime91To47.toArray()));
				System.out.println("60-48\t" + totalTime60To48.size() + "\t" + ArrayTools.mean(totalTime60To48.toArray()) + "\t" + ArrayTools.std(totalTime60To48.toArray()) + "\t" + ArrayTools.max(totalTime60To48.toArray()));
				System.out.println("52-53\t" + totalTime52To53.size() + "\t" + ArrayTools.mean(totalTime52To53.toArray()) + "\t" + ArrayTools.std(totalTime52To53.toArray()) + "\t" + ArrayTools.max(totalTime52To53.toArray()));
				System.out.println("52-51\t" + totalTime52To51.size() + "\t" + ArrayTools.mean(totalTime52To51.toArray()) + "\t" + ArrayTools.std(totalTime52To51.toArray()) + "\t" + ArrayTools.max(totalTime52To51.toArray()));
			}
			if (countingRWCrossingsZUR) {
				System.out.println("Nodes\tCount\tAvgTime\tStdDevTime");
				System.out.println("352To39\t" + totalTime352To39.size() + "\t" + ArrayTools.mean(totalTime352To39.toArray()) + "\t" + ArrayTools.std(totalTime352To39.toArray()));
				System.out.println("39To352\t" + totalTime39To352.size() + "\t" + ArrayTools.mean(totalTime39To352.toArray()) + "\t" + ArrayTools.std(totalTime39To352.toArray()));
				System.out.println("355To356\t" + totalTime355To356.size() + "\t" + ArrayTools.mean(totalTime355To356.toArray()) + "\t" + ArrayTools.std(totalTime355To356.toArray()));
				System.out.println("356To355\t" + totalTime356To355.size() + "\t" + ArrayTools.mean(totalTime356To355.toArray()) + "\t" + ArrayTools.std(totalTime356To355.toArray()));
				
				System.out.println("raw for R:");
				System.out.println("data352To39<-c(" + ArrayTools.toString(totalTime352To39.toArray(), ",") + ");");
				System.out.println("data39To352<-c(" + ArrayTools.toString(totalTime39To352.toArray(), ",") + ");");
				System.out.println("data355To356<-c(" + ArrayTools.toString(totalTime355To356.toArray(), ",") + ");");
				System.out.println("data356To355<-c(" + ArrayTools.toString(totalTime356To355.toArray(), ",") + ");");
			}
		} catch (IOException e) {e.printStackTrace();}
	}
	
	
	private static void printOutTime(PrintStream outTimes, EdgeDetails ed, String aircraftID, boolean straight) {
		outTimes.println(aircraftID + "\t" + ed.edgeID + "\t" + ed.length + "\t" + ed.time + "\t" + (straight ? "straight" : "turn"));
	}
	
	public static double angle(GroundMovementWriter gmw, int edge1, int edge2) {
		GroundMovementWriter.Edge e1 = gmw.getEdgeWithID(edge1);
		GroundMovementWriter.Edge e2 = gmw.getEdgeWithID(edge2);

		int ia, ib, ic;
		if (e1.getStartNode() == e2.getStartNode()) {
			ia = e1.getEndNode();
			ib = e1.getStartNode();
			ic = e2.getEndNode();
		} else if (e1.getStartNode() == e2.getEndNode()) {
			ia = e1.getEndNode();
			ib = e1.getStartNode();
			ic = e2.getStartNode();
		} else if (e1.getEndNode() == e2.getStartNode()) {
			ia = e1.getStartNode();
			ib = e1.getEndNode();
			ic = e2.getEndNode();
		} else {
			ia = e1.getStartNode();
			ib = e1.getEndNode();
			ic = e2.getStartNode();
		}
		
		GroundMovementWriter.Node a = gmw.getNodeWithID(ia);
		GroundMovementWriter.Node b = gmw.getNodeWithID(ib);
		GroundMovementWriter.Node c = gmw.getNodeWithID(ic);
		
		return AutoTaxiways.angleBetweenPoints(new LatLng(a.getLatitude(),a.getLongitude()), new LatLng(b.getLatitude(), b.getLongitude()), new LatLng(c.getLatitude(), c.getLongitude()));
	}
	
	/**@return null if the route is all straight or all curved, or a point where it changes between the two if it does
	 * - assumes there will only be one point of division
	 * - also assumes that we've just added an edge, and so we start looking from the last added edge*/
	private static Integer pointToDivideRoute(List<EdgeDetails> edges) {
		if (edges.size() <= 2) { // nothing to divide!
			return null;
		}
		
		//Integer rval = null;
		
		if (debug) {
			System.out.println();
			System.out.print("Divide?");
			for (EdgeDetails ed : edges) {
				System.out.print(" " + ed);
			}
			System.out.println();
		}
		
		// A: were we straight or curved without this edge?
		// B: are the newly added edge + predecessor straight or curved? 
		// Does A==B? Yes - no split. No - split.  
		// work out from the curved end to find the split point, this biases the search to labelling more edges as curved
		boolean straightWithoutLastEdge = subRoutesAreStraight(edges.subList(0, edges.size() - 2));
		if (debug) System.out.println("StraightWithoutLastEdge? " + straightWithoutLastEdge);
		boolean straightLast100m = routeEndIsStraight(edges);
		if (debug) System.out.println("StraightLast100m? " + straightLast100m);
		
		if (straightWithoutLastEdge == straightLast100m) { // no change - no split
			if (debug) System.out.println("DIV null");
			return null;
		}
		
		if (straightLast100m) { // this means that the start was curved, so work from the end removing edges until the subroute becomes curved
			//if (debug) System.out.println("DIV " + (edges.size() - 2));
			//return edges.size() - 2;
			
			for (int i = edges.size() - 1; i >= 0; i--) {
				if (!subRoutesAreStraight(edges.subList(0, i))) {
					if (debug) System.out.println("DIV " + i);
					return i;
				}
			}
			
			// if we get to here, we couldn't find anywhere to split, so don't
			if (debug) System.out.println("DIV null");
			return null;
		} else { // the start was straight, so work from the end adding edges until we add a pair that make the subroute straight (possibly gobbling up more of the route as part of this curve)
			for (int i = edges.size() - 3; i >= 0; i--) {
				if (subRoutesAreStraight(edges.subList(i, edges.size() - 1))) {
					if (debug) System.out.println("DIV " + i);
					return i;
				}
			}
			
			// if we get to here, we couldn't find anywhere to split, so don't
			if (debug) System.out.println("DIV null");
			return null;
		}
		
//		// loop over the edges from start, as route grows if it changes to curved / straight, that's the division point
//		// we want to err on the side of giving more edges to the curve so start at the end that's curved and work from there
//		boolean curvedFirst = !routeIsStraight(edges.subList(0, edges.size() - 2));
//		boolean curvedLast = !routeIsStraight(edges.subList(2, edges.size() - 1));
//		if (debug) System.out.println("CurvedFirst? " + curvedFirst);
//		if (debug) System.out.println("CurvedLast? " + curvedLast);
//		
//		if (curvedFirst == curvedLast) { // no change - no split
//			if (debug) System.out.println("DIV null");
//			return null;
//		}
//		
//		if (curvedFirst) {
//			for (int i = 2; i < edges.size(); i++) {
//				if (routeIsStraight(edges.subList(0, i))) { // route was curved at start, but in adding this point it's straight
//					if (debug) System.out.println("DIV " + i);
//					return i;
//				}
//			}
//			if (debug) System.out.println("DIV null");
//			return null; // didn't find a point of change
//		} else {
//			for (int i = edges.size() - 3; i >= 0; i--) {
//				if (!routeIsStraight(edges.subList(i, edges.size() - 1))) { // route was straight at start, but in adding this point it's curved
//					if (debug) System.out.println("DIV " + i);
//					return i;
//				}
//			}
//			if (debug) System.out.println("DIV null");
//			return null; // didn't find a point of change
//		}
	}
	
//	private static boolean routeIsStraight(List<EdgeDetails> edges) {
//		double totalLength = 0;
//		double totalAngle = 0;
//		
//		for (EdgeDetails ed : edges) {
//			if (debug) System.out.print(ed.edgeID + " ");
//			totalLength += ed.length;
//			totalAngle += ed.angle;
//		}
//		
//		boolean rval = (totalAngle / totalLength) < (45.0 / 100.0)/*(60.0 / 100.0)*/; // turning rate should be less than equiv of 45deg in 200m)
//		if (debug) System.out.println(rval + " --- " + totalAngle  +"," + totalLength);
//		return rval;
//	}
	
	public static Integer windowPointToDivideRoute(List<EdgeDetails> edges, boolean debug) {
		//double windowSize = 75;
		double windowSize = ST_WINDOWLENGTH_M;
		
		if (debug) {
			System.out.print("Checking: ");
			for (EdgeDetails ed : edges) {
				System.out.print(" " + ed.edgeID);
			}
			System.out.println();
		}
		
		if (edges.size() <= 2) {
			if (debug) System.out.println("  - too short, no split");
			return null;
		}
		
		int startOfWindow = 0;
		int endOfWindow = 1;
		
		boolean first = true;
		boolean done = false;
		boolean previouslyStraight = true;
		while (!done && (endOfWindow < edges.size())) {
			// first, move window along
			// remove previous edge if not on first iteration
			if (!first) {
				startOfWindow++;
			}
			
			// add additional edges until window is required length
			while ((endOfWindow < edges.size()) && (getRouteLength(edges.subList(startOfWindow, endOfWindow)) < windowSize)) {
				endOfWindow++;
			}
			
			boolean currentlyStraight = routeIsStraight(edges.subList(startOfWindow, endOfWindow));
			
			if (!first && (previouslyStraight != currentlyStraight)) { // moving the window forward one edge has changed it from straight>curved, or vice versa
				// if we were on a curve, grab an extra edge to catch the end of the curve
				// without this, a load of short gentle turns are broken into straights (e.g. MAN edges 147,148)
				if (!previouslyStraight) {
					startOfWindow++;
				}
				
				if (debug) { 
					System.out.println("DIV " + (startOfWindow));
					System.out.println("That is, before edge " + edges.get(startOfWindow) + " is " + (previouslyStraight ? " straight" : " curved") + ", after is " + (currentlyStraight ? " straight" : " curved"));
				}
				return startOfWindow; // so, make the split at the front of this window
			}
			
			previouslyStraight = currentlyStraight;
			first = false;
		}
		
		if (debug) System.out.println(" - all " + (previouslyStraight ? " straight" : " curved"));
		return null;
	}
	
	
	// alternative method. Move 100m long window along route: that is, look at groups of edges up to 100m long
	// if any contain turns of more than X degrees, then route is curved. 
	public static boolean subRoutesAreStraight(List<EdgeDetails> edges) {
		double maxAngle = ST_MAX_ANGLE_DEG;
		if (edges.size() < 1) {
			if (debug) System.out.println("  - A");
			return false;
		} else if (edges.size() == 1) {
			if (debug) System.out.println("  - B:" + (edges.get(0).angle < maxAngle));
			return edges.get(0).angle < maxAngle; // if any one edge has this at start, we'll always count that as a turn
		}
		
		double windowSize = ST_WINDOWLENGTH_M;
		int frontOfWindow = 0;
		int endOfWindow = 1;
		
		boolean first = true;
		boolean done = false;
		while (!done && (endOfWindow < edges.size())) {
			// first, move window along
			// remove previous edge if not on first iteration
			if (!first) {
				frontOfWindow++;
			} else {
				first = false;
			}
			
			// add additional edges until window is required length
			while ((endOfWindow < edges.size()) && (getRouteLength(edges.subList(frontOfWindow, endOfWindow)) < windowSize)) {
				endOfWindow++;
			}
			
			if (!routeIsStraight(edges.subList(frontOfWindow, endOfWindow))) {
				if (debug) System.out.println("  - false");
				return false;
			}
		}
		
		if (debug) System.out.println("  - true");
		return true;
	}
	
	private static boolean routeEndIsStraight(List<EdgeDetails> edges) {
		double endLength = ST_ENDLENGTH_M; // metres
		
		if (edges.isEmpty()) {
			return true;
		}
		
		int start = edges.size() - 1;
		while ((start > 0) && (getRouteLength(edges.subList(start, edges.size() - 1)) < endLength)) {
			start--;
		}
		
		return routeIsStraight(edges.subList(start, edges.size() - 1));
	}
	
	private static boolean routeIsStraight(List<EdgeDetails> edges) {
		if (debug) {
			System.out.print("RouteIsStraight:");
			for (EdgeDetails ed : edges) {
				System.out.print(" " + ed.edgeID);
			}
			//System.out.println();
		}
		
		double maxAngle = ST_MAX_ANGLE_DEG;
		double angle = getRouteAngle(edges);
		boolean result = angle < maxAngle;
		if (debug) System.out.println((result ? " - Y" : " - N") + " (" + angle + "," + getRouteLength(edges) + ")");
		return result;
	}
	
	private static double getRouteLength(List<EdgeDetails> edges) {
		double rval = 0;
		for (EdgeDetails ed : edges) {
			rval += ed.length;
		}
		
		return rval;
	}
	
	private static double getRouteAngle(List<EdgeDetails> edges) {
		double rval = 0;
		for (EdgeDetails ed : edges) {
			rval += ed.angle;
		}
		
		return rval;
	}
	
	public static class EdgeDetails {
		private int edgeID;
		private double length;
		private double time;
		private double angle; // angle with prev edge
		private boolean ignored;

		public EdgeDetails(int edgeID, double length, double time, double angle, boolean ignored) {
			this.edgeID = edgeID;
			this.length = length;
			this.time = time;
			this.angle = angle;
			this.ignored = ignored;
		}
		
		public int getEdgeID() {
			return edgeID;
		}
		
		public double getLength() {
			return length;
		}
		
		public double getAngle() {
			return angle;
		}
		
		public boolean isIgnored() {
			return ignored;
		}		
		
		@Override
		public String toString() {
			return "ED[" + edgeID + ":" + length+"m,"+angle+"deg,"+time + "s," + (ignored?"ignored":"retained")+"]";
		}
	}
	
	/**exists purely for debugging purposes*/
    public static void debugRouteToKML(String filePrefix, GroundMovementWriter gmw, List<EdgeDetails> original, List<List<EdgeDetails>> straights, List<List<EdgeDetails>> turns) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		final Document documentOriginal = document.createAndAddDocument().withName(filePrefix + " original").withOpen(false);
		final Document documentStraights = document.createAndAddDocument().withName(filePrefix + " straights").withOpen(true);
		final Document documentTurns = document.createAndAddDocument().withName(filePrefix + " turns").withOpen(true);
		//final Style style = document.createAndAddStyle().withId("placemarkStyle");
		//style.createAndSetIconStyle().withIcon(new Icon().withHref("http://maps.google.com/mapfiles/kml/shapes/placemark_circle.png")).withColor("ffff7777").withScale(1);
		//final Style styleSnapped = document.createAndAddStyle().withId("placemarkStyleSnapped");
		//styleSnapped.createAndSetIconStyle().withIcon(new Icon().withHref("http://maps.google.com/mapfiles/kml/shapes/placemark_circle.png")).withColor("ff7777ff").withScale(1);
		
		final Style styleOriginal = documentOriginal.createAndAddStyle().withId("linestyleOriginal");
		styleOriginal.createAndSetLineStyle()
		.withColor("ff0000ff")
		.withWidth(4.0d);
		final Style styleStraights = documentStraights.createAndAddStyle().withId("linestyleStraights");
		styleStraights.createAndSetLineStyle()
		.withColor("ff00ff00")
		.withWidth(4.0d);
		final Style styleTurns = documentTurns.createAndAddStyle().withId("linestyleTurns");
		styleTurns.createAndSetLineStyle()
		.withColor("ffff0000")
		.withWidth(4.0d);
		
		for (EdgeDetails ed : original) {
			Edge e = gmw.getEdgeWithID(ed.edgeID);
			Node n1 = gmw.getNodeWithID(e.getStartNode());
			Node n2 = gmw.getNodeWithID(e.getEndNode());
			
			LineString ls = documentOriginal.createAndAddPlacemark().withName("Original " + ed.edgeID).withStyleUrl("#linestyleOriginal").createAndSetLineString();
			ls.addToCoordinates(n1.getLongitude() + "," + n1.getLatitude() + ",0");
			ls.addToCoordinates(n2.getLongitude() + "," + n2.getLatitude() + ",0");
		}
		
		int i = 0;
		for (List<EdgeDetails> l : straights) {
			final Document documentLocal = documentStraights.createAndAddDocument().withName("Straight " + Integer.toString(i++)).withOpen(false);
			for (EdgeDetails ed : l) {
				Edge e = gmw.getEdgeWithID(ed.edgeID);
				Node n1 = gmw.getNodeWithID(e.getStartNode());
				Node n2 = gmw.getNodeWithID(e.getEndNode());
				
				LineString ls = documentLocal.createAndAddPlacemark().withName("Straight " + ed.edgeID + ", " + ed.angle).withStyleUrl("#linestyleStraights").createAndSetLineString();
				ls.addToCoordinates(n1.getLongitude() + "," + n1.getLatitude() + ",0");
				ls.addToCoordinates(n2.getLongitude() + "," + n2.getLatitude() + ",0");
			}
		}
		
		i = 0;
		for (List<EdgeDetails> l : turns) {
			for (EdgeDetails ed : l) {
				final Document documentLocal = documentTurns.createAndAddDocument().withName("Turn " + Integer.toString(i++)).withOpen(false);
				
				Edge e = gmw.getEdgeWithID(ed.edgeID);
				Node n1 = gmw.getNodeWithID(e.getStartNode());
				Node n2 = gmw.getNodeWithID(e.getEndNode());
				
				LineString ls = documentLocal.createAndAddPlacemark().withName("Turn " + ed.edgeID + ", " + ed.angle).withStyleUrl("#linestyleTurns").createAndSetLineString();
				ls.addToCoordinates(n1.getLongitude() + "," + n1.getLatitude() + ",0");
				ls.addToCoordinates(n2.getLongitude() + "," + n2.getLatitude() + ",0");
			}
		}
		
		try {
			kml.marshal(new File(filePrefix + ".kml"));
			System.out.println(filePrefix + ".kml written");
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
