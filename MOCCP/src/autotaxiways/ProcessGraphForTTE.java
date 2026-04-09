package autotaxiways;

//import qpptw.TaxiwayGraph;

/**
 * Reads a GM file to get graph
 * Take a few user-specified options on operating mode etc
 * Generates the inputs for TTE in matlab
 *  - for each possible edge transition, this includes the angle (given previous edge) and the distance along the current edge
 *  - also for gate and runway edges with no transitions before them
 *  - these are duplicated to cover all operating modes and deps/arrs
 */
public class ProcessGraphForTTE {
	public static final String SEPARATOR = "\t";
	
	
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
		
		String gmFile = "C:\\sb\\github-gmtools\\export\\examples\\MAN_OSM_GM.txt";
		int[] opModes = {0, 1};
		int[] types = {0, 1};
		
		// ============== end of config =============
		

		// read graph
		GroundMovementWriter gmw = new GroundMovementWriter(gmFile);
		AutoTaxiways autoTaxiways = new AutoTaxiways(gmw);
		
		// iterate over all possible edge transitions
		for (TaxiEdge[] te : autoTaxiways.getAllEdgeTransitions(false)) {
			// for this transition, generate a line for each op mode and type
			
			//System.out.println(te[0].getId() + "," + te[1].getId() + ":");
					
			// distance is just length of this edge
			double distance = te[1].getLength();
			
			// was using base 10 in excel for raw data
			double log_distance = Math.log10(distance + 1);
			
			double angle = AutoTaxiways.angleBetweenEdges(te[0], te[1]);
			double log_angle = Math.log10(angle + 1);
			
			// distance_long - is the length of this edge (or this and the one before if angle is below threshold) over a threshold?
			// in python this was sections with (angle < 30 deg) && (length > 500m)
			//   ... here two edges can only be up to 100m so we'll say it's straight if it's less than 6deg
			double distance_long;
			if (angle < 6) {
				distance_long = distance;
			} else {
				distance_long = 0;
			}
			
			// angle error is zero for non-start edges
			double angle_error = 0;
						
			for (int opMode : opModes) {
				for (int type : types) {
					//rav
					//System.out.println(type + SEPARATOR + distance + SEPARATOR + angle_error + SEPARATOR + distance_long + SEPARATOR + opMode + SEPARATOR + log_distance + SEPARATOR + log_angle + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + te[0].getId() + SEPARATOR + te[1].getId());
					
					//rav no logs
					System.out.println(type + SEPARATOR + distance + SEPARATOR + angle_error + SEPARATOR + distance_long + SEPARATOR + opMode + SEPARATOR + angle + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + te[0].getId() + SEPARATOR + te[1].getId());
				}
			}
		}
		
		
		// iterate over all possible start edges (RW and gates)
		for (TaxiEdge te : autoTaxiways.getAllStartEdges()) {
			// for this edge, generate a line for each op mode and type
			
			//System.out.println(te.getId() + ":");
			
			// distance is just length of this edge
			double distance = te.getLength();
			
			// was using base 10 in excel for raw data
			double log_distance = Math.log10(distance + 1);
			
			double angle = 0;
			double log_angle = Math.log10(angle + 1);
			
			// distance_long - is the length of this edge (or this and the one before if angle is below threshold) over a threshold?
			// in python this was sections with (angle < 30 deg) && (length > 500m)
			//   ... here two edges can only be up to 100m so we'll say it's straight if it's less than 6deg
			double distance_long = 0;
						
			for (int opMode : opModes) {
				for (int type : types) {
					// angle error - for manchester this is just 2 for deps, 0 for arrs
					double angle_error = (type == 0) ? 2 : 0;
					
					//rav
					//System.out.println(type + SEPARATOR + distance + SEPARATOR + angle_error + SEPARATOR + distance_long + SEPARATOR + opMode + SEPARATOR + log_distance + SEPARATOR + log_angle + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + -1 + SEPARATOR + te.getId());
					
					//rav no logs
					System.out.println(type + SEPARATOR + distance + SEPARATOR + angle_error + SEPARATOR + distance_long + SEPARATOR + opMode + SEPARATOR + angle + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + 0 + SEPARATOR + -1 + SEPARATOR + te.getId());
				}
			}
		}
	}
}
