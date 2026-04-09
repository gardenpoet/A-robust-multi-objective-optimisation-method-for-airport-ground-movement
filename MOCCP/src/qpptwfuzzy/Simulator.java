package qpptwfuzzy;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Icon;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.KmlFactory;
import de.micromata.opengis.kml.v_2_2_0.ListItemType;
import de.micromata.opengis.kml.v_2_2_0.Placemark;
import de.micromata.opengis.kml.v_2_2_0.Style;
import de.micromata.opengis.kml.v_2_2_0.TimeSpan;
import fuzzySets.TriangularMembershipFn;
import jeep.util.ProgressDisplay;
import qpptwfuzzy.Node.Type;
import qpptwfuzzy.Route.EdgeReservation;
import qpptwfuzzy.Route.PositionInRoute;
import uk.me.jstott.jcoord.LatLng;

/**
 * This class takes a taxiway graph, taxi time estimator, and a set of aircraft with routes, and steps forward in time,
 * moving aircraft around the map. If an aircraft tries to enter an area where another aircraft is present, it will
 * wait until that aircraft has moved.
 * 
 * TODO add arriving aircraft to runway manager. Also need to implement runway reservation logic. (always returns "clear" currently)
 * 
 * To cope with Fuzzy times, currently the start times are all converted into crisp ones by taking the modal value
 */
public class Simulator {
	private boolean DEBUG_MESSAGES = false;
	private boolean PROGRESS_OUTPUT = false;
	
	private static final boolean KEEP_ARRIVALS = false; // enable to keep arrivals on the stand once they've completed.
	private static final double TIME_TO_KEEP_ARRIVALS = 5 * 60 * 1000; // 5 minutes?
	
	private ProgressDisplay progress;
	private int outputProgressEvery = 1; // output progress every n iterations
	
	private static final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'"); // for XML / KML writing of times for animation
	private static final SimpleDateFormat sdfBrief = new SimpleDateFormat("dd/MM HH:mm"); // for XML / KML writing of times for animation
	
	private enum CollisionAvoidanceMethod { /**reserve all neighbouring edges around an ac and prevent others entering*/QPPTWStyle, /**looks for collisions on the path ahead, and stops just before*/LookAhead }
	
	private TaxiwayGraph taxiwayGraph;
	private TaxiTimeEstimator taxiTimeEstimator;
	
	/**the aircraft to route, sorted by the time at which they appear in the system. (for now, this is just the time they start moving
	 * for arrivals, and 10 mins before that for departures)*/
	private Aircraft[] aircrafts;
	
	/**the aircraft*/
	private List<Aircraft> currentAircrafts;
	
	/**gap between updates of the simulator - make smaller for increased smoothness*/
	private long timeInterval;
	
	private double startTime;
	private double endTime;
	private double currentTime;
	
	/**for determining whether we need to stop to avoid collisions*/
	private double minimumGapInMetres;
	
	/**a threshold to detect whether a newly placed aircraft will be in the same spot as an existing one - just a small one to avoid double rounding issues*/
	private static final double PLACEMENT_COLLISION_THRESHOLD_METRES = 1.0;

	/** static record of aircraft positions at each time interval */
	private AircraftPosition[][] aircraftPositions;
	
	/**keep track of whether edges crossing runways are blocked or not*/
	private RunwayCrossingManager runwayCrossingManager;
	
	/**for departures*/
	private static final long MINIMUM_TIME_GAP_BETWEEN_DEPARTING_AIRCRAFT_ON_RUNWAY = 60 * 1000;
	
	/**for arrivals*/
	private static final long MINIMUM_TIME_GAP_BETWEEN_ARRIVING_AIRCRAFT_ON_RUNWAY = 2 * 60 * 1000; 

	private CollisionAvoidanceMethod collisionAvoidanceMethod;
	
	private PrintStream aircraftPositionsOut;
	private static final String APSEPARATOR = ",";
		
	public Simulator(long startTime, long endTime, long timeInterval, Aircraft[] aircrafts, TaxiwayGraph tg, TaxiTimeEstimator tte) {
		this.startTime = startTime;
		this.endTime = endTime;
		this.timeInterval = timeInterval;
		this.aircrafts = aircrafts;
		this.taxiwayGraph = tg;
		this.taxiTimeEstimator = tte;
		
		this.minimumGapInMetres = 60;
		this.aircraftPositions = new AircraftPosition[(int)(1 + ((endTime - startTime) / timeInterval))][];
		this.currentAircrafts = new ArrayList<Aircraft>(aircrafts.length);
		
		this.runwayCrossingManager = new RunwayCrossingManager(startTime, new String[0]);
		
		this.collisionAvoidanceMethod = CollisionAvoidanceMethod.LookAhead;
		
		this.currentTime = -1;
		
		this.progress = null;
		
		this.aircraftPositionsOut = null;
	}
	
	public void enableDebugMessages(boolean b) {
		this.DEBUG_MESSAGES = b;
	}
	
	public void enableProgressOutput(boolean b) {
		this.PROGRESS_OUTPUT = b;
	}
	
	public void enableJeepProgressOutput(boolean b) {
		if (b) {
			this.progress = new ProgressDisplay( (long) (this.endTime - this.startTime) );
		} else {
			this.progress = null;
		}
	}
	
	public void setAircraftPositionsOut(PrintStream aircraftPositionsOut) {
		this.aircraftPositionsOut = aircraftPositionsOut;
	}
	
	private void printSafelyToAircraftPositionsOut(String s) {
		synchronized (this.aircraftPositionsOut) {
			this.aircraftPositionsOut.println(s);
		}
	}
	
	/**output progress every n iterations*/
	public void setOutputProgressEvery(int outputProgressEvery) {
		this.outputProgressEvery = outputProgressEvery;
	}
	
	public void setMinimumGapInMetres(double minimumGapInMetres) {
		this.minimumGapInMetres = minimumGapInMetres;
	}
	
