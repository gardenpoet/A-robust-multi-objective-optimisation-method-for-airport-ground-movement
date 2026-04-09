package qpptwfuzzy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import fuzzySets.MembershipFn;
import fuzzySets.MembershipFnMetric;

public class Aircraft implements Comparable<Aircraft> {
	public enum Type {ARRIVAL, DEPARTURE, OTHER}
	
	/**unique identifier for this AC movement*/
	private final String id;
	private final Type type;
	private String aircraftEquipment;
	private Node originNode;
	private Node destinationNode;
	
	public MembershipFn originTime;
	
	public MembershipFn destinationTime;
	
	private Route route;
	
	// data connected with simulator
	private Map<Aircraft,Double> distancesFromOtherAircrafts;
	/**index of position in route (negative if not on route)*/
	private Route.PositionInRoute currentPosition;
	
	// used in simulator...
	private boolean completedMovement;
	private double timeStartedMovement;
	private double timeCompletedMovement;
	private double additionalTimeToWaitOnRunway; // usually zero, but if another aircraft appears after this one, this is how long a ghost of this ac should remain to keep the RW blocked for
	
	private int numberOfWaits;
	private double timeWait;
	
	/**once a route is assigned, this is either the pushback time, or the time of leaving the runway after touchdown*/
	private MembershipFn routeStartTime;
	
	/**std aircraft moves at speed 1; this figure multiplies that to give an actual speed*/
	private double speedCoefficient;
	
	/**just keeps track of last uncertainty coefficient used for this aircraft for output*/
	private double membershipUncertainty;
	
	public int gmwID;
	
	public Aircraft(String id, Type type, Node origin, Node destination, MembershipFn originTime, MembershipFn destinationTime) {
		this.id = id;
		this.type = type;
		this.originNode = origin;
		this.destinationNode = destination;
		this.originTime = originTime;
		this.destinationTime = destinationTime;
		
		this.aircraftEquipment = null;
		this.currentPosition = null;
		this.distancesFromOtherAircrafts = new TreeMap<Aircraft,Double>();
		this.currentPosition = null;
		this.completedMovement = false;
		this.timeStartedMovement = -1;
		this.timeCompletedMovement = -1;
		this.additionalTimeToWaitOnRunway = 0;
		this.route = new Route();
		this.numberOfWaits = 0;
		this.timeWait = 0;
		
		this.speedCoefficient = 1.0;
		this.membershipUncertainty = 0;
	}
	
	public Type getType() {
		return type;
	}

	public String getAircraftEquipment() {
		return aircraftEquipment;
	}

	public void setAircraftEquipment(String aircraftEquipment) {
		this.aircraftEquipment = aircraftEquipment;
	}

	public MembershipFn getOriginTime() {
		return originTime;
	}

	public MembershipFn getDestinationTime() {
		return destinationTime;
	}
	
	public void setOriginTime(MembershipFn originTime) {
		this.originTime = originTime;
	}
	
	public void setDestinationTime(MembershipFn destinationTime) {
		this.destinationTime = destinationTime;
	}

	public Route getRoute() {
		return route;
	}

	public void setRoute(Route route) {
		this.route = route;
		
		// set start time according to route
		if (this.type == Type.DEPARTURE) {
			this.routeStartTime = route.getNodeVisits().get(0).getTimePeriod().getB(); // get last possible time that AC can leave first node
		} else {
			this.routeStartTime = route.getNodeVisits().get(0).getTimePeriod().getA(); // get earliest possible time that AC can leave runway
		}
		
		// also update edge reservations
		for (Route.EdgeReservation e : route.getEdgeReservations()) {
			e.getEdge().addAircraftReservation(new Edge.Reservation(this, e.getTimePeriod().getA(), e.getTimePeriod().getB(), e.getTimePeriod().getDuration()));
		}
	}
	
	public List<Edge> getRemainingRouteEdges() {
		if ((this.route == null) || (this.currentPosition == null)) {
			return new ArrayList<Edge>();
		} else {
			return this.route.getEdgesStillToVisit(getCurrentPosition());
		}
	}

	public MembershipFn getRouteStartTime() {
		return routeStartTime;
	}
	
	public void setCurrentPosition(Route.PositionInRoute currentPosition) {
		if ((currentPosition.isWaiting()) && ((this.currentPosition == null) || (!this.currentPosition.isWaiting()))) {
			this.numberOfWaits++;
		}
		this.currentPosition = currentPosition; 
	}
	
	public void setCurrentPositionToOrigin() {
		if (!this.route.getEdges().isEmpty()) {
			this.currentPosition = new Route.PositionInRoute(this.route, Route.PositionInRoute.Type.START, this.route.getEdges().get(0), 0, 0, false);
			this.numberOfWaits = 0;
			this.timeWait = 0;
		}
	}
	
	public Route.PositionInRoute getCurrentPosition() {
		return currentPosition;
	}
	
	public int getNumberOfWaits() {
		return numberOfWaits;
	}
	
	public void setCompletedMovement(boolean completedMovement) {
		this.completedMovement = completedMovement;
	}
	
