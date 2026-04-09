package qpptwfuzzy;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


import qpptwfuzzy.TaxiTimeEstimator.TimeEstimate;
import uk.me.jstott.jcoord.LatLng;
import uk.me.jstott.jcoord.UTMRef;
import fuzzySets.MembershipFn;
import qpptwfuzzy.Route.PositionInRoute.Type;

/**
 * wraps up data related to an allocated route
 */
public class Route {
	private List<EdgeReservation> edgeReservations;
	private List<NodeVisit> nodeVisits;
	private List<Edge> edges;
	private List<Boolean> edgeDirections;
	private double length;
	private double taxiTime;
	private double fuelCost;
	@SuppressWarnings("unused")
	private static final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy-HH:mm:ss"); // for debugging
	private static final double CONSTANT_FUEL_FLOW = 0.0895;
	private static final double HOLD_FUEL_FLOW = 0.0762;
	
	/**create an empty route*/
	public Route() {
		this(new ArrayList<EdgeReservation>(), new ArrayList<Route.NodeVisit>());
	}
	
	public Route(List<EdgeReservation> edgeReservations, List<NodeVisit> nodeVisits) {
		this.edgeReservations = edgeReservations;
		this.nodeVisits = nodeVisits;
		this.length = 0;
		
		this.edges = new ArrayList<Edge>(edgeReservations.size());
		for (int i = 0; i < edgeReservations.size(); i++) {
			this.edges.add(edgeReservations.get(i).getEdge());
			this.length += edgeReservations.get(i).getEdge().getLength();
		}
		
		this.edgeDirections = computeDirections(nodeVisits, edges);
		this.taxiTime = 0;
		this.fuelCost = 0;
	}
	
	public List<EdgeReservation> getEdgeReservations() {
		return edgeReservations;
	}
	
	public List<Edge> getEdges() {
		return edges;
	}
	
	public double getLength() {
		return length;
	}
	
	public List<NodeVisit> getNodeVisits() {
		return nodeVisits;
	}
	
	public List<Boolean> getEdgeDirections() {
		return edgeDirections;
	}
	
	/**updates the time and speed on each edge assuming no obstacles. accounts for aircraft type, speed coefficient, and speedMembershipWeight (ie where in the membership fn we'll take the time from)
	 * @param speedMembershipWeight - 0-1: if 0.5, take the modal value, otherwise, 0-0.5 is the position in LB-modal, and 0.5-1 is the position in modal-UB
	 * */
	public void updateUnimpededEdgeTimes(TaxiTimeEstimator tte, Aircraft.Type aircraftType, String operatingMode, double speedCoefficient, double speedMembershipWeight) {
		if ((speedMembershipWeight < 0) || (speedMembershipWeight > 1)) {
			throw new IllegalArgumentException("speedMembershipWeight must be between 0 and 1, but was " + speedMembershipWeight);
		}
		List<EdgeReservation> edges;
		if (aircraftType == qpptwfuzzy.Aircraft.Type.ARRIVAL) {
			edges = this.edgeReservations;
		}else {
			edges = new ArrayList<>(this.edgeReservations); // 创建副本
		    Collections.reverse(edges);
		}
		EdgeReservation prev = null;
		for (EdgeReservation er : edges) {
			TimeEstimate te;
			te  = new TimeEstimate(0,0,0);
			if (aircraftType == qpptwfuzzy.Aircraft.Type.ARRIVAL) {
			    te = tte.estimateTime(null, null, Collections.singletonList(er.getEdge()), prev != null ? prev.getEdge() : null, aircraftType, operatingMode);}
			else {
				te = ((LookupTaxiTimeEstimator)tte).estimateTimeUsingNextEdge(Collections.singletonList(er.getEdge()), prev != null ? prev.getEdge() : null, aircraftType, operatingMode);
			}
			
			double time = calcAdjustedTime(te, speedCoefficient, speedMembershipWeight);
			
			er.setUnimpededTime((long)time);  
			
			prev = er;
		}
	}
	
