package misc;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.Map.Entry;

import autotaxiways.AutoTaxiways;
import autotaxiways.AutoTaxiways.Runway;
import autotaxiways.GroundMovementWriter;
import autotaxiways.GroundMovementWriter.Aircraft;
import autotaxiways.GroundMovementWriter.Aircraft.Type;
import autotaxiways.TaxiNode;

public class OperatingMode {
	// NB - excel spreadsheet on results is MAN_Flights_OpMode.xlsx - on desktop and in AirOps/Data/MAN/Processed
	private static final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH:mm:ss");
	
	public static void main(String[] args) {
		// what's the operating mode of the airport?
		String inGM = "MAN_GM_withFlights-20131105_090000-20131112_085900.txt"; // 5/11/2013 was a tuesday
		
		GroundMovementWriter gmw = new GroundMovementWriter(inGM);
		AutoTaxiways at = new AutoTaxiways(gmw);
		
		System.out.println("Found " + at.getRunways().size() + " runways:");
		for (Entry<String, Runway> e : at.getRunways().entrySet()) {
			System.out.println(e.getKey());
			
			//ArrayTools.dump(e.getValue().getEntranceNodes1().toArray());
			//ArrayTools.dump(e.getValue().getEntranceNodes2().toArray());
		}

		System.out.println("Node\tRunwayForArrivals\tRunwayForDepartures");
		Map<TaxiNode,String[]> runwaysForNodes = at.determineRunwaysForNodes();
		for (Entry<TaxiNode,String[]> e : runwaysForNodes.entrySet()) {
			System.out.println(e.getKey().getId() + "\t" + e.getValue()[0] + "\t" + e.getValue()[1]);
		}
		
		// get aircraft and sort by time
		Aircraft[] as = gmw.getAircraft().toArray(new Aircraft[gmw.getAircraft().size()]);
		Arrays.sort(as, new Comparator<Aircraft>() {
			@Override
			public int compare(Aircraft a1, Aircraft a2) {
				// sort by timestamp
				long ts1 = a1.getType()==Type.arrival?a1.getStartTime()[0]:a1.getEndTime()[0];
				long ts2 = a2.getType()==Type.arrival?a2.getStartTime()[0]:a2.getEndTime()[0];
				
				return Long.compare(ts1, ts2);
			}
		});
		
		// loop over the aircraft
		System.out.println("ACID\tType\tTime\tHRTime\tRunway\tRunwayAccessNode\tTotalTaxiTime\tStartNode\tEndNode");
		for (Aircraft a : as) {
			if (a.getType()==Type.arrival) {
				TaxiNode tn = at.getNodeByGMWId(a.getStartNode());
				String runway = runwaysForNodes.get(tn)[0];
				long time = a.getStartTime()[0];
				long etime = a.getEndTime()[0];
				System.out.println(a.getSeqNo() + "\t" + "A" + "\t" + time + "\t" + sdf.format(time) + "\t" + runway + "\t" + tn.getId() + "\t" + ((etime-time)/60000) + "\t" + a.getStartNode() + "\t" + a.getEndNode());
			} else if (a.getType()==Type.departure) {
				TaxiNode tn = at.getNodeByGMWId(a.getEndNode());
				String runway = runwaysForNodes.get(tn)[1];
				long time = a.getEndTime()[0];
				long stime = a.getStartTime()[0];
				System.out.println(a.getSeqNo() + "\t" + "D" + "\t" + time + "\t" + sdf.format(time) + "\t" + runway + "\t" + tn.getId() + "\t" + ((time-stime)/60000) + "\t" + a.getStartNode() + "\t" + a.getEndNode());
			}
		}
		
		// TODO output changes. so TS:runway X appears to be being used for deps/arrs (for man, we know three modes, so use those?)
	}
}
