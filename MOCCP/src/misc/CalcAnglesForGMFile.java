package misc;

import autotaxiways.AutoTaxiways;
import autotaxiways.GroundMovementWriter;

public class CalcAnglesForGMFile {

	public static void main(String[] args) {
		GroundMovementWriter gmw = new GroundMovementWriter("I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedwithFlights.txt");
		AutoTaxiways at = new AutoTaxiways(gmw);
		
		at.graphEdgeAnglesToGMStyleFile("I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedwithFlights_EdgeAngles.txt", true);
	}

}
