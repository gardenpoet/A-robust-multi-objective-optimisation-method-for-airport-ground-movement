package misc;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import misc.AnalysisForDatasetsPaper.EdgeDetails;
import qpptwfuzzy.Util;
import autotaxiways.AutoTaxiways;
import autotaxiways.GroundMovementWriter;
import autotaxiways.GroundMovementWriter.Edge.Specification;
import autotaxiways.TaxiEdge;

public class StraightsAndTurnsForDatasetsPaper {

	public static void main(String[] args) {
		// read GM file
		final GroundMovementWriter gmw = new GroundMovementWriter("MAN_OSM_GM.txt");
		
		// read shortest paths
		final String shortestPathFilename = "MAN_OSM_GM_ShortestPaths.txt";
		
		final String SEPARATOR = "\t";
	
		final boolean writeKML = false;
		boolean localDebug = false;
		final int limit = Integer.MAX_VALUE;//10000;
		final boolean outputStyleIsGMFormat = true;
		
		final Map<Integer, Map<Integer, Integer>> countsStraights = new HashMap<>(); // keys are current, prev
		final Map<Integer, Map<Integer, Integer>> countsTurns = new HashMap<>(); // keys are current, prev
		
		// also keep track of first/last edges in paths, which will be stands or runway accesses. This will have "null" previous edges
		final Set<Integer> standEdgeIDs = new HashSet<>();
		final Set<Integer> runwayExitEdgeIDs = new HashSet<>();
		
		try {
			BufferedReader inShortestPaths = new BufferedReader(new FileReader(shortestPathFilename));
	
			// skip first three lines
			inShortestPaths.readLine();
			inShortestPaths.readLine();
			inShortestPaths.readLine();
			
			//- So, take all the "shortest" routes calc'd for una
			//- Analyse these using straight/turn algorithm from datasets paper
			//- For each edge, count how often it is classed as a straight or turn (split by predecessor edges) 
	
			double totalDistance = 0;
			double totalDistanceStraights = 0;
			double totalDistanceTurns = 0;
			double distanceStraightsThisAircraft = 0;
			double distanceTurnsThisAircraft = 0;
			int countStraights = 0;
			int countTurns = 0;
			int countAllIncluded = 0;
	
			// repeat for each route...
			int counter = 0;
			String line;
			while ((line = inShortestPaths.readLine()) != null) {
				//localDebug = (counter == 805);
				if (localDebug || ((counter % 10000) == 0)) Util.debugPrintln("Line :"+counter+": " + line);
				
				List<EdgeDetails> currentACRoute = new ArrayList<EdgeDetails>();
				List<EdgeDetails> currentRun = new ArrayList<EdgeDetails>();
				List<List<EdgeDetails>> currentACstraights = new ArrayList<List<EdgeDetails>>();
				List<List<EdgeDetails>> currentACturns = new ArrayList<List<EdgeDetails>>();
				
				// path is in col 4
				String[] cols = line.split(";");
				String path = cols[4].substring(1, cols[4].length() - 1); // strip [] from ends
				String[] edgeIDs = path.split(",");
				
				List<Boolean> edgesStraight = new ArrayList<>();
				List<GroundMovementWriter.Edge> edges = new ArrayList<>();
				
				Integer edgeID = null;
				
				// for each edge...
				for (String edgeIDString : edgeIDs) {
					Integer prevEdgeID = edgeID;
					EdgeDetails ed = null;
					
					// create new edge details, if we have time data
					edgeID = Integer.parseInt(edgeIDString);
					GroundMovementWriter.Edge edge = gmw.getEdgeWithID(edgeID);
					double length = edge.getLength();
					edges.add(edge);
						
					double angle;
					if (currentRun.isEmpty()) {
						angle = 0;
					} else {
						angle = AnalysisForDatasetsPaper.angle(gmw, currentRun.get(currentRun.size() - 1).getEdgeID(), edgeID);
					}
						
					ed = new EdgeDetails(edgeID, length, 0, angle, false);
				
					if (localDebug) System.out.println("Adding edge " + ed);
					currentRun.add(ed);
					Integer division = AnalysisForDatasetsPaper.windowPointToDivideRoute(currentRun, localDebug);
					if (localDebug) System.out.println("A:" + division);
					if (division != null) { // we're dividing, so is the bit before division a straight or a turn?
						if (AnalysisForDatasetsPaper.subRoutesAreStraight(currentRun.subList(0, division))) {
							for(EdgeDetails ed2 : currentRun.subList(0, division)) {
								if (!ed2.isIgnored()) {
									//printOutTime(outTimes, ed2, aircraftID, true);
									totalDistanceStraights += ed2.getLength();
									distanceStraightsThisAircraft += ed2.getLength();
									countStraights++;
									countAllIncluded++;
									edgesStraight.add(true); // this edge is a straight
								}
							}
							currentACstraights.add(new ArrayList<EdgeDetails>(currentRun.subList(0, division)));
						} else {
							for(EdgeDetails ed2 : currentRun.subList(0, division)) {
								if (!ed2.isIgnored()) {
									//printOutTime(outTimes, ed2, aircraftID, false);
									totalDistanceTurns += ed2.getLength();
									distanceTurnsThisAircraft += ed2.getLength();
									countTurns++;
									countAllIncluded++;
									edgesStraight.add(false); // this edge is a turn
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
				}
				
				// now at the end of the route: handle the remaining part
				if (AnalysisForDatasetsPaper.subRoutesAreStraight(currentRun)) {
					for(EdgeDetails ed2 : currentRun) {
						if (!ed2.isIgnored()) {
							//printOutTime(outTimes, ed2, prevAircraftID, true); // print previous AC's id, as that's the one that's just finished
							totalDistanceStraights += ed2.getLength();
							distanceStraightsThisAircraft += ed2.getLength();
							countStraights++;
							countAllIncluded++;
							edgesStraight.add(true); // this edge is a straight
						}
					}
					currentACstraights.add(currentRun);
				} else {
					for(EdgeDetails ed2 : currentRun) {
						if (!ed2.isIgnored()) {
							//printOutTime(outTimes, ed2, prevAircraftID, false);
							totalDistanceTurns += ed2.getLength();
							distanceTurnsThisAircraft += ed2.getLength();
							countTurns++;
							countAllIncluded++;
							edgesStraight.add(false); // this edge is a turn
						}
					}
					currentACturns.add(currentRun);
				}
				
				if (!currentACRoute.isEmpty() && (counter < 10)) {
					if (writeKML) AnalysisForDatasetsPaper.debugRouteToKML("StraightsAndTurnsFor" + counter, gmw, currentACRoute, currentACstraights, currentACturns);
				}
				
				// finally, loop over the route again, but (given previous edge) add to straight / turn counts for each edge
				GroundMovementWriter.Edge prev = null;
				for (int i = 0; i < edges.size(); i++) {
					GroundMovementWriter.Edge edge = edges.get(i);
					boolean straight = edgesStraight.get(i);
					
					if (localDebug) Util.debugPrintln(edge + ",prev:" + prev + "---" + (straight ? "straight":"turn"));
					
					if (straight) {
						addOneToCount(edge, prev, countsStraights);
					} else {
						addOneToCount(edge, prev, countsTurns);
					}
					
					prev = edge;
				}
				
				// also, take first and last edges and add to runway/stand stores as appropriate
				for (String s : new String[]{edgeIDs[0],edgeIDs[edgeIDs.length - 1]}) {
					GroundMovementWriter.Edge e = gmw.getEdgeWithID(Integer.parseInt(s));
					if (e.getSpecification()==Specification.gate) {
						standEdgeIDs.add(e.getSeqNo());
					} else {
						runwayExitEdgeIDs.add(e.getSeqNo());
					}
				}
				
				//System.exit(0);
				
				if (counter >= limit) {
					break;
				}
				
				counter++;
			} // while over file
			
			inShortestPaths.close();
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
		
		Util.debugPrintln(countsStraights);
		Util.debugPrintln(countsTurns);
		
		// now the results:
		// we look at every possible edge-edge transition
		// classify according to the highest counts in the straight/turn maps
		// or classify based on angle along if not in the maps (record this)
		
		Util.debugPrintln("OUTPUT...");
		
		if (outputStyleIsGMFormat) {
			System.out.println(";EdgeID;PreviousEdgeID;StraightOrTurn;");
		}
		
		AutoTaxiways at = new AutoTaxiways(gmw);
		
		for (TaxiEdge[] pair : at.getAllEdgeTransitions(true)) { // note, this doesn't get edges with a "null" previous - i.e. stands / runways
			//System.out.println(pair[0].getId() + " ---> " + pair[1].getId());
			
			//System.out.println(pair[0] + " ---- " + gmw.getEdgeWithID(Integer.parseInt(pair[0].getId())));
			
			TaxiEdge curTE = pair[0];
			TaxiEdge prevTE = pair[1];
			GroundMovementWriter.Edge curEdge = gmw.getEdgeWithID(Integer.parseInt(pair[0].getId()));
			GroundMovementWriter.Edge prevEdge = gmw.getEdgeWithID(Integer.parseInt(pair[1].getId()));
			
			int countStraight = getCount(curEdge, prevEdge, countsStraights);
			int countTurn = getCount(curEdge, prevEdge, countsTurns);
			
			//System.out.println("Straight:" + countStraight + ", Turn:" + countTurn);
			
			// any value takes precedence over a "null" (-1), so always pick the greater one
			// if equal, then calc angle and use that with threshold
			
			String s;
			String st;
			if (countStraight > countTurn) {
				st = "straight";
				s = SEPARATOR + st + SEPARATOR + "a" + SEPARATOR + "";
			} else if (countTurn > countStraight) {
				st = "turn";
				s = SEPARATOR + st + SEPARATOR + "a" + SEPARATOR + "";
			} else { // they're equal - so calc
				double angle = AutoTaxiways.angleBetweenEdges(curTE, prevTE);
				boolean turn = angle > 30;
				
				String type = (countStraight < 0) ? "c" : "b(" + countStraight + ")";
				if (turn) {
					st = "turn";
					s = SEPARATOR + st + SEPARATOR + type + SEPARATOR + angle;
				} else {
					st = "straight";
					s = SEPARATOR + st + SEPARATOR + type + SEPARATOR + angle;
				}
			}
			
			if (outputStyleIsGMFormat) {
				System.out.println(";" + pair[0].getId() + ";" + pair[1].getId() + ";" + st + ";");
			} else {
				System.out.println(pair[0].getId() + "-" + curEdge.specification + SEPARATOR + pair[1].getId() + "-" + prevEdge.specification + s);
			}
		}
		
		// repeat for all runway edges and stand edges
		// RWs are straight, stands are turns
		for (int i : runwayExitEdgeIDs) {
			if (outputStyleIsGMFormat) {
				System.out.println(";" + i + ";-1;turn;");//System.out.println(";" + i + ";-1;straight;");
			} else {
				//System.out.println(pair[0].getId() + "-" + curEdge.specification + SEPARATOR + pair[1].getId() + "-" + prevEdge.specification + s);
			}
		}
		for (int i : standEdgeIDs) {
			if (outputStyleIsGMFormat) {
				System.out.println(";" + i + ";-1;turn;");
			} else {
				//System.out.println(pair[0].getId() + "-" + curEdge.specification + SEPARATOR + pair[1].getId() + "-" + prevEdge.specification + s);
			}
		}
	}
	
	/**
	 * add 1 to the count for a given (edge, previousEdge) pair
	 */
	private static void addOneToCount(GroundMovementWriter.Edge curEdge, GroundMovementWriter.Edge prevEdge, Map<Integer, Map<Integer, Integer>> counts) {
		int curEdgeID = (curEdge != null) ? curEdge.getSeqNo() : -1;
		int prevEdgeID = (prevEdge != null) ? prevEdge.getSeqNo() : -1;
		
		 // keys are current, prev
		Map<Integer, Integer> currentEdgeMap = counts.get(curEdgeID);
		
		if (currentEdgeMap == null) {
			currentEdgeMap = new HashMap<>();
			counts.put(curEdgeID, currentEdgeMap);
		}
		
		Integer currentValue = currentEdgeMap.get(prevEdgeID);
		
		if (currentValue == null) {
			currentValue = 1;
		} else {
			currentValue += 1;
		}
		
		currentEdgeMap.put(prevEdgeID, currentValue);
	}
	
	private static int getCount(GroundMovementWriter.Edge curEdge, GroundMovementWriter.Edge prevEdge, Map<Integer, Map<Integer, Integer>> counts) {
		int curEdgeID = (curEdge != null) ? curEdge.getSeqNo() : -1;
		int prevEdgeID = (prevEdge != null) ? prevEdge.getSeqNo() : -1;
		
		 // keys are current, prev
		Map<Integer, Integer> currentEdgeMap = counts.get(curEdgeID);
		
		if (currentEdgeMap == null) {
			return -1;
		}
		
		Integer currentValue = currentEdgeMap.get(prevEdgeID);
		
		if (currentValue == null) {
			return -1;
		} else {
			return currentValue;
		}
	}
}
