package misc;

import SBUtils.ArrayTools;
import autotaxiways.GroundMovementWriter;

public class DebugFuzzyMANRoutes {

	// trying to work out why we have arrivals travelling south
	public static void main(String[] args) {
		//layout used by routing code
		GroundMovementWriter gmw = new GroundMovementWriter("C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt");
		
		// find routes with transitions from edge 498 to 497 (ie south)
		for (GroundMovementWriter.Route r : gmw.getRoutes()) {
			//System.out.println("checking route " + r);
			int prev = r.getPath()[0];
			boolean match = false;
			for (int i : r.getPath()) {
				if ((prev == 498) && (i == 497)) {
					match = true;
					break;
				}
				prev = i;
			}
			
			if (match) {
				// now, find an AC with that route
				for (GroundMovementWriter.Aircraft a : gmw.getAircraft()) {
					if (ArrayTools.contains(a.getRouteIDs(), r.getSeqNo())) {
						System.out.println(a.getSeqNo() + ", " + a.getType());
					}
				}
			}
		}
	}

}