	public void run() {
		Set<Aircraft> startedThisTurn = new TreeSet<Aircraft>(); // using treeset to avoid nondeterminism that comes with hashset
		String debugACID = null;//"970";//null;//"1004"; // debug messages will appear for this AC if specified
		
		// for each time step
		int timeStepIndex = 0;
		for (currentTime = this.startTime; currentTime <= this.endTime; currentTime += this.timeInterval) {
			if (PROGRESS_OUTPUT) {
				if (((currentTime - startTime) % (timeInterval * outputProgressEvery)) == 0) {
					printProgress("Current timestep:" + currentTime + " - " + sdf.format(currentTime));
				}
			}
			if (this.progress != null) {
				this.progress.incrementBy(timeInterval);
			}
			
			runwayCrossingManager.updateTime(currentTime);
			startedThisTurn.clear();
			
			// first - loop over all aircraft and look for any due to start - and add to currentAircraft if they are
			// look for an existing aircraft sitting in the same spot:
			//   - for any due to appear on a stand: if there is one already, remove it - this is probably just a change in callsign by same AC
			//   - for any due to appear on a runway: if there is one - then it's not moved out of the way yet - signal an error)
			for (Aircraft a : this.aircrafts) {
				DEBUG_MESSAGES = a.getId().equals(debugACID);
				
				if (!a.isCompletedMovement() && !this.currentAircrafts.contains(a) && /*(a.originScheduledTime >= currentTime) &&*/ (a.originTime.modal() <= (currentTime + this.timeInterval))) { // if not previously finished, and if not already started, and due to start in this time period or a previous one
					// check we're not about to place on top of an existing aircraft
					Aircraft existingInSamePosition = null;
					for (Aircraft a2 : this.currentAircrafts) {
						// TODO may need to distinguish between placement on stands and runways (gap needs to be bigger on runways!)
						if ((a2.getCurrentPosition() != null) && (Util.distance(a2.getCurrentPosition().getCurrentCoords(), a.getOriginNode().getLatLonCoordinate()) < PLACEMENT_COLLISION_THRESHOLD_METRES)) {
							existingInSamePosition = a2;
							
							// if it's on a runway, add standard separation time to aircraft landing time and we'll try again then.
							if (a.getOriginNode().getType() == Type.RUNWAY) {
								double newStart = currentTime + MINIMUM_TIME_GAP_BETWEEN_ARRIVING_AIRCRAFT_ON_RUNWAY;
								a.setOriginTime(new TriangularMembershipFn(newStart, newStart, newStart));
							}
						}
					}
					
					boolean okToStart = false;
					if (existingInSamePosition != null) {
						if (a.getOriginNode().getType() == Type.STAND) {
							// check that the existing AC is just sitting on the stand - if it's travelling through then that's a different problem and we need to flag up an error.
							if (existingInSamePosition.isCompletedMovement()) {
								this.currentAircrafts.remove(existingInSamePosition);
								okToStart = true;
							} else {
								if (DEBUG_MESSAGES) printDebug("WARNING: couldn't place aircraft " + a + " on stand because " + existingInSamePosition + " is in the way!");
							}
						} else if (a.getOriginNode().getType() == Type.RUNWAY) {
							if (DEBUG_MESSAGES) printDebug("WARNING: couldn't land aircraft " + a + " because " + existingInSamePosition + " is in the way!");
						} else { // trying to drop somewhere else
							if (DEBUG_MESSAGES) printDebug("WARNING: couldn't place aircraft " + a + " because " + existingInSamePosition + " is in the way!");
						}
					} else {
						okToStart = true;
					}
					
					if (okToStart) {
						if (DEBUG_MESSAGES) printDebug("Aircraft " + a + " has started.");
						a.setCurrentPositionToOrigin();
						a.setTimeStartedMovement(currentTime);
						startedThisTurn.add(a);
						this.currentAircrafts.add(a);
					}
				}
			}
			
			Set<Aircraft> toRemove = new TreeSet<Aircraft>(); // aircraft to be removed from currentAircraft at the end of this cycle
			
			// set reservations based on current positions
			Map<Edge,Aircraft> reservations = new TreeMap<Edge,Aircraft>();
			if (collisionAvoidanceMethod == CollisionAvoidanceMethod.QPPTWStyle) {
				for (Aircraft a : this.currentAircrafts) {
					if (a.getCurrentPosition() != null) {
						Edge currentEdge = a.getCurrentPosition().getCurrentEdge();
						if (currentEdge != null) {
							for (Edge e : currentEdge.getConflictingEdges()) {
								if (reservations.containsKey(e)) {
									if (DEBUG_MESSAGES) printDebug("Can't reserve edge " + e + " for " + a + " because it's already taken by " + reservations.get(e));
								} else {
									reservations.put(e, a);
								}
							}
						}
					}
				}
			}
			
			// compute new position for each aircraft and check whether it's allowable or not
			aircraftLoop:
			for (Aircraft a : this.currentAircrafts) {
				DEBUG_MESSAGES = a.getId().equals(debugACID);
				
				// if aircraft has completed route, see if it's exceeded the delay period needed and if it has, remove from graph
				if (a.isCompletedMovement()) {
					if (a.getDestinationNode().getType() == Type.RUNWAY) {
						//if ((a.getTimeCompletedMovement() + MINIMUM_TIME_GAP_BETWEEN_DEPARTING_AIRCRAFT_ON_RUNWAY + a.getAdditionalTimeToWaitOnRunway()) >= currentTime) { // original, did this straight away, but surely we want to keep the AC on the graph to block others from reaching the RW until this one has cleared
						if ((a.getTimeCompletedMovement() + MINIMUM_TIME_GAP_BETWEEN_DEPARTING_AIRCRAFT_ON_RUNWAY + a.getAdditionalTimeToWaitOnRunway()) <= currentTime) {
									runwayCrossingManager.addAircraftToRunway(a.getDestinationNode().getMetaName(), a);
							toRemove.add(a);
							continue aircraftLoop; // no point processing this one any further, move to next AC
						}
					} else if (!KEEP_ARRIVALS && (a.getDestinationNode().getType() == Type.STAND)) {
						if ((a.getTimeCompletedMovement() + TIME_TO_KEEP_ARRIVALS) <= currentTime) {
							toRemove.add(a);
							continue aircraftLoop; // no point processing this one any further, move to next AC
						}
					}
				} else {
					// not completed, and in fact start this turn. It's already been allocated to the origin, so do nothing else to position
					if (startedThisTurn.contains(a)) {
						continue aircraftLoop;
					}
					
					// otherwise, figure out new position...
				
					// compute distance travelled since previous timestamp, and convert to a position
					Route.PositionInRoute newPosition = computeNewPosition(a);
				
					// compute distance of new position from all other aircraft for separation... (may no longer be necessary)
					Map<Aircraft,Double> newDistances = new TreeMap<Aircraft,Double>();
					
					boolean disallowMove = false;
					
					// use same model as QPPTW. An aircraft reserves the edge it's in and all neighbours. If another aircraft tries to move
					// into a space that's reserved, then it can't - //but it will go as far as it can.
					if (collisionAvoidanceMethod == CollisionAvoidanceMethod.QPPTWStyle) {
						if (newPosition.getCurrentEdge() != null) {
							Aircraft conflictingAircraft = reservations.get(newPosition.getCurrentEdge()); 
							if ((conflictingAircraft != null) && (conflictingAircraft != a)) {
								disallowMove = true;
							}
						}
					} else if (collisionAvoidanceMethod == CollisionAvoidanceMethod.LookAhead) {
						// for all other aircraft, work out whether their remaining routes conflict with the current
						// aircraft's remaining route. If any of them do, only stop if the other aircraft is in the next
						// conflicting section that the current ac will reach, and we are just about to enter that section.
						List<Edge> remainingRouteThisAC = a.getRemainingRouteEdges();
						
						otherAircraftLoop:
						for (Aircraft aOther : this.currentAircrafts) {
							if (a != aOther) {
								List<Edge> remainingRouteOnOtherAC = aOther.getRemainingRouteEdges();
	
								PositionInRoute amendedPosition = amendIfRoutesCollide(a, aOther, newPosition, remainingRouteThisAC, remainingRouteOnOtherAC);
								
								// if the returned route position is different to the one we tried, we'll need to keep the one
								// if it means less movement. If a null was returned, we'll just be staying put, so we can stop checking.
								if (amendedPosition == null) {
									disallowMove = true;
									if (DEBUG_MESSAGES) printDebug("Couldn't move aircraft " + a + " to " + newPosition + " because " + aOther + " is in the way!");
									break otherAircraftLoop;
								} else if (amendedPosition != newPosition) {
									if (DEBUG_MESSAGES) printDebug("Suggested amendment to new position for " + a + ", from " + newPosition + " to " + amendedPosition + " to avoid " + aOther);
									if (amendedPosition.getCurrentPositionInRoute() < newPosition.getCurrentPositionInRoute()) {
										newPosition = amendedPosition;
										if (DEBUG_MESSAGES) printDebug("accepted");
									} else {
										if (DEBUG_MESSAGES) printDebug("rejected");
									}
								}
							}
						}
					}
					
					// finally, check whether the move involves crossing a runway and block if necessary
					Route.PositionInRoute amendedPosition = runwayCrossingManager.trimRouteIfNeeded(a, a.getRemainingRouteEdges(), newPosition);
					if (amendedPosition == null) {
						disallowMove = true;
						if (DEBUG_MESSAGES) printDebug("Couldn't move aircraft " + a + " to " + newPosition + " because occupied runway is in the way!");
					} else if (amendedPosition != newPosition) {
						if (DEBUG_MESSAGES) printDebug("Runway manager suggested amendment to new position for " + a + ", from " + newPosition + " to " + amendedPosition);
						newPosition = amendedPosition; // always accept a runway manager suggestion
						if (DEBUG_MESSAGES) printDebug("accepted");
					}
					
					// assuming we've ok'd the move, check we still don't get within the threshold distance! if we do, issue a warning only?
					if (!disallowMove) {
						for (Aircraft aOther : this.currentAircrafts) {
							if (aOther != a) {
								// is either aircraft at the end of its route? we'll allow closeness on the stands. (RW taken care of elsewhere)
								// so only check distance if both are not.
								if (!(((newPosition.getType() == Route.PositionInRoute.Type.END)) || (aOther.getCurrentPosition().getType() == Route.PositionInRoute.Type.END))) {
									double distance = Util.distance(newPosition.getCurrentCoords(), aOther.getCurrentPosition().getCurrentCoords());
									if (distance < minimumGapInMetres) {
										if (DEBUG_MESSAGES) printDebug("WARNING: COLLISION DETECTED. SEPARATION IS " + distance + " between " + a + " and " + aOther);
									}
								}
							}
						}
					}
						
					// if not too close...
					if (!disallowMove) {
						if (DEBUG_MESSAGES) printDebug("Moving aircraft " + a + " to " + newPosition);
						
						// update position to new position
						a.setCurrentPosition(newPosition);
						
						// store current distance from all other acs
						a.setDistancesFromOtherAircrafts(newDistances);
						
						// if runway is just moving, it may be crossing the runway. This will already have been OK'd, so book the runway out now.
						runwayCrossingManager.addAircraftCrossingToRunwayIfNecessary(a, newPosition);
						
						// has aircraft arrived at destination?
						if (newPosition.getType() == Route.PositionInRoute.Type.END) {
							if (!a.isCompletedMovement()) { // if it hadn't already been marked as completed...
								a.setCompletedMovement(true);
								a.setTimeCompletedMovement(currentTime);
								
								if (DEBUG_MESSAGES) printDebug(a + " has completed movement at " + sdf.format(currentTime));
							}
							
							// If on a stand, keep it there; if on a runway, mark it for removal (keep for runway delay period - the separation time)
							if (a.getDestinationNode().getType() == Type.STAND) {
								/*do nothing?*/
							} else if (a.getDestinationNode().getType() == Type.RUNWAY) {
								/*do nothing here - this is taken care of higher up*/
							}
						}
					} else { // otherwise, add a new position to show that we're waiting, if need be
						a.updateWaitTime();
						if (!a.getCurrentPosition().isWaiting()) { // if aircraft wasn't previously waiting, mark it as such
							PositionInRoute pWait = a.getCurrentPosition().copyOfButWaiting();
							a.setCurrentPosition(pWait);
						}
					} // end of tooClose if block
				} // end of new position block 
				
				// if too close, do nothing.
			} // loop over all aircrafts
			
			// remove any that are completed
			for (Aircraft a : toRemove) {
				this.currentAircrafts.remove(a);
			}
			
			// loop over all current aircrafts and create a position record for each at the current position
			StringBuffer buf = new StringBuffer(Double.toString(currentTime));
			this.aircraftPositions[timeStepIndex] = new AircraftPosition[this.currentAircrafts.size()];
			for (int i = 0; i < currentAircrafts.size(); i++) {
				this.aircraftPositions[timeStepIndex][i] = new AircraftPosition(currentTime, currentAircrafts.get(i), currentAircrafts.get(i).getCurrentPosition().getCurrentCoords(), currentAircrafts.get(i).getCurrentPosition().isWaiting());
				
//				if (currentAircrafts.get(i).getId().contains("960") && (currentTime % 1000 == 0)) {
//					Util.debugPrintln("AC960\t" + currentTime + "\t" + currentAircrafts.get(i).getCurrentPosition().getCurrentCoords());
//				}
				
				buf.append(APSEPARATOR + this.aircraftPositions[timeStepIndex][i].toCSVString(APSEPARATOR));
			}
			
			if (this.aircraftPositionsOut != null) {
				printSafelyToAircraftPositionsOut(buf.toString());
			}
		
			timeStepIndex++;
		} // loop over timesteps
	}
	
