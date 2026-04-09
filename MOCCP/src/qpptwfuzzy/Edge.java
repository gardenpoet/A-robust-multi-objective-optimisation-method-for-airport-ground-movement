package qpptwfuzzy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import org.jgrapht.graph.DefaultWeightedEdge;

import fuzzySets.CoGApproximation;
import fuzzySets.MembershipFn;
import fuzzySets.YagerApproximation;
import uk.me.jstott.jcoord.LatLng;
import uk.me.jstott.jcoord.UTMRef;
import SBUtils.ArrayTools;

public class Edge extends DefaultWeightedEdge implements Comparable<Edge> {
	private static final long serialVersionUID = -1611685052956733173L;

	private final String name;
	private final double length;
	private Node nodeA;
	private Node nodeB;
	private SortedSet<TimeWindow> setOfSortedTimeWindows;
	private List<Reservation> reservations;
	
	/**the set of edges that are close enough to this one that they will be blocked when this edge is occupied - also includes this edge
	 * but remains empty until determineConflictingEdges() is called
	 * */
	private Set<Edge> conflictingEdges;
	
	/**minimum time in milliseconds required to traverse this edge - time-windows shorter than this are typically disallowed*/
	private double minTaxiTime;
	
	public Edge(String name, double length) {
		this.name = name;
		this.length = length;
		this.nodeA = null;
		this.nodeB = null;
		this.setOfSortedTimeWindows = new TreeSet<TimeWindow>(new TimeWindow.StartTimeComparator(new CoGApproximation(100))); // was Yager, but this gives a bias to very wide fcns
		this.conflictingEdges = new TreeSet<Edge>();
		this.minTaxiTime = 0; // initially no limit
		this.reservations = new ArrayList<Reservation>();
	}
	
	public void setInitialTimePeriod(MembershipFn startTime, MembershipFn endTime) {
		this.setOfSortedTimeWindows.clear();
		this.setOfSortedTimeWindows.add(new TimeWindow(startTime, endTime));
	}
	
//	/** find time periods which overlap with the specified one.
//	 * 
//	 * Crisp version works like this: 
//	 	for each, there are four possibilities: (1) reserved time period perfectly matches
//	 	available period, in which case we remove the available period and return true
//	 	(2) reserved time period starts before available period and ends during/after: return false
//	 	(3) reserved time period starts before/during available period and ends after: return false
//	 	(4) reserved time period starts during available period and ends during available period: replace 
//	 	available period as appropriate with up to two shorter periods, and return true
//	 	In practice, the best way to do this is to find a window which can contain the required period, divide it
//	 	if necessary, and return true - or return false if no window was found
//	 	
//	 	With fuzzy one, there are a few possibilities:
//	 	(1) all a-cuts of the reserved period fit into the available period; divide it into two shorter periods and ret true
//	 	(2) no a-cuts of the reserved period fit into the available period; return false
//	 	(3) there is overlap: some a-cuts of the reserved period start within the available period, and some end within the available period
//	 	    --- currently this is rejected
//	 	
//	 	@param aircraft getting the reservation
//	 	@return true if period successfully reserved
//	*/	
//	public boolean reserveTimePeriod(MembershipFn reservationStartTime, MembershipFn reservationEndTime, Aircraft a) {
//		TimeWindow toReplace = findTimeWindowMatchingPeriod(reservationStartTime, reservationEndTime);
//		
//		// we didn't find a matching time window. return false. otherwise, update the time windows
//		if (toReplace == null) {
//			return false;
//		} else {
//			// remove the original time window
//			this.setOfSortedTimeWindows.remove(toReplace);
//			
//			// do we need to split at the start? (the available period starts some time before the requested period)
//			if (reservationStartTime > toReplace.getStartTime()) {
//				TimeWindow tw = new TimeWindow(toReplace.getStartTime(), reservationStartTime - 1);
//				this.setOfSortedTimeWindows.add(tw);
//			}
//			
//			// do we need to split at the end? (the available period ends some time after the requested period)
//			if (reservationEndTime < toReplace.getEndTime()) {
//				TimeWindow tw = new TimeWindow(reservationEndTime + 1, toReplace.getEndTime());
//				this.setOfSortedTimeWindows.add(tw);
//			}
//			
//			return true;
//		}
//	}
//	
//	public boolean isAvailableForTimePeriod(MembershipFn startTime, MembershipFn endTime) {
//		return findTimeWindowMatchingPeriod(startTime, endTime) != null;
//	}
//	
//	private TimeWindow findTimeWindowMatchingPeriod(MembershipFn startTime, MembershipFn endTime) {
//		// iterate through the time windows until we find one which starts before the required times
//		// and ends after the required times
//		TimeWindow toReplace = null;
//		for (TimeWindow tw : this.setOfSortedTimeWindows) {
//			System.out.println(tw);
//			if (tw.getStartTime().upperBound() <= startTime) {
//				if (tw.getEndTime() >= endTime) { // start is before the requested period, and end is after
//					toReplace = tw;
//					break;
//				}
//			} else { // we've now passed the requested start time, so we fail 
//				break;
//			}
//		}
//		
//		return toReplace;
//	}
	