	public void updateUnimpededEdgeTimes2(TaxiTimeEstimator tte, FuelCostEstimator fce, Aircraft.Type aircraftType, String operatingMode) {
		List<EdgeReservation> edges;
		if (aircraftType == qpptwfuzzy.Aircraft.Type.ARRIVAL) {
			edges = this.edgeReservations;
		}else {
			edges = new ArrayList<>(this.edgeReservations); // 创建副本
		    Collections.reverse(edges);
		}
		EdgeReservation prev = null;
		for (EdgeReservation er : edges) {
			TimeEstimate te;
			te  = new TimeEstimate(0,0,0);
			if (aircraftType == qpptwfuzzy.Aircraft.Type.ARRIVAL) {
			    te = tte.estimateTime(null, null, Collections.singletonList(er.getEdge()), prev != null ? prev.getEdge() : null, aircraftType, operatingMode);}
			else {
				te = ((LookupTaxiTimeEstimator)tte).estimateTimeUsingNextEdge(Collections.singletonList(er.getEdge()), prev != null ? prev.getEdge() : null, aircraftType, operatingMode);
			}
			qpptwfuzzy.FuelCostEstimator.TimeEstimate fe;
			fe  = new qpptwfuzzy.FuelCostEstimator.TimeEstimate(0,0,0);
			if (aircraftType == qpptwfuzzy.Aircraft.Type.ARRIVAL) {
			    fe = fce.estimateTime(null, null, Collections.singletonList(er.getEdge()), prev != null ? prev.getEdge() : null, aircraftType, operatingMode);}
			else {
				fe = ((LookupFuelCostEstimator)fce).estimateTimeUsingNextEdge(Collections.singletonList(er.getEdge()), prev != null ? prev.getEdge() : null, aircraftType, operatingMode);
			}
			
			long taxitime = te.getProbableTime();
			if (taxitime>=86400*1000) {
				System.out.println(taxitime);
			}
//			if (taxitime<0) {
//				System.out.println("taxitime" + taxitime);
//			}
			long fuelcost = fe.getProbableTime();
			er.setUnimpededTime2(taxitime, fuelcost);
			prev = er;
		}
	}
	
	public static double calcAdjustedTime(TimeEstimate te, double speedCoefficient, double speedMembershipWeight) {
		double time;
		if (speedMembershipWeight < 0.5) {
			time = ((te.getProbableTime() - te.getLowerBound()) * speedMembershipWeight) + te.getLowerBound();
		} else if (speedMembershipWeight > 0.5) {
			time = ((te.getUpperBound() - te.getProbableTime()) * (speedMembershipWeight - 0.5)) + te.getProbableTime();
		} else {
			time = te.getProbableTime();
		}
		
		time *= speedCoefficient;
		
		return time;
	}
	
	/**
	 * get remaining edges in route given a current position in the route (returned list includes current edge)
	 */
	public List<Edge> getEdgesStillToVisit(PositionInRoute currentPosition) {
		if (currentPosition.getType() == Type.END) {
			return new ArrayList<Edge>();
		} else if (currentPosition.getType() == Type.START) {
			return getEdges();
		} else {
			return this.edges.subList(currentPosition.currentPositionInRoute, this.edges.size());
		}
	}
	
	public Node getStartNode() {
		return nodeVisits.get(0).node;
	}
	
	public Node getEndNode() {
		return nodeVisits.get(nodeVisits.size() - 1).node;
	}
	
	public MembershipFn getStartTime() {
		return this.getEdgeReservations().get(0).getTimePeriod().getA();
	}
	
	public MembershipFn getEndTime() {
		return this.getEdgeReservations().get(this.getEdgeReservations().size() - 1).getTimePeriod().getB();
	}
	
	private List<Boolean> computeDirections(List<NodeVisit> nodeVisits, List<Edge> edges) {
		List<Boolean> rval = new ArrayList<Boolean>(edges.size());
		for (int i = 0; i < edges.size(); i++) {
			rval.add(edges.get(i).getNodeA() == nodeVisits.get(i).getNode());
		}
		
		return rval;
	}
	
	public long getTotalWaitTime() {
		long rval = 0;
		for (EdgeReservation er : this.edgeReservations) {
			rval += er.getWaitTime();
		}
		
		return rval;
	}
	
	public int getTotalWaitNumber() {
		int rval = 0;
		for (EdgeReservation er : this.edgeReservations) {
			if (er.getWaitTime()>0) {
				rval+=1;
			}
		}
		
		return rval;
	}
	