	/**
	 * quite crude just now: takes the aircraft's current position, and allocated route, 
	 * and works out where it will be after one timestep, all going well
	 * 
	 * this approach takes the time step and talks along each edge at the speed determined by the edge reservation
	 */
	private Route.PositionInRoute computeNewPosition(Aircraft a) {
		Route.PositionInRoute current = a.getCurrentPosition();
		
		// if at end of route, don't bother!
		if (current.getType() == Route.PositionInRoute.Type.END) {
			return current;
		}
		
		// how much distance will be covered in a timestep?
		//double distanceMetresRemaining = taxiTimeEstimator.getDistanceTravelledInTime(a, this.timeInterval);
		long timeRemaining = this.timeInterval;
		
		// now, move along the path from the current position, chopping off bits of the remaining time until it's used up
		List<EdgeReservation> edgeList = a.getRoute().getEdgeReservations();
		int currentEdgeIndex = current.getCurrentPositionInRoute();
		EdgeReservation currentEdge = edgeList.get(currentEdgeIndex);
		double distanceAlongCurrentEdge = current.getDistanceAlongEdgeMetres();
		//List<Boolean> edgeDirections = a.getRoute().getEdgeDirections();
		Route.PositionInRoute.Type positionType = Route.PositionInRoute.Type.MID; // most of the time it'll be mid
		while (timeRemaining > 0) {
			// if there's no current edge, it's because we've hit the end, finish.
			if (currentEdge == null) {
				positionType = Route.PositionInRoute.Type.END;
				timeRemaining = 0;
			} else { // otherwise, there's some time left. how far will we travel on the current edge in that time?
				double updatedSpeed = /*a.getSpeedCoefficient() * */currentEdge.getUnimpededSpeed(); // speed coefficient now handled when setting unimpeded time
				double distanceOnCurrentEdgeThisTick = updatedSpeed * timeRemaining;
				double distanceLeftOnCurrentEdge = (currentEdge.getEdge().getLength() - distanceAlongCurrentEdge);
				
				if (distanceOnCurrentEdgeThisTick < distanceLeftOnCurrentEdge) {
					// if the distance left is less that what's left on the current edge, finish. Set distance along edge appropriately
					distanceAlongCurrentEdge += distanceOnCurrentEdgeThisTick;
					timeRemaining = 0;
				} else {
					// otherwise, move on to the next edge and remove the time taken to travel the remainder of the edge
					timeRemaining -= (long)(distanceLeftOnCurrentEdge / updatedSpeed); // take of the time that will be used up on this edge
					
					currentEdgeIndex++;
					if (currentEdgeIndex < edgeList.size()) {
						currentEdge = edgeList.get(currentEdgeIndex);
					} else {
						currentEdge = null;
						positionType = Route.PositionInRoute.Type.END; // only here because we hit the end of the route.
					}
					distanceAlongCurrentEdge = 0; // for subsequent edges, we've not travelled any distance along them this timestep
				}
			}
		}
		
		// marked as "not waiting" just now, as this is the position assumiong that we didn't need to wait
		Route.PositionInRoute rval = new Route.PositionInRoute(a.getRoute(), positionType, (currentEdge!=null?currentEdge.getEdge():null), currentEdgeIndex, distanceAlongCurrentEdge, false);
		
		/*
		if (a.getId().contains("968") && (current.getCurrentEdge() != rval.getCurrentEdge())) {
			System.out.println("   possibly moving from edge " + current.getCurrentEdge() + " >>>>>> " + rval.getCurrentEdge() + " at " + this.currentTime + "," + sdfBrief.format(this.currentTime));
		}
		*/
		
		return rval;
	}
	
