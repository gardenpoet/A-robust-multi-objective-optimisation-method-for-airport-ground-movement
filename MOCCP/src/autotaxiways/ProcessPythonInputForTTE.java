package autotaxiways;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

import SBUtils.ArrayTools;

public class ProcessPythonInputForTTE {
	private final static String SEPARATOR = "\t";
	
	/**
	 * Note - now only used for the debugging bits - which edges are covered by routes?
	 * 	 * Takes the python-generated matlab input and a GM file (assumes that the two are for the same taxiway graph, and that rows correspond to aircraft IDs)
	 * Outputs original rows with traffic levels at zero, and extra duplicate rows needed to complete the picture 
	 * for multiple operating modes and arr/deps (also adds ID)
	 * 
	 * can also output some debug stuff - which edge-edges aren't covered? TODO could add extra routes for these
	 */
	public static void main(String[] args) {
		String inputMatlabFile = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\ProcessingMAN_RavNoLogs.txt"; // file used for training from Excel
		String gmFile = "C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights.txt"; // 
		int[] opModes = {0, 1};
		int[] types = {0, 1}; // dep,arr
		
		// ============== end of config =============
		
		// read graph
		GroundMovementWriter gmw = new GroundMovementWriter(gmFile);
		AutoTaxiways autoTaxiways = new AutoTaxiways(gmw);
		
		// keep track of all edges covered by data
		Map<Integer,Map<Integer,Integer>> allEdgeCounts = new HashMap<>(); // this will store counts of data points for each edge; inner keys are edge IDs, outer keys are "previous" edge IDs or null for start edges
		
		
		// read python-generated input file
		try {
			BufferedReader in = new BufferedReader(new FileReader(inputMatlabFile));
			
			int id = 1;
			String line;
			while ((line = in.readLine()) != null) {
				// cols are:  type,distance,angle_error,distance_long,operation_mode,angle,QDepDep,QDepArr,QArrDep,QArrArr,NDepDep,NDepArr,NArrDep,NArrArr,taxiTime
				String[] cols = line.split(SEPARATOR);
				
				String type = cols[0].trim();
				String distance = cols[1].trim();
				String angle_error = cols[2].trim();
				String distance_long = cols[3].trim();
				String operation_mode = cols[4].trim();
				String angle = cols[5].trim();
				String QDepDep = cols[6].trim();
				String QDepArr = cols[7].trim();
				String QArrDep = cols[8].trim();
				String QArrArr = cols[9].trim();
				String NDepDep = cols[10].trim();
				String NDepArr = cols[11].trim();
				String NArrDep = cols[12].trim();
				String NArrArr = cols[13].trim();
				String taxiTime = cols[14].trim();
				
				// now, output a row for this route, for the product of opModes and arr/deps
				// the departures will also be duplicated with / without u-turns so we can get an average time for those
				for (int replacedOpMode : opModes) {
					for (int replacedType : types) {
						if (replacedType == 0) { // dep
							System.out.println(ArrayTools.toString(new Object[]{replacedType,distance,0,distance_long,replacedOpMode,angle,0,0,0,0,0,0,0,0,id}, SEPARATOR));
							System.out.println(ArrayTools.toString(new Object[]{replacedType,distance,2,distance_long,replacedOpMode,angle,0,0,0,0,0,0,0,0,id}, SEPARATOR));
						} else {
							System.out.println(ArrayTools.toString(new Object[]{replacedType,distance,0,distance_long,replacedOpMode,angle,0,0,0,0,0,0,0,0,id}, SEPARATOR));
						}
					}
				}
				//System.out.println(ArrayTools.toString(new Object[]{type,distance,angle_error,distance_long,operation_mode,angle,0,0,0,0,0,0,0,0,id}, SEPARATOR));
				
				//System.out.println(ArrayTools.toString(gmw.getRoutes().get(id - 1).getPath()));
//				double d = 0;
//				for (int eid : gmw.getRoutes().get(id - 1).getPath()) {
//					d += gmw.getEdgeWithID(eid).getLength();
//				}
//				System.out.println(d);
				System.out.println("Processing route " + id);
				processRouteEdgeCounts(allEdgeCounts, gmw.getRoute(id).getPath());
				
				id++;
			}
			
			in.close();
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
		
		System.out.println(allEdgeCounts.toString());
		
		List<TaxiEdge[]> allTransitions = autoTaxiways.getAllEdgeTransitions(true);
		Set<TaxiEdge> allStartEdges = autoTaxiways.getAllStartEdges();
		
		for (TaxiEdge te : allStartEdges) {
			int id = Integer.parseInt(te.getId());
			
			if (allEdgeCounts.get(null).get(id) == null) {
				System.out.println("No count for start " + id + "(" + te.getMeta() + ")");
			}
		}
		System.out.println("==============");
		for (TaxiEdge[] te : allTransitions) {
			int id0 = Integer.parseInt(te[0].getId());
			int id1 = Integer.parseInt(te[1].getId());
			
			
			
			if ((allEdgeCounts.get(id0) == null) || (allEdgeCounts.get(id0).get(id1) == null)) {
				System.out.println("No count for " + id0 + "(" + te[0].getMeta() + ")" + " > " + id1 + "(" + te[1].getMeta() + ")");
			}
		}
		System.out.println(Arrays.toString(gmw.getRoute(723).getPath()));
	}

	private static void processRouteEdgeCounts(Map<Integer,Map<Integer,Integer>> counts, int[] edges) {
		Integer previousEdge = null;
		
		for (int currentEdge : edges) {
			System.out.println("Edge " + previousEdge + ">" + currentEdge);
			
			Map<Integer,Integer> countsForPrevEdge = counts.get(previousEdge);
			if (countsForPrevEdge == null) {
				countsForPrevEdge = new HashMap<>();
				counts.put(previousEdge, countsForPrevEdge);
			}
			
			Integer i = countsForPrevEdge.get(currentEdge);
			if (i == null) {
				i = 0;
			}
			
			countsForPrevEdge.put(currentEdge, i + 1);
			
			previousEdge = currentEdge;
		}
	}
}