	/**total time for route, assuming no holdups, including speed + membership fn weight adjustments*/
	public double[] getTotalUnimpededTime() {
		double rval1 = 0;
		double rval2 = 0;
		for (EdgeReservation er : this.edgeReservations) {
			rval1 += er.getUnimpededTime();
			rval2 += er.getUnimpededFuel();
//			if (rval1<0) {
//			System.out.println("raval1" + rval1);}
//			if (rval2<0) {
//			System.out.println("raval2" + rval2);}
		}
		double[] rval = new double[2];
		rval[0] = rval1;
		rval[1] = rval2;
		return rval;
	}

	
	public String debugRouteTabSeparated() {
		String rval = "EdgeName\tEdgeLength\tEdgeMinTaxiTime\tERWaitTime\tERTimeIn\tERTimeOut\tERTime" + System.lineSeparator();
		for (EdgeReservation er : this.edgeReservations) {
			rval += er.edge.getName() + "\t" + er.edge.getLength() + "\t" + er.getEdge().getMinTaxiTime() + "\t" + er.getWaitTime() + "\t" + er.getTimePeriod().getA() + "\t" + er.getTimePeriod().getB() + /*"\t" + (er.getTimePeriod().getB() - er.getTimePeriod().getA()) + */System.lineSeparator();
		}
		
		return rval;
	}
	
	public String debugRouteReadable() {
		String rval = "EdgeName (EdgeLength,EdgeMinTaxiTime)\tERWaitTime\tERTimeIn>>>ERTimeOut\tERTime" + System.lineSeparator();
		for (EdgeReservation er : this.edgeReservations) {
			rval += er.edge.getName() + " (" + er.edge.getLength() + "," + er.getEdge().getMinTaxiTime() + ")\t" + er.getWaitTime() + "\t" + Tests.formatMembershipFnAsDates(er.getTimePeriod().getA()) + " >>> " + Tests.formatMembershipFnAsDates(er.getTimePeriod().getB()) + "\t" + er.getTimePeriod().getA() + " >>> " + er.getTimePeriod().getB() + /*"\t" + (er.getTimePeriod().getB() - er.getTimePeriod().getA()) + */System.lineSeparator();
		}
		
		return rval;
	}
	
	/**@return a string listing the edges where waits are scheduled, with their length in ms*/
	public String debugWaits() {
		String s = "";
		
//		for (int i = 0; i < this.edgeReservations.size(); i++) {
//			EdgeReservation er = this.edgeReservations.get(i);
//			if (er.waitTime > 0) {
//				s += (s.isEmpty()?"":",") + er.getEdge().getName() + "_" + er.getWaitTime();
//				
//				// try to figure out cause of wait - look at next edge and get its previous reservation
//				String cause = "_UNKNOWN";
//				if (((i + 1) < edgeReservations.size())) {
//					EdgeReservation nextER = this.edgeReservations.get(i + 1);
//					Edge.Reservation nextR = nextER.getEdge().getReservationBefore(nextER.getTimePeriod().getA());
//					if ((nextR != null) && (nextR.getAircraft() != null)) {
//						cause = "_AC" + nextR.getAircraft().getId();
//					}
//				}
//				
//				s += cause;
//			}
//		}
		
		return s;
	}
	
	/**
	 * node - the node visited
	 * timePeriod - the time range during which the aircraft may pass this node
	 * */
	public static class NodeVisit {
		private Node node;
		private QPPTWFuzzy.TimePeriod timePeriod;
		
		public NodeVisit(Node node, QPPTWFuzzy.TimePeriod timePeriod) {
			this.node = node;
			this.timePeriod = timePeriod;
		}
		
		public NodeVisit(Node node, QPPTWOriginal.TimePeriod timePeriod) {
			this.node = node;
			this.timePeriod = new QPPTWFuzzy.TimePeriod(timePeriod);
		}
		
		public NodeVisit(Node node, AMOA.TimePeriod timePeriod) {
			this.node = node;
			this.timePeriod = new QPPTWFuzzy.TimePeriod(timePeriod);
		}
		
		public Node getNode() {
			return node;
		}
		
		public QPPTWFuzzy.TimePeriod getTimePeriod() {
			return timePeriod;
		}
		
		@Override
		public String toString() {
			return "NV[" + this.node + "|" + this.timePeriod + "]";
		}
	}
	