	/**
	 * @param nameMinusKML - file to write to
	 * @param timeIntervalForKML - the simulation has very short time intervals to avoid collisions etc. We don't need this for display (actually, GE has a practical limit of a few thousand placemarks), so this specifies the gap to use between updates in milliseconds. Suggest 10000. (the actual interval may be different if this isn't an exact multiple of the simulation interval) 
	 */
	public void toKML(String nameMinusKML, long timeIntervalForKML) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(nameMinusKML).withOpen(true);
		
		// add a liststyle to hide the individual placemarks from the list (speeds thing up a bit)
		document.createAndAddStyle().createAndSetListStyle().setListItemType(ListItemType.CHECK_HIDE_CHILDREN);
		
		// generate a style node for each aircraft
		Style[] stylesNode = new Style[aircrafts.length];
		Random rnd = new Random(10);
		for (int i = 0; i < stylesNode.length; i++) {
			int r = ((1 + rnd.nextInt(2)) * 128) - 1; // done like this so we get bigger differences in colour
			int g = ((1 + rnd.nextInt(2)) * 128) - 1;
			int b = ((1 + rnd.nextInt(2)) * 128) - 1;
			String strR = (r < 16 ? "0" : "") + Integer.toHexString(r); // add leading 0 to string if needed
			String strG = (g < 16 ? "0" : "") + Integer.toHexString(g);
			String strB = (b < 16 ? "0" : "") + Integer.toHexString(b);
			//printDebug("ff " + " "+strB + " "+strG + " "+strR);
			
			stylesNode[i] = document.createAndAddStyle().withId("placemarkStyleNodes" + i);
			stylesNode[i].createAndSetIconStyle().withIcon(new Icon().withHref("http://maps.google.com/mapfiles/kml/shapes/airports.png")).withColor("ff" + strB + strG + strR).withScale(1);
		}
		
