package misc;

import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.HashMap;
import java.util.Map;

public class AnalyseWaits {

	public static void main(String[] args) {
		// takes a SimlatorAircraftMovements file as an input
		// outputs all waits + lengths and AC ID's
		String inputFile = (args.length < 1) ? "testACMovements.txt" : args[0];
		String outputFile = (args.length < 2) ? "Waits.txt" : args[1];
		
		// file is CSV
		// first column is timestamp, then for each aircraft the following:
		// this.timestamp + separator + this.aircraft.getId() + separator + this.lat + separator + this.lon + separator + (this.waiting ? "waiting" : "notWaiting")
		// ie time,acid,lat,lon,waiting|notWaiting
		
		// so, loop over file
		// create a Map of aircraft that are waiting, with their start times
		// for each AC, see if it's waiting or not
		// if it is, add to map (if not already there)
		// if it isn't, but is in the map, then remove it from the map and output the time
		
		try {
			BufferedReader in = new BufferedReader(new FileReader(inputFile));
			PrintStream out = new PrintStream(new FileOutputStream(outputFile));
			
			Map<String,Double> waitingACs = new HashMap<String, Double>();
			double previousTimestamp = Double.POSITIVE_INFINITY;
			int resetCount = 0;
			int lineNum = 0;
			out.println("Run,AircraftID,WaitStart,WaitEnd,WaitLength");
			
			String line;
			while((line = in.readLine()) != null) {
				lineNum++;
				if (lineNum % 1000000 == 0) {
					System.out.println("Processing line " + lineNum);
				}
				
				String[] cols = line.split(",");
				
				double timestamp = Double.parseDouble(cols[0]);
				
				// if timestamp resets, then clear list of waiting aircraft and start again
				if (timestamp < previousTimestamp) {
					System.out.println("Timestamp reset (" + ++resetCount + ") - " + waitingACs.size() + " still-waiting aircraft cleared.");
					waitingACs.clear();
				}
				
				// move through the aircraft, and process
				for (int i = 1; i < cols.length; i += 5) {
					// check this ac's timestamp matches master - it should!
					if (!cols[i].equals(cols[0])) {
						System.err.println("Timstamp mismatch, col " + i + " on line " + lineNum);
					}
					
					String acID = cols[i + 1];
					String waiting = cols[i + 4];
					
					if (waiting.equals("waiting")) {
						if (!waitingACs.containsKey(acID)) {
							waitingACs.put(acID, Double.valueOf(timestamp));
						}
					} else {
						Double startTime = waitingACs.remove(acID);
						if (startTime != null) {
							out.println(resetCount + "," + acID + "," + startTime + "," + timestamp + "," + (timestamp - startTime));
						}
					}
				}
				
				previousTimestamp = timestamp;
			}
			
			in.close();
			out.close();
			
			System.out.println("All done - written to " + outputFile);
		} catch (IOException e) {
			System.err.println("FAILED");
			e.printStackTrace();
		}
	}

}