	public boolean isTaxiway() {
		return (nodeA.getType() == Node.Type.INTERMEDIATE) ||
				(nodeA.getType() == Node.Type.HOLDING_POINT) ||
				(nodeB.getType() == Node.Type.INTERMEDIATE) ||
				(nodeB.getType() == Node.Type.HOLDING_POINT);
	}

	public Node getNodeA() {
		return nodeA;
	}

	public void setNodeA(Node nodeA) {
		this.nodeA = nodeA;
	}

	public Node getNodeB() {
		return nodeB;
	}

	public void setNodeB(Node nodeB) {
		this.nodeB = nodeB;
	}

	public String getName() {
		return name;
	}

	public double getLength() {
		return length;
	}
	
	public void setMinTaxiTime(double minTaxiTime) {
		this.minTaxiTime = minTaxiTime;
	}
	
	public double getMinTaxiTime() {
		return minTaxiTime;
	}
	
	public void determineConflictingEdges(Collection<Edge> allEdges, double thresholdDistanceInMetres) {
		this.conflictingEdges.add(this);
		for (Edge edge : allEdges) {
			if (edge != this) {
				// if edges adjacent, they are conflicting
				// if edges intersect, they are conflicting
				// otherwise, if the edges are less than the threshold apart, they also conflict
				if (edge.isAdjacentTo(this) || (edge.intersects(this)) || (edge.distanceFrom(this) < thresholdDistanceInMetres)) {
					this.conflictingEdges.add(edge);
				}
			}
		}
	}
	
	/**for convenience, conflicting Edges also contains this edge*/
	public Set<Edge> getConflictingEdges() {
		return conflictingEdges;
	}
	
	public boolean conflictsWith(Edge that) {
		return this.conflictingEdges.contains(that);
	}
	
	public SortedSet<TimeWindow> getSetOfSortedTimeWindows() {
		return setOfSortedTimeWindows;
	}
	
	public boolean isAdjacentTo(Edge te) {
		return containsNode(te.getNodeA()) || containsNode(te.getNodeB());
	}
	
	public double distanceFrom(Edge that) {
		// take the four end points, and calc distance from each to the nearest point on the other edge
		double distance1 = this.nearestPointOnLine(that.getNodeA().getLatLonCoordinate(), true)[2];
		double distance2 = this.nearestPointOnLine(that.getNodeB().getLatLonCoordinate(), true)[2];
		double distance3 = that.nearestPointOnLine(this.getNodeA().getLatLonCoordinate(), true)[2];
		double distance4 = that.nearestPointOnLine(this.getNodeB().getLatLonCoordinate(), true)[2];
		
		return ArrayTools.min(new double[] {distance1, distance2, distance3, distance4});
	}
	
	/**uses x/y coords rather than lat/lon as it's 2D geometry*/
	public boolean intersects(Edge that) {
		double x1 = this.nodeA.getxCoordinate();
		double y1 = this.nodeA.getyCoordinate();
		double x2 = this.nodeB.getxCoordinate();
		double y2 = this.nodeB.getyCoordinate();
		double x3 = that.nodeA.getxCoordinate();
		double y3 = that.nodeA.getyCoordinate();
		double x4 = that.nodeB.getxCoordinate();
		double y4 = that.nodeB.getyCoordinate();
		
		// make equations
		double a1 = (y2-y1)/(x2-x1);
		double b1 = y1 - a1*x1; 
		double a2 = (y4-y3)/(x4-x3);
		double b2 = y3 - a2*x3;
		
    	// line parallel? check intercept and if that's equal, lines overlap as long as x1,x2 and x3,x4 overlap (ie x3 or x4 is between x1&x2)
		if ((a1 == a2) && (b1 == b2)) {
			double min = Math.min(x1, x2);
			double max = Math.max(x1, x2);
			return ((x3 > min) && (x3 < max)) || ((x4 > min) && (x4 < max));
		} else { // lines not parallel. figure out where they intersect, then check that lies between x1,x2 and x3,x4 
			double x0 = -(b1-b2)/(a1-a2);
			
			double min1 = Math.min(x1, x2);
			double max1 = Math.max(x1, x2);
			double min2 = Math.min(x3, x4);
			double max2 = Math.max(x3, x4);
			
			return (x0 > min1) && (x0 < max1) && (x0 > min2) && (x0 < max2);
		}
	}
	
	public boolean containsNode(Node tn) {
		return (this.nodeA == tn) || (this.nodeB == tn);
	}
	
	@Override
	public int compareTo(Edge that) {
		return this.name.compareTo(that.name);
	}
	
	@Override
	public boolean equals(Object that) {
		return this.compareTo((Edge)that) == 0;
	}
	
