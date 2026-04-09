package misc;

import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.HashMap;
import java.util.Map;

import autotaxiways.AutoTaxiways;
import SBUtils.ArrayTools;
import uk.me.jstott.jcoord.LatLng;

public class RecalcGMEdgeLengths {

	// the edge lengths in GM files were originally incorrect (lat/lng were there wrong way round before calculation)
	// this will re-read the node coords and re-write the edge detail with correct lengths
	@SuppressWarnings("unused")
	public static void main(String[] args) {
		String inFile = "MAN_GM.txt";
		String outFile = inFile + "_correctedLengths.txt";
		String inTaxiTimes = null;//"MAN_GM_EdgeTaxiTimes-20131105_090000-20131112_085900.txt"; // set null if this is to be ignored
		String outTaxiTimes = (inTaxiTimes == null) ? null : inTaxiTimes + "_correctedLengths.txt"; 
		
		Map<String,LatLng> nodes = new HashMap<String,LatLng>();
		Map<String,Double> edgeLengths = new HashMap<String,Double>();
		
		// assumes fixed format for simplicity
		try {
			BufferedReader in = new BufferedReader(new FileReader(inFile));
			PrintStream out = new PrintStream(new FileOutputStream(outFile));
			//PrintStream out = System.out;
			BufferedReader inTT = null;
			PrintStream outTT = null;
			if (inTaxiTimes != null) {
				inTT = new BufferedReader(new FileReader(inTaxiTimes));
				outTT = new PrintStream(new FileOutputStream(outTaxiTimes));
			}
			
			boolean inNodesSection = false;
			boolean inEdgesSection = false;
			
			String line;
			while ((line = in.readLine()) != null) {
				if (line.startsWith("%SECTION%")) {
					inNodesSection = false;
					inEdgesSection = false;
					
					if (line.contains("Nodes")) {
						inNodesSection = true;
					} else if (line.contains("Edges")) {
						inEdgesSection = true;
					}
				} else if (!line.contains("FIELDS") && !line.contains("DESCRIPTION") && !line.contains("END")) {
					if (inNodesSection) {
						String[] cols = line.split(";", -1);
						String id = cols[1];
						double lat = Double.parseDouble(cols[4]);
						double lon = Double.parseDouble(cols[5]);
						nodes.put(id, new LatLng(lat, lon));
					}
					
					if (inEdgesSection) {
						String[] cols = line.split(";", -1);
						String id = cols[1];
						String node0 = cols[2];
						String node1 = cols[3];

						LatLng ll0 = nodes.get(node0);
						LatLng ll1 = nodes.get(node1);
						
						double distance = AutoTaxiways.distance(ll0, ll1);
						edgeLengths.put(id, distance);
						
						cols[5] = Double.toString(distance);
						cols[7] = cols[5]; // traversal time is just equal to distance
								
						for (int i = 0; i < cols.length; i++) {
							line = ArrayTools.toString(cols, ";");
						}
					}
				}
				
				out.println(line);
			}
			
			if (inTT != null) {
				while ((line = inTT.readLine()) != null) {
					if (!line.startsWith("AircraftSeqNoAndLabel")) { // not the header
						String[] cols = line.split(",");
						String edgeID = cols[3];
						//System.out.println(edgeID + "," + cols[4] + "," + edgeLengths.get(edgeID));
						cols[4] = Double.toString(edgeLengths.get(edgeID));
						line = ArrayTools.toString(cols, ",");
					}
					
					outTT.println(line);
				}
			}
			
			in.close();
			out.close();
			if (inTT != null) {
				inTT.close();
				outTT.close();
			}
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
	}

}
