package qpptwfuzzy;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import qpptwfuzzy.Node.Type;
import fuzzySets.MembershipFn;
import fuzzySets.TriangularMembershipFn;


/**
 * Container for the set of aircraft movement requests that will be input to the routing algorithm
 * 
 */
public class AircraftStore {
	private Set<Aircraft> aircrafts;
	private TaxiwayGraph taxiwayGraph;
	private double earliestTimestamp;
	private double latestTimestamp;
	private boolean fixACTimes;
	private long runwaySeparationTime;
	private RunwayManager runwayManager;
	
	/**
	 * @param taxiwayGraph - used to get objects for origin/destination nodes
	 */
	public AircraftStore(TaxiwayGraph taxiwayGraph, boolean fixACTimes) {
		this.aircrafts = new TreeSet<Aircraft>();
		this.taxiwayGraph = taxiwayGraph;
		this.fixACTimes = fixACTimes;
		this.runwaySeparationTime = 2 * 60 * 1000; // currently fixed to 2 mins
		if (this.fixACTimes) {
			this.runwayManager = new RunwayManager();
		} else {
			this.runwayManager = null;
		}
	}
	
	public Set<Aircraft> getAircrafts() {
		return this.aircrafts;
	}
	
	/**get all aircraft with both start and end scheduled times within the period (ignores unknown / undefined times)*/
	public Set<Aircraft> getAircraftsForTimePeriod(double startInclusive, double endExclusive) {
		Set<Aircraft> rval = new TreeSet<Aircraft>();
		for (Aircraft a : this.aircrafts) {
//			if (a.getType()== qpptwfuzzy.Aircraft.Type.ARRIVAL) {
//				continue;  // Skip departure aircraft
//			}
			if (((a.getOriginTime().lowerBound() < 0) || ((a.getOriginTime().lowerBound() >= startInclusive) && (a.getOriginTime().upperBound() < endExclusive))) && ((a.getDestinationTime().upperBound() < 0) || ((a.getDestinationTime().upperBound() >= startInclusive) && (a.getDestinationTime().upperBound() < endExclusive)))) {
				rval.add(a);
			}
//			rval.add(a); // for debug simulator with 1 aircraft
		}
		
		return rval;
	}
	
	public double getEarliestTimestamp() {
		return earliestTimestamp;
	}
	
	public double getLatestTimestamp() {
		return latestTimestamp;
	}
	
	public void readDataFileAndInitialise(String filename) {
		this.readData(filename, null, null, true);
	}
	
	public void readDataFileAndResetRunwayNodes(String filename, Node startNodeForArrivals, Node endNodeForDepartures, boolean includeTows) {
		this.readData(filename, startNodeForArrivals, endNodeForDepartures, includeTows);
	}
	
	/**just fixes destination/origin times*/
	public void makeACTimesRelativeToEarliestTimestamp() {
		for (Aircraft a : this.aircrafts) {
			// preserve -1 "unknown" values
			double destLB = a.getDestinationTime().lowerBound();
			destLB = (destLB < 0) ? destLB : destLB - this.earliestTimestamp;
			double destM = a.getDestinationTime().modal();
			destM = (destM < 0) ? destM : destM - this.earliestTimestamp;
			double destUB = a.getDestinationTime().upperBound();
			destUB = (destUB < 0) ? destUB : destUB - this.earliestTimestamp;
			double orgLB = a.getOriginTime().lowerBound();
			orgLB = (orgLB < 0) ? orgLB : orgLB - this.earliestTimestamp;
			double orgM = a.getOriginTime().modal();
			orgM = (orgM < 0) ? orgM : orgM - this.earliestTimestamp; 
			double orgUB = a.getOriginTime().upperBound();
			orgUB = (orgUB < 0) ? orgUB : orgUB - this.earliestTimestamp;
			
			a.setDestinationTime(new TriangularMembershipFn(destLB, destM, destUB));
			a.setOriginTime(new TriangularMembershipFn(orgLB, orgM, orgUB));
		}
		this.latestTimestamp -= this.earliestTimestamp;
		this.earliestTimestamp = 0;
	}
	
