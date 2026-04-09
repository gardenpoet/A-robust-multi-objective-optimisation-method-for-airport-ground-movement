package autotaxiways;

import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.TreeMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

/**
 * Version 2 - instead of edge-edge pairs going in to matlab, we have whole routes. Python script generates the Matlab input
 * This code takes the routes and the output from matlab, and determines averages for all the edges, given each one's previous edge
 * These are written out to two files ready for the LookupTaxiTimeEstimator
 * 
 * Can also be switched so that the previous edges are replaced by next edges (used for backwards routing)
 */
public class ProcessGraphForTTE2 {
	public static final String IN_SEPARATOR = ",";
	public static final String OUT_SEPARATOR = "\t";
	public static final String FROMML_SEPARATOR = "\\s+";
	
	
	// in python data, added a few lines with angle_error==2 to determine time caused by U-turns; ignore those. Average = 0.93mins
	// also, because all ACs at same time, traffic levels are screwed up!
	
	@SuppressWarnings("unchecked")
	public static void main(String[] args) {
		// outputs: 
		// type - always 0 and 1 (dep, arr)
		// distance
		// angle error - 0 for arrivals, 2 for departures (at MAN - may need some extra logic for airports with no pushback) - applied to edge following gate only
		// distance_long
		// operation_mode - user-specified
		// log_distance
		// log_angle
		// QDepDep - always 0 (no traffic)
		// QDepArr - always 0 (no traffic)
		// QArrDep - always 0 (no traffic)
		// QArrArr - always 0 (no traffic)
		// NDepDep - always 0 (no traffic)
		// NDepArr - always 0 (no traffic)
		// NArrDep - always 0 (no traffic)
		// NArrArr - always 0 (no traffic)
		// edgeID 1 (previous edge, may be null)
		// edgeID 2 (edge that time should be calc'd for)
		
		// prev edges, crisp times
//		final String gmFile = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt"; // for the paths
//		final String inToMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\ProcessingMAN_extra_Rav.txt"; // only needed to check that there is no divergence in mode/type (this would imply <>30 paths for an AC so we'll need to recode somewhere) 
//		final String inFromMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\predicts_extra_Rav.txt"; // for the times
//		final String outToMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_extra_Rav_edgeIDs.txt"; // edgeIDs 
//		final String outFromMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_extra_Rav_times.txt"; // aggregate times
//		final boolean NEXT_EDGES_INSTEAD_OF_PREVS = false;
		
		// prev edges, triangular times
//		final String gmFile = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt"; // for the paths
//		final String inToMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\ProcessingMAN_extra_Rav.txt"; // only needed to check that there is no divergence in mode/type (this would imply <>30 paths for an AC so we'll need to recode somewhere) 
//		final String inFromMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\predicts_extra_Rav_triangles.txt"; // for the times
//		final String outToMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_extra_Rav_edgeIDs.txt"; // edgeIDs 
//		final String outFromMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_extra_Rav_times_triangles.txt"; // aggregate times
//		final boolean NEXT_EDGES_INSTEAD_OF_PREVS = false;
		
		// next edges, crisp times
//		final String gmFile = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt"; // for the paths
//		final String inToMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\ProcessingMAN_extra_Rav.txt"; // only needed to check that there is no divergence in mode/type (this would imply <>30 paths for an AC so we'll need to recode somewhere) 
//		final String inFromMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\predicts_extra_Rav.txt"; // for the times
//		final String outToMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_extra_Rav_nextEdges_edgeIDs.txt"; // edgeIDs 
//		final String outFromMatlab = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_extra_Rav_nextEdges_times.txt"; // aggregate times
//		final boolean NEXT_EDGES_INSTEAD_OF_PREVS = true;
		
		// next edges, triangular times
		final String gmFile = "/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt"; // for the paths
		final String inToMatlab = "/home/michal/Documents/lincoln/FuzzyQPPTW/data/ProcessingMAN_extra_Rav.txt"; // only needed to check that there is no divergence in mode/type (this would imply <>30 paths for an AC so we'll need to recode somewhere) 
		final String inFromMatlab = "/home/michal/Documents/lincoln/FuzzyQPPTW/data/predicts_extra_Rav_triangles.txt"; // for the times
		final String outToMatlab = "/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_extra_Rav_nextEdges_edgeIDs.txt"; // edgeIDs 
		final String outFromMatlab = "/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_extra_Rav_nextEdges_times_triangles.txt"; // aggregate times
		final boolean NEXT_EDGES_INSTEAD_OF_PREVS = true;
		
		final int[] modes = {0, 1}; // 1,2 RW
		final int[] types = {0, 1}; // 0=dep,1=arr
		final int nShortestPaths = 30;
		final int startLineToML = 1414; // inclusive, start 1
		final int startFlightIDGM = 1421; // inclusive, start 1 // possibly has some extra lines because python script drops routes that are too short (so probably errors)
		final double timeToAddForPushback = 0.93; // in minutes
		final double timeToSubtractForRWCrossing = 42.4 / 60.0; // in minutes - only applies to departures with opMode1 (2RW) 
		
		
		// ============== end of config =============
		

		// read graph
		GroundMovementWriter gmw = new GroundMovementWriter(gmFile);
		@SuppressWarnings("unused")
		AutoTaxiways autoTaxiways = new AutoTaxiways(gmw);
		
		// somewhere to store the values for each situation
		// each map will store counts of data points for each edge; inner keys are edge IDs, outer keys are "previous" edge IDs or null for start edges
		Map<Integer,Map<Integer,List<Time>>> edgeDataMode0Arrivals = new TreeMap<>(new IntegerNullComparator());
		Map<Integer,Map<Integer,List<Time>>> edgeDataMode0Departures = new TreeMap<>(new IntegerNullComparator());
		Map<Integer,Map<Integer,List<Time>>> edgeDataMode1Arrivals = new TreeMap<>(new IntegerNullComparator());
		Map<Integer,Map<Integer,List<Time>>> edgeDataMode1Departures = new TreeMap<>(new IntegerNullComparator());
		
		// read the file, and chuck in the values
		// ignore up to line 1414 (starting at 1)
		// there are 30 paths for each AC
		// these then alternate between dep and arr
		// these then alternate between modes
		// then 174 gates
		// no need to filter out all with error == 2, skipping "real" tracks, and
		// although previously we added a few of these at the end to work out the time a U-turn adds on
		// this has now been removed again. The resulting average is at top of this file
		boolean isTriangular = false; // set true if first row has three elements
		try {
			BufferedReader inToML = new BufferedReader(new FileReader(inToMatlab));
			BufferedReader inFromML = new BufferedReader(new FileReader(inFromMatlab));

			int lineNumberToML = 1;
			int flightIDGM = startFlightIDGM;
			String lineToML, lineFromML;
			int currentModeIndex = 0, currentTypeIndex = 0, currentPathNumber = 0;
			while ((lineToML = inToML.readLine()) != null) {
				lineFromML = inFromML.readLine();
				
				final int currentType = types[currentTypeIndex];
				final boolean departure = (currentType == 0);
				final int currentMode = modes[currentModeIndex];
				
				System.out.println(lineNumberToML + " " + currentType + " " + currentMode + " " + currentPathNumber);
				
				if (lineNumberToML >= startLineToML) {
					String[] colsFromML = lineFromML.trim().split(FROMML_SEPARATOR);
					String[] colsToML = lineToML.split(IN_SEPARATOR);
					
					// check triangularness
					if (colsFromML.length > 1) {
						isTriangular = true;
					} else if (isTriangular && colsFromML.length != 3) {
						inToML.close();
						inFromML.close();
						throw new Error("Dodgy line length on line " + lineNumberToML + " of " + inFromMatlab + ":" + colsFromML.length);
					}
					
					// check that type is still as expected (col 0)
					int foundType = Integer.parseInt(colsToML[0].trim());
					if (foundType != currentType) {
						inToML.close();
						inFromML.close();
						throw new Error("Type mismatch on line " + lineNumberToML + " of " + inToMatlab + ":expected " + currentType + ", got " + foundType);
					}
					
					// check that mode is as expected
					int acMode = Integer.parseInt(gmw.getAircraft(flightIDGM).getRunwayUsed());
					int foundMode = Integer.parseInt(colsToML[4].trim());
					if ((foundMode != currentMode) || (acMode != currentMode)) {
						inToML.close();
						inFromML.close();
						throw new Error("Mode mismatch on line " + lineNumberToML + " of " + inToMatlab + ", and aircraft " + flightIDGM + ":expected " + currentMode + ", got " + foundMode + " in toML and " + acMode + " in GM file");
					}
					
					// get times
					Time timeForRoute = null;
					try {
						timeForRoute = isTriangular ? new Time(Double.parseDouble(colsFromML[0]), Double.parseDouble(colsFromML[1]), Double.parseDouble(colsFromML[2])) : new Time(Double.parseDouble(colsFromML[0]));
					} catch (NumberFormatException e) {
						inToML.close();
						inFromML.close();
						throw new Error("Trouble reading times on line " + lineNumberToML + " of " + inFromMatlab + ":" + lineFromML);
					}
					
					// adjust for RW Crossing (model has this built-in, but we will add on any delay as part of routing)
					if (departure && (currentMode == 1)) {
						timeForRoute = timeForRoute.getTimeWithConstantAdded(-timeToSubtractForRWCrossing);
					}
					
					// get the appropriate route for the edge numbers - id is just the line number
					int[] edgeIDs = gmw.getRoute(flightIDGM).getPath();
					
					// loop over the edges to get the total length
					double totalRouteLength = 0;
					for (int curEdgeID : edgeIDs) {
						totalRouteLength += gmw.getEdgeWithID(curEdgeID).getLength();
					}
					
					// loop over the edges again, now dividing up the times as appropriate
					GroundMovementWriter.Edge prevEdge = null;
					for (int index = 0; index < edgeIDs.length; index++) {
						int curEdgeID = edgeIDs[index];
						
						GroundMovementWriter.Edge curEdge = gmw.getEdgeWithID(curEdgeID);
						double curEdgeLength = curEdge.getLength();
						double multiplier = curEdgeLength / totalRouteLength;
						
						// take the one or three times and divide
						Time timeForEdge = timeForRoute.getTimeAsMultipleOf(multiplier);
						
						// first edge and departure? add on U-turn pushback time (actually, always just make it the crisp time)
						if ((prevEdge == null) && departure) {
							timeForEdge = timeForEdge.getTimeWithConstantAdded(timeToAddForPushback);
						}
						
						// the store to add to depends on the type and op mode of the flight
						Map<Integer,Map<Integer,List<Time>>> edgeData;
						if ((currentMode == 0) && !departure) {
							edgeData = edgeDataMode0Arrivals;				
						} else if ((currentMode == 0) && departure) {
							edgeData = edgeDataMode0Departures;
						} else if ((currentMode == 1) && !departure) {
							edgeData = edgeDataMode1Arrivals;
						} else {
							edgeData = edgeDataMode1Departures;
						}
						
						// store selected, now it's time to add the data for the appropriate edge-edge pair
						GroundMovementWriter.Edge otherEdgeInPair;
						if (NEXT_EDGES_INSTEAD_OF_PREVS) {
							otherEdgeInPair = ((index + 1) < edgeIDs.length) ? gmw.getEdgeWithID(edgeIDs[index + 1]) : null;
						} else {
							otherEdgeInPair = prevEdge;
						}
						
						Map<Integer,List<Time>> m = edgeData.get(otherEdgeInPair != null ? otherEdgeInPair.getSeqNo() : null);
						if (m == null) {
							m = new TreeMap<>(new IntegerNullComparator());
							edgeData.put(otherEdgeInPair != null ? otherEdgeInPair.getSeqNo() : null, m);
						}
						List<Time> l = m.get(curEdgeID);
						if (l == null) {
							l = new ArrayList<>();
							m.put(curEdgeID, l);
						}
						l.add(timeForEdge);
						
						prevEdge = curEdge;
					}
					
					// update counters
					currentPathNumber = (currentPathNumber + 1) % nShortestPaths;
					if (currentPathNumber == 0) {
						currentTypeIndex = (currentTypeIndex + 1) % types.length;
						if (currentTypeIndex == 0) {
							currentModeIndex = (currentModeIndex + 1) % modes.length;
						}
					}
					
					flightIDGM++; // only advance this once we start processing flights
				}
					
				lineNumberToML++;
			}
			
			inToML.close();
			inFromML.close();
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
		
		System.out.println("Done");

		// iterate over all possible edge transitions
		// get averages
		Map<Integer,Map<Integer,Time>> aggregateEdgeDataMode0Arrivals = aggregateTimes(edgeDataMode0Arrivals);
		Map<Integer,Map<Integer,Time>> aggregateEdgeDataMode0Departures = aggregateTimes(edgeDataMode0Departures);
		Map<Integer,Map<Integer,Time>> aggregateEdgeDataMode1Arrivals = aggregateTimes(edgeDataMode1Arrivals);
		Map<Integer,Map<Integer,Time>> aggregateEdgeDataMode1Departures = aggregateTimes(edgeDataMode1Departures);
		
		// use dummy data for the columns preceding the edge ids
		String dummyColumns = "[TYPE]	[DISTANCE]	0.0	11.576634594712951	[MODE]	1.0995644429787927	0.8208579894396999	0	0	0	0	0	0	0	0";
		
		System.out.println("Writing out to files: " + outToMatlab + " and " + outFromMatlab);
		try {
			PrintStream outToML = new PrintStream(new FileOutputStream(outToMatlab));
			PrintStream outFromML = new PrintStream(new FileOutputStream(outFromMatlab));
			
			int currentTypeIndex = 0, currentModeIndex = 0;
			
			for (Map<Integer,Map<Integer,Time>> curMap : new Map[]{aggregateEdgeDataMode0Departures,aggregateEdgeDataMode0Arrivals,aggregateEdgeDataMode1Departures,aggregateEdgeDataMode1Arrivals}) {
				final int currentType = types[currentTypeIndex];
				final int currentMode = modes[currentModeIndex];
				String dummyColumnsUpdated = dummyColumns.replace("[TYPE]", Integer.toString(currentType)).replace("[MODE]", Integer.toString(currentMode));
				for (Entry<Integer,Map<Integer,Time>> e1 : curMap.entrySet()) {
					for (Entry<Integer,Time> e2 : e1.getValue().entrySet()) {
						//System.out.println(e1.getKey() + "->" + e2.getKey() + ": " + e2.getValue());
						double edgeLength = gmw.getEdgeWithID(e2.getKey()).getLength();
						
						outToML.println(dummyColumnsUpdated.replace("[DISTANCE]",  Double.toString(edgeLength)) + OUT_SEPARATOR + (e1.getKey()==null?-1:e1.getKey()) + OUT_SEPARATOR + e2.getKey());
						if (e2.getValue().crisp) {
							outFromML.println(e2.getValue().modal);
						} else {
							outFromML.println(e2.getValue().lb + OUT_SEPARATOR + e2.getValue().modal + OUT_SEPARATOR + e2.getValue().ub);
						}
					}
				}
				
				currentTypeIndex = (currentTypeIndex + 1) % types.length;
				if (currentTypeIndex == 0) {
					currentModeIndex = (currentModeIndex + 1) % modes.length;
				}
			}
			
			outToML.close();
			outFromML.close();
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}

		System.out.println("All done.");
	}
	
	private static Map<Integer,Map<Integer,Time>> aggregateTimes(Map<Integer,Map<Integer,List<Time>>> edgeData) {
		Map<Integer,Map<Integer,Time>> rval = new TreeMap<>(new IntegerNullComparator());
		for (Entry<Integer,Map<Integer,List<Time>>> e1 : edgeData.entrySet()) {
			Map<Integer,Time> aggregates = new TreeMap<>(new IntegerNullComparator());
			rval.put(e1.getKey(), aggregates);
			
			for (Entry<Integer,List<Time>> e2 : e1.getValue().entrySet()) {
				Time total = null;
				
				for (Time t : e2.getValue()) {
					if (total == null) {
						total = t;
					} else {
						total = total.add(t);
					}
				}
				
				Time aggregate = total.getTimeAsMultipleOf(1.0 / e2.getValue().size());
				
				aggregates.put(e2.getKey(), aggregate);
			}
		}
		
		return rval;
	}
	
	private static class Time {
		private final double modal;
		private final double lb;
		private final double ub;
		private final boolean crisp;
		public Time(double modal) {
			this.modal = modal;
			this.crisp = true;
			this.lb = this.ub = Double.NaN;
		}
		public Time(double lb, double modal, double ub) {
			this.modal = modal;
			this.crisp = false;
			this.lb = lb;
			this.ub = ub;
		}
		
		public Time getTimeAsMultipleOf(double multiplier) {
			if (this.crisp) {
				return new Time(this.modal * multiplier);
			} else {
				return new Time(this.lb * multiplier, this.modal * multiplier, this.ub * multiplier);
			}
		}
		
		public Time getTimeWithConstantAdded(double toAdd) {
			if (this.crisp) {
				return new Time(this.modal + toAdd);
			} else {
				return new Time(this.lb + toAdd, this.modal + toAdd, this.ub + toAdd);
			}
		}
		
		public Time add(Time toAdd) {
			if (this.crisp) {
				return new Time(this.modal + toAdd.modal);
			} else {
				return new Time(this.lb + toAdd.lb, this.modal + toAdd.modal, this.ub + toAdd.ub);
			}
		}
		
		@Override
		public String toString() {
			if (this.crisp) {
				return "Time["+this.modal+"]";
			} else {
				return "Time["+this.lb+"," +this.modal+","+this.ub+"]";
			}
		}
	}
	
	private static class IntegerNullComparator implements Comparator<Integer> {
		@Override
		public int compare(Integer o1, Integer o2) {
			if ((o1 == null) && (o2 == null)) {
				return 0;
			} else if (o1 == null) {
				return -1;
			} else if (o2 == null) {
				return 1;
			} else {
				return o1.compareTo(o2);
			}
		}
	}
}