		int increment = (int)(timeIntervalForKML / this.timeInterval);
		increment = Math.max(increment, 1); // must be at least 1!
		
		int timeStepIndex = 0;
		for (double currentTime = this.startTime; currentTime <= this.endTime; currentTime += timeIntervalForKML) {
			for (int i = 0; i < aircraftPositions[timeStepIndex].length; i++) {
				AircraftPosition ap = aircraftPositions[timeStepIndex][i];
				Aircraft aircraft = ap.getAircraft();
				
				String name = aircraft.getId() + " " + (aircraft.getType()==Aircraft.Type.DEPARTURE?"Dep RW[" + sdf.format(aircraft.getDestinationTime().modal()):"Arr RW[" + sdf.format(aircraft.getOriginTime().modal()) + "] @" + currentTime);
				
//				if (aircraft.getId().contains("960")) {
//					Util.debugPrintln(currentTime + "\t" + ap.getTimestamp() + "\t" + ap.getCoords());
//				}
				
				// TODO might replace this with a line showing range of possible positions somehow
				String wait = "";//nv.getWaitPeriod() > 0 ? ", wait: " + nv.getWaitPeriod() : "";
				Placemark p = document.createAndAddPlacemark().withName("A"+name+wait).withStyleUrl("#placemarkStyleNodes"+i);
				p.createAndSetPoint().addToCoordinates(ap.getLon(), ap.getLat());
				TimeSpan ts = p.createAndSetTimeSpan();
				
				// timeA and timeB - how long is the placemark apparent for?
				double timeA = currentTime;
				double timeB = currentTime + timeIntervalForKML;
				
				if (timeA < Long.MAX_VALUE) {
					ts.setBegin(sdf.format(new Date((long)timeA)));
				}
				if (timeB < Long.MAX_VALUE) {
					ts.setEnd(sdf.format(new Date((long)timeB)));
				}
			} // end of loop over aircrafts
			
			timeStepIndex+=increment;
		} // end of loop over timesteps