	/**
	 * edge - the edge the reservation applies to
	 * timePeriod - the earliest and latest times that the aircraft may be on this edge
	 * aircraft - the AC that the edge is reserved for
	 */
	public static class EdgeReservation {
		private Edge edge;
		private QPPTWFuzzy.TimePeriod timePeriod;
		private double fuelCost;
		private Aircraft aircraft;
		
		/** for analysis rather than part of the algorithm (at least for now) */
		private long waitTime;
		
		/**the time that the aircraft would have taken on this edge had there been no waiting - needed for simulator*/
		private long unimpededTime;
		private long unimpededFuel;
		private double unimpededSpeed;
		
		public EdgeReservation(Edge edge, QPPTWFuzzy.TimePeriod timePeriod, Aircraft aircraft) {
			this.edge = edge;
			this.timePeriod = timePeriod;
			this.waitTime = 0;
			this.aircraft = aircraft;
			this.unimpededTime = -1;
			this.unimpededFuel = -1;
			this.unimpededSpeed = Double.NaN;
		}
		
		public EdgeReservation(Edge edge, QPPTWOriginal.TimePeriod timePeriod, Aircraft aircraft) {
			this.edge = edge;
			this.timePeriod = new QPPTWFuzzy.TimePeriod(timePeriod);
			this.waitTime = 0;
			this.aircraft = aircraft;
			this.unimpededTime = -1;
			this.unimpededFuel = -1;
			this.unimpededSpeed = Double.NaN;
		}
		
		public EdgeReservation(Edge edge, AMOA.TimePeriod timePeriod, double fuelCost, Aircraft aircraft) {
			this.edge = edge;
			this.timePeriod = new QPPTWFuzzy.TimePeriod(timePeriod);
			this.fuelCost = fuelCost;
			this.waitTime = 0;
			this.aircraft = aircraft;
			this.unimpededTime = -1;
			this.unimpededFuel = -1;
			this.unimpededSpeed = Double.NaN;
		}

		public void setUnimpededTime(long unimpededTime) {
			this.unimpededTime = unimpededTime;
			this.unimpededSpeed = this.edge.getLength() / unimpededTime;
		}
		
		public void setUnimpededTime2(long unimpededTime, long unimpededFuel) {
			this.unimpededTime = unimpededTime;
			this.unimpededFuel = unimpededFuel;
			this.unimpededSpeed = this.edge.getLength() / unimpededTime;
		}
		
		public long getUnimpededTime() {
			return unimpededTime;
		}
		
		public long getUnimpededFuel() {
			return unimpededFuel;
		}
		
		public double getUnimpededSpeed() {
			return unimpededSpeed;
		}
		
		public Edge getEdge() {
			return edge;
		}
		
		public QPPTWFuzzy.TimePeriod getTimePeriod() {
			return timePeriod;
		}
		
		public double getfuelCost() {
			return fuelCost;
		}
		
		public void setWaitTime(long waitTime) {
			this.waitTime = waitTime;
		}
		
		public long getWaitTime() {
			return waitTime;
		}
		
		public Aircraft getAircraft() {
			return aircraft;
		}
		
		@Override
		public String toString() {
			return "ER [" + this.edge + "|" + this.timePeriod + "]";
		}
	}

	public static class PositionInRoute {
		/**where are we in the route? not started, somewhere along it, or at the end?*/
		public enum Type {START,MID,END}
		
		private final Route route;
		private final Type type;
		private Edge currentEdge;
		private final double distanceAlongEdgeMetres;
		private int currentPositionInRoute;
		private final LatLng currentCoords;
		private boolean nodeAFirst;
		private final boolean waiting;
		
		/**
		 * @param route
		 * @param type
		 * @param currentEdge
		 * @param currentPositionInRoute - index in route's edge list where Edge resides
		 * @param distanceAlongEdgeMetres
		 */
		public PositionInRoute(Route route, Type type, Edge currentEdge, int currentPositionInRoute, double distanceAlongEdgeMetres, boolean waiting) {
			this.route = route;
			this.type = type;
			this.setCurrentEdge(currentEdge, currentPositionInRoute);
			this.distanceAlongEdgeMetres = distanceAlongEdgeMetres;
			this.waiting = waiting;
	
			if (type == Type.START) {
				this.currentCoords = route.getStartNode().getLatLonCoordinate();
			} else if (type == Type.END) {
				this.currentCoords = route.getEndNode().getLatLonCoordinate();
			} else { // anywhere else in the route we need to be more clever!
				this.currentCoords = computeCoord();
			}
		}
		