	@Override
	public int hashCode() {
		return this.name.hashCode();
	}
	
	/**
	 * @return array of doubles: lat/lon/distanceInM
	 */
	public double[] nearestPointOnLine(LatLng latLon, boolean limitToEnds) {
		// get eqn of line, get eqn of perpendicular line from it to the point, find intersection
		// if limitToEnds is true, then if the intersection is beyond the end of the line, the nearest point is just the nearest end
		
		// first convert to UTM coords so we can do linear maths in metres rather than degrees
		// this is slow but it's the only simple way to use GPS coords and still be able to plot perpenticular lines
//		LatLng llEndLine1 = new LatLng(endLine1Lat, endLine1Lon);
//		LatLng llEndLine2 = new LatLng(endLine2Lat, endLine2Lon);
		UTMRef utmPoint = latLon.toUTMRef();
//		UTMRef utmEndLine1 = llEndLine1.toUTMRef();
//		UTMRef utmEndLine2 = llEndLine2.toUTMRef();
		double pointX = utmPoint.getEasting();
		double pointY = utmPoint.getNorthing();
//		double endLine1X = utmEndLine1.getEasting();
//		double endLine1Y = utmEndLine1.getNorthing();
//		double endLine2X = utmEndLine2.getEasting();
//		double endLine2Y = utmEndLine2.getNorthing();
		double endLine1X = this.getNodeA().getxCoordinate();
		double endLine1Y = this.getNodeA().getyCoordinate();
		double endLine2X = this.getNodeB().getxCoordinate();
		double endLine2Y = this.getNodeB().getyCoordinate();

		// calc eqn of line
		double mLine = (endLine2Y - endLine1Y) / (endLine2X - endLine1X);
		double cLine = endLine1Y - (mLine * endLine1X);

		// eqn of line to point
		double mLine2 = -1 / mLine; // perpendicular lines have m1m2=-1, so new gradient is -1/m1
		double cLine2 = pointY - (mLine2 * pointX);

		// intersection X (x=c1-c2 / m2-m1)
		double intX = (cLine - cLine2) / (mLine2 - mLine);
		double intY = (mLine2 * intX) + cLine2;

		// if out of bounds, pick nearest end and return
		if (limitToEnds && ((intX < Math.min(endLine1X, endLine2X)) || (intX > Math.max(endLine1X, endLine2X)))) {
			double distance1 = Util.distance(this.nodeA.getLatLonCoordinate(), latLon);
			double distance2 = Util.distance(this.nodeB.getLatLonCoordinate(),latLon);
			double[] rval;
			if (distance1 < distance2) {
				rval = Arrays.copyOf(this.nodeA.toLatLonArray(), 3);
				rval[2] = distance1;
			} else {
				rval = Arrays.copyOf(this.nodeB.toLatLonArray(), 3);
				rval[2] = distance2;
			}
			return rval;
		} else {
			// convert back to lat/lon
			UTMRef rval = new UTMRef(intX, intY, utmPoint.getLatZone(), utmPoint.getLngZone());
			LatLng llRval = rval.toLatLng();
	
			return new double[] {llRval.getLat(), llRval.getLng(), Util.distance(llRval, latLon)};
		}
	}
	
	public void addAircraftReservation(Reservation reservation) {
		this.reservations.add(reservation);
	}
	
//	/**@return last reservation ending before the specified one in time, or null if none exists*/
//	public Reservation getReservationBefore(long time) {
//		long earliest = Long.MAX_VALUE;
//		Reservation rval = null;
//		for (Reservation r : reservations) {
//			if ((r.endTime < time) && (r.endTime > earliest)) {
//				earliest = r.endTime;
//				rval = r;
//			}
//		}
//		
//		return rval;
//	}
	
	/**This is just for finding the causing aircraft for delays*/
	public static class Reservation {
		private Aircraft aircraft;
		private MembershipFn startTime;
		private MembershipFn endTime;
		private MembershipFn transitTime;
		public Reservation(Aircraft aircraft, MembershipFn startTime, MembershipFn endTime, MembershipFn transitTime) {
			this.aircraft = aircraft;
			this.startTime = startTime;
			this.endTime = endTime;
			this.transitTime = transitTime;
		}
		
		public Aircraft getAircraft() {
			return aircraft;
		}
		
		public MembershipFn getStartTime() {
			return startTime;
		}
		
		public MembershipFn getEndTime() {
			return endTime;
		}
		
		public MembershipFn getTransitTime() {
			return transitTime;
		}
	}
	
	@Override
	public String toString() {
		return "Edge_" + this.getName() + "_" + this.getNodeA() + "-" + this.getNodeB();
	}
	
	public static class EdgeNameComparator implements Comparator<Edge> {
		@Override
		public int compare(Edge o1, Edge o2) {
			return o1.getName().compareTo(o2.getName());
		}
	}
}