		try {
			String filename = nameMinusKML + ".kml";
			if (kml.marshal(new File(filename))) {
				System.out.println(filename + " written successfully");
			} else {
				System.out.println(filename + " not written");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	/**
	 * is it okay to proceed to the specified position in routeCurrent, given that an aircraft is trying to proceed along routeOther?
	 * (current aircraft needed for current position to work out if it's worth bothering to move at all, and for generating a new positionInRoute if needed)
	 * 
	 * if it is, then either the position is returned
	 * if it is okay to proceed part of the way, a modified position is returned
	 * if it is not okay to proceed at all, null is returned
	 */
	private Route.PositionInRoute amendIfRoutesCollideOriginal(Aircraft a, Aircraft aOther, Route.PositionInRoute newPosition, List<Edge> currentRoute, List<Edge> otherRoute) {
		// work out which parts of the current AC's route conflict with the other AC's route
		// we're after the latest possible point of conflict. Any gaps in the conflicting block could be
		// deliberately there to allow for passing by, so wherever that happens we end the conflict block.
		// to do this, we'll start from the end of this aircraft's route, and the start of the other aircraft's route
		// we first work along both looking for coinciding edges. After that, we work along one edge at a time until we get a divergence,
		// at which point we stop.
		
		// stage 1, what's the last point in the current route to appear in the other route?
		// also includes ponts which conflic
		int indexInCurrentRoute = currentRoute.size() - 1;
		int indexInOtherRoute = -1;
		while (indexInCurrentRoute >= 0) {
			indexInOtherRoute = otherRoute.indexOf(currentRoute.get(indexInCurrentRoute));
			if (indexInOtherRoute < 0) {
				indexInCurrentRoute--;
			} else {
				break;
			}
		}
		
		// stage 2, move along both routes and look for where the conflict stops
		// (NB - could move in either direction on 'other' route, so decide which first)
		// directionForwards == false if, from our perspective, the other aircraft is backing away from us rather than coming forwards towards us.
		boolean directionForwards = ((indexInOtherRoute + 1) < otherRoute.size()) && (indexInCurrentRoute > 0) && (currentRoute.get(indexInCurrentRoute - 1) == otherRoute.get(indexInOtherRoute + 1)); // we're going forwards through the other route if the next element in the other route matches the previous element in the current route
		boolean done = false;
		int conflictBeginIndexInOtherRoute = directionForwards ? indexInOtherRoute : -1;
		//int conflictEndIndexInOtherRoute = directionForwards ? -1 : indexInOtherRoute;
		//int conflictEndIndexInThisRoute = indexInCurrentRoute;
		// no conflicting point found? no need to do stage 2, but still need to look for crossed paths below
		if (indexInOtherRoute >= 0) {
			while (!done && (indexInCurrentRoute > 0) && ((directionForwards && ((indexInOtherRoute + 1) < otherRoute.size())) || (!directionForwards && (indexInOtherRoute > 0)))) {
				if (currentRoute.get(indexInCurrentRoute - 1) != otherRoute.get(indexInOtherRoute + (directionForwards ? 1 : -1))) {
					done = true;
				} else {
					indexInOtherRoute += (directionForwards ? 1 : -1);
					indexInCurrentRoute--;
					
					if (directionForwards) {
						//conflictEndIndexInOtherRoute = indexInOtherRoute;
					} else {
						conflictBeginIndexInOtherRoute = indexInOtherRoute;
					}
				}
			}
		}
		// by this point, indexInCurrentRoute contains the beginning of the last point of conflict in the route
		int conflictBeginIndexInThisRoute = indexInCurrentRoute;
		
		// add in crossed paths. Where this happens, there won't be shared edges, so this means 
		// getting the set of edges that conflict with the other aircraft's current position
		// and its next couple of future positions
		// and working out if any of those are in our path. If they are, then we'll need to work out if that's before any other conflict
		// point on the route and mark the numerous variables as appropriate.
		// LATE CROSSOVER DETECTION: an issue was occurring because crossover is only checked two route positions ahead, and it was looking at conflicting edges more conservatively.
		// If AC1 shares edges ABC with AC2, AC1 will be waiting 1 edges before A. However, as AC2 approaches, a "crossover" is detected at edges A and 1 before A, so the conflict
		// area is pushed 1 edge back from where AC1 is waiting. This means it's now inside the conflict area and starts moving, passing through the same space as AC2. To avoid, we
		// add 1 on to the edges affected by a crossover. (this may not be perfect - if there are lots of short edges there might still be an issue)
		
		// TODO +1 not working - nothing now completes!
		// maybe just check for crossovers along whole route?
		// or exclude checking for crossovers in sections already covered by confict area
		
//		for (int otherPosition = 0; otherPosition < otherRoute.size(); otherPosition++) { // look at conflicts with other AC's future positions, up to the first conflict that has already been found
//			if (otherRoute.size() > otherPosition) { // only interested if the other aircraft's route contains enough edges to inspect
//				for (Edge otherEdge : otherRoute.get(otherPosition).getConflictingEdges()) {
//					int i = currentRoute.indexOf(otherEdge); // is the conflicting edge in the current route?
//					if ((i > 0) && ((indexInOtherRoute < 0) || (i < conflictBeginIndexInThisRoute))) { // we're only interested if we either hadn't found a conflict already, or if we had, if this one is earlier in the current AC's route
//						conflictBeginIndexInThisRoute = /*conflictEndIndexInThisRoute = */i/* + 1*/; // +1, because the conflict will be at a node, and +1 is the edge beyond the node. Later on we'll work back to find a non-conflicting edge with the +1 edge, which should also be non-conflicting with the node
//						conflictBeginIndexInOtherRoute = 0; // we'll assume that the other AC is already in the area of conflict (the crossing of paths)
//						//conflictEndIndexInOtherRoute = otherPosition; // conflict is with other AC's current position in other route
//					}
//				}
//			}
//		}
		// get the set of edges that the other aircraft's remaining route will conflict with (using edge IDs because Edge implements compareTo() inconsistently with equals() - need to fix that)
		// each ID maps to a 2 element array of ints, with the earliest and 
		Set<String> otherRouteEdgeIDsAndTheirConflicts = new TreeSet<String>();
		for (int otherPosition = 0; otherPosition < otherRoute.size(); otherPosition++) { // iterate over other AC's route
			for (Edge e : otherRoute.get(otherPosition).getConflictingEdges()) {
				otherRouteEdgeIDsAndTheirConflicts.add(e.getName());
			}
		}
		// now do any of those conflict with our route?
		
		
		//System.out.println((currentRoute.size() - 1) + ":" + conflictBeginIndexInThisRoute);
		//conflictBeginIndexInThisRoute = Math.min(currentRoute.size() - 1, conflictBeginIndexInThisRoute); // needed to correct for the i+1 in the crossover checking block above - will cause an indexOutOfBoundsException further below if a crossover at an end of a route is round (two AC starting/ending on same point). This should never occur close enough together to cause the later crossover detection issue described above 
		
		// still no conflict found? allow the move.
		if (conflictBeginIndexInOtherRoute < 0) {
			return newPosition;
		}
		
		// first, if we are already past the point of no return (that is, the point of conflict starts at edge 0)
		// then accept our move. The other AC will just need to get out of the way. (actually this one shouldn't trigger
		// because we only get here if the other AC is in the conflict area, and checks at earlier generations should have
		// stopped us getting into the conflict already) - as a safeguard we should check for collisions elsewhere though
		if (conflictBeginIndexInThisRoute == 0) {
			return newPosition;
		}
		
		// work out whether the other aircraft is past the point of no return (that is, find the last edge on its route to not conflict 
		// with the first edge in the conflict area)
		int preConflictIndexForOther = conflictBeginIndexInOtherRoute - 1;
		while ((preConflictIndexForOther >= 0) && (otherRoute.get(conflictBeginIndexInOtherRoute).conflictsWith(otherRoute.get(preConflictIndexForOther)))) {
			preConflictIndexForOther--;
		}
		
		// is the other aircraft in the conflict area yet? if not, we'll deal with the issue later. We'll move, and if necessary
		// bag the conflict area first.
		// we can tell if it is because we'll have been unable to find an edge in the "Other" route that didn't conflict with
		// and edge in the conflicting section (shared by both routes). In this case, preConflictIndexForOther will be < 0
		//if (conflictBeginIndexInOtherRoute > 0) { // old method: if other AC current pos was after conflict begin area, it was already in the so the other AC isn't in the conflict area yet
		if (preConflictIndexForOther >= 0) {
			return newPosition;
		}
		
		// figure out the last edge on the current route before the conflict
		// int preConflictIndex = indexInCurrentRoute - 1; (original approach was just edge immediately before the conflict)
		// now we work back along the current route from the start of the conflict (Edge A) until we find an edge B that's not in the list of A's neighbours
		int preConflictIndex = conflictBeginIndexInThisRoute - 1;
		while ((preConflictIndex >= 0) && (currentRoute.get(conflictBeginIndexInThisRoute).conflictsWith(currentRoute.get(preConflictIndex)))) {
			preConflictIndex--;
		}
		// if we weren't able to find a non-conflicting edge in the route ahead, it's already too late to stop, so continue anyway.
		// this will trigger an error elsewhere, but that's entirely appropriate.
		if (preConflictIndex < 0) {
			return newPosition;
		}
		
		// if the other aircraft is in the conflict area, but it's moving away from us (that is, in the same direction as we are)
		// then we can proceed to a point before the conflict area, just the same as if there was an oncoming aircraft that we'll 
		// need to wait for to get out of the way. Because we are only looking at the remaining route, the conflict area will start
		// where the other aircraft is. We shouldn't be in a situation where the two aircraft are on the same edge as we'll have
		// caught that in the past! (In case we need it in future, they are both moving in the same direction if directionForwards == false)
		
		// if the current position is at the end of the edge immediately before the conflict area, then return null (don't move)
		// this will be that the preConflitIndex is zero (the current edge that we're on), and we're at the end of it
		if ((preConflictIndex == 0) && (a.getCurrentPosition().getDistanceAlongEdgeMetres() == a.getCurrentPosition().getCurrentEdge().getLength())) {
			return null;
		}
				
		// where is the proposed new position in the route? 
		// (different to the index that's stored in the PositionInRoute object, 
		// because the route here is only what's left)
		int indexProposed = currentRoute.indexOf(newPosition.getCurrentEdge());
		
		// if we couldn't find where the proposed position is in the route, we're in trouble.
		if (indexProposed < 0) {
			if (DEBUG_MESSAGES) printDebug("ERROR: amendIfRoutesCollide(): couldn't find position in route.");
		}
		
		// if the proposed position is before the last point of conflict, then it's fine to go ahead.
		if (indexProposed <= preConflictIndex) {
			return newPosition;
		}
		
		// if it is after / during the last point of conflict, then we can proceed some of the way, but will have to stop before the
		// conflict area. Create a new PositionInRoute object to reflect this. (we'll be allowed to go to the end of the last non-conflicting edge)
		// index of edge for updated position will need to be in the whole Route, not just the remaining edges. This is easy; add the index for the aircraft's current position to the preConflictIndex to get the absolute position in the route.
		int indexInRouteOfPreConflictIndex = a.getCurrentPosition().getCurrentPositionInRoute() + preConflictIndex;
		Route.PositionInRoute rval = new Route.PositionInRoute(a.getRoute(), Route.PositionInRoute.Type.MID, currentRoute.get(preConflictIndex), indexInRouteOfPreConflictIndex, currentRoute.get(preConflictIndex).getLength(), true);
		return rval;
	}
	
	private Route.PositionInRoute amendIfRoutesCollide(Aircraft a, Aircraft aOther, Route.PositionInRoute newPosition, List<Edge> currentRoute, List<Edge> otherRoute) {
		// get the set of edges that the other aircraft's remaining route will conflict with (using edge IDs because Edge implements compareTo() inconsistently with equals() - need to fix that)
		// each ID maps to an int, the earliest point that it will be reached in the other route 
		Map<String, Integer> otherRouteEdgeIDsAndTheirConflicts = new TreeMap<String, Integer>();
		for (int otherPosition = 0; otherPosition < otherRoute.size(); otherPosition++) { // iterate over other AC's route
			for (Edge e : otherRoute.get(otherPosition).getConflictingEdges()) {
				Integer i = otherRouteEdgeIDsAndTheirConflicts.get(e.getName());
				if ((i == null) || (otherPosition < i.intValue())) {
					otherRouteEdgeIDsAndTheirConflicts.put(e.getName(), otherPosition);
				}
			}
		}
	
		// now, if our route contains any of these IDs, then the two routes conflict.
		// there might be a few blocks of conflicting edges in the current AC's route. This will be because of
		// gaps where the two ACs diverge to pass each other. So, we will work back from the end of the current
		// AC's route to find where the last point of conflict starts
		int lastEdgeIndexBeforeConflictInThisRoute = -1;
		//int conflictEndIndexInThisRoute = -1;
		int conflictBeginIndexInOtherRoute = -1;
		boolean conflictFound = false;
		boolean done = false;
		for (int indexInCurrentRoute = currentRoute.size() - 1; (indexInCurrentRoute >= 0) && !done; indexInCurrentRoute--) { // keep going until we run out of the current route or we've completed finding the last conflict block
			Edge e = currentRoute.get(indexInCurrentRoute);
			Integer indexInOtherRoute = otherRouteEdgeIDsAndTheirConflicts.get(e.getName());
			if (indexInOtherRoute != null) {
				if (!conflictFound) { // if we've not found a conflicting index yet... 
					//conflictEndIndexInThisRoute = indexInCurrentRoute; // and the end point of the conflict in the current route
					conflictBeginIndexInOtherRoute = indexInOtherRoute; // store this as the beginning point in the other route ()
					conflictFound = true;
				} else { // we're already processing a conflict block. Update beginning point in other route if this edge is earlier than the previous ones we've seen
					if (indexInOtherRoute < conflictBeginIndexInOtherRoute) {
						conflictBeginIndexInOtherRoute = indexInOtherRoute; // store this as the beginning point in the other route ()
					}
				}
			} else if (/*(conflictEndIndexInThisRoute >= 0)*/conflictFound && (lastEdgeIndexBeforeConflictInThisRoute < 0)) { // if this edge isn't in conflict with the other route (indexInOtherRoute==null), but we had previously found conflicts and haven't yet set the beginning point of the conflict
				lastEdgeIndexBeforeConflictInThisRoute = indexInCurrentRoute; // set this point as the first pre-conflict edge
				done = true;
			}
		}
		
		// if our route does not contain any of these IDs, the routes don't conflict. Allow the move.
		if (!conflictFound) {
			return newPosition;
		}
		
		// if we weren't able to find a non-conflicting edge in the route ahead, it's already too late to stop, so continue anyway.
		// this will trigger an error elsewhere, but that's entirely appropriate.
		if (lastEdgeIndexBeforeConflictInThisRoute < 0) {
			//System.out.println(a + " IS PROCEEDING ON TO " + newPosition.getCurrentEdge() + " EVEN THOUGH " + aOther + " IS IN THE WAY!");
			return newPosition;
		}
		
		// work out whether the other aircraft is past the point of no return (that is, find the last edge on its route to not conflict 
		// with the first edge in the conflict area)
		int preConflictIndexForOther = conflictBeginIndexInOtherRoute - 1;
		/* This is no longer needed, because the conflictBeginIndexInOtherRoute now accounts for conflicting edges, not just edges shared between the routes.
		 * The result is that now we just need to subtract 1 to get preConflictIndexForOther
		while ((preConflictIndexForOther >= 0) && (otherRoute.get(conflictBeginIndexInOtherRoute).conflictsWith(otherRoute.get(preConflictIndexForOther)))) {
			preConflictIndexForOther--;
		}
		*/
		
		// is the other aircraft in the conflict area yet? if not, we'll deal with the issue later. We'll move, and if necessary
		// bag the conflict area first.
		// we can tell if it is because we'll have been unable to find an edge in the "Other" route that didn't conflict with
		// and edge in the conflicting section (shared by both routes). In this case, preConflictIndexForOther will be < 0
		if (preConflictIndexForOther >= 0) {
			return newPosition;
		}
		
		// if the current position is at the end of the edge immediately before the conflict area, then return null (don't move)
		// this will be that the preConflictIndex is zero (the current edge that we're on), and we're at the end of it
		if ((lastEdgeIndexBeforeConflictInThisRoute == 0) && (a.getCurrentPosition().getDistanceAlongEdgeMetres() == a.getCurrentPosition().getCurrentEdge().getLength())) {
			return null;
		}
				
		// where is the proposed new position in the route? (different to the index that's stored in the PositionInRoute object, because the route here is only what's left)
		int indexProposed = currentRoute.indexOf(newPosition.getCurrentEdge()); // indexOf okay to use here, were just want the first occurrence of the edge in the remaining route
		
		// if we couldn't find where the proposed position is in the route, we're in trouble.
		if (indexProposed < 0) {
			if (DEBUG_MESSAGES) printDebug("ERROR: amendIfRoutesCollide(): couldn't find position in route.");
		}
		
		// if the proposed position is before the last point of conflict, then it's fine to go ahead.
		if (indexProposed <= lastEdgeIndexBeforeConflictInThisRoute) {
			return newPosition;
		}
		
		// if it is after / during the last point of conflict, then we can proceed some of the way, but will have to stop before the
		// conflict area. Create a new PositionInRoute object to reflect this. (we'll be allowed to go to the end of the last non-conflicting edge)
		// index of edge for updated position will need to be in the whole Route, not just the remaining edges. This is easy; add the index for the aircraft's current position to the preConflictIndex to get the absolute position in the route.
		int indexInRouteOfPreConflictIndex = a.getCurrentPosition().getCurrentPositionInRoute() + lastEdgeIndexBeforeConflictInThisRoute;
		Route.PositionInRoute rval = new Route.PositionInRoute(a.getRoute(), Route.PositionInRoute.Type.MID, currentRoute.get(lastEdgeIndexBeforeConflictInThisRoute), indexInRouteOfPreConflictIndex, currentRoute.get(lastEdgeIndexBeforeConflictInThisRoute).getLength(), true);
		return rval;
	}
	
	private void printDebug(String s) {
		System.out.println(s);
	}
	
	private void printProgress(String s) {
		System.out.println(s);
	}
	
	/**
	 * TODO
	 * This will keep track of aircraft currently occupying the runway, and will block edges that cross it
	 * To finish this, we'll need some extra data in the GM file: IDs of runways, and 
	 */
	private static class RunwayCrossingManager {
		public RunwayCrossingManager(long currentTime, String[] runwayIDs) {
			// will need to keep a store of any edges that cross runways here
		}
		
		/**
		 * @return proposed position if all clear, null if no points clear, amended position if some travel is allowable 
		 * */
		public Route.PositionInRoute trimRouteIfNeeded(Aircraft a, List<Edge> currentRoute, Route.PositionInRoute proposedPosition) {
			// how far along the route will we be going?
			int proposedIndex = currentRoute.indexOf(proposedPosition.getCurrentEdge());
			
			if (proposedIndex < 0) { // could happen if at end of route
				return proposedPosition;
			}
			
			// check each edge on the route. keep track of the last index that is clear
			int lastIndexClear = -1;
			for (int i = 0; i <= proposedIndex; i++) {
				if (isEdgeClear(currentRoute.get(i))) {
					lastIndexClear = i;
				} else {
					break;
				}
			}
			
			// no clear points found; return null
			if (lastIndexClear < 0) {
				return null;
			} else if (lastIndexClear == proposedIndex) { // route clear, return proposed position
				return proposedPosition;
			} else { // route only part clear, return amended position (end of last free edge)
				Route.PositionInRoute rval = new Route.PositionInRoute(a.getRoute(), Route.PositionInRoute.Type.MID, currentRoute.get(lastIndexClear), lastIndexClear, currentRoute.get(lastIndexClear).getLength(), true);
				return rval;
			}
		}
		
		private boolean isEdgeClear(Edge e) {
			// check edges against current runways
			
			return true; // return true if edge isn't on runway, or if runway is clear
		}
		
		private void updateTime(double time) {
			
		}
		
		private void addAircraftToRunway(String runwayID, Aircraft a) {
			
		}
		
		/**once an aircraft is about to move to a position, point it here, and the runway will be booked or freed up
		 * if the AC moves into edges that cross it
		 * */
		private void addAircraftCrossingToRunwayIfNecessary(Aircraft a, Route.PositionInRoute newPosition) {
			// is proposed movement going to cross the runway?
			// yes - book the runway
			
			// no - was AC already crossing runway? if so, unbook the runway
		}
		
		private boolean isRunwayCurrentlyOccupied(String runwayID) {
			return false;
		}
	}
		
	/**records a static position of an aircraft at a given point in time*/
	public static class AircraftPosition {
		private final double timestamp;
		private final double speedInMetresPerSec;
		private final Aircraft aircraft; // this will be used to pull out ID and other info
		private final double lat;
		private final double lon;
		private final boolean waiting;
		
		public AircraftPosition(double timestamp, Aircraft aircraft, LatLng coords, boolean waiting) {
			this.aircraft = aircraft;
			this.timestamp = timestamp;
			this.lat = coords.getLat();
			this.lon = coords.getLng();
			this.speedInMetresPerSec = 0;
			this.waiting = waiting;
		}

		public double getTimestamp() {
			return timestamp;
		}

		public double getSpeedInMetresPerSec() {
			return speedInMetresPerSec;
		}

		public Aircraft getAircraft() {
			return aircraft;
		}

		public double getLat() {
			return lat;
		}
		
		public double getLon() {
			return lon;
		}
		
		public boolean isWaiting() {
			return waiting;
		}
		
		public String toCSVString(String separator) {
			return this.timestamp + separator + this.aircraft.getId() + separator + this.lat + separator + this.lon + separator + (this.waiting ? "waiting" : "notWaiting");
		}
	}
}