		public PositionInRoute copyOfButWaiting() {
			return new PositionInRoute(route, type, currentEdge, currentPositionInRoute, distanceAlongEdgeMetres, true);
		}
		
		private LatLng computeCoord() {
			if (distanceAlongEdgeMetres == 0) {
				return this.nodeAFirst ? currentEdge.getNodeA().getLatLonCoordinate() : currentEdge.getNodeB().getLatLonCoordinate(); 
			} else if (distanceAlongEdgeMetres == this.currentEdge.getLength()) {
				return this.nodeAFirst ? currentEdge.getNodeB().getLatLonCoordinate() : currentEdge.getNodeA().getLatLonCoordinate();
			} else {
				double distance = currentEdge.getLength();
				UTMRef utmA = currentEdge.getNodeA().getLatLonCoordinate().toUTMRef();
				UTMRef utmB = currentEdge.getNodeB().getLatLonCoordinate().toUTMRef();
				double fraction = nodeAFirst ? (distanceAlongEdgeMetres / distance) : 1 - (distanceAlongEdgeMetres / distance);
				double newEasting = utmA.getEasting() + (utmB.getEasting() - utmA.getEasting()) * fraction;
				double newNorthing = utmA.getNorthing() + (utmB.getNorthing() - utmA.getNorthing()) * fraction;
				UTMRef utmNew = new UTMRef(newEasting, newNorthing, utmA.getLatZone(), utmA.getLngZone());
				return utmNew.toLatLng();
			}
		}
		
		public Type getType() {
			return type;
		}
		
		public Edge getCurrentEdge() {
			return currentEdge;
		}
		
		public boolean isWaiting() {
			return waiting;
		}
	
		/**
		 * Sets the current edge. Also needs index - in case edge appears in route more than once
		 * @param currentEdge
		 * @param index
		 */
		private void setCurrentEdge(Edge currentEdge, int index) {
			this.currentEdge = currentEdge;
			
			if (currentEdge != null) {
				//this.currentPositionInRoute = this.route.getEdges().indexOf(currentEdge);
				this.currentPositionInRoute = index;
				this.nodeAFirst = this.route.edgeDirections.get(this.currentPositionInRoute);
			} else {
				this.currentPositionInRoute = -1;
			}
		}
		
		public LatLng getCurrentCoords() {
			return currentCoords;
		}
		
		public double getDistanceAlongEdgeMetres() {
			return distanceAlongEdgeMetres;
		}
		
		public int getCurrentPositionInRoute() {
			return currentPositionInRoute;
		}
		
		public boolean isNodeAFirst() {
			return nodeAFirst;
		}
		
		@Override
		public String toString() {
			StringBuffer buf = new StringBuffer();
			if (currentEdge != null) {
				buf.append("PIR[");
				buf.append(currentEdge);
				buf.append(",");
				if (this.nodeAFirst) {
					buf.append(this.currentEdge.getNodeA());
					buf.append(">");
					buf.append(this.currentEdge.getNodeB());
				} else {
					buf.append(this.currentEdge.getNodeB());
					buf.append(">");
					buf.append(this.currentEdge.getNodeA());
				}
				buf.append(" ");
				buf.append(distanceAlongEdgeMetres);
				buf.append("m (");
				buf.append(this.currentCoords);
				buf.append(")]");
			} else {
				buf.append("PIR[");
				buf.append(type);
				buf.append(" (");
				buf.append(currentCoords);
				buf.append(")");
			}
			
			return buf.toString();
		}
	}


	public double[] getTaxiTimeFuelCost() {
		long rval1 = 0;
		long rval2 = 0;
		double cc = 1000;
		for (EdgeReservation er : this.edgeReservations) {
//			rval1 += er.getTimePeriod().getDuration().modal()+er.getWaitTime();
			rval1 += er.getTimePeriod().getDuration().modal();
			rval2 += er.getfuelCost();
		}
		double[] rval = new double[2];
		rval[0] = rval1;
		rval[1] = rval2;
		return rval;
	}

}