	/**read data from GM file and initialise - ASSUMES that aircraft are in time order for fixing runway times/separations */
	private void readData(String filename, Node arrivalsNode, Node departuresNode, boolean includeTows) {
		this.earliestTimestamp = Long.MAX_VALUE;
		this.latestTimestamp = Long.MIN_VALUE;
		
		try {
			Map<String, Node> nodes = this.taxiwayGraph.getNodes();
			BufferedReader in = new BufferedReader(new FileReader(filename));
			
			int stage = -1; // stage 0=nodes,1=edges,2=aircraft
			Map<String,Integer> indices = new HashMap<String,Integer>(); // somewhere to keep column indices
			String line;
			
			fileLoop:
			while ((line = in.readLine()) != null) {
				//System.out.println(line);
				if (line.startsWith("%SECTION%")) {
					if (line.contains("Nodes")) {
						stage = 0;
					} else if (line.contains("Edges")) {
						stage = 1;
					} else if (line.contains("Aircraft")) { // this is done elsewhere at the moment
						stage = 2;
					} else {
						stage = -1; // ignore other data
					}
				} else if (line.startsWith("%FIELDS%")) {
					indices.clear();
					String[] headings = line.split(";");
					for (int i = 0; i < headings.length; i++) {
						indices.put(headings[i], i);
					}
				} else if (line.startsWith("%DESCRIPTION%")) {
					/*do nothing?*/
				} else if (line.startsWith("%")) {
					/*do nothing?*/
				} else { // a data line
					String[] cols = line.split(";");
					
					if (stage == 2) {
						String id = cols[indices.get("aircraft_id")];
						Aircraft.Type type = Aircraft.Type.valueOf(cols[indices.get("type")].toUpperCase());
						
						if (!includeTows && (type == Aircraft.Type.OTHER)) {
							continue fileLoop;
						}
						
						Node origin = null;
						Node destination = null;
						
						if (type == Aircraft.Type.ARRIVAL) {
							origin = arrivalsNode;
						}

						if (type == Aircraft.Type.DEPARTURE) {
							destination = departuresNode;
						}
						
						if (origin == null) {
							origin = nodes.get(cols[indices.get("start_node")]);
						}
						
						if (destination == null) {
							destination = nodes.get(cols[indices.get("end_node")]);
						}
						
						String strOriginTimes = cols[indices.get("start_time")];
						String[] originTimes = strOriginTimes.substring(1, strOriginTimes.length() - 1).replaceAll("inf", "-1").split(","); // strip [] and split by commas
						MembershipFn originTime = new TriangularMembershipFn(Long.parseLong(originTimes[0]), Long.parseLong(originTimes[1]), Long.parseLong(originTimes[2]));
						
						String strDestinationTimes = cols[indices.get("end_time")];
						String[] destinationTimes = strDestinationTimes.substring(1, strDestinationTimes.length() - 1).replaceAll("inf", "-1").split(","); // strip [] and split by commas
						MembershipFn destinationTime = new TriangularMembershipFn(Long.parseLong(destinationTimes[0]), Long.parseLong(destinationTimes[1]), Long.parseLong(destinationTimes[2]));
						
						//a.speedProfile = Integer.parseInt(cols[indices.get("speed_profile")]);

						Aircraft a = new Aircraft(id, type, origin, destination, originTime, destinationTime);
//						if (originEarliestTime > -1) {
//							a.setOriginEarliestTime(originEarliestTime);
//						}
//						if (originLatestTime > -1) {
//							a.setOriginLatestTime(originLatestTime);
//						}
//						if (destinationEarliestTime > -1) {
//							a.setDestinationEarliestTime(destinationEarliestTime);
//						}
//						if (destinationLatestTime > -1) {
//							a.setDestinationLatestTime(destinationLatestTime);
//						}
						fixTimesIfNecessary(a);
						this.aircrafts.add(a);
						
						if ((originTime.lowerBound() < earliestTimestamp) && (originTime.lowerBound() > -1)) { // only update if a timestamp is specified 
							earliestTimestamp = originTime.lowerBound();
						}
						if (destinationTime.upperBound() > latestTimestamp) {
							latestTimestamp = destinationTime.upperBound();
						}
					}
				}
			} // end of loop over file
			
			in.close();
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
	}
	
	/**look for existing aircraft that will be using the same runway at the same time, if necessary, */
	private void fixTimesIfNecessary(Aircraft a) {
		if (!fixACTimes) {
			return;
		}
		
		// try to add to runway, this will update the scheduled times as needed to accommodate previous reservations
		this.runwayManager.checkAndBook(a);
//		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd' 'HH:mm:ss'Z'");
//		System.out.println(a + " " + sdf.format(a.originScheduledTime) + " " + sdf.format(a.destinationScheduledTime));
//		if (this.runwayManager.checkAndBook(a) >= 0) {
//			System.out.println("   - changed to " + a + " " + sdf.format(a.originScheduledTime) + " " + sdf.format(a.destinationScheduledTime));
//		}
	}
		
	/**this keeps track of the runways being used by the aircraft. May be useful in the simulator too,
	 * but here it's used to fix scheduled times that are the same (shouldn't be an issue if we get real data
	 * with actual runway times rather than scheduled)
	 */
	private class RunwayManager {
		/**reservations for each runway - RunwayID>List of reservations (sorted by ascending time)*/
		Map<String,List<Reservation>> reservations;
		
		public RunwayManager() {
			this.reservations = new TreeMap<String,List<Reservation>>();
		}
		
		/**
		 * check that the given aircraft's runway time is acceptable (ie falls in a big enough window),
		 * and book a slot for it on the runway
		 * for arrivals, this means 2 mins before scheduled time
		 * for deps, this means 2 mins after scheduled time
		 * for "other" movements, this does nothing
		 * 
		 * if time isn't, then push it back until it is
		 * @return updated scheduled time or -1 if no change
		 * */
		public double checkAndBook(Aircraft a) {
			boolean arrival;
			if (a.getOriginNode().getType() == Type.RUNWAY) {
				arrival = true;
			} else if (a.getOriginNode().getType() == Type.RUNWAY) {
				arrival = false;
			} else {
				return -1;
			}
			
			// get existing reservations, add runway if needed
			String runway = arrival ? a.getOriginNode().getMetaName() : a.getDestinationNode().getMetaName();
			List<Reservation> reservationsForRunway = this.reservations.get(runway);
			if (reservationsForRunway == null) {
				reservationsForRunway = addRunway(runway);
			}

			double aircraftRunwayBeginTime = arrival ? a.getOriginTime().modal() - runwaySeparationTime : a.getDestinationTime().modal();
			double aircraftRunwayEndTime = arrival ? a.getOriginTime().modal() : a.getDestinationTime().modal() + runwaySeparationTime;
			
			// iterate over reservations until we either reach the end or 
			// until we reach a gap that's after the AC's sched time and is long enough
			int positionToInsertAfter = -1;
			for (int i = 0; i < reservationsForRunway.size(); i++) {
				// does this reservation end before this AC's sched time? if it does, look at next
				if (reservationsForRunway.get(i).endTime < aircraftRunwayBeginTime) {
					positionToInsertAfter = i;
					continue;
				}
					
				// we only get here if we're in the territory of the AC's sched time
				// if there are no more reservations, stop looking. We'll add the reservation to the end of the list. (that is, after this one)
				if (i >= (reservationsForRunway.size() - 1)) {
					positionToInsertAfter = i;
					break;
				}
				
				// is there another reservation in the future? if it starts later than the slot needed for this AC, we've found our insert point
				if (reservationsForRunway.get(i + 1).startTime > aircraftRunwayEndTime) {
					positionToInsertAfter = i;
					break;
				}

				// move on and look at next possible slot
				positionToInsertAfter = i;
			}
							
			// if inserting after another reservation, does the other reservation end after our sched time? if so, update it
			boolean timesUpdated = false;
			if ((positionToInsertAfter > 0) && (positionToInsertAfter < reservationsForRunway.size())) {
				if (reservationsForRunway.get(positionToInsertAfter).endTime >= aircraftRunwayBeginTime) {
					timesUpdated = true;
					aircraftRunwayBeginTime = reservationsForRunway.get(positionToInsertAfter).endTime;
					aircraftRunwayEndTime = aircraftRunwayBeginTime + runwaySeparationTime;
				}
			}
			
			// book a slot
			((ArrayList<Reservation>)reservationsForRunway).add(positionToInsertAfter + 1, new Reservation(aircraftRunwayBeginTime, aircraftRunwayEndTime, a));
			
			// update AC with new times if necessary, and return
			if (timesUpdated) {
				if (arrival) {
					a.setOriginTime(new TriangularMembershipFn(aircraftRunwayEndTime, aircraftRunwayEndTime, aircraftRunwayEndTime));
					return aircraftRunwayEndTime;
				} else {
					a.setDestinationTime(new TriangularMembershipFn(aircraftRunwayBeginTime, aircraftRunwayBeginTime, aircraftRunwayBeginTime));
					return aircraftRunwayBeginTime;
				}
			}
			
			return -1;
		}
		
		private List<Reservation> addRunway(String runwayID) {
			List<Reservation> l = new ArrayList<Reservation>();
			this.reservations.put(runwayID, l);
			return l;
		}
		
		private class Reservation {
			double startTime;
			double endTime;
			@SuppressWarnings("unused")
			Aircraft aircraft;
			public Reservation(double startTime, double endTime, Aircraft aircraft) {
				this.startTime = startTime;
				this.endTime = endTime;
				this.aircraft = aircraft;
			}
			@SuppressWarnings("unused")
			public boolean coversTime(double time, double alpha) {
				return (time >= startTime) && (time <= endTime);
			}
		}
	} // end of RunwayManager class
}
