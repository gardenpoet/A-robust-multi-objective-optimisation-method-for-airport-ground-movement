package autotaxiways;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

import SBUtils.ArrayTools;

public class ProcessForPython {
	public static void main(String[] args) {
		//GroundMovementWriter gmw = new GroundMovementWriter("I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedwithFlights.txt"); // original snapped data
		GroundMovementWriter gmw = new GroundMovementWriter("C:\\sb\\Dropbox\\Research\\AirportOperations\\FromLincoln\\fuzzyMAN\\MAN_GM_SnappedwithFlights_AndAllPredictRoutes.txt"); // with extra paths added for all stands
		String anglesFile = "I:\\Data\\ManchesterAirport\\Processed\\MAN_GM_SnappedwithFlights_EdgeAngles.txt";
		boolean first;
		
		System.out.print("nodes = [");
		
		first = true;
		for (GroundMovementWriter.Node node : gmw.getNodes()) {
			if (first) {
				first = false;
			} else {
				System.out.print(", ");
			}
			
			System.out.print("[" + node.getSeqNo() + "," + node.getX() + "," + node.getY() + "," + node.getLatitude() + "," + node.getLongitude() + ",'" + node.getName() + "','" + node.getSpecification() + "']");
		}
		
		System.out.println("]");
		
		System.out.print("edges = [");
		
		first = true;
		for (GroundMovementWriter.Edge edge : gmw.getEdges()) {
			if (first) {
				first = false;
			} else {
				System.out.print(", ");
			}
			
			System.out.print("[" + edge.getSeqNo() + "," + edge.getStartNode() + "," + edge.getEndNode() + ",0," + edge.getLength() + "]");
		}
		
		System.out.println("]");
		
		System.out.print("aircrafts = [");
		
		first = true;
		for (GroundMovementWriter.Aircraft a : gmw.getAircraft()) {
			if (first) {
				first = false;
			} else {
				System.out.print(", ");
			}
			
			String routeIDString = "[" + ArrayTools.toString(a.getRouteIDs(), ",") + "],";
			//String runwayString = a.getRunwayUsed() + ",";
			
			System.out.print("[" + a.getSeqNo() + ",'" + a.getType() + "'," + a.getStartNode() + "," + a.getEndNode() + ",[" + ArrayTools.toString(a.getStartTime(), ",") + "],[" + ArrayTools.toString(a.getEndTime(), ",") + "]," + a.getAppearanceTime() + "," + routeIDString + a.getSpeedProfile() + "," + a.getSpeedMin() + "," + a.getSpeedIdeal() + "," + a.getSpeedMax() + "," + a.getWeightClass() + "," + a.getSidRoute() + "," + a.getTakeoffSpeedGroup() + "," + a.getRunwayUsed() + "]");
		}
		
		System.out.println("]");
		
		System.out.print("routes = {");
		
		first = true;
		for (GroundMovementWriter.Route r : gmw.getRoutes()) {
			if (first) {
				first = false;
			} else {
				System.out.print(", ");
			}
			
			System.out.print(r.getSeqNo() + ":[" + ArrayTools.toString(r.getPath(), ",") + "]");
		}
		
		System.out.println("}");
		
		System.out.print("angles = [");
		
		first = true;
		try {
			BufferedReader in = new BufferedReader(new FileReader(anglesFile));
			
			String line;
			while ((line = in.readLine()) != null) {
				if (line.startsWith(";")) {
					if (first) {
						first = false;
					} else {
						System.out.print(", ");
					}
					
					System.out.print("[" + line.substring(1, line.length() - 1).replace(";", ",") + "]");
				}
			}
			
			in.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
		
		System.out.println("]");
	}
}