	public boolean isCompletedMovement() {
		return completedMovement;
	}
	
	public double getSpeedCoefficient() {
		return speedCoefficient;
	}
	
	public void setSpeedCoefficient(double speedCoefficient) {
		this.speedCoefficient = speedCoefficient;
	}
	
	public double getMembershipUncertainty() {
		return membershipUncertainty;
	}
	
	public void setMembershipUncertainty(double membershipUncertainty) {
		this.membershipUncertainty = membershipUncertainty;
	}
	
	public String getId() {
		return id;
	}

	public Node getOriginNode() {
		return originNode;
	}

	public Node getDestinationNode() {
		return destinationNode;
	}

	public double getTimeCompletedMovement() {
		return timeCompletedMovement;
	}
	
	public void setTimeCompletedMovement(double timeCompletedMovement) {
		this.timeCompletedMovement = timeCompletedMovement;
	}
	
	public double getTimeStartedMovement() {
		return timeStartedMovement;
	}

	public void setTimeStartedMovement(double timeStartedMovement) {
		this.timeStartedMovement = timeStartedMovement;
	}

	public void setDistancesFromOtherAircrafts(
			Map<Aircraft, Double> distancesFromOtherAircrafts) {
		this.distancesFromOtherAircrafts = distancesFromOtherAircrafts;
	}
	
	public Map<Aircraft, Double> getDistancesFromOtherAircrafts() {
		return distancesFromOtherAircrafts;
	}
	
	/**how long in milliseconds this aircraft has to wait after that one before taking off. Currently fixed to 2 minutes for all*/
	public long runwaySeparationAfter(Aircraft that) {
		return 2 * 60 * 1000;
	}
	
	public void setAdditionalTimeToWaitOnRunway(double additionalTimeToWaitOnRunway) {
		this.additionalTimeToWaitOnRunway = additionalTimeToWaitOnRunway;
	}
	
	public double getAdditionalTimeToWaitOnRunway() {
		return additionalTimeToWaitOnRunway;
	}
	
	@Override
	public String toString() {
		StringBuffer buf = new StringBuffer();
		buf.append("AC");
		buf.append(this.id);
		buf.append(" [");
		buf.append(this.type.toString().charAt(0));
		buf.append(" N");
		buf.append(this.originNode.getName());
		buf.append(">N");
		buf.append(this.destinationNode.getName());
		buf.append(", (");
		buf.append(this.currentPosition != null ? this.currentPosition.getCurrentCoords() : "");
		buf.append(")]");
		
		return buf.toString();
	}
	
	/**sorts aircraft according to sequence in JSched paper. That is, in ascending order of times
	 * (wheel-on time on runway for arrivals, expected earliest pushback for departures)
	 * BUT, arrivals always dealt with ahead of departures, and both always dealt with ahead of other
	 * */
	public static class NaturalAircraftSequenceComparator implements Comparator<Aircraft> {
		private MembershipFnMetric metricForComparisons;
		
		public NaturalAircraftSequenceComparator(MembershipFnMetric metric) {
			this.metricForComparisons = metric;
		}
		
		@Override
		public int compare(Aircraft ac0, Aircraft ac1) {
			if (ac0.getType() != ac1.getType()) {
				if (ac0.getType() == Type.ARRIVAL) {
					return -1;
				} else if (ac1.getType() == Type.ARRIVAL) {
					return 1;
				} else if (ac0.getType() == Type.DEPARTURE) {
					return -1;
				} else { //if (ac1.getType() == Type.DEPARTURE) {
					return 1;
				}
			} else {
				int cmp;
				if (ac0.getType() == Type.DEPARTURE) { // for departures, compare on runway time (time at destination)
					cmp = (int)(Double.compare(metricForComparisons.compute(ac0.getDestinationTime(), 1), metricForComparisons.compute(ac1.getDestinationTime(), 1))); 
				} else { // for arrivals and others, compare on time to leave origin (runway time or off-block for towing) 
					cmp = (int)(Double.compare(metricForComparisons.compute(ac0.getOriginTime(), 1), metricForComparisons.compute(ac1.getOriginTime(), 1)));
				}
				
				if (cmp == 0) { // still equal, compare on ID so we always get the same ordering
					return ac0.id.compareTo(ac1.id);
				} else {
					return cmp;
				}
			}
		}
	}
	
	@Override
	/**this is implemented just so the treeset holding distances can maintain a deterministic ordering*/
	public int compareTo(Aircraft that) {
		return Long.signum(this.id.compareTo(that.id));
	}
	
	@Override
	public boolean equals(Object that) {
		return this.id.equals(((Aircraft)that).id);
	}
	
	@Override
	public int hashCode() {
		return this.id.hashCode();
	}

	public void setOriginNode(Node s_i) {
		this.originNode = s_i;
	}

	public void setDestinationNode(Node t_i) {
		// TODO Auto-generated method stub
		this.destinationNode = t_i;
	}

	public double getWaitTime() {
		
		return this.timeWait;
	}

	public void updateWaitTime() {
		// TODO Auto-generated method stub
		this.timeWait += 0.1*1000;
	}
}
