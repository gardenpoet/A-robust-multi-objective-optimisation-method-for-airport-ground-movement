package autotaxiways;

import java.util.List;

import autotaxiways.GroundMovementWriter.Aircraft.Type;
import bak.pcj.list.IntArrayList;
import bak.pcj.list.IntList;

/**
 * This generates a set of flights, each of which takes the n shortest paths from gate to runway (or vice versa)
 * repeated over all gates and runways. The intention is to get full coverage of all likely routes that ACs will take.
 * The output GM file from here will be read by ProcessForPython, this will go into the python script, which will generate
 * an input for matlab, which will predict the times, which will be fed into ProcessGraphForTTE2.
 * 
 * Note - current python script determines mode from data. probably need to add in an extra line to cover that
 * This script can add to the end of the aircraft arrays the mode (0/1)
 */
public class GenerateRoutesForPrediction {
	public static void main(String[] args) {
		GroundMovementWriter gmw = new GroundMovementWriter("I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedwithFlights.txt"); // just need the layout here
		String gmwOut = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt";
		int nShortestPaths = 30;
		
		// ============ end of config =================
		AutoTaxiways at = new AutoTaxiways(gmw);
		
		TaxiNode tn23REntrance = at.getEndRunwayAccess("23R", true);
		TaxiNode tn23RExit = at.getEndRunwayAccess("23R", false);
		TaxiNode tn23LEntrance = at.getEndRunwayAccess("23L", true);
		
		// loop over all stands
		int count = 0;
		for (String standID : at.getStandIDs()) {
			TaxiNode standNode = at.getStand(standID);
			
			// loop over all runways (for now, we assume modes 0 and 1, ie 1 or 2 runways - and for us this means arrivals always on 23R and deps either on 23R or 23L)
			for (int mode = 0; mode < 2; mode++) {
				// for this stand and runway, we want an arrival and a departure
				for (boolean departure : new boolean[]{true, false}) {
					// determine start and end nodes
					TaxiNode startNode, endNode;
					if (departure) {
						startNode = standNode;
						endNode = (mode == 0) ? tn23REntrance : tn23LEntrance;
					} else {
						startNode = tn23RExit;
						endNode = standNode;
					}
					
					// determine n shortest paths
					List<List<TaxiEdge>> shortestPaths = at.getNShortestPaths(startNode, endNode, nShortestPaths, false);
					
					// make times for all ACs different to zero traffic levels
					int time = 0;
					
					// save to GM file. Create a route and an aircraft for each.
					for (int i = 0; i < nShortestPaths; i++) {
						IntList edgeIDs = new IntArrayList();
						for (TaxiEdge te : shortestPaths.get(i)) {
							edgeIDs.add(Integer.parseInt(te.getId()));
						}
						
						GroundMovementWriter.Route r = new GroundMovementWriter.Route(edgeIDs.toArray());
						gmw.addRoute(r);
						GroundMovementWriter.Aircraft a = new GroundMovementWriter.Aircraft(departure?Type.departure:Type.arrival, Integer.parseInt(startNode.getId()), Integer.parseInt(endNode.getId()), new long[]{time,time,time}, new long[]{time+2,time+2,time+2}, 0);
						a.setRouteIDs(new int[]{r.getSeqNo()});
						a.setRunwayUsed(Integer.toString(mode));
						gmw.addAircraft(a);
						
						//System.out.println(r.getSeqNo() + "," + a.getSeqNo() + "," + edgeIDs);
						//at.graphNodesAndEdgesToKML("A"+i, new ArrayList<TaxiNode>(), shortestPaths.get(i));
						
						time+=4;
					}
				}
			}
			
			System.out.println("Done " + count++ + " of " + at.getStandIDs().size());
		}
		
		System.out.println("Writing to " + gmwOut);
		gmw.writeFile(gmwOut);
		System.out.println("All done.");
	}
}
