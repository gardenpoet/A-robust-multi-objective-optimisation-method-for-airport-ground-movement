package qpptwfuzzy;

import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.jgrapht.Graph;
import org.jgrapht.Graphs;
import org.jgrapht.util.FibonacciHeap;
import org.jgrapht.util.FibonacciHeapNode;

import com.sun.tools.xjc.reader.gbind.Element;

import ccp.CCPalgorithm;
import ccpmultiobjective.CCPamoa;
import fuzzySets.MembershipFn;
import fuzzySets.MembershipFnMetric;
import fuzzySets.TriangularMembershipFn;
import fuzzySets.YagerApproximation;
import qpptwfuzzy.Aircraft.Type;
import qpptwfuzzy.QPPTWOriginal.TimePeriod;
import qpptwfuzzy.Route.EdgeReservation;
import qpptwfuzzy.Route.NodeVisit;
import qpptwfuzzy.TaxiTimeEstimator.TimeEstimate;

/**
 * This is a straight copy of qpptw.QPPTW - the non-fuzzy version - with the following amendments for compatibility with qpptwfuzzy package:
 * All "long" times replaced with "double" values
 * Wherever fuzzy times are provided, this will use only the modal value.
 */
public class AMOA implements QPPTWGeneric {
	private static final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy-HH:mm:ss"); // for debugging
	
	private static final boolean USE_NEXTEDGE_TTE_IF_AVAILABLE = true;

	private static final String jump = null;
	private static final double MAX_SPEED_MS = 15.43;
	private static final double MAX_ACC = 0.98;
    private static final double CONSTANT_FUEL_FLOW = 0.0858;
    private static final double HOLD_FUEL_FLOW = 0.0762;
    private static final double ACC_FUEL_FLOW = 0.3041;
    private static final double PENALTY_VALUE = 86400 * 1000;
	
	//public TaxiwayGraph taxiwayGraph;
	private TaxiwayGraph taxiwayGraph;
	private LookupHeuristic lookupHeuristic;
	private TaxiTimeEstimator taxiTimeEstimator;
	private FuelCostEstimator fuelCostEstimator;
	
	/**expressed as a multiple of the estimated travel time for an edge*/
	@SuppressWarnings("unused")
	private double bufferTimeAfterProportionate;
	/**in milliseconds*/
	private double bufferTimeAfterFixed;
	
	/**in metres per millisecond*/
	private double bufferSpeedVariation;
	
	private PrintStream outEndTimes;
	
	public AMOA(TaxiwayGraph taxiwayGraph, LookupHeuristic lookupHeuristic, TaxiTimeEstimator taxiTimeEstimator, FuelCostEstimator fuelCostEstimator) {
		this.taxiwayGraph = taxiwayGraph;
		this.lookupHeuristic = lookupHeuristic;
		this.taxiTimeEstimator = taxiTimeEstimator;
		this.fuelCostEstimator = fuelCostEstimator;
		this.bufferTimeAfterFixed = 0;
		this.bufferTimeAfterProportionate = 0;
		this.bufferSpeedVariation = 0;
		this.outEndTimes = null;
	}
	
	//xw added 
	public TaxiTimeEstimator GetTaxiTimeEstimator() {
		return taxiTimeEstimator;
	}
	
	/**sets speed buffer in m/s*/
	public void setBufferSpeedVariationMS(double bufferSpeedVariation) {
		this.bufferSpeedVariation = bufferSpeedVariation / 1000;
	}
	
	/***
	 * find routes for the specified aircrafts.
	 * this will set the "route" object for each aircraft as appropriate
	 * this will update the time windows in the taxiwayGraph object to reflect the new allocations
	 * 
	 * @return true if all aircraft routed successfully, false if there were any failures
	 */
	public boolean allocateRoutes(Collection<Aircraft> aircrafts, String operatingMode) {
		boolean rval = true; // default to true - if any failures occur, set this to false
		
		for (Aircraft aircraft : aircrafts) {
			Route route = allocateRoute(aircraft, aircraft.getType() == Type.DEPARTURE, operatingMode);
			if (route != null) {
				aircraft.setRoute(route);
			} else {
				rval = false;
			}
		}
		
		return rval;
	}


	public Aircraft[] PostRerouting( Aircraft[] toRoute,AircraftStore as ) {	
		return toRoute;
	}
	public double TestConstructRouteCCP(Route route, boolean backwards, Aircraft aircraft, String operationMode) {
		//LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
		double taxiDuration = Long.MAX_VALUE;
		int edgesize = route.getEdges().size();
		for (int i=0; i<edgesize; i++)
		{
			//Edge edge =route.getEdges().get(i);
			//taxiDuration =(LookuptaxiTimeEstimator)taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), null, aircraft.getType(), null).getProbableTime();
			if (!backwards) {
				String PreEdgeID;
				if (i==0) PreEdgeID = "-1";
				else PreEdgeID = route.getEdges().get(i-1).getName();
				//(String curEdgeID, String prevEdgeID, Type type, String mode);	
				//taxiDuration = this.taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), null, aircraft.getType(), null).getProbableTime();
				taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(route.getEdges().get(i).getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();							
				break;
			} 	
		}
		return taxiDuration;
	}
	
	//xw to calculate taxi time with known route
	// CCP: construct route in line with known routes in respective scenarios
public Route ConstructRouteCCP(Route route, boolean backwards, Aircraft aircraft, String operationMode) {
	double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
	double time_c = time_i; // current time
	LinkedList<Route.EdgeReservation> edgeReservations = new LinkedList<Route.EdgeReservation>();
	LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
	Node preNode = null;
	//LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
	double nodeStartTime = Long.MAX_VALUE,nodeEndTime = Long.MAX_VALUE; //record node information
	double edgeBeginTime = Long.MAX_VALUE;
	double edgeEndTime = Long.MAX_VALUE;
	double taxiDuration = Long.MAX_VALUE;
	double fuelCost = Long.MAX_VALUE;
	double waitTime = Long.MAX_VALUE;
	int edgesize = route.getEdges().size();
	for (int i=0; i<edgesize; i++)
	{
		Edge edge = !backwards ? route.getEdges().get(i) : route.getEdges().get(edgesize-1-i);// the route already has normal sequence
		Map<String, Node> MapNodes = taxiwayGraph.getNodes();
		Node NodeA = null, NodeB = null;
		boolean FlagA = false, FlagB = false;
		for (String key: MapNodes.keySet())
		{
			if (edge.getNodeA().getxCoordinate() == MapNodes.get(key).getxCoordinate())
				{NodeA = MapNodes.get(key);FlagA = true;}
			else if  (edge.getNodeB().getxCoordinate() == MapNodes.get(key).getxCoordinate())
				{NodeB = MapNodes.get(key);FlagB = true;}
			if (FlagA & FlagB)
				break;
		}
		if (FlagA & FlagB);
		else {System.err.println("Error constructing route....");System.exit(0);}
		
		double preWaitTime = 0; // wait time scheduled by the constructed route
		Route.EdgeReservation er =  !backwards ? route.getEdgeReservations().get(i) : route.getEdgeReservations().get(edgesize-1-i);
		preWaitTime = er.getWaitTime();
		if (preWaitTime>0) {
			int ddd = 1;
			}
		edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(NodeA, NodeB).toArray()[0]);
		if (!backwards) {
			
			String PreEdgeID;
			if (i==0) PreEdgeID = "-1";
			else PreEdgeID = route.getEdges().get(i-1).getName();
			//(String curEdgeID, String prevEdgeID, Type type, String mode);	
			//taxiDuration = this.taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), null, aircraft.getType(), null).getProbableTime();
			taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();	
			fuelCost = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();	
				for (TimeWindow Fj_eL : edge.getSetOfSortedTimeWindows()) {		
					//System.out.println(Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal());
					if (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal() >= taxiDuration && Fj_eL.getEndTime().modal()>= time_c + taxiDuration) { 
						//edgeBeginTime = Math.max(time_c + preWaitTime,Fj_eL.getStartTime().modal());
						edgeBeginTime = time_c;
						waitTime = Math.max(preWaitTime, Fj_eL.getStartTime().modal() - time_c);
						if (waitTime>0) {
							int ddd = 1;  //
							}
						//edgeEndTime = edgeBeginTime + taxiDuration;		
						edgeEndTime = edgeBeginTime + taxiDuration + waitTime;
						time_c = edgeEndTime;		
						nodeEndTime = Fj_eL.getEndTime().modal(); 
						break;
					}}					
		} else { // backwards routing
			edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(NodeB, NodeA).toArray()[0]);
			//edge = route.getEdges().get(edgesize-1-i);
			String NextEdgeID;
			if (i==0) NextEdgeID = "-1";
			else NextEdgeID = route.getEdges().get(edgesize-i).getName();
			
			
			taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(edge.getName(),  NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			fuelCost = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTimeUsingNextEdge(edge.getName(), NextEdgeID,aircraft.getType(), operationMode).getProbableTime();
				//taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(edge.getName(),  NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			
//			System.out.println("CurrentID"+edge.getName() + " NextID: " + NextEdgeID);
//			System.out.println("Edge time: " + taxiDuration);
			
			//taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(edge.getName(), NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			// start time is latest arrival at current node, end time is latest arrival at previous node
			TimeWindow[] timeWindows = edge.getSetOfSortedTimeWindows().toArray(new TimeWindow[edge.getSetOfSortedTimeWindows().size()]);
			//reverse the time windows
			 for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
				 TimeWindow temp = timeWindows[end];
			        timeWindows[end] = timeWindows[start];
			        timeWindows[start] = temp;
			    }

			for (TimeWindow Fj_eL : timeWindows) {
				/*Expand labels for edges where time intervals overlap*/
				if (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal() >= taxiDuration && time_c - taxiDuration >= Fj_eL.getStartTime().modal() ) { // that is, window starts after this label ends
					//edgeEndTime = Math.min(time_c - preWaitTime,Fj_eL.getEndTime().modal());
					//edgeEndTime = Math.min(time_c,Fj_eL.getEndTime().modal());
					edgeEndTime = time_c;
					waitTime = Math.max(preWaitTime, time_c - Fj_eL.getEndTime().modal());
					if (waitTime>0) {
						int ddd = 1;   //for debug
						}
					//edgeBeginTime = edgeEndTime - taxiDuration;		
					edgeBeginTime = edgeEndTime - taxiDuration - waitTime;	
					
//					edgeEndTime = time_c; // it ensures that there is a tw for the edge
//					edgeBeginTime =  edgeBeginTime - preWaitTime - taxiDuration;
					
					time_c = edgeBeginTime;
					nodeStartTime = Fj_eL.getStartTime().modal();
					break;
				}									
				}
			}						
		Route.EdgeReservation e = new Route.EdgeReservation(edge, new TimePeriod(edgeBeginTime, edgeEndTime), fuelCost, aircraft);
		e.setWaitTime((long)waitTime);


		if  (!backwards) edgeReservations.addLast(e);
		else edgeReservations.addFirst(e);

	
		
		// add to node visits
		if (i==0)
		{
			if  (!backwards) 
				{
					NodeVisit nvfirst = new Route.NodeVisit(edge.getNodeA(), new TimePeriod(time_i, Double.POSITIVE_INFINITY));
					nodeVisits.addLast(nvfirst);
				}
			else 
				{
					NodeVisit nvfirst = new Route.NodeVisit(edge.getNodeA(), new TimePeriod(0, time_i));
					nodeVisits.addFirst(nvfirst);
				}			
			if  (!backwards) 
				{
					NodeVisit nv = new Route.NodeVisit(edge.getNodeB(), new TimePeriod(time_c, nodeEndTime));
					nodeVisits.addLast(nv);
				}
			else 
				{
					NodeVisit nv = new Route.NodeVisit(edge.getNodeB(), new TimePeriod(nodeStartTime, time_c));
					nodeVisits.addFirst(nv);
				}
			preNode = edge.getNodeB();
			continue;
		}
				
		Node curNode = (preNode == edge.getNodeA())? edge.getNodeB(): edge.getNodeA();
		
		if  (!backwards) 
			{
				NodeVisit nv = new Route.NodeVisit(curNode, new TimePeriod(time_c, nodeEndTime));
				nodeVisits.addLast(nv);
			}
		else 
			{NodeVisit nv = new Route.NodeVisit(curNode, new TimePeriod(nodeStartTime, time_c));
			nodeVisits.addFirst(nv);}
		preNode = curNode;
		//NodeVisit nv = new Route.NodeVisit(route.getNodeVisits().get(i).getNode(), new TimePeriod(edgeBeginTime, edgeEndTime));
		//nodeVisits.addFirst(nv);

		
	}
	Route r = new Route(edgeReservations, nodeVisits);
	double testwait = r.getTotalWaitTime();
	//Route r = new Route(edgeReservations, route.getNodeVisits());
	return r;
}

public Route ConstructRouteMOCCP(Route route, boolean backwards, Aircraft aircraft, String operationMode) {
	//TODO
	return null;
}

public Route DebugConstructRouteCCP(Route route, boolean backwards, Aircraft aircraft, String operationMode) {
	double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
	double time_c = time_i; // current time
	LinkedList<Route.EdgeReservation> edgeReservations = new LinkedList<Route.EdgeReservation>();
	LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
	Node preNode = null;
	//LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
	double nodeStartTime = Long.MAX_VALUE,nodeEndTime = Long.MAX_VALUE; //record node information
	double edgeBeginTime = Long.MAX_VALUE;
	double edgeEndTime = Long.MAX_VALUE;
	double taxiDuration = Long.MAX_VALUE;
	double fuelCost = Long.MAX_VALUE;
	double waitTime = Long.MAX_VALUE;
	int edgesize = route.getEdges().size();
	for (int i=0; i<edgesize; i++)
	{
		Edge edge = !backwards ? route.getEdges().get(i) : route.getEdges().get(edgesize-1-i);// the route already has normal sequence
		Map<String, Node> MapNodes = taxiwayGraph.getNodes();
		Node NodeA = null, NodeB = null;
		boolean FlagA = false, FlagB = false;
		for (String key: MapNodes.keySet())
		{
			if (edge.getNodeA().getxCoordinate() == MapNodes.get(key).getxCoordinate())
				{NodeA = MapNodes.get(key);FlagA = true;}
			else if  (edge.getNodeB().getxCoordinate() == MapNodes.get(key).getxCoordinate())
				{NodeB = MapNodes.get(key);FlagB = true;}
			if (FlagA & FlagB)
				break;
		}
		if (FlagA & FlagB);
		else {System.err.println("Error constructing route....");System.exit(0);}
		
		double preWaitTime = 0; // wait time scheduled by the constructed route
//		Route.EdgeReservation er =  !backwards ? route.getEdgeReservations().get(i) : route.getEdgeReservations().get(edgesize-1-i);
//		preWaitTime = er.getWaitTime();
			
		edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(NodeA, NodeB).toArray()[0]);
		if (!backwards) {
			
			String PreEdgeID;
			if (i==0) PreEdgeID = "-1";
			else PreEdgeID = route.getEdges().get(i-1).getName();
			//(String curEdgeID, String prevEdgeID, Type type, String mode);	
			//taxiDuration = this.taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), null, aircraft.getType(), null).getProbableTime();
			taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();
			fuelCost = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();
				for (TimeWindow Fj_eL : edge.getSetOfSortedTimeWindows()) {		
					//System.out.println(Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal());
					if (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal() >= taxiDuration && Fj_eL.getEndTime().modal()>= time_c + taxiDuration) { 
						//edgeBeginTime = Math.max(time_c + preWaitTime,Fj_eL.getStartTime().modal());
						edgeBeginTime = time_c;
						waitTime = Math.max(preWaitTime, Fj_eL.getStartTime().modal() - time_c);
						//edgeEndTime = edgeBeginTime + taxiDuration;		
						edgeEndTime = edgeBeginTime + taxiDuration + waitTime;
						time_c = edgeEndTime;		
						nodeEndTime = Fj_eL.getEndTime().modal(); 
						break;
					}}					
		} else { // backwards routing
			edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(NodeB, NodeA).toArray()[0]);
			//edge = route.getEdges().get(edgesize-1-i);
			String NextEdgeID;
			if (i==0) NextEdgeID = "-1";
			else NextEdgeID = route.getEdges().get(edgesize-i).getName();
			
			
			taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(edge.getName(),  NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			fuelCost = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTimeUsingNextEdge(edge.getName(), NextEdgeID,aircraft.getType(), operationMode).getProbableTime();
				//taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(edge.getName(),  NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			
//			System.out.println("CurrentID"+edge.getName() + " NextID: " + NextEdgeID);
//			System.out.println("Edge time: " + taxiDuration);
			
			//taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(edge.getName(), NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			// start time is latest arrival at current node, end time is latest arrival at previous node
			TimeWindow[] timeWindows = edge.getSetOfSortedTimeWindows().toArray(new TimeWindow[edge.getSetOfSortedTimeWindows().size()]);
			//reverse the time windows
			 for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
				 TimeWindow temp = timeWindows[end];
			        timeWindows[end] = timeWindows[start];
			        timeWindows[start] = temp;
			    }

			for (TimeWindow Fj_eL : timeWindows) {
				/*Expand labels for edges where time intervals overlap*/
				if (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal() >= taxiDuration && time_c - taxiDuration >= Fj_eL.getStartTime().modal() ) { // that is, window starts after this label ends
					//edgeEndTime = Math.min(time_c - preWaitTime,Fj_eL.getEndTime().modal());
					//edgeEndTime = Math.min(time_c,Fj_eL.getEndTime().modal());
					edgeEndTime = time_c;
					waitTime = Math.max(preWaitTime, time_c - Fj_eL.getEndTime().modal());
					//edgeBeginTime = edgeEndTime - taxiDuration;		
					edgeBeginTime = edgeEndTime - taxiDuration - waitTime;	
					
//					edgeEndTime = time_c; // it ensures that there is a tw for the edge
//					edgeBeginTime =  edgeBeginTime - preWaitTime - taxiDuration;
					
					time_c = edgeBeginTime;
					nodeStartTime = Fj_eL.getStartTime().modal();
					break;
				}									
				}
			}						
		Route.EdgeReservation e = new Route.EdgeReservation(edge, new TimePeriod(edgeBeginTime, edgeEndTime), fuelCost, aircraft);
		e.setWaitTime((long)waitTime);


		if  (!backwards) edgeReservations.addLast(e);
		else edgeReservations.addFirst(e);

	
		
		// add to node visits
		if (i==0)
		{
			if  (!backwards) 
				{
					NodeVisit nvfirst = new Route.NodeVisit(edge.getNodeA(), new TimePeriod(time_i, Double.POSITIVE_INFINITY));
					nodeVisits.addLast(nvfirst);
				}
			else 
				{
					NodeVisit nvfirst = new Route.NodeVisit(edge.getNodeA(), new TimePeriod(0, time_i));
					nodeVisits.addFirst(nvfirst);
				}			
			if  (!backwards) 
				{
					NodeVisit nv = new Route.NodeVisit(edge.getNodeB(), new TimePeriod(time_c, nodeEndTime));
					nodeVisits.addLast(nv);
				}
			else 
				{
					NodeVisit nv = new Route.NodeVisit(edge.getNodeB(), new TimePeriod(nodeStartTime, time_c));
					nodeVisits.addFirst(nv);
				}
			preNode = edge.getNodeB();
			continue;
		}
				
		Node curNode = (preNode == edge.getNodeA())? edge.getNodeB(): edge.getNodeA();
		
		if  (!backwards) 
			{
				NodeVisit nv = new Route.NodeVisit(curNode, new TimePeriod(time_c, nodeEndTime));
				nodeVisits.addLast(nv);
			}
		else 
			{NodeVisit nv = new Route.NodeVisit(curNode, new TimePeriod(nodeStartTime, time_c));
			nodeVisits.addFirst(nv);}
		preNode = curNode;
		//NodeVisit nv = new Route.NodeVisit(route.getNodeVisits().get(i).getNode(), new TimePeriod(edgeBeginTime, edgeEndTime));
		//nodeVisits.addFirst(nv);

		
	}
	Route r = new Route(edgeReservations, nodeVisits);
	double testwait = r.getTotalWaitTime();
	//Route r = new Route(edgeReservations, route.getNodeVisits());
	return r;
}

//xw calculate taxi time for CCP 
public double[] CalTaxiTimeCCP(Route route, boolean backwards, Aircraft aircraft, String operationMode) {
	double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
	double time_c = time_i; // current time
	LinkedList<Route.EdgeReservation> edgeReservations = new LinkedList<Route.EdgeReservation>();
	LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
	Node preNode = null;
	//LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
	double nodeStartTime = Long.MAX_VALUE,nodeEndTime = Long.MAX_VALUE; //record node information
	double edgeBeginTime = Long.MAX_VALUE;
	double edgeEndTime = Long.MAX_VALUE;
	double taxiDuration = Long.MAX_VALUE;
	double[] values = new double[2];   // Jiaxing
	double fuelCost = Long.MAX_VALUE;   // Jiaxing
	double total_fuelcost = 0;  // Jiaxing
	double waitTime = Long.MAX_VALUE;
	if (route == null) {
		values[0] = 1e20;
		return values;
	}
	int edgesize = route.getEdges().size();
	for (int i=0; i<edgesize; i++)
	{
		Edge edge = !backwards ? route.getEdges().get(i) : route.getEdges().get(edgesize-1-i);// the route is already has normal sequence
		Map<String, Node> MapNodes = taxiwayGraph.getNodes();
		Node NodeA = null, NodeB = null;
		boolean FlagA = false, FlagB = false;
		for (String key: MapNodes.keySet())
		{
			if (edge.getNodeA().getxCoordinate() == MapNodes.get(key).getxCoordinate())
				{NodeA = MapNodes.get(key);FlagA = true;}
			else if  (edge.getNodeB().getxCoordinate() == MapNodes.get(key).getxCoordinate())
				{NodeB = MapNodes.get(key);FlagB = true;}
			if (FlagA & FlagB)
				break;
		}
		double preWaitTime = 0; // wait time scheduled by the constructed route
		Route.EdgeReservation er =  !backwards ? route.getEdgeReservations().get(i) : route.getEdgeReservations().get(edgesize-1-i);
		preWaitTime = er.getWaitTime();
		if(preWaitTime>0) {
			int dddd=1; //for debug;
		}
		

		edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(NodeA, NodeB).toArray()[0]);
		
		//taxiDuration =(LookuptaxiTimeEstimator)taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), null, aircraft.getType(), null).getProbableTime();
		if (!backwards) {
			
			String PreEdgeID;
			if (i==0) PreEdgeID = "-1";
			else PreEdgeID = route.getEdges().get(i-1).getName();
			//(String curEdgeID, String prevEdgeID, Type type, String mode);	
			//taxiDuration = this.taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), null, aircraft.getType(), null).getProbableTime();
			if (((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode)==null) {
				int ddd = 1;
			}
			taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();
			fuelCost = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTime(edge.getName(), PreEdgeID,aircraft.getType(), operationMode).getProbableTime();
				for (TimeWindow Fj_eL : edge.getSetOfSortedTimeWindows()) {		
					//System.out.println(Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal());
					if (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal() >= taxiDuration && Fj_eL.getEndTime().modal()>= time_c + taxiDuration) { 
						edgeBeginTime = Math.max(time_c + preWaitTime,Fj_eL.getStartTime().modal());
						waitTime = Math.max(preWaitTime, Fj_eL.getStartTime().modal() - time_c);
						edgeEndTime = edgeBeginTime + taxiDuration;
						time_c = edgeEndTime;		
						nodeEndTime = Fj_eL.getEndTime().modal(); 
						break;
					}}					
		} else { // backwards routing
			String NextEdgeID;
			if (i==0) NextEdgeID = "-1";
			else NextEdgeID = route.getEdges().get(edgesize-i).getName();
			taxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(edge.getName(), NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			fuelCost = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTimeUsingNextEdge(edge.getName(), NextEdgeID, aircraft.getType(), operationMode).getProbableTime();
			//double testtaxiDuration = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTime(NextEdgeID,edge.getName() , aircraft.getType(), operationMode).getProbableTime();
			
			// start time is latest arrival at current node, end time is latest arrival at previous node
			TimeWindow[] timeWindows = edge.getSetOfSortedTimeWindows().toArray(new TimeWindow[edge.getSetOfSortedTimeWindows().size()]);
			
//			if(preWaitTime>0)
//			{
//				System.out.println("Edge: " + er.getEdge().getName() );
//				System.out.println("pre taxi time: " + preWaitTime);
//				System.out.println("========== " );
//				for (TimeWindow Fj_eL : timeWindows) {
//						 System.out.println("TW: [ " + Fj_eL.getStartTime().modal() + ", " + Fj_eL.getEndTime().modal() + " ]");
//					 }
//				
//			}
			//reverse the time windows
			 for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
				 TimeWindow temp = timeWindows[end];
			        timeWindows[end] = timeWindows[start];
			        timeWindows[start] = temp;
			    }
			for (TimeWindow Fj_eL : timeWindows) {
				/*Expand labels for edges where time intervals overlap*/
				if (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal() >= taxiDuration && time_c - taxiDuration >= Fj_eL.getStartTime().modal() ) { // that is, window starts after this label ends
					edgeEndTime = Math.min(time_c - preWaitTime,Fj_eL.getEndTime().modal());
					waitTime = Math.max(preWaitTime, time_c - Fj_eL.getEndTime().modal());
					edgeBeginTime = edgeEndTime - taxiDuration;									
					time_c = edgeBeginTime;
					nodeStartTime = Fj_eL.getStartTime().modal();
					break;
				}									
				}
			}
		if(waitTime>0) {
			int dddd=1; //for debug;
		}
		total_fuelcost += fuelCost;  //  Jiaxing
		// add to node visits
		if (i==0)
		{
			if  (!backwards) 
				{
					NodeVisit nvfirst = new Route.NodeVisit(edge.getNodeA(), new TimePeriod(time_i, Double.POSITIVE_INFINITY));
					nodeVisits.addLast(nvfirst);
				}
			else 
				{
					NodeVisit nvfirst = new Route.NodeVisit(edge.getNodeA(), new TimePeriod(0, time_i));
					nodeVisits.addFirst(nvfirst);
				}			
			if  (!backwards) 
				{
					NodeVisit nv = new Route.NodeVisit(edge.getNodeB(), new TimePeriod(time_c, nodeEndTime));
					nodeVisits.addLast(nv);
				}
			else 
				{
					NodeVisit nv = new Route.NodeVisit(edge.getNodeB(), new TimePeriod(nodeStartTime, time_c));
					nodeVisits.addFirst(nv);
				}
			preNode = edge.getNodeB();
			continue;
		}
				
		Node curNode = (preNode == edge.getNodeA())? edge.getNodeB(): edge.getNodeA();
		
		if  (!backwards) 
			{
				NodeVisit nv = new Route.NodeVisit(curNode, new TimePeriod(time_c, nodeEndTime));
				nodeVisits.addLast(nv);
			}
		else 
			{NodeVisit nv = new Route.NodeVisit(curNode, new TimePeriod(nodeStartTime, time_c));
			nodeVisits.addFirst(nv);}
		preNode = curNode;
		//NodeVisit nv = new Route.NodeVisit(route.getNodeVisits().get(i).getNode(), new TimePeriod(edgeBeginTime, edgeEndTime));
		//nodeVisits.addFirst(nv);

		
	}
	NodeVisit startNV = nodeVisits.get(0);
	NodeVisit endNV = nodeVisits.get(nodeVisits.size() - 1);			
	double startTime = (aircraft.getType() == Type.DEPARTURE) ? startNV.getTimePeriod().getB().modal() : startNV.getTimePeriod().getA().modal();
	double endTime = (aircraft.getType() == Type.DEPARTURE) ? endNV.getTimePeriod().getB().modal() : endNV.getTimePeriod().getA().modal();
	values[0] = endTime - startTime;  //   Jiaxing
	values[1] = total_fuelcost;  //  Jiaxing
	return values;   //  Jiaxing
//	return (endTime - startTime);

}
	
	
	private double func(double taxiDuration) {
	
	return taxiDuration*CONSTANT_FUEL_FLOW;
}

	/**
	 * The core QPPTW algorithm. Allocate a conflict-free route to the specified aircraft.
	 * (algorithm 1 in Ravizza2013) 
	 * 
	 * does not alter the timewindows of edges or add the route to the AC.
	 * 
	 * @param backwards - departures are routed from end to start - set true for this to happen
	 * @param op mode - to be passed to TaxiTimeEstimator
	 */
	public Route allocateRoute(Aircraft aircraft, boolean backwards, String operatingMode) {
		// init
		Node s_i = aircraft.getOriginNode(); // source node
		Node t_i = aircraft.getDestinationNode(); // terminal node
		double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
		
		// line 1
		FibonacciHeap<Label> H = new FibonacciHeap<Label>(); // JGraphT FibonacciHeap - elements are wrapped in FibonacciHeapNode objects, which contain a key (heap is sorted according to the key values) 
		
		// line 2 - might be more efficient to store these in the Node objects
		Map<Node,Set<Label>> Lvs = new HashMap<Node,Set<Label>>();
		
		for (Node n : this.taxiwayGraph.getNodes().values()) {
			Set<Label> s = new HashSet<Label>();
			if (n.getxCoordinate() == s_i.getxCoordinate()) {// force the same node match in different graph
				s_i = n;}
			else if (n.getxCoordinate() == t_i.getxCoordinate()) t_i = n;
			Lvs.put(n, s);
		}	
		
		Label L;
		if (!backwards) {
			// line 3
			double cost = time_i;
			L = new Label(s_i, new TimePeriod(time_i, Double.POSITIVE_INFINITY), null, cost, aircraft, null);
		} else {
			// line 3 - for backwards, cost function is negative (we want latest possible start times), time_i is the desired end time of the route
			double cost = -time_i;
			L = new Label(t_i, new TimePeriod(0, time_i), null, cost, aircraft, null);
		}

		// line 4
		L.associatedNode = new FibonacciHeapNode<AMOA.Label>(L);
		H.insert(L.associatedNode, L.getCost());
		

		
		// line 5 - add label to source or terminal node as appropriate
		Lvs.get(!backwards ? s_i : t_i).add(L);
		
		
		
		boolean b = false;//aircraft.getId().contains("995");
		
		// line 6
		while (!H.isEmpty()) {
			// line 7 - take the minimal element from the heap (that is, the label with the earliest possible start time)
			L = H.removeMin().getData();
			L.associatedNode = null; // this shows that L is no longer in the heap so we won't try to delete it at line 29
			
			if (b) System.out.println("############## Removed label " + L + "##############");
			
			// line 8
			if ((!backwards && (L.vL == t_i)) || (backwards && (L.vL == s_i))) { // this label represents a route to the target
				// line 9
				Route R = L.constructRoute(backwards, aircraft);
				
				// line 10
				return R;
			}
			
			if (!backwards) { // implementation as in paper. changed version for "backwards" (departures) comes in the else block
				// line 11 - for each outgoing edge
				edgeLoop:
				for (Edge e : this.taxiwayGraph.getGraph().edgesOf(L.vL)) {
					// disallow u-turns
					if (e == L.previousEdge) {
						continue edgeLoop;
					}
					
					if (b) System.out.println("----EDGE " + e + "-------------");
					// line 12 - for each time-window
					timeWindowLoop:
					for (TimeWindow Fj_eL : e.getSetOfSortedTimeWindows()) {
						if (b) System.out.println("TW:" + Fj_eL);
						// line 13
						/*Expand labels for edges where time intervals overlap*/
						// line 14 - does this time window start before the label ends?
						if (Fj_eL.getStartTime().modal() > L.IL.getB()) { // that is, window starts after this label ends 
							// line 15
							if (b) System.out.println("BREAK");
							break timeWindowLoop; /*if not, consider the next outgoing edge*/
						} 
						
						// line 16 - does this time window end before the label starts? 
						if (Fj_eL.getEndTime().modal() < L.IL.getA()) { 
							// line 17
							if (b) System.out.println("CONT");
							continue timeWindowLoop; /*if so, consider the next time-window*/
						}
						
						if (b) System.out.println("***");
						
						// line 18 - time of entry to edge (either the time of arrival, or the start of the time-window, whichever is latest)
						double time_in = Math.max(L.IL.getA(), Fj_eL.getStartTime().modal());
						
						// line 19
						/*a^j_eL > a_L => waiting*/
						double waitTime = 0;
						if (Fj_eL.getStartTime().modal() > L.IL.getA()) {
							//System.out.println(aircraft + " waiting on edge " + e.getName());
							waitTime = Fj_eL.getStartTime().modal() - L.IL.getA();
						}
						
						// line 20 - earliest possible time that edge will be exited
						// also need to work out previous edge for time estimate
						double timeEstimate = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), L.previousEdge, aircraft.getType(), operatingMode).getProbableTime();
						double time_out = time_in + timeEstimate;
						
						//System.out.println("21-" + time_in + ":" + time_out + " --- " + Fj_eL.getStartTime() + " wait:"+waitTime);
						
						// line 21 - if the exit time is within the time-window (allowing for buffer time), then expand the route
						if ((time_out + bufferTimeAfter(aircraft.getOriginNode(), L.vL, e, timeEstimate)) <= Fj_eL.getEndTime().modal()) {
							// line 22 - get the node that the current edge leads to.
							Node u = (e.getNodeA() != L.vL) ? e.getNodeA() : e.getNodeB();
							
							// line 23 - make a new label
							// covers time period of time_out (earliest arrival time at node) to Fj_eL.getEndTime() (latest arrival time, the end of the window)
							Label LDash = new Label(u, new TimePeriod(time_out, Fj_eL.getEndTime().modal()), L, time_out, aircraft, e);
							LDash.setWaitTime(waitTime);
							
							// line 24
							/*dominance check*/
							
							// line 25
							Set<Label> Lu = Lvs.get(u);
							for (Label lHat : Lu.toArray(new Label[Lu.size()])) { // copy to array so we can remove labels from the set within the loop
								// line 26
								if (lHat.dominates(LDash)) {
									// line 27
									continue timeWindowLoop; /*next time window*/
								}
								
								// line 28
								if (LDash.dominates(lHat)) {
									// line 29
									if (lHat.associatedNode != null) { // SB - if not already removed from heap, remove now
										H.delete(lHat.associatedNode);
										lHat.associatedNode = null;
									}
									
									// line 30
									Lu.remove(lHat);
								}
							} // end of line 25 foreach
								
							// line 31
							LDash.associatedNode = new FibonacciHeapNode<AMOA.Label>(LDash);
							H.insert(LDash.associatedNode, LDash.getCost());
							
							// line 32
							Lu.add(LDash);
						} // end of line 21 if
					} // end of line 12 if
				} // end of line 11 for
			} else { // for "backwards" routing...
				// line 11 - for each incoming edge
				Set<Edge> edges = this.taxiwayGraph.getGraph().edgesOf(L.vL);
				
				edgeLoop:
				for (Edge e : edges) {
					// disallow u-turns
					if (e == L.previousEdge) {
						continue edgeLoop;
					}
					
					if (b) System.out.println("----EDGE " + e + "-------------");
					// line 12 - for each time-window
					TimeWindow[] timeWindows = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
					timeWindowLoop:
					for (TimeWindow Fj_eL : timeWindows) {
						if (b) System.out.println("TW:" + Fj_eL);
						// line 13
						/*Expand labels for edges where time intervals overlap*/

						// line 14 - does this time window start before the label ends?
						// with FW, need to check that TW starts before the latest possible time that we can be at this edge (IL.a)
						// also need to check that TW ends after the earliest possible time that we can be at this edge (IL.b - which can be +inf)
						// with BW, need to check the same things. BUT IL.b is the "fixed" time, and IL.a is the one which could be -inf
						// however, this seems to be okay. It means we'll possibly look at more than one TW per edge, but one of these
						// will dominate and be chosen
						if (Fj_eL.getStartTime().modal() > L.IL.getB()) {
							// line 15
							if (b) System.out.println("BREAK");
							break timeWindowLoop; /*if TW starts after the label ends, consider the next outgoing edge*/
						}
						
						// line 16 - does this time window end before the label starts?
						if (Fj_eL.getEndTime().modal() < L.IL.getA()) { // that is, window starts after this label ends
							// line 17
							if (b) System.out.println("CONT");
							continue timeWindowLoop; /*if TW ends before the label starts, consider the next time-window*/
						}
						
						if (b) System.out.println("***");
						
						// line 18 - time of exit from edge (either the time of departure, or the end of the time-window, whichever is earliest)
						double time_out = Math.min(L.IL.getB(), Fj_eL.getEndTime().modal());
						
						// line 19
						/*a^j_eL > a_L => waiting*/
						double waitTime = 0;
						if (Fj_eL.getEndTime().modal() < L.IL.getB()) {
							//System.out.println(aircraft + " waiting on edge " + e.getName() + "," + sdf.format(Fj_eL.getEndTime()) +","+ sdf.format(L.IL.b) + "\t\t" + sdf.format(aircraft.getDestinationScheduledTime()));
							waitTime = L.IL.getB() - Fj_eL.getEndTime().modal();
						}
					
						// line 20 - earliest possible time that edge will be entered
						// also need to work out previous edge for time estimate
						// 20/8/2015: swapped edge with previous edge here, so that time estimate still happens in the "correct" direction
						//            of course, if we're at the end of the route then prev edge is null. We need to spoof this (always possible at 
						//            MAN due to the topology - there is always one single edge leading to the final one before the runway)
						//            At the other end, if the current edge is a stand, prev edge should be null (but well never do this, because when
						//            swapping we'll never calc time for stand edge)
						//            All this to say - routing backwards with the prev edge doesn't work :(
						//original:
						//double time_in = time_out - this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), L.previousEdge, aircraft.getType(), operatingMode).getProbableTime();
						//swapped:
						//Edge edge1 = (L.previousEdge != null) ? L.previousEdge : e;
						//Edge edge2 = (L.previousEdge != null) ? e : L.previousEdge;
						//double time_in = time_out - this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(edge1), edge2, aircraft.getType(), operatingMode).getProbableTime();
						//back to original for now, but using alternative code for lookup TTE if desired:
						double timeEstimate;
						if (USE_NEXTEDGE_TTE_IF_AVAILABLE && (this.taxiTimeEstimator instanceof LookupTaxiTimeEstimator)) {
							timeEstimate = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), L.previousEdge, aircraft.getType(), operatingMode).getProbableTime();
						} else { // other TTEs probably ignore previousEdge anyway
							timeEstimate = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), L.previousEdge, aircraft.getType(), operatingMode).getProbableTime();
						}
						
			
						
//						if (e.getNodeA().getxCoordinate() == 548070.0628829137 && L.previousEdge.getNodeA().getxCoordinate() == 548100.9856440146)
//						{
//							System.out.println("Edges: " + e.getName() + " to " + L.previousEdge .getName());
//							System.out.println("EdgeTimes for edge " + timeEstimate);
//							System.out.println("wait: "+waitTime);
//							
//						}
						double time_in = time_out - timeEstimate;
						
						if (b) System.out.println("EdgeTimes for edge " + e.getName() + " :" + sdf.format(time_in) + ">" + sdf.format(time_out) + " --- " + Fj_eL.getStartTime().modal() + " wait:"+waitTime);
						
						// line 21 - if the entry time is within the time-window, then expand the route
						if ((time_in - bufferTimeAfter(aircraft.getOriginNode(), L.vL, e, timeEstimate)) >= Fj_eL.getStartTime().modal()) {
							if (b) System.out.println("Expanding");
							
							// line 22 - get the node that the current edge leads to.
							Node u = (e.getNodeA() != L.vL) ? e.getNodeA() : e.getNodeB();
							
							// line 23 - make a new label
							// covers time period of Fj_eL.getStartTime() (earliest arrival time, beginning of the window) to time_in (earliest entry time to edge)
							// for backwards routing, time is inverse
							Label LDash = new Label(u, new TimePeriod(Fj_eL.getStartTime().modal(), time_in), L, -time_in, aircraft, e);
							LDash.setWaitTime(waitTime);
							
							// line 24
							/*dominance check*/
							
							// line 25
							Set<Label> Lu = Lvs.get(u);
							for (Label lHat : Lu.toArray(new Label[Lu.size()])) { // copy to array so we can remove labels from the set within the loop
								// line 26
								if (lHat.dominates(LDash)) {
									// line 27
									if (b) System.out.println("Dominated, try next TW");
									continue timeWindowLoop; /*next time window*/
								}
								
								// line 28
								if (LDash.dominates(lHat)) {
									// line 29
									if (lHat.associatedNode != null) { // SB - if not already removed from heap, remove now
										H.delete(lHat.associatedNode);
										lHat.associatedNode = null;
									}
									
									// line 30
									Lu.remove(lHat);
								}
							} // end of line 25 foreach
							
							// line 31 - insert new label into heap
							if (b) System.out.println("Inserting new label to heap");
							LDash.associatedNode = new FibonacciHeapNode<AMOA.Label>(LDash);
							H.insert(LDash.associatedNode, LDash.getCost());
							
							// line 32
							Lu.add(LDash);
						} else { // end of line 21 if
							if (b) System.out.println("Out of time - not expanding");
						}
					} // end of line 12 if
				} // end of line 11 for
			} // end of forwards/backwards block
		} // end of line 6 while
		
		// line 33
		return null;
	}
	
	boolean isElementInList(List<ArrayList> list, ArrayList element) {
         for (ArrayList arr : list) {
             if (arr.toString().equals(element.toString())) {
                 return true; // 找到了元素，返回 true
             }
         }
         return false; // 没找到元素，返回 false
     }
	
	
	//consider stopping the timewindow loop once find a avialable timewindow;
	public Route[] allocateRoute2(Aircraft aircraft, boolean backwards, String operatingMode) {
		int heur = 1;
		// init
		Node s_i = ( this.taxiwayGraph).getNodes().get(aircraft.getOriginNode().getName()); // source node
		Node t_i = ( this.taxiwayGraph).getNodes().get(aircraft.getDestinationNode().getName()); // terminal node
		double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
		
		Map<String,List<ArrayList>> SG = new HashMap<>(); // recording the paths expanded
		Map<String, List<Object[]>> G_closed = new HashMap<>();
        Map<String, List<Object[]>> G_open = new HashMap<>();
        List<ArrayList> Open = new ArrayList<>();  // might include multiple labels from the same node;
        List<String> Goaln = new ArrayList<>();
        List<double[]> Costs = new ArrayList<>();

        boolean b = false;
        
        // Initialize start node
        double[] startState = {0, 0};
        double[] startF = new double[2];
        
        if (!backwards) {
        	Object[] go = new Object[2];
			go[0] = new TimePeriod(time_i, Double.POSITIVE_INFINITY);
			go[1] = new double[]{0, 0};
			List<Object[]> go_list = new ArrayList<>();
			go_list.add(go);
        	G_open.put(s_i.getName(),  go_list);
        	double[] Heu;
        	if (heur==1) {
        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(s_i, t_i);
        	Heu = heuristic(minPath);}
        	else {
        	Heu = heuristic2(aircraft, time_i, new TimePeriod(time_i, Double.POSITIVE_INFINITY), null, true, backwards, operatingMode, s_i, t_i);}
        	
			startF = F(startState, Heu);
        } else {
        	Object[] go = new Object[2];
			go[0] = new TimePeriod(0, time_i);
			go[1] = new double[]{0, 0};
			List<Object[]> go_list = new ArrayList<>();
			go_list.add(go);
        	G_open.put(s_i.getName(),  go_list);
        	double[] Heu;
        	if (heur==1) {
        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(t_i, s_i);
        	Heu = heuristic(minPath);}
        	else {
        	Heu = heuristic2(aircraft, time_i, new TimePeriod(0, time_i), null, true, backwards, operatingMode, t_i, s_i);}
            startF = F(startState, Heu);
        }
        ArrayList<Object> array = new ArrayList<>();
        if (!backwards) {
        	array.add(s_i.getName());
            array.add(startState);
            array.add(startF);
            array.add(null);
        	array.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
        else {
        	array.add(t_i.getName());
            array.add(startState);
            array.add(startF);
            array.add(null);
        	array.add(new TimePeriod(0, time_i));
        }
        Open.add(array);
        List<Object> arrr = new ArrayList<>();
        arrr.add(startState);
        arrr.add(null);
        arrr.add(null);
        if (!backwards) {
            arrr.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
        else {
            arrr.add(new TimePeriod(0, time_i));
             }
        List<ArrayList> arrayy = new ArrayList<>();
        arrayy.add((ArrayList) arrr);
        if (!backwards) {
        SG.put(s_i.getName(), arrayy);}
        else {
        	SG.put(t_i.getName(), arrayy);
        }
        
        // construt the route set
        Route[] vec_route = null;
        while (!Open.isEmpty()) {
            boolean verbose = false;
			if (verbose) {
                System.out.println("Open: " + Open.size());
            } 
			// delete the candidate in the open set of which time window is dominated for the same node
//			List toRemove = new ArrayList<>();
//			for (int i = 0; i < Open.size(); i++) {
//				List cur = Open.get(i);
//				String cur0 = (String) cur.get(0);
//				double[] cur1 = (double[]) cur.get(1);
//				double[] cur2 = (double[]) cur.get(2);
//				Edge cur3 = (Edge) cur.get(3);
//				TimePeriod cur4 = (TimePeriod) cur.get(4);
//				for (int j = 0; j < Open.size(); j++) {
//					if (i != j) {
//						List other = Open.get(j);
//						String other0 = (String) other.get(0);
//						double[] other1 = (double[]) other.get(1);
//						double[] other2 = (double[]) other.get(2);
//						Edge other3 = (Edge) cur.get(3);
//						TimePeriod other4 = (TimePeriod) other.get(4);
//						if (other0.equals(cur0)&&other1[0]==(cur1[0])&&other2[0]==(cur2)[0]&&other3.equals(cur3)&&cur4.getB()>=other4.getB()&&cur4.getA()<=other4.getA()) {
//							toRemove.add(other);
//						}
//					}
//				}
//			}
//			Open.removeAll(toRemove);
			ArrayList<Object> selected = selectBestAlternative(Open);
            Open.remove(selected);
            String sel0 = (String) selected.get(0);
            double[] sel1 = (double[]) selected.get(1);
            double[] sel2 = (double[]) selected.get(2);
            Edge sel3 = (Edge) selected.get(3);
            TimePeriod win = (TimePeriod) selected.get(4);
            Object[] goo = new Object[2];
			goo[0] = win;
			goo[1] = sel1;
            G_closed.putIfAbsent(sel0, new ArrayList<Object[]>());
            G_closed.get(sel0).add(goo);

            if (G_open.containsKey(sel0) && G_open.get(sel0).size() > 1) {
                G_open.get(sel0).remove(sel1);
            } else {
                G_open.remove(sel0);
            }
            
            if ((!backwards&&sel0.equals(t_i.getName()))||(backwards&&sel0.equals(s_i.getName()))) {
            	Goaln.add(sel0);
                Costs.add(sel1);
                List<ArrayList> Openx = new ArrayList<>(Open);
                for (ArrayList sol : Open) {
                    if (domination(sel1, (double[])sol.get(2))) {
                        Openx.remove(sol);
                    }
                }
                Open = new ArrayList<>(Openx);
                continue;
            } else {
            	Node no = this.taxiwayGraph.getNodes().get(sel0);
            	for (Edge e : this.taxiwayGraph.getGraph().edgesOf(no)) {
                		if (e==selected.get(3)) {
                			continue;
                		}
                    double costt; 
                    if (!backwards) {
                    	costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
                    	} else {
                    		if (USE_NEXTEDGE_TTE_IF_AVAILABLE && (this.taxiTimeEstimator instanceof LookupTaxiTimeEstimator)) {
                    			costt = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    						} else { // other TTEs probably ignore previousEdge anyway
    							costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    						}
                    	}
                    double costf;
                    if (Math.abs(costt-86400000)<0.1) {
                    	costf = 86400000;
                    	continue;
                    }
                    else{
                    	costf = func(costt);}
                    
                    //
                    List<TimePeriod> WINDOWS = new ArrayList<>();
                    TimePeriod win2 = null;
                    double waitTime = 0;
                    double time_out = Double.POSITIVE_INFINITY;
               	 	double time_in = Double.NEGATIVE_INFINITY;
                    TimeWindow[] timeWindows = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
                    if (backwards) {
                    //reverse the time windows
                    for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
       				    TimeWindow temp = timeWindows[end];
       			        timeWindows[end] = timeWindows[start];
       			        timeWindows[start] = temp;}}
                    timeWindowLoop:
                    for (TimeWindow Fj_eL : timeWindows) {
//                    	System.out.println(Fj_eL);
//                    	 if (e.getSetOfSortedTimeWindows().size()>80) {
//                    	 System.out.println(e.getSetOfSortedTimeWindows().size());}
                    	if (!backwards) {
    					if (b) System.out.println("TW:" + Fj_eL);
    						// line 13
    						/*Expand labels for edges where time intervals overlap*/
    						// line 14 - does this time window start before the label ends?
    					if (Fj_eL.getStartTime().modal() > win.getB()) { // that is, window starts after this label ends 
    							// line 15
    						if (b) System.out.println("BREAK");
    						break timeWindowLoop; /*if not, consider the next outgoing edge*/
    					} 
    						
    						// line 16 - does this time window end before the label starts? 
    					if (Fj_eL.getEndTime().modal() < win.getA()) { 
    							// line 17
    						if (b) System.out.println("CONT");
    						continue timeWindowLoop; /*if so, consider the next time-window*/
    					}
    						
    					if (b) System.out.println("***");
    						
    						// line 18 - time of entry to edge (either the time of arrival, or the start of the time-window, whichever is latest)
    					time_in = Math.max(win.getA(), Fj_eL.getStartTime().modal());
    						
    						// line 19
    						/*a^j_eL > a_L => waiting*/
    					if (Fj_eL.getStartTime().modal() > win.getA()) {
    							//System.out.println(aircraft + " waiting on edge " + e.getName());
    						waitTime = Fj_eL.getStartTime().modal() - win.getA();
    					}
    						
    						// line 20 - earliest possible time that edge will be exited
    						// also need to work out previous edge for time estimate
    					double timeEstimate = costt;
    					time_out = time_in + timeEstimate;
    					if (time_out > Fj_eL.getEndTime().modal()) {
    						continue timeWindowLoop;}else {
    							win2 = new TimePeriod(time_out, Fj_eL.getEndTime().modal());
    							break;
//    							WINDOWS.add(new TimePeriod(time_out, Fj_eL.getEndTime().modal()));  //consider reserve multiple windows 
    						}
    					}
                    	else {
                    		if (Fj_eL.getStartTime().modal() > win.getB()) {
    							// line 15
    							if (b) System.out.println("BREAK");
    							continue timeWindowLoop; /*if TW starts after the label ends, consider the next outgoing edge*/
    						}
    						
    						// line 16 - does this time window end before the label starts?
    						if (Fj_eL.getEndTime().modal() < win.getA()) { // that is, window starts after this label ends
    							// line 17
    							if (b) System.out.println("CONT");
    							break timeWindowLoop; /*if TW ends before the label starts, consider the next time-window*/
    						}
    						
    						if (b) System.out.println("***");
    						
    						// line 18 - time of exit from edge (either the time of departure, or the end of the time-window, whichever is earliest)
    						time_out = Math.min(win.getB(), Fj_eL.getEndTime().modal());
    						
    						// line 19
    						/*a^j_eL > a_L => waiting*/
    						if (Fj_eL.getEndTime().modal() < win.getB()) {
    							//System.out.println(aircraft + " waiting on edge " + e.getName() + "," + sdf.format(Fj_eL.getEndTime()) +","+ sdf.format(L.IL.b) + "\t\t" + sdf.format(aircraft.getDestinationScheduledTime()));
    							waitTime = win.getB() - Fj_eL.getEndTime().modal();
    						}
    				
    						double timeEstimate = costt;
    						time_in = time_out - timeEstimate;
    						if (time_in < Fj_eL.getStartTime().modal()) {
    							continue timeWindowLoop;} else {
    								win2 = new TimePeriod(Fj_eL.getStartTime().modal(), time_in);
    								break;
//    								WINDOWS.add(new TimePeriod(Fj_eL.getStartTime().modal(), time_in));  
        					}}}
                    if (win2!=null) {
                    Node otherNode;
                    if (e.getNodeA().getName().equals(no.getName())) {
                    	otherNode = e.getNodeB(); // 如果给定点是边的起点，则另一个点是终点
                    } else {  
                    	otherNode = e.getNodeA(); // 如果给定点是边的终点，则另一个点是起点
                    }
                    double le = e.getLength();
                    double[] ce = new double[2];
                    ce[0] = costt + waitTime;
//                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW+function(waitTime, le, costt);
                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW;
                    double[] ge = new double[2];
                    ge[0] = sel1[0] + ce[0];
                    ge[1] = sel1[1] + ce[1];
                    Object[] ob = new Object[2];
                    ob[0] = win2;
                    ob[1] = ge;
                    // g_m dominated by any vector in G_open amd G_closed
                    boolean dominated = false;
                    List<Object[]> G_open_no = new ArrayList<>();
                    if (G_closed.get(otherNode.getName())!=null) {
                    	G_open_no.addAll(G_closed.get(otherNode.getName()));
                    }
                    if (G_open.get(otherNode.getName())!=null) {
                    	G_open_no.addAll(G_open.get(otherNode.getName()));
                    }
                    if (G_open_no!=null) {
                    for (Object[] gee : G_open_no) {
                        if (domination2(gee, ob)) {
                            dominated = true;
                            break;
                        }
                    }
                    }
                    double[] H;
                    if (!backwards) {
                    	if (heur==1) {
                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, t_i);
                    	H = heuristic(minPath);	}
                    	else {
                    	H = heuristic2(aircraft, time_out, win2, e, false, backwards, operatingMode, otherNode, t_i);
                    	}
                    }
                    else {
                    	if (heur==1) {
                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, s_i);
                	    H = heuristic(minPath);}
                    	else {
                    	H = heuristic2(aircraft, time_in, win2, e, false, backwards, operatingMode, otherNode, s_i);
                    	}
                    } 
                    double[] fe = F(ge, H);
                    ArrayList<Object> array1 = new ArrayList<>();
                    array1.add(otherNode.getName());
                    array1.add(ge);
                    array1.add(fe);
                    array1.add(e);
					array1.add(win2);
                    // Record the path explored
                    List<Object> arr3 = new ArrayList<>();
                    arr3.add(ge);
                    arr3.add(ce);
                    arr3.add(e);
                    arr3.add(win2);
                    List<ArrayList> array3 = new ArrayList<>();
                    array3.add((ArrayList) arr3);
                    // f_m dominated by any vector in  Costs
                    boolean dominated1 = false;
                    for (double[] costSol : Costs) {
                        if (domination(costSol, fe)) {
                            dominated1 = true;
                            break;
                        }
                    }
                    // 
                    boolean dominated2 = false;
                    
                    if (!SG.containsKey(otherNode.getName())) {
                        if (!dominated1) {
                        	Open.add(array1);
                        	if (SG.containsKey(otherNode.getName())) {
                        		SG.get(otherNode.getName()).add(array3.get(0));
                        	} else {
                            SG.put(otherNode.getName(), array3);
                        	}
                        }
                        	if (G_open.containsKey(otherNode.getName())) {
                        		G_open.get(otherNode.getName()).add(ob);
                        	} else {
                        		List<Object[]> ob_list = new ArrayList<>();
                        		ob_list.add(ob);
                            G_open.put(otherNode.getName(), ob_list);
                        	}
                    } else { 
                      if ((G_open_no.contains(ob))) {
//                    	if (SG.containsKey(otherNode.getName())) {
//                    		SG.get(otherNode.getName()).add(array3.get(0));
//                    	} else {
//                        SG.put(otherNode.getName(), array3);
                    	SG.get(otherNode.getName()).add(array3.get(0));
                    	
                        } else if (!dominated) {
                        	if (G_open.get(otherNode.getName()) != null) {
                        	    Iterator<Object[]> iterator = G_open.get(otherNode.getName()).iterator();
                        	    while (iterator.hasNext()) {
                        	        Object[] vec = iterator.next();
                        	        if (domination2(ob, vec)) {
                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	            Iterator<ArrayList> openIterator = Open.iterator();
                        	            while (openIterator.hasNext()) {
                        	                ArrayList arr = openIterator.next();
                        	                if (arr.get(1)==vec[1] && arr.get(4)==vec[0] && arr.get(0).equals(otherNode.getName())) {
                        	                    openIterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	                    break;
                        	                }
                        	            }
                        	        }
                        	    }
                        	}

                        	if (G_closed.get(otherNode.getName()) != null) {
                        	    Iterator<Object[]> iterator = G_closed.get(otherNode.getName()).iterator();
                        	    while (iterator.hasNext()) {
                        	        Object[] vec = iterator.next();
                        	        if (domination2(ob, vec)) {
                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	        }
                        	    }
                        	}

                        	if (!dominated1) {
                                Open.add(array1);
//                                if (SG.containsKey(otherNode.getName())) {
//                            		SG.get(otherNode.getName()).add(array3.get(0));
//                            	} else {
//                                SG.put(otherNode.getName(), array3);
                                SG.get(otherNode.getName()).add(array3.get(0));
                            	
                            	if (G_open.containsKey(otherNode.getName())) {
                            		G_open.get(otherNode.getName()).add(ob);
                            	} else {
                            		List<Object[]> ob_list = new ArrayList<>();
                            		ob_list.add(ob);
                                G_open.put(otherNode.getName(), ob_list);
                            	}
                        	}
                        }
                }
                    } 
                    }
            }
            }
        if (Open.isEmpty()) {
        	if (Costs.size()>1) {
        		int aa = 1;  // for debug
        	}
        	if (!backwards) {
        	    vec_route = ConstructRoute(s_i,t_i,SG,Costs, backwards, aircraft, operatingMode);
        } else {
        	vec_route = ConstructRoute(t_i,s_i,SG,Costs, backwards, aircraft, operatingMode);
        }}
        if (vec_route.length==0) {
        	int indicator=1;
        	while (vec_route.length==0) {
        		indicator++;
        		if (indicator>20) {
        			break;
        		}
        		vec_route = allocateRoute3(aircraft,backwards,operatingMode,indicator);
        }
        	return vec_route;}
        else {
        	return vec_route;
        }
	}
	
	private boolean domination2(Object[] gee, Object[] ob) {
		TimePeriod win1 = (TimePeriod) gee[0];
		TimePeriod win2 = (TimePeriod) ob[0];
		double[] ge = (double[]) gee[1];
		double[] vec = (double[]) ob[1];
		boolean flag1 = domination(ge, vec);
		boolean flag2 = false;
		if (win1.getA()<=win2.getA()&&win1.getB()>=win2.getB()) {
			flag2 = true;
		}
		return flag1&&flag2;
	}

	//consider continuing the timewindow loop once find a avialable timewindow;;
	public Route[] allocateRoute3(Aircraft aircraft, boolean backwards, String operatingMode, int indicator) {
		int heur = 1;
		// init
		Node s_i = ( this.taxiwayGraph).getNodes().get(aircraft.getOriginNode().getName()); // source node
		Node t_i = ( this.taxiwayGraph).getNodes().get(aircraft.getDestinationNode().getName()); // terminal node
		double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
		
		Map<String,List<ArrayList>> SG = new HashMap<>(); // recording the paths expanded
		Map<String, List<Object[]>> G_closed = new HashMap<>();
        Map<String, List<Object[]>> G_open = new HashMap<>();
        List<ArrayList> Open = new ArrayList<>();  // might include multiple labels from the same node;
        List<String> Goaln = new ArrayList<>();
        List<double[]> Costs = new ArrayList<>();

        boolean b = false;
        
        // Initialize start node
        double[] startState = {0, 0};
        double[] startF = new double[2];
        if (!backwards) {
        	Object[] go = new Object[2];
			go[0] = new TimePeriod(time_i, Double.POSITIVE_INFINITY);
			go[1] = new double[]{0, 0};
			List<Object[]> go_list = new ArrayList<>();
			go_list.add(go);
        	G_open.put(s_i.getName(),  go_list);
        	double[] Heu;
        	if (heur==1) {
        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(s_i, t_i);
        	Heu = heuristic(minPath);}
        	else {
        	Heu = heuristic2(aircraft, time_i, new TimePeriod(time_i, Double.POSITIVE_INFINITY), null, true, backwards, operatingMode, s_i, t_i);}
        	
			startF = F(startState, Heu);
        } else {
        	Object[] go = new Object[2];
			go[0] = new TimePeriod(0, time_i);
			go[1] = new double[]{0, 0};
			List<Object[]> go_list = new ArrayList<>();
			go_list.add(go);
        	G_open.put(s_i.getName(),  go_list);
        	double[] Heu;
        	if (heur==1) {
        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(t_i, s_i);
        	Heu = heuristic(minPath);}
        	else {
        	Heu = heuristic2(aircraft, time_i, new TimePeriod(0, time_i), null, true, backwards, operatingMode, t_i, s_i);}
            startF = F(startState, Heu);
        }
        ArrayList<Object> array = new ArrayList<>();
        if (!backwards) {
        	array.add(s_i.getName());
            array.add(startState);
            array.add(startF);
            array.add(null);
        	array.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
        else {
        	array.add(t_i.getName());
            array.add(startState);
            array.add(startF);
            array.add(null);
        	array.add(new TimePeriod(0, time_i));
        }
        Open.add(array);
        List<Object> arrr = new ArrayList<>();
        arrr.add(startState);
        arrr.add(null);
        arrr.add(null);
        if (!backwards) {
            arrr.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
        else {
            arrr.add(new TimePeriod(0, time_i));
             }
        List<ArrayList> arrayy = new ArrayList<>();
        arrayy.add((ArrayList) arrr);
        if (!backwards) {
        SG.put(s_i.getName(), arrayy);}
        else {
        	SG.put(t_i.getName(), arrayy);
        }
        
        // construt the route set
        Route[] vec_route = null;
        while (!Open.isEmpty()) {
            boolean verbose = false;
			if (verbose) {
                System.out.println("Open: " + Open.size());
            } 
			ArrayList<Object> selected = selectBestAlternative(Open);
            Open.remove(selected);
            String sel0 = (String) selected.get(0);
            double[] sel1 = (double[]) selected.get(1);
            double[] sel2 = (double[]) selected.get(2);
            Edge sel3 = (Edge) selected.get(3);
            TimePeriod win = (TimePeriod) selected.get(4);
            Object[] goo = new Object[2];
			goo[0] = win;
			goo[1] = sel1;
            G_closed.putIfAbsent(sel0, new ArrayList<Object[]>());
            G_closed.get(sel0).add(goo);

            if (G_open.containsKey(sel0) && G_open.get(sel0).size() > 1) {
                G_open.get(sel0).remove(sel1);
            } else {
                G_open.remove(sel0);
            }
            
            if ((!backwards&&sel0.equals(t_i.getName()))||(backwards&&sel0.equals(s_i.getName()))) {
            	Goaln.add(sel0);
                Costs.add(sel1);
                List<ArrayList> Openx = new ArrayList<>(Open);
                for (ArrayList sol : Open) {
                    if (domination(sel1, (double[])sol.get(2))) {
                        Openx.remove(sol);
                    }
                }
                Open = new ArrayList<>(Openx);
                continue;
            } else {
            	Node no = this.taxiwayGraph.getNodes().get(sel0);
            	for (Edge e : this.taxiwayGraph.getGraph().edgesOf(no)) {
                		if (e==selected.get(3)) {
                			continue;
                		}
                    double costt; 
                    if (!backwards) {
                    	costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
                    	} else {
                    		if (USE_NEXTEDGE_TTE_IF_AVAILABLE && (this.taxiTimeEstimator instanceof LookupTaxiTimeEstimator)) {
                    			costt = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    						} else { // other TTEs probably ignore previousEdge anyway
    							costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    						}
                    	}
                    double costf;
                    if (Math.abs(costt-86400000)<0.1) {
                    	costf = 86400000;
                    	continue;
                    }
                    else{
                    	costf = func(costt);}
                    
                    //
                    List<Object[]> WINDOWS = new ArrayList<>();
                    TimeWindow[] timeWindows = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
                    if (backwards) {
                    //reverse the time windows
                    for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
       				    TimeWindow temp = timeWindows[end];
       			        timeWindows[end] = timeWindows[start];
       			        timeWindows[start] = temp;}}

                    int count = 0;
                    if (indicator>timeWindows.length) {
                    	continue;
                    }
                    timeWindowLoop:
                    for (TimeWindow Fj_eL : timeWindows) {
                    	TimePeriod win1 = null;
                        double waitTime = 0;
                        double time_out = Double.POSITIVE_INFINITY;
                   	    double time_in = Double.NEGATIVE_INFINITY;
                    	if (!backwards) {
    					if (b) System.out.println("TW:" + Fj_eL);
    						// line 13
    						/*Expand labels for edges where time intervals overlap*/
    						// line 14 - does this time window start before the label ends?
    					if (Fj_eL.getStartTime().modal() > win.getB()) { // that is, window starts after this label ends 
    							// line 15
    						if (b) System.out.println("BREAK");
    						break timeWindowLoop; /*if not, consider the next outgoing edge*/
    					} 
    						
    						// line 16 - does this time window end before the label starts? 
    					if (Fj_eL.getEndTime().modal() < win.getA()) { 
    							// line 17
    						if (b) System.out.println("CONT");
    						continue timeWindowLoop; /*if so, consider the next time-window*/
    					}
    						
    					if (b) System.out.println("***");
    						
    						// line 18 - time of entry to edge (either the time of arrival, or the start of the time-window, whichever is latest)
    					time_in = Math.max(win.getA(), Fj_eL.getStartTime().modal());
    						
    						// line 19
    						/*a^j_eL > a_L => waiting*/
    					if (Fj_eL.getStartTime().modal() > win.getA()) {
    							//System.out.println(aircraft + " waiting on edge " + e.getName());
    						waitTime = Fj_eL.getStartTime().modal() - win.getA();
    					}
    						
    						// line 20 - earliest possible time that edge will be exited
    						// also need to work out previous edge for time estimate
    					double timeEstimate = costt;
    					time_out = time_in + timeEstimate;
    					if (time_out > Fj_eL.getEndTime().modal()) {
    						continue timeWindowLoop;}else {
    							win1 = new TimePeriod(time_out, Fj_eL.getEndTime().modal());
    							Object[] obj = new Object[2];
    							obj[0] = win1;
    							obj[1] = waitTime;
    							WINDOWS.add(obj);  //consider multiple windows 
    						}
    					}
                    	else {
                    		if (Fj_eL.getStartTime().modal() > win.getB()) {
    							// line 15
    							if (b) System.out.println("BREAK");
    							continue timeWindowLoop; /*if TW starts after the label ends, consider the next outgoing edge*/
    						}
    						
    						// line 16 - does this time window end before the label starts?
    						if (Fj_eL.getEndTime().modal() < win.getA()) { // that is, window starts after this label ends
    							// line 17
    							if (b) System.out.println("CONT");
    							break timeWindowLoop; /*if TW ends before the label starts, consider the next time-window*/
    						}
    						
    						if (b) System.out.println("***");
    						
    						// line 18 - time of exit from edge (either the time of departure, or the end of the time-window, whichever is earliest)
    						time_out = Math.min(win.getB(), Fj_eL.getEndTime().modal());
    						
    						// line 19
    						/*a^j_eL > a_L => waiting*/
    						if (Fj_eL.getEndTime().modal() < win.getB()) {
    							//System.out.println(aircraft + " waiting on edge " + e.getName() + "," + sdf.format(Fj_eL.getEndTime()) +","+ sdf.format(L.IL.b) + "\t\t" + sdf.format(aircraft.getDestinationScheduledTime()));
    							waitTime = win.getB() - Fj_eL.getEndTime().modal();
    						}
    				
    						double timeEstimate = costt;
    						time_in = time_out - timeEstimate;
    						if (time_in < Fj_eL.getStartTime().modal()) {
    							continue timeWindowLoop;} else {
    								win1 = new TimePeriod(Fj_eL.getStartTime().modal(), time_in);
    								Object[] obj = new Object[2];
        							obj[0] = win1;
        							obj[1] = waitTime;
        							WINDOWS.add(obj);  //consider multiple windows 
        					}}}
                    removeDominatedIntervals(WINDOWS);
                    if (WINDOWS.isEmpty()) {
                    	continue;
                    }else {
                    	 TimePeriod win2;
                    	 double waitTime;
                    int explore_len;
                    if (backwards?sel0==t_i.getName():sel0==s_i.getName()) {
                    	explore_len = 1;
                    } else {
                    	explore_len = Math.min(indicator, WINDOWS.size());
                    }
                    for (int i = 0; i < explore_len; i++) {
                    		win2 = (TimePeriod) WINDOWS.get(i)[0];
                    		waitTime = (double) WINDOWS.get(i)[1];
                    Node otherNode;
                    if (e.getNodeA().getName().equals(no.getName())) {
                    	otherNode = e.getNodeB(); // 如果给定点是边的起点，则另一个点是终点
                    } else {  
                    	otherNode = e.getNodeA(); // 如果给定点是边的终点，则另一个点是起点
                    }
                    double le = e.getLength();
                    double[] ce = new double[2];
                    ce[0] = costt + waitTime;
//                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW+function(waitTime, le, costt);
                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW;
                    double[] ge = new double[2];
                    ge[0] = sel1[0] + ce[0];
                    ge[1] = sel1[1] + ce[1];
                    Object[] ob = new Object[2];
                    ob[0] = win2;
                    ob[1] = ge;
                    // g_m dominated by any vector in G_open amd G_closed
                    boolean dominated = false;
                    List<Object[]> G_open_no = new ArrayList<>();
                    if (G_closed.get(otherNode.getName())!=null) {
                    	G_open_no.addAll(G_closed.get(otherNode.getName()));
                    }
                    if (G_open.get(otherNode.getName())!=null) {
                    	G_open_no.addAll(G_open.get(otherNode.getName()));
                    }
                    if (G_open_no!=null) {
                    for (Object[] gee : G_open_no) {
                        if (domination2(gee, ob)) {
                            dominated = true;
                            break;
                        }
                    }
                    }
                    double[] H;
                    if (!backwards) {
                    	if (heur==1) {
                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, t_i);
                    	H = heuristic(minPath);	}
                    	else {
                    	H = heuristic2(aircraft, win2.getA(), win2, e, false, backwards, operatingMode, otherNode, t_i);
                    	}
                    }
                    else {
                    	if (heur==1) {
                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, s_i);
                	    H = heuristic(minPath);}
                    	else {
                    	H = heuristic2(aircraft, win2.getB(), win2, e, false, backwards, operatingMode, otherNode, s_i);
                    	}
                    } 
                    double[] fe = F(ge, H);
                    ArrayList<Object> array1 = new ArrayList<>();
                    array1.add(otherNode.getName());
                    array1.add(ge);
                    array1.add(fe);
                    array1.add(e);
					array1.add(win2);
                    // Record the path explored
                    List<Object> arr3 = new ArrayList<>();
                    arr3.add(ge);
                    arr3.add(ce);
                    arr3.add(e);
                    arr3.add(win2);
                    List<ArrayList> array3 = new ArrayList<>();
                    array3.add((ArrayList) arr3);
                    // f_m dominated by any vector in  Costs
                    boolean dominated1 = false;
                    for (double[] costSol : Costs) {
                        if (domination(costSol, fe)) {
                            dominated1 = true;
                            break;
                        }
                    }
                    // 
                    boolean dominated2 = false;
                    
                    if (!SG.containsKey(otherNode.getName())) {
                        if (!dominated1) {
                        	Open.add(array1);
                        	if (SG.containsKey(otherNode.getName())) {
                        		SG.get(otherNode.getName()).add(array3.get(0));
                        	} else {
                            SG.put(otherNode.getName(), array3);
                        	}
                        }
                        	if (G_open.containsKey(otherNode.getName())) {
                        		G_open.get(otherNode.getName()).add(ob);
                        	} else {
                        		List<Object[]> ob_list = new ArrayList<>();
                        		ob_list.add(ob);
                            G_open.put(otherNode.getName(), ob_list);
                        	}
                    } else { 
                      if ((G_open_no.contains(ob))) {
                    	SG.get(otherNode.getName()).add(array3.get(0));
                    	
                        } else if (!dominated) {
                        	if (G_open.get(otherNode.getName()) != null) {
                        	    Iterator<Object[]> iterator = G_open.get(otherNode.getName()).iterator();
                        	    while (iterator.hasNext()) {
                        	        Object[] vec = iterator.next();
                        	        if (domination2(ob, vec)) {
                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	            Iterator<ArrayList> openIterator = Open.iterator();
                        	            while (openIterator.hasNext()) {
                        	                ArrayList arr = openIterator.next();
                        	                if (arr.get(1)==vec[1] && arr.get(4)==vec[0] && arr.get(0).equals(no.getName())) {
                        	                    openIterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	                    break;
                        	                }
                        	            }
                        	        }
                        	    }
                        	}

                        	if (G_closed.get(otherNode.getName()) != null) {
                        	    Iterator<Object[]> iterator = G_closed.get(otherNode.getName()).iterator();
                        	    while (iterator.hasNext()) {
                        	        Object[] vec = iterator.next();
                        	        if (domination2(ob, vec)) {
                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	        }
                        	    }
                        	}

                        	if (!dominated1) {
                                Open.add(array1);
                                SG.get(otherNode.getName()).add(array3.get(0));
                            	
                            	if (G_open.containsKey(otherNode.getName())) {
                            		G_open.get(otherNode.getName()).add(ob);
                            	} else {
                            		List<Object[]> ob_list = new ArrayList<>();
                            		ob_list.add(ob);
                                G_open.put(otherNode.getName(), ob_list);
                            	}
                        	}
                        }
                }
                    } 
                    }
            }
            }}
        if (Open.isEmpty()) {
        	if (Costs.size()>1) {
        		int aa = 1;  // for debug
        	}
        	if (!backwards) {
        	    vec_route = ConstructRoute(s_i,t_i,SG,Costs, backwards, aircraft, operatingMode);
        } else {
        	vec_route = ConstructRoute(t_i,s_i,SG,Costs, backwards, aircraft, operatingMode);
        }}
 
        return vec_route;
        }
	
	//consider stopping the timewindow loop once find a avialable timewindow;
	public Route[] allocateRoute4(Aircraft aircraft, boolean backwards, String operatingMode) {
		int heur = 2;
		// init
		Node s_i = ( this.taxiwayGraph).getNodes().get(aircraft.getOriginNode().getName()); // source node
		Node t_i = ( this.taxiwayGraph).getNodes().get(aircraft.getDestinationNode().getName()); // terminal node
		double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
		
		Map<String,List<ArrayList>> SG = new HashMap<>(); // recording the paths expanded
		Map<String, List<Object[]>> G_closed = new HashMap<>();
        Map<String, List<Object[]>> G_open = new HashMap<>();
        List<ArrayList> Open = new ArrayList<>();  // might include multiple labels from the same node;
        List<String> Goaln = new ArrayList<>();
        List<double[]> Costs = new ArrayList<>();

        boolean b = false;
        
        // Initialize start node
        double[] startState = {0, 0};
        double[] startF = new double[2];
        
        if (!backwards) {
        	Object[] go = new Object[2];
			go[0] = new TimePeriod(time_i, Double.POSITIVE_INFINITY);
			go[1] = new double[]{0, 0};
			List<Object[]> go_list = new ArrayList<>();
			go_list.add(go);
        	G_open.put(s_i.getName(),  go_list);
        	double[] Heu;
        	if (heur==1) {
        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(s_i, t_i);
        	Heu = heuristic(minPath);}
        	else {
        	Heu = heuristic2(aircraft, time_i, new TimePeriod(time_i, Double.POSITIVE_INFINITY), null, true, backwards, operatingMode, s_i, t_i);}
        	
			startF = F(startState, Heu);
        } else {
        	Object[] go = new Object[2];
			go[0] = new TimePeriod(0, time_i);
			go[1] = new double[]{0, 0};
			List<Object[]> go_list = new ArrayList<>();
			go_list.add(go);
        	G_open.put(t_i.getName(),  go_list);
        	double[] Heu;
        	if (heur==1) {
        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(t_i, s_i);
        	Heu = heuristic(minPath);}
        	else {
        	Heu = heuristic2(aircraft, time_i, new TimePeriod(0, time_i), null, true, backwards, operatingMode, t_i, s_i);}
            startF = F(startState, Heu);
        }
        ArrayList<Object> array = new ArrayList<>();
        if (!backwards) {
        	array.add(s_i.getName());
            array.add(startState);
            array.add(startF);
            array.add(null);
        	array.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
        else {
        	array.add(t_i.getName());
            array.add(startState);
            array.add(startF);
            array.add(null);
        	array.add(new TimePeriod(0, time_i));
        }
        Open.add(array);
        List<Object> arrr = new ArrayList<>();
        arrr.add(startState);
        arrr.add(null);
        arrr.add(null);
        if (!backwards) {
            arrr.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
        else {
            arrr.add(new TimePeriod(0, time_i));
             }
        List<ArrayList> arrayy = new ArrayList<>();
        arrayy.add((ArrayList) arrr);
        if (!backwards) {
        SG.put(s_i.getName(), arrayy);}
        else {
        	SG.put(t_i.getName(), arrayy);
        }
        if (aircraft.getId().equals("169")) {
        	int ddd = 1;
        }
        // construt the route set
        Route[] vec_route = null;
        while (!Open.isEmpty()) {
            boolean verbose = false;
			if (verbose) {
                System.out.println("Open: " + Open.size());
            } 
			// delete the candidate in the open set of which time window is dominated for the same node
//			List toRemove = new ArrayList<>();
//			for (int i = 0; i < Open.size(); i++) {
//				List cur = Open.get(i);
//				String cur0 = (String) cur.get(0);
//				double[] cur1 = (double[]) cur.get(1);
//				double[] cur2 = (double[]) cur.get(2);
//				Edge cur3 = (Edge) cur.get(3);
//				TimePeriod cur4 = (TimePeriod) cur.get(4);
//				for (int j = 0; j < Open.size(); j++) {
//					if (i != j) {
//						List other = Open.get(j);
//						String other0 = (String) other.get(0);
//						double[] other1 = (double[]) other.get(1);
//						double[] other2 = (double[]) other.get(2);
//						Edge other3 = (Edge) cur.get(3);
//						TimePeriod other4 = (TimePeriod) other.get(4);
//						if (other0.equals(cur0)&&other1[0]==(cur1[0])&&other2[0]==(cur2)[0]&&other3.equals(cur3)&&cur4.getB()>=other4.getB()&&cur4.getA()<=other4.getA()) {
//							toRemove.add(other);
//						}
//					}
//				}
//			}
//			Open.removeAll(toRemove);
			ArrayList<Object> selected = selectBestAlternative(Open);
            Open.remove(selected);
            String sel0 = (String) selected.get(0);
            double[] sel1 = (double[]) selected.get(1);
            double[] sel2 = (double[]) selected.get(2);
            Edge sel3 = (Edge) selected.get(3);
            TimePeriod win = (TimePeriod) selected.get(4);
            Object[] goo = new Object[2];
			goo[0] = win;
			goo[1] = sel1;
            G_closed.putIfAbsent(sel0, new ArrayList<Object[]>());
            G_closed.get(sel0).add(goo);

            if (G_open.containsKey(sel0) && G_open.get(sel0).size() > 1) {
                G_open.get(sel0).remove(sel1);
            } else {
                G_open.remove(sel0);
            }
            
            if ((!backwards&&sel0.equals(t_i.getName()))||(backwards&&sel0.equals(s_i.getName()))) {
            	Goaln.add(sel0);
                Costs.add(sel1);
                List<ArrayList> Openx = new ArrayList<>(Open);
                for (ArrayList sol : Open) {
                    if (domination(sel1, (double[])sol.get(2))) {
                        Openx.remove(sol);
                    }
                }
                Open = new ArrayList<>(Openx);
                continue;
            } else {
            	Node no = this.taxiwayGraph.getNodes().get(sel0);
            	for (Edge e : this.taxiwayGraph.getGraph().edgesOf(no)) {
                		if (e==selected.get(3)) {
                			continue;
                		}
                    double costt; 
                    double costf;
                    if (!backwards) {
                    	costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
                    	costf = this.fuelCostEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();;
                    	} else {
                    		if (USE_NEXTEDGE_TTE_IF_AVAILABLE && (this.taxiTimeEstimator instanceof LookupTaxiTimeEstimator)) {
                    			costt = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
                    			costf = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    						} else { // other TTEs probably ignore previousEdge anyway
    							costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    							costf = this.fuelCostEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
    						}
                    	}
                    
                    //
                    List<TimePeriod> WINDOWS = new ArrayList<>();
                    TimePeriod win2 = null;
                    double waitTime = 0;
                    double time_out = Double.POSITIVE_INFINITY;
               	 	double time_in = Double.NEGATIVE_INFINITY;
                    TimeWindow[] timeWindows = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
                    if (backwards) {
                    	 if (aircraft.getId().equals("169")) {
                         	int ddd = 1;
                         }
                    //reverse the time windows
                    for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
       				    TimeWindow temp = timeWindows[end];
       			        timeWindows[end] = timeWindows[start];
       			        timeWindows[start] = temp;}}
                    timeWindowLoop:
                    for (TimeWindow Fj_eL : timeWindows) {
//                    	System.out.println(Fj_eL);
//                    	 if (e.getSetOfSortedTimeWindows().size()>80) {
//                    	 System.out.println(e.getSetOfSortedTimeWindows().size());}
                    	if (!backwards) {
    					if (b) System.out.println("TW:" + Fj_eL);
    						// line 13
    						/*Expand labels for edges where time intervals overlap*/
    						// line 14 - does this time window start before the label ends?
    					if (Fj_eL.getStartTime().modal() > win.getB()) { // that is, window starts after this label ends 
    							// line 15
    						if (b) System.out.println("BREAK");
    						break timeWindowLoop; /*if not, consider the next outgoing edge*/
    					} 
    						
    						// line 16 - does this time window end before the label starts? 
    					if (Fj_eL.getEndTime().modal() < win.getA()) { 
    							// line 17
    						if (b) System.out.println("CONT");
    						continue timeWindowLoop; /*if so, consider the next time-window*/
    					}
    						
    					if (b) System.out.println("***");
    						
    						// line 18 - time of entry to edge (either the time of arrival, or the start of the time-window, whichever is latest)
    					time_in = Math.max(win.getA(), Fj_eL.getStartTime().modal());
    						
    						// line 19
    						/*a^j_eL > a_L => waiting*/
    					if (Fj_eL.getStartTime().modal() > win.getA()) {
    							//System.out.println(aircraft + " waiting on edge " + e.getName());
    						waitTime = Fj_eL.getStartTime().modal() - win.getA();
    					}
    						
    						// line 20 - earliest possible time that edge will be exited
    						// also need to work out previous edge for time estimate
    					double timeEstimate = costt;
    					time_out = time_in + timeEstimate;
    					if (time_out > Fj_eL.getEndTime().modal()) {
    						continue timeWindowLoop;}else {
    							win2 = new TimePeriod(time_out, Fj_eL.getEndTime().modal());
    							break;
//    							WINDOWS.add(new TimePeriod(time_out, Fj_eL.getEndTime().modal()));  //consider reserve multiple windows 
    						}
    					}
                    	else {
                    		if (Fj_eL.getStartTime().modal() > win.getB()) {
    							// line 15
    							if (b) System.out.println("CONT");
    							continue timeWindowLoop; /*if TW starts after the label ends, consider the next time-window*/
    						}
    						
    						// line 16 - does this time window end before the label starts?
    						if (Fj_eL.getEndTime().modal() < win.getA()) { // that is, window starts after this label ends
    							// line 17
    							if (b) System.out.println("BREAK");
    							break timeWindowLoop; /*if TW ends before the label starts, consider the next outgoing edge*/
    						}
    						
    						if (b) System.out.println("***");
    						
    						// line 18 - time of exit from edge (either the time of departure, or the end of the time-window, whichever is earliest)
    						time_out = Math.min(win.getB(), Fj_eL.getEndTime().modal());
    						
    						// line 19
    						/*a^j_eL > a_L => waiting*/
    						if (Fj_eL.getEndTime().modal() < win.getB()) {
    							//System.out.println(aircraft + " waiting on edge " + e.getName() + "," + sdf.format(Fj_eL.getEndTime()) +","+ sdf.format(L.IL.b) + "\t\t" + sdf.format(aircraft.getDestinationScheduledTime()));
    							waitTime = win.getB() - Fj_eL.getEndTime().modal();
    						}
    				
    						double timeEstimate = costt;
    						time_in = time_out - timeEstimate;
    						if (time_in < Fj_eL.getStartTime().modal()) {
    							continue timeWindowLoop;} else {
    								win2 = new TimePeriod(Fj_eL.getStartTime().modal(), time_in);
    								break;
//    								WINDOWS.add(new TimePeriod(Fj_eL.getStartTime().modal(), time_in));  
        					}}}
                    if (win2!=null) {
                    Node otherNode;
                    if (e.getNodeA().getName().equals(no.getName())) {
                    	otherNode = e.getNodeB(); // 如果给定点是边的起点，则另一个点是终点
                    } else {  
                    	otherNode = e.getNodeA(); // 如果给定点是边的终点，则另一个点是起点
                    }
                    double le = e.getLength();
                    double[] ce = new double[2];
                    ce[0] = costt + waitTime;
//                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW+function(waitTime, le, costt);
                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW;
                    double[] ge = new double[2];
                    ge[0] = sel1[0] + ce[0];
                    ge[1] = sel1[1] + ce[1];
                    Object[] ob = new Object[2];
                    ob[0] = win2;
                    ob[1] = ge;
                    // g_m dominated by any vector in G_open amd G_closed
                    boolean dominated = false;
                    List<Object[]> G_open_no = new ArrayList<>();
                    if (G_closed.get(otherNode.getName())!=null) {
                    	G_open_no.addAll(G_closed.get(otherNode.getName()));
                    }
                    if (G_open.get(otherNode.getName())!=null) {
                    	G_open_no.addAll(G_open.get(otherNode.getName()));
                    }
                    if (G_open_no!=null) {
                    for (Object[] gee : G_open_no) {
                        if (domination2(gee, ob)) {
                            dominated = true;
                            break;
                        }
                    }
                    }
                    double[] H;
                    if (!backwards) {
                    	if (heur==1) {
                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, t_i);
                    	H = heuristic(minPath);	}
                    	else {
                    	H = heuristic2(aircraft, time_out, win2, e, false, backwards, operatingMode, otherNode, t_i);
                    	}
                    }
                    else {
                    	if (heur==1) {
                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, s_i);
                	    H = heuristic(minPath);}
                    	else {
                    	H = heuristic2(aircraft, time_in, win2, e, false, backwards, operatingMode, otherNode, s_i);
                    	}
                    } 
                    double[] fe = F(ge, H);
                    ArrayList<Object> array1 = new ArrayList<>();
                    array1.add(otherNode.getName());
                    array1.add(ge);
                    array1.add(fe);
                    array1.add(e);
					array1.add(win2);
                    // Record the path explored
                    List<Object> arr3 = new ArrayList<>();
                    arr3.add(ge);
                    arr3.add(ce);
                    arr3.add(e);
                    arr3.add(win2);
                    List<ArrayList> array3 = new ArrayList<>();
                    array3.add((ArrayList) arr3);
                    // f_m dominated by any vector in  Costs
                    boolean dominated1 = false;
                    for (double[] costSol : Costs) {
                        if (domination(costSol, fe)) {
                            dominated1 = true;
                            break;
                        }
                    }
                    // 
                    if (dominated1) {
                    	int ddddd = 1;
                    }
                    
                    if (!SG.containsKey(otherNode.getName())) {
                        if (!dominated1) {
                        	Open.add(array1);
                        	if (SG.containsKey(otherNode.getName())) {
                        		SG.get(otherNode.getName()).add(array3.get(0));
                        	} else {
                            SG.put(otherNode.getName(), array3);
                        	}
                        }
                        	if (G_open.containsKey(otherNode.getName())) {
                        		G_open.get(otherNode.getName()).add(ob);
                        	} else {
                        		List<Object[]> ob_list = new ArrayList<>();
                        		ob_list.add(ob);
                            G_open.put(otherNode.getName(), ob_list);
                        	}
                    } else { 
                      if ((G_open_no.contains(ob))) {
//                    	if (SG.containsKey(otherNode.getName())) {
//                    		SG.get(otherNode.getName()).add(array3.get(0));
//                    	} else {
//                        SG.put(otherNode.getName(), array3);
                    	SG.get(otherNode.getName()).add(array3.get(0));
                    	
                        } else if (!dominated) {
                        	if (G_open.get(otherNode.getName()) != null) {
                        	    Iterator<Object[]> iterator = G_open.get(otherNode.getName()).iterator();
                        	    while (iterator.hasNext()) {
                        	        Object[] vec = iterator.next();
                        	        if (domination2(ob, vec)) {
                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	            Iterator<ArrayList> openIterator = Open.iterator();
                        	            while (openIterator.hasNext()) {
                        	                ArrayList arr = openIterator.next();
                        	                if (arr.get(1)==vec[1] && arr.get(4)==vec[0] && arr.get(0).equals(otherNode.getName())) {
                        	                    openIterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	                    break;
                        	                }
                        	            }
                        	        }
                        	    }
                        	}

                        	if (G_closed.get(otherNode.getName()) != null) {
                        	    Iterator<Object[]> iterator = G_closed.get(otherNode.getName()).iterator();
                        	    while (iterator.hasNext()) {
                        	        Object[] vec = iterator.next();
                        	        if (domination2(ob, vec)) {
                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
                        	        }
                        	    }
                        	}

                        	if (!dominated1) {
                                Open.add(array1);
//                                if (SG.containsKey(otherNode.getName())) {
//                            		SG.get(otherNode.getName()).add(array3.get(0));
//                            	} else {
//                                SG.put(otherNode.getName(), array3);
                                SG.get(otherNode.getName()).add(array3.get(0));
                            	
                            	if (G_open.containsKey(otherNode.getName())) {
                            		G_open.get(otherNode.getName()).add(ob);
                            	} else {
                            		List<Object[]> ob_list = new ArrayList<>();
                            		ob_list.add(ob);
                                G_open.put(otherNode.getName(), ob_list);
                            	}
                        	}
                        }
                }
                    } 
                    }
            }
            }
        if (Open.isEmpty()) {
        	if (aircraft.getId().equals("169")) {
            	int ddd = 1;
            }
        	if (Costs.size()>1) {
        		int aa = 1;  // for debug
        	}
        	if (!backwards) {
        	    vec_route = ConstructRoute(s_i,t_i,SG,Costs, backwards, aircraft, operatingMode);
        } else {
        	vec_route = ConstructRoute(t_i,s_i,SG,Costs, backwards, aircraft, operatingMode);
        }}
        if (vec_route.length==0) {
        	int indicator1=1;
        	boolean flag = true;
        	while (flag) {
        		indicator1++;
        		if (indicator1>20) {
        			break;
        		}
        		vec_route = allocateRoute5(aircraft,backwards,operatingMode,indicator1);
        		if (vec_route.length>0) {
        			if (vec_route[0]!= null) {
        				break;
        			}
        		}
        }
        	return vec_route;}
        else if (vec_route[0]==null) {
        	int indicator1=1;
        	boolean flag = true;
        	while (flag) {
        		indicator1++;
        		if (indicator1>20) {
        			break;
        		}
        		vec_route = allocateRoute5(aircraft,backwards,operatingMode,indicator1);
        		if (vec_route.length>0) {
        			if (vec_route[0]!= null) {
        				break;
        			}
        		}
        }
        	return vec_route;}
        else {
        	return vec_route;
        }
 
	}
	
	//consider continuing the timewindow loop once find a avialable timewindow;
		public Route[] allocateRoute5(Aircraft aircraft, boolean backwards, String operatingMode,int indicator) {
			int heur = 1;
			// init
			Node s_i = ( this.taxiwayGraph).getNodes().get(aircraft.getOriginNode().getName()); // source node
			Node t_i = ( this.taxiwayGraph).getNodes().get(aircraft.getDestinationNode().getName()); // terminal node
			double time_i = !backwards ? aircraft.getOriginTime().modal() : aircraft.getDestinationTime().modal(); // initial time
			
			Map<String,List<ArrayList>> SG = new HashMap<>(); // recording the paths expanded
			Map<String, List<Object[]>> G_closed = new HashMap<>();
	        Map<String, List<Object[]>> G_open = new HashMap<>();
	        List<ArrayList> Open = new ArrayList<>();  // might include multiple labels from the same node;
	        List<String> Goaln = new ArrayList<>();
	        List<double[]> Costs = new ArrayList<>();

	        boolean b = false;
	        
	        // Initialize start node
	        double[] startState = {0, 0};
	        double[] startF = new double[2];
	        
	        if (!backwards) {
	        	Object[] go = new Object[2];
				go[0] = new TimePeriod(time_i, Double.POSITIVE_INFINITY);
				go[1] = new double[]{0, 0};
				List<Object[]> go_list = new ArrayList<>();
				go_list.add(go);
	        	G_open.put(s_i.getName(),  go_list);
	        	double[] Heu;
	        	if (heur==1) {
	        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(s_i, t_i);
	        	Heu = heuristic(minPath);}
	        	else {
	        	Heu = heuristic2(aircraft, time_i, new TimePeriod(time_i, Double.POSITIVE_INFINITY), null, true, backwards, operatingMode, s_i, t_i);}
	        	
				startF = F(startState, Heu);
	        } else {
	        	Object[] go = new Object[2];
				go[0] = new TimePeriod(0, time_i);
				go[1] = new double[]{0, 0};
				List<Object[]> go_list = new ArrayList<>();
				go_list.add(go);
	        	G_open.put(t_i.getName(),  go_list);
	        	double[] Heu;
	        	if (heur==1) {
	        	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(t_i, s_i);
	        	Heu = heuristic(minPath);}
	        	else {
	        	Heu = heuristic2(aircraft, time_i, new TimePeriod(0, time_i), null, true, backwards, operatingMode, t_i, s_i);}
	            startF = F(startState, Heu);
	        }
	        ArrayList<Object> array = new ArrayList<>();
	        if (!backwards) {
	        	array.add(s_i.getName());
	            array.add(startState);
	            array.add(startF);
	            array.add(null);
	        	array.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
	        else {
	        	array.add(t_i.getName());
	            array.add(startState);
	            array.add(startF);
	            array.add(null);
	        	array.add(new TimePeriod(0, time_i));
	        }
	        Open.add(array);
	        List<Object> arrr = new ArrayList<>();
	        arrr.add(startState);
	        arrr.add(null);
	        arrr.add(null);
	        if (!backwards) {
	            arrr.add(new TimePeriod(time_i, Double.POSITIVE_INFINITY));}
	        else {
	            arrr.add(new TimePeriod(0, time_i));
	             }
	        List<ArrayList> arrayy = new ArrayList<>();
	        arrayy.add((ArrayList) arrr);
	        if (!backwards) {
	        SG.put(s_i.getName(), arrayy);}
	        else {
	        	SG.put(t_i.getName(), arrayy);
	        }
	        
	        // construt the route set
	        Route[] vec_route = null;
	        while (!Open.isEmpty()) {
	            boolean verbose = false;
				if (verbose) {
	                System.out.println("Open: " + Open.size());
	            } 
				// delete the candidate in the open set of which time window is dominated for the same node
//				List toRemove = new ArrayList<>();
//				for (int i = 0; i < Open.size(); i++) {
//					List cur = Open.get(i);
//					String cur0 = (String) cur.get(0);
//					double[] cur1 = (double[]) cur.get(1);
//					double[] cur2 = (double[]) cur.get(2);
//					Edge cur3 = (Edge) cur.get(3);
//					TimePeriod cur4 = (TimePeriod) cur.get(4);
//					for (int j = 0; j < Open.size(); j++) {
//						if (i != j) {
//							List other = Open.get(j);
//							String other0 = (String) other.get(0);
//							double[] other1 = (double[]) other.get(1);
//							double[] other2 = (double[]) other.get(2);
//							Edge other3 = (Edge) cur.get(3);
//							TimePeriod other4 = (TimePeriod) other.get(4);
//							if (other0.equals(cur0)&&other1[0]==(cur1[0])&&other2[0]==(cur2)[0]&&other3.equals(cur3)&&cur4.getB()>=other4.getB()&&cur4.getA()<=other4.getA()) {
//								toRemove.add(other);
//							}
//						}
//					}
//				}
//				Open.removeAll(toRemove);
				ArrayList<Object> selected = selectBestAlternative(Open);
	            Open.remove(selected);
	            String sel0 = (String) selected.get(0);
	            double[] sel1 = (double[]) selected.get(1);
	            double[] sel2 = (double[]) selected.get(2);
	            Edge sel3 = (Edge) selected.get(3);
	            TimePeriod win = (TimePeriod) selected.get(4);
	            Object[] goo = new Object[2];
				goo[0] = win;
				goo[1] = sel1;
	            G_closed.putIfAbsent(sel0, new ArrayList<Object[]>());
	            G_closed.get(sel0).add(goo);

	            if (G_open.containsKey(sel0) && G_open.get(sel0).size() > 1) {
	                G_open.get(sel0).remove(sel1);
	            } else {
	                G_open.remove(sel0);
	            }
	            
	            if ((!backwards&&sel0.equals(t_i.getName()))||(backwards&&sel0.equals(s_i.getName()))) {
	            	Goaln.add(sel0);
	                Costs.add(sel1);
	                List<ArrayList> Openx = new ArrayList<>(Open);
	                for (ArrayList sol : Open) {
	                    if (domination(sel1, (double[])sol.get(2))) {
	                        Openx.remove(sol);
	                    }
	                }
	                Open = new ArrayList<>(Openx);
	                int ddd = 1;
	                continue;
	            } else {
	            	Node no = this.taxiwayGraph.getNodes().get(sel0);
	            	for (Edge e : this.taxiwayGraph.getGraph().edgesOf(no)) {
	                		if (e==selected.get(3)) {
	                			continue;
	                		}
	                    double costt; 
	                    double costf;
	                    if (!backwards) {
	                    	costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
	                    	costf = this.fuelCostEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();;
	                    	} else {
	                    		if (USE_NEXTEDGE_TTE_IF_AVAILABLE && (this.taxiTimeEstimator instanceof LookupTaxiTimeEstimator)) {
	                    			costt = ((LookupTaxiTimeEstimator)this.taxiTimeEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
	                    			costf = ((LookupFuelCostEstimator)this.fuelCostEstimator).estimateTimeUsingNextEdge(Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
	    						} else { // other TTEs probably ignore previousEdge anyway
	    							costt = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
	    							costf = this.fuelCostEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), sel3, aircraft.getType(), operatingMode).getProbableTime();
	    						}
	                    	}
	                    
	                    //
	                    List<Object[]> WINDOWS = new ArrayList<>();
	                    TimeWindow[] timeWindows = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
	                    if (backwards) {
	                    //reverse the time windows
	                    for (int start = 0, end = timeWindows.length-1; start < end; start++, end--) {
	       				    TimeWindow temp = timeWindows[end];
	       			        timeWindows[end] = timeWindows[start];
	       			        timeWindows[start] = temp;}}
	                    int count = 0;
	                    if (indicator>timeWindows.length) {
	                    	continue;
	                    }
	                    timeWindowLoop:
	                    for (TimeWindow Fj_eL : timeWindows) {
	                    	TimePeriod win1 = null;
	                        double waitTime = 0;
	                        double time_out = Double.POSITIVE_INFINITY;
	                   	    double time_in = Double.NEGATIVE_INFINITY;
	                    	if (!backwards) {
	    					if (b) System.out.println("TW:" + Fj_eL);
	    						// line 13
	    						/*Expand labels for edges where time intervals overlap*/
	    						// line 14 - does this time window start before the label ends?
	    					if (Fj_eL.getStartTime().modal() > win.getB()) { // that is, window starts after this label ends 
	    							// line 15
	    						if (b) System.out.println("BREAK");
	    						break timeWindowLoop; /*if not, consider the next outgoing edge*/
	    					} 
	    						
	    						// line 16 - does this time window end before the label starts? 
	    					if (Fj_eL.getEndTime().modal() < win.getA()) { 
	    							// line 17
	    						if (b) System.out.println("CONT");
	    						continue timeWindowLoop; /*if so, consider the next time-window*/
	    					}
	    						
	    					if (b) System.out.println("***");
	    						
	    						// line 18 - time of entry to edge (either the time of arrival, or the start of the time-window, whichever is latest)
	    					time_in = Math.max(win.getA(), Fj_eL.getStartTime().modal());
	    						
	    						// line 19
	    						/*a^j_eL > a_L => waiting*/
	    					if (Fj_eL.getStartTime().modal() > win.getA()) {
	    							//System.out.println(aircraft + " waiting on edge " + e.getName());
	    						waitTime = Fj_eL.getStartTime().modal() - win.getA();
	    					}
	    						
	    						// line 20 - earliest possible time that edge will be exited
	    						// also need to work out previous edge for time estimate
	    					double timeEstimate = costt;
	    					time_out = time_in + timeEstimate;
	    					if (time_out > Fj_eL.getEndTime().modal()) {
	    						continue timeWindowLoop;}else {
	    							win1 = new TimePeriod(time_out, Fj_eL.getEndTime().modal());
	    							Object[] obj = new Object[2];
	    							obj[0] = win1;
	    							obj[1] = waitTime;
	    							WINDOWS.add(obj);  //consider multiple windows 
	    						}
	    					}
	                    	else {
	                    		if (Fj_eL.getStartTime().modal() > win.getB()) {
	    							// line 15
	    							if (b) System.out.println("BREAK");
	    							continue timeWindowLoop; /*if TW starts after the label ends, consider the next outgoing edge*/
	    						}
	    						
	    						// line 16 - does this time window end before the label starts?
	    						if (Fj_eL.getEndTime().modal() < win.getA()) { // that is, window starts after this label ends
	    							// line 17
	    							if (b) System.out.println("CONT");
	    							break timeWindowLoop; /*if TW ends before the label starts, consider the next time-window*/
	    						}
	    						
	    						if (b) System.out.println("***");
	    						
	    						// line 18 - time of exit from edge (either the time of departure, or the end of the time-window, whichever is earliest)
	    						time_out = Math.min(win.getB(), Fj_eL.getEndTime().modal());
	    						
	    						// line 19
	    						/*a^j_eL > a_L => waiting*/
	    						if (Fj_eL.getEndTime().modal() < win.getB()) {
	    							//System.out.println(aircraft + " waiting on edge " + e.getName() + "," + sdf.format(Fj_eL.getEndTime()) +","+ sdf.format(L.IL.b) + "\t\t" + sdf.format(aircraft.getDestinationScheduledTime()));
	    							waitTime = win.getB() - Fj_eL.getEndTime().modal();
	    						}
	    				
	    						double timeEstimate = costt;
	    						time_in = time_out - timeEstimate;
	    						if (time_in < Fj_eL.getStartTime().modal()) {
	    							continue timeWindowLoop;} else {
	    								win1 = new TimePeriod(Fj_eL.getStartTime().modal(), time_in);
	    								Object[] obj = new Object[2];
	        							obj[0] = win1;
	        							obj[1] = waitTime;
	        							WINDOWS.add(obj);  //consider multiple windows 
	        					}}}
	                    removeDominatedIntervals(WINDOWS);
	                    if (WINDOWS.isEmpty()) {
	                    	continue;
	                    }else {
	                    	 TimePeriod win2;
	                    	 double waitTime;
	                    int explore_len;
	                    if (backwards?sel0==t_i.getName():sel0==s_i.getName()) {
	                    	explore_len = 1;
	                    } else {
	                    	explore_len = Math.min(indicator, WINDOWS.size());
	                    }
	                    for (int i = 0; i < explore_len; i++) {
	                    		win2 = (TimePeriod) WINDOWS.get(i)[0];
	                    		waitTime = (double) WINDOWS.get(i)[1];
	                    Node otherNode;
	                    if (e.getNodeA().getName().equals(no.getName())) {
	                    	otherNode = e.getNodeB(); // 如果给定点是边的起点，则另一个点是终点
	                    } else {  
	                    	otherNode = e.getNodeA(); // 如果给定点是边的终点，则另一个点是起点
	                    }
	                    double le = e.getLength();
	                    double[] ce = new double[2];
	                    ce[0] = costt + waitTime;
//	                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW+function(waitTime, le, costt);
	                    ce[1] = costf + waitTime/1000*HOLD_FUEL_FLOW;
	                    double[] ge = new double[2];
	                    ge[0] = sel1[0] + ce[0];
	                    ge[1] = sel1[1] + ce[1];
	                    Object[] ob = new Object[2];
	                    ob[0] = win2;
	                    ob[1] = ge;
	                    // g_m dominated by any vector in G_open amd G_closed
	                    boolean dominated = false;
	                    List<Object[]> G_open_no = new ArrayList<>();
	                    if (G_closed.get(otherNode.getName())!=null) {
	                    	G_open_no.addAll(G_closed.get(otherNode.getName()));
	                    }
	                    if (G_open.get(otherNode.getName())!=null) {
	                    	G_open_no.addAll(G_open.get(otherNode.getName()));
	                    }
	                    if (G_open_no!=null) {
	                    for (Object[] gee : G_open_no) {
	                        if (domination2(gee, ob)) {
	                            dominated = true;
	                            break;
	                        }
	                    }
	                    }
	                    double[] H;
	                    if (!backwards) {
	                    	if (heur==1) {
	                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, t_i);
	                    	H = heuristic(minPath);	}
	                    	else {
	                    	H = heuristic2(aircraft, win2.getA(), win2, e, false, backwards, operatingMode, otherNode, t_i);
	                    	}
	                    }
	                    else {
	                    	if (heur==1) {
	                    	List<Edge> minPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(no, s_i);
	                	    H = heuristic(minPath);}
	                    	else {
	                    	H = heuristic2(aircraft, win2.getB(), win2, e, false, backwards, operatingMode, otherNode, s_i);
	                    	}
	                    } 
	                    double[] fe = F(ge, H);
	                    ArrayList<Object> array1 = new ArrayList<>();
	                    array1.add(otherNode.getName());
	                    array1.add(ge);
	                    array1.add(fe);
	                    array1.add(e);
						array1.add(win2);
	                    // Record the path explored
	                    List<Object> arr3 = new ArrayList<>();
	                    arr3.add(ge);
	                    arr3.add(ce);
	                    arr3.add(e);
	                    arr3.add(win2);
	                    List<ArrayList> array3 = new ArrayList<>();
	                    array3.add((ArrayList) arr3);
	                    // f_m dominated by any vector in  Costs
	                    boolean dominated1 = false;
	                    for (double[] costSol : Costs) {
	                        if (domination(costSol, fe)) {
	                            dominated1 = true;
	                            break;
	                        }
	                    }
	                    // 
	                    boolean dominated2 = false;
	                    
	                    if (!SG.containsKey(otherNode.getName())) {
	                        if (!dominated1) {
	                        	Open.add(array1);
	                        	if (SG.containsKey(otherNode.getName())) {
	                        		SG.get(otherNode.getName()).add(array3.get(0));
	                        	} else {
	                            SG.put(otherNode.getName(), array3);
	                        	}
	                        }
	                        	if (G_open.containsKey(otherNode.getName())) {
	                        		G_open.get(otherNode.getName()).add(ob);
	                        	} else {
	                        		List<Object[]> ob_list = new ArrayList<>();
	                        		ob_list.add(ob);
	                            G_open.put(otherNode.getName(), ob_list);
	                        	}
	                    } else { 
	                      if ((G_open_no.contains(ob))) {
	                    	SG.get(otherNode.getName()).add(array3.get(0));
	                    	
	                        } else if (!dominated) {
	                        	if (G_open.get(otherNode.getName()) != null) {
	                        	    Iterator<Object[]> iterator = G_open.get(otherNode.getName()).iterator();
	                        	    while (iterator.hasNext()) {
	                        	        Object[] vec = iterator.next();
	                        	        if (domination2(ob, vec)) {
	                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
	                        	            Iterator<ArrayList> openIterator = Open.iterator();
	                        	            while (openIterator.hasNext()) {
	                        	                ArrayList arr = openIterator.next();
	                        	                if (arr.get(1)==vec[1] && arr.get(4)==vec[0] && arr.get(0).equals(no.getName())) {
	                        	                    openIterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
	                        	                    break;
	                        	                }
	                        	            }
	                        	        }
	                        	    }
	                        	}

	                        	if (G_closed.get(otherNode.getName()) != null) {
	                        	    Iterator<Object[]> iterator = G_closed.get(otherNode.getName()).iterator();
	                        	    while (iterator.hasNext()) {
	                        	        Object[] vec = iterator.next();
	                        	        if (domination2(ob, vec)) {
	                        	            iterator.remove(); // 使用迭代器的 remove() 方法安全地删除元素
	                        	        }
	                        	    }
	                        	}

	                        	if (!dominated1) {
	                                Open.add(array1);
	                                SG.get(otherNode.getName()).add(array3.get(0));
	                            	
	                            	if (G_open.containsKey(otherNode.getName())) {
	                            		G_open.get(otherNode.getName()).add(ob);
	                            	} else {
	                            		List<Object[]> ob_list = new ArrayList<>();
	                            		ob_list.add(ob);
	                                G_open.put(otherNode.getName(), ob_list);
	                            	}
	                        	}
	                        }
	                }
	                    } 
	                    }
	            }
	            }}
	        if (Open.isEmpty()) {
	        	if (Costs.size()>1) {
	        		int aa = 1;  // for debug
	        	}
	        	if (!backwards) {
	        	    vec_route = ConstructRoute(s_i,t_i,SG,Costs, backwards, aircraft, operatingMode);
	        } else {
	        	vec_route = ConstructRoute(t_i,s_i,SG,Costs, backwards, aircraft, operatingMode);
	        }}
	        return vec_route;
		}
	
	private double function(double waitTime, double le, double costt) {
		if (waitTime>0) {
			double acc_time = (le/(costt/1000))/MAX_ACC;
			return acc_time*ACC_FUEL_FLOW;
		}else {
		return 0;
	}
	}

	private void removeDominatedIntervals(List<Object[]> intervals) {
        List<TimePeriod> toRemove = new ArrayList<>();
        
        for (int i = 0; i < intervals.size(); i++) {
        	TimePeriod currentInterval = (TimePeriod) intervals.get(i)[0];
        	double waitT1 = (double) intervals.get(i)[1];
            double currentStart = currentInterval.getA();
            double currentEnd = currentInterval.getB();
            
            for (int j = 0; j < intervals.size(); j++) {
                if (i != j) {
                	TimePeriod otherInterval = (TimePeriod) intervals.get(j)[0];
                	double waitT2 = (double) intervals.get(j)[1];
                    double otherStart = otherInterval.getA();
                    double otherEnd = otherInterval.getB();
                    
                    if (waitT2<=waitT1 && otherStart <= currentStart && otherEnd >= currentEnd) {
                        toRemove.add(currentInterval);
                        break;
                    }
                }
            }
        }
        
        intervals.removeAll(toRemove);
    }

	private double[] heuristic(List<Edge> minPath) {
		double minTaxitime;
        double minFuelcost;
        if (minPath == null) {
            minTaxitime = PENALTY_VALUE;
            minFuelcost = func(minTaxitime);
        } else {
            double minDistance = 0;
            for (Edge e : minPath) {
                minDistance += e.getLength();
            }
            minTaxitime = minDistance / MAX_SPEED_MS*1000;
            minFuelcost = func(minTaxitime);
        }
        return new double[]{minTaxitime, minFuelcost};
	}
	
	private double[] heuristic2(Aircraft aircraft, double time_i, TimePeriod win, Edge e, boolean initial, boolean backwards,String operatingMode, Node s_i, Node t_i) {
		double minTaxitime;
        double minFuelcost;
        QPPTWGeneric qpptw;
        qpptw = new QPPTWOriginal(taxiwayGraph, taxiTimeEstimator);
        
        double ss = win.getA();
        double tt = win.getB();
        qpptwfuzzy.QPPTWOriginal.TimePeriod win2 = new qpptwfuzzy.QPPTWOriginal.TimePeriod(ss,tt); 
        Route r = ((QPPTWOriginal) qpptw).allocateRoute2(time_i, s_i, t_i, aircraft, win2, e, initial, backwards, operatingMode);
        if (r==null) {
        	minTaxitime = PENALTY_VALUE;
        	minFuelcost = PENALTY_VALUE;
        }else {
        double time = 0;
		double fuelcost = 0;
        time = r.getTaxiTimeFuelCost()[0];
		fuelcost = time*CONSTANT_FUEL_FLOW;
		minTaxitime = time;
		minFuelcost = fuelcost;
        }
		return new double[]{minTaxitime, minFuelcost};
	}

	// work backwards from current labelset to get route (or forwards for a "backwards" routing)
    private Route[] ConstructRoute(Node no, Node noo, Map<String, List<ArrayList>> SG, List<double[]> Costs, boolean backwards, Aircraft aircraft, String operatingMode) {
    	
    	Route[] vec_route = new Route[Costs.size()];
//    	Node noo;
//    	if (!backwards) {
//    		noo = ( this.taxiwayGraph).getNodes().get(aircraft.getDestinationNode().getName());
//    	} else {
//    		noo = ( this.taxiwayGraph).getNodes().get(aircraft.getOriginNode().getName());
//    	}
    	for (int i=0; i<Costs.size(); i++) {
    		if (Costs.get(i)[0]<PENALTY_VALUE) {
    		LinkedList<Route.EdgeReservation> edgeReservations = new LinkedList<Route.EdgeReservation>();
            LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
            TimePeriod win = new TimePeriod(0, 0);
            for (ArrayList arr : SG.get(noo.getName())) {
    			double[] ge = (double[]) arr.get(0);
    			if (Eequals(ge, Costs.get(i))) {
    				win = (TimePeriod) arr.get(3);
    				break;}
    			}
            nodeVisits.addFirst(new Route.NodeVisit(noo, win));
    		ConstructPath(Costs.get(i), aircraft, backwards, no, noo, SG, edgeReservations, nodeVisits);
    		vec_route[i] = new Route(edgeReservations, nodeVisits);
    	}}
		return vec_route;
	}

	private boolean Eequals(double[] a, double[] b) {
		boolean arraysEqual = true;
		for (int i = 0; i < a.length; i++) {
		    if (Math.abs(a[i] - b[i])>0.000001) {
		        arraysEqual = false;
		        break;
		    }
		}
		return arraysEqual;
	}

	private void ConstructPath(double[] gg, Aircraft a, boolean backwards, Node final_i, Node n, Map<String, List<ArrayList>> SG, LinkedList<Route.EdgeReservation> edgeReservations,LinkedList<Route.NodeVisit> nodeVisits) {
		if (n.getName().equals(final_i.getName())) {
//			Route r = new Route(edgeReservations, nodeVisits);
		return;
	} else {
		int bbb = 1;
		for (ArrayList arr : SG.get(n.getName())) {
			double[] ge = (double[]) arr.get(0);
			double[] ce = (double[]) arr.get(1);
			if (Eequals(ge, gg)) {
				double [] ggg = new double[2];
				ggg[0] = ge[0] - ce[0];
				ggg[1] = ge[1] - ce[1];
				double edgeBeginTime = Long.MAX_VALUE;
				double edgeEndTime = Long.MAX_VALUE;
				Edge edge = (Edge) arr.get(2);
				TimePeriod win = (TimePeriod) arr.get(3);
				// To find the timeperiod of the previous node
				Edge edge1 = null;
				TimePeriod win1 = null;
				Node otherNode;
            	if (edge.getNodeA().getName().equals(n.getName())) {
            	    otherNode = edge.getNodeB(); // 如果给定点是边的起点，则另一个点是终点
            	} else {
            	    otherNode = edge.getNodeA(); // 如果给定点是边的终点，则另一个点是起点
            	}
     
				for (ArrayList arr1 : SG.get(otherNode.getName())) {
					double[] ge1 = (double[]) arr1.get(0);
					double[] ce1 = (double[]) arr1.get(1);
					if (Eequals(ge1, ggg)) {
						edge1 = (Edge) arr1.get(2);
						win1 = (TimePeriod) arr1.get(3);
					break;}
				}
				if (!backwards) {
					// start time is earliest arrival at previous node, end time is earliest arrival at current node
					edgeBeginTime = win1.a;
					edgeEndTime = win.a;
					/* stefan's way
					if (l == this) {
						edgeEndTime = this.IL.getA();
						edgeBeginTime = Math.min(edgeEndTime - time, l.predL.IL.getB());
					} else {
						edgeEndTime = edgeBeginTime;
						edgeBeginTime = Math.min(l.IL.getA() - time, l.predL.IL.getB());
					}
					*/
				} else { // backwards routing
					//548100.9856440146 edge 561
					//if (edge.getNodeA().getxCoordinate() == 548070.0628829137 )
	
					// start time is latest arrival at current node, end time is latest arrival at previous node
					edgeBeginTime = win.b;
					edgeEndTime = win1.b;
					/* stefan's way
					if (l == this) {
						edgeBeginTime = this.IL.getB();
						edgeEndTime = Math.max(edgeBeginTime + time, l.predL.IL.getA());
					} else {
						edgeBeginTime = edgeEndTime;
						edgeEndTime = Math.max(l.IL.getB() + time, l.predL.IL.getA());
					}
					*/
				
				}
				
				Route.EdgeReservation e = new Route.EdgeReservation(edge, new TimePeriod(edgeBeginTime, edgeEndTime), ce[1], a);
				
				//xw add wait time
				if (!backwards) {
					double waitime = 0;
					if (edge1 != null) {
						if(((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTime(e.getEdge().getName(), edge1.getName(), a.getType(), "1")== null) {
							int ddd = 1;
							System.out.println(a.getId());
						}
						waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTime(e.getEdge().getName(), edge1.getName(), a.getType(), "1").getProbableTime();}
					else  waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTime(e.getEdge().getName(), "-1", a.getType(), "1").getProbableTime();
					
					if (waitime > 0) {
						e.setWaitTime((long)waitime);
					}
				}
				else
				{
				 //waiting? yes if traversal was longer than expected
					double waitime = 0;
					if (edge1 != null)
						waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTimeUsingNextEdge(e.getEdge().getName(), edge1.getName(), a.getType(), "1").getProbableTime();
					else  waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTimeUsingNextEdge(e.getEdge().getName(), "-1", a.getType(), "1").getProbableTime();
					if (waitime > 0) {
					e.setWaitTime((long)waitime);
				}
				}
	
					
				if (!backwards) {
					edgeReservations.addFirst(e);
				} else {
					edgeReservations.addLast(e);
				}
			
				// add to node visits
				NodeVisit nv = new Route.NodeVisit(otherNode, win1);
				
				if (!backwards) {
					nodeVisits.addFirst(nv);
				} else {
					nodeVisits.addLast(nv);
				}
			
			 //revise wait time bug, added XW
			if (backwards) {
				double[] BugsValue = new double[(edgeReservations.size())];
				int BugsIDCountt = 0;
				for (Route.EdgeReservation er: edgeReservations)
				{
					if(er.getWaitTime()>0)
					{
						BugsValue[BugsIDCountt] = er.getWaitTime();
					}
					BugsIDCountt++;
				}
				for (int BugsIDCount=0; BugsIDCount<edgeReservations.size(); BugsIDCount++)
				{
					if(BugsValue[BugsIDCount]>0)
					{					
						Route.EdgeReservation temp = new Route.EdgeReservation(edgeReservations.get(BugsIDCount).getEdge(), new TimePeriod(edgeReservations.get(BugsIDCount).getTimePeriod().getA().modal(), edgeReservations.get(BugsIDCount).getTimePeriod().getB().modal() - BugsValue[BugsIDCount]), edgeReservations.get(BugsIDCount).getfuelCost(), a);																	
						edgeReservations.get(BugsIDCount).setWaitTime(0);
						edgeReservations.set(BugsIDCount, temp);
						//arrange the wait itme AS LATE AS POSSIBLE
						boolean BoolMove = true;	
						for (int j=BugsIDCount+1; j<edgeReservations.size(); j++)
						{					
							for (TimeWindow Fj_eL : edgeReservations.get(j).getEdge().getSetOfSortedTimeWindows()) 		
							{
								if( Fj_eL.getEndTime().modal() >= (edgeReservations.get(j).getTimePeriod().getB().modal() - BugsValue[BugsIDCount])  && Fj_eL.getStartTime().modal() <= (edgeReservations.get(j).getTimePeriod().getA().modal()-BugsValue[BugsIDCount]))
									{
										temp = new Route.EdgeReservation(edgeReservations.get(j).getEdge(), new TimePeriod(edgeReservations.get(j).getTimePeriod().getA().modal()- BugsValue[BugsIDCount], edgeReservations.get(j).getTimePeriod().getB().modal()-BugsValue[BugsIDCount]), edgeReservations.get(BugsIDCount).getfuelCost(), a);												
										double PreWaitTime = edgeReservations.get(j).getWaitTime();
										edgeReservations.set(j, temp);
										edgeReservations.get(j).setWaitTime((long)PreWaitTime);
										break;
									}
								// have to wait at previous edge
								else if (Fj_eL.getStartTime().modal() > edgeReservations.get(j).getTimePeriod().getA().modal() - BugsValue[BugsIDCount])
									{
										temp = new Route.EdgeReservation(edgeReservations.get(j-1).getEdge(), new TimePeriod(edgeReservations.get(j-1).getTimePeriod().getA().modal(), edgeReservations.get(j-1).getTimePeriod().getB().modal()+BugsValue[BugsIDCount]), edgeReservations.get(BugsIDCount).getfuelCost(), a);												
										double PreWaitTime = edgeReservations.get(j-1).getWaitTime();
										edgeReservations.set(j-1, temp);
										edgeReservations.get(j-1).setWaitTime((long) BugsValue[BugsIDCount]+ (long)PreWaitTime);
										BoolMove = false;break;
									}
							}	
							if (!BoolMove) 
								break;
						}
						if (BoolMove)//last edge has to wait
						{
							temp = new Route.EdgeReservation(edgeReservations.get(edgeReservations.size()-1).getEdge(), new TimePeriod(edgeReservations.get(edgeReservations.size()-1).getTimePeriod().getA().modal(), edgeReservations.get(edgeReservations.size()-1).getTimePeriod().getB().modal()+BugsValue[BugsIDCount]), edgeReservations.get(BugsIDCount).getfuelCost(), a);												
							edgeReservations.set(edgeReservations.size()-1, temp);
							edgeReservations.get(edgeReservations.size()-1).setWaitTime((long)BugsValue[BugsIDCount]);
							BoolMove = false;break;
						}
						
	//					temp = new Route.EdgeReservation(edgeReservations.get(BugsIDCount+1).getEdge(), new TimePeriod(edgeReservations.get(BugsIDCount+1).getTimePeriod().getA().modal()- BugsValue[BugsIDCount], edgeReservations.get(BugsIDCount+1).getTimePeriod().getB().modal() ), a);												
	//					edgeReservations.set(BugsIDCount+1, temp);
	//					edgeReservations.get(BugsIDCount+1).setWaitTime((long)BugsValue[BugsIDCount]);
					}					
				}
			}
			ConstructPath(ggg, a, backwards, final_i, otherNode, SG, edgeReservations, nodeVisits);
		break;}
	}
	}
	}
    
	private ArrayList selectBestAlternative(List<ArrayList> open) {
	    List<ArrayList> non_dom = global_f(open);
	    if (non_dom.size() == 1) {
	        return non_dom.get(0);
	    } else {
	        Collections.sort(non_dom, new Comparator<ArrayList>() {
	            @Override
	            public int compare(ArrayList o1, ArrayList o2) {
	                double[] arr1 = (double[]) o1.get(1);
	                double[] arr2 = (double[]) o2.get(1);
	                // 假设你希望按照数组的第一个元素进行比较
	                return Double.compare(arr1[0], arr2[0]);
	            }
	        });
	        return non_dom.get(0);
	    }
	}


    private List global_f(List<ArrayList> buf2) {
        List<ArrayList> globalFront = new ArrayList<>();
        List<ArrayList> solutionsX = new ArrayList<>(buf2);

        for (ArrayList solutionY : solutionsX) {
            boolean yIsDominated = false;
            for (ArrayList solutionX : solutionsX) {
                if (domination((double[])solutionX.get(2), (double[])solutionY.get(2))) {
                    yIsDominated = true;
                    break;
                }
            }
            if (!yIsDominated && !containsSolution(globalFront, solutionY)) {
                globalFront.add(solutionY);
            }
        }
        return globalFront;
    }

    // Determines whether globalFront already contains the specified solution.
    private boolean containsSolution(List<ArrayList> globalFront, ArrayList solutionY) {
        for (ArrayList sol : globalFront) {
            if (isEqual(sol, solutionY)) {
                return true;
            }
        }
        return false;
    }

    // Compare two solutions for equality
    private boolean isEqual(ArrayList sol, ArrayList solutionY) {
        if (sol.size() != solutionY.size()) {
            return false;
        }
        for (int i = 0; i < sol.size(); i++) {
            if (sol.get(i) != solutionY.get(i)) {
                return false;
            }
        }
        return true;
    }

    private boolean domination(double[] self, double[] other) {
        boolean notWorse = true;
        boolean strictlyBetter = false;
        
        // Loop through each value in the tuples
        for (int i = 0; i < 2; i++) {
            double x = self[i];
            double y = other[i];
            
            if (x > y) {
                notWorse = false;
            } else if (y > x) {
                strictlyBetter = true;
            }
        }
        
        return notWorse && strictlyBetter;
    }
    
	// Method F
    double[] F(double[] exact, double[] H) {
        double[] result = new double[exact.length];
        for (int i = 0; i < exact.length; i++) {
            result[i] = exact[i] + H[i];
        }
        return result;
    }
	/**
	 * Update the time-windows in the taxiway graph according to the specified route
	 * algorithm 2 in Ravizza2013
	 * Aircraft needed so we can track which aircraft caused a time window to be trimmed and detect which ones are blocking others 
	 * */
	@SuppressWarnings("unused")
	public void readjustTimeWindows(Route route, Aircraft aircraft) {
		// line 1
		reservationLoop:
		for (EdgeReservation f : route.getEdgeReservations()) {
			// line 2
			conflictingEdgeLoop:
			for (Edge e : f.getEdge().getConflictingEdges()) { // conflicting edges set also includes the edge itself
				// line 3
				timeWindowLoop:
				for (TimeWindow Fj_e : e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()])) { // convert to array so we can modify the set
					// line 4
					if (f.getTimePeriod().getB().modal() <= Fj_e.getStartTime().modal()) {
						// line 5
						continue conflictingEdgeLoop;/*time-window is too late*/
					}
					
					// line 6
					if (f.getTimePeriod().getA().modal() < Fj_e.getEndTime().modal()) {
						// line 7
						/*otherwise, time-window is too early*/
						
						// line 8 - remove window if it would become too short to be useful
						if (f.getTimePeriod().getA().modal() < Fj_e.getStartTime().modal() + e.getMinTaxiTime()) { // the reservation starts less than the min taxi time after the start of the window
							// line 9
							if (Fj_e.getEndTime().modal() - e.getMinTaxiTime() < f.getTimePeriod().getB().modal()) { // the reservation ends less than the min taxi time before the end of the window
								// line 10 - delete the window
								e.getSetOfSortedTimeWindows().remove(Fj_e);
							
							// line 11 - the reservation ends more than the min taxi time before the end of the window
							} else {
								// line 12
								/*shorten start time of window - TimeWindow objects are immutable, so delete the old one and add a new one*/
								
								// line 13
								TimeWindow tw = new TimeWindow(f.getTimePeriod().getB(), Fj_e.getEndTime());
								e.getSetOfSortedTimeWindows().remove(Fj_e);
								e.getSetOfSortedTimeWindows().add(tw);
							}
							
						// line 14
						} else { // reservation starts more than the min taxi time after the start of the window
							// line 15 - reservation ends less than the min taxi time before the end of the window
							if (Fj_e.getEndTime().modal() - e.getMinTaxiTime() < f.getTimePeriod().getB().modal()) {
								// line 16
								/*shorten end of time-window*/
								
								// line 17 - delete old and create new
								TimeWindow tw = new TimeWindow(Fj_e.getStartTime(), f.getTimePeriod().getA());
								e.getSetOfSortedTimeWindows().remove(Fj_e);
								e.getSetOfSortedTimeWindows().add(tw);
								
							// line 18 - reservation splits window into two chunks, both larger than the min taxi time
							} else {
								// line 19
								/*split time-window*/
								
								// line 20
								
								TimeWindow tw1 = new TimeWindow(Fj_e.getStartTime(), f.getTimePeriod().getA());
								
								// line 21
								TimeWindow tw2 = new TimeWindow(f.getTimePeriod().getB(), Fj_e.getEndTime());
								
								e.getSetOfSortedTimeWindows().remove(Fj_e);
								e.getSetOfSortedTimeWindows().add(tw1);
								e.getSetOfSortedTimeWindows().add(tw2);
							}
						} // end of line 8 if
					} // end of line 6 if
				} // end of line 3 for
			} // end of line 2 for
		} // end of line 1 for
	}
	
	
	public void RelaxTimeWindows(Route route) {
		
		for (EdgeReservation f : route.getEdgeReservations()) {
			
			for (Edge e : f.getEdge().getConflictingEdges()) {// conflicting edges set  includes the edge itself
				TimeWindow[] TWs = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
				for (int i=0; i< TWs.length; i++)
				{
					if (f.getTimePeriod().getB().modal() >= TWs[i].getStartTime().modal()) {
						if  (TWs[i].getEndTime().modal() == f.getTimePeriod().getA().modal())
						{
							if (  i+1 < TWs.length && TWs[i+1].getStartTime().modal() == f.getTimePeriod().getA().modal()) {
								//connect two TWs
								e.getSetOfSortedTimeWindows().remove(TWs[i]);
								e.getSetOfSortedTimeWindows().remove(TWs[i+1]);
								e.getSetOfSortedTimeWindows().add(new TimeWindow (TWs[i].getStartTime(), TWs[i+1].getEndTime()));
								break;}
							else {
								//extend the TW	
								//TimeWindow tw = new TimeWindow (TWs[i].getStartTime(), f.getTimePeriod().getB());
								e.getSetOfSortedTimeWindows().remove(TWs[i]);
								//e.getSetOfSortedTimeWindows().add(tw);
								e.getSetOfSortedTimeWindows().add(new TimeWindow (TWs[i].getStartTime(), f.getTimePeriod().getB()));
								break;
							}
								
						}
						else if  (TWs[i].getStartTime().modal() == f.getTimePeriod().getB().modal()) {
							// TWs[i] right after the f.windows
							e.getSetOfSortedTimeWindows().remove(TWs[i]);
							e.getSetOfSortedTimeWindows().add(new TimeWindow (f.getTimePeriod().getA(), TWs[i].getEndTime()));							
						}
					} 
					else {//directly add the f.windows	
						e.getSetOfSortedTimeWindows().add(new TimeWindow (f.getTimePeriod().getA(),f.getTimePeriod().getB()));
						break;				
					}
				}

			}
			
		}	
	}
	
	
	/**how long should the buffer after an edge be?
	 * @param start and current - needed if heuristically deciding buffer time based on distance from journey start
	 * @param e - the edge if calculating time proportionate to edge length
	 * @param timeEstimate - the original time estimate if scaling
	 * @return pad time in milliseconds
	 */
	private double bufferTimeAfter(Node start, Node current, Edge e, double timeEstimate) {
		// fixed padding time per edge
		if ((this.bufferSpeedVariation == 0) && (this.bufferTimeAfterFixed == 0) && (this.bufferTimeAfterProportionate == 0)) {
			return this.bufferTimeAfterFixed;
		}
//		
//		// padding time proportionate to edge length
//		double time = taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Arrays.asList(new Edge[]{e}), null, null, null).getProbableTime();
//		return (time * 0.2);
		
//		// padding time proportionate to total distance so far (Euclidean for speed)
//		TaxiTimeEstimator tte = new TaxiTimeEstimator(TaxiTimeEstimator.Method.EUCLIDEAN);
//		tte.setParameter(TaxiTimeEstimator.TOTAL_DISTANCE_PARAM_SPEEDMS, Double.valueOf(10));
//		double time = tte.estimateTime(start, current, Arrays.asList(new Edge[0]), null, null, null).getProbableTime();
//		return (time * 0.2);
		
		// padding based on variation in speed
		double distance = e.getLength();
		double speed = distance / timeEstimate;
		double lowSpeed = speed - bufferSpeedVariation; // only really interested in low speed - if it's faster, we'll just use less of the window.
		lowSpeed = Math.max(lowSpeed, speed / 3.0); // check that we're not going negative (or slowing down to less than 1/3)
		double lowTime = distance / lowSpeed;
		
		//Util.debugPrintln("d=" + distance + ",t=" + timeEstimate + ", speed=" + speed + ", lowSpeed=" + lowSpeed + ", lowTime=" + lowTime);
		
		return lowTime;
	}
	
	private class Label {
		/**vertex reached*/
		private Node vL;
		
		/**times that aircraft could reach this */
		private TimePeriod IL;
		
		/**previous label on the route*/
		private Label predL;
		
		/** not in the paper, but helpful to keep this separate */
		private double cost;
		
		private FibonacciHeapNode<Label> associatedNode;
		
		@SuppressWarnings("unused")
		private Aircraft aircraft;
		
		private double waitTime;
		
		/**last edge used to reach this label*/
		private Edge previousEdge;
		
		public Label(Node vertex, TimePeriod timePeriod, Label previousLabel, double cost, Aircraft aircraft, Edge previousEdge) {
			this.vL = vertex;
			this.IL = timePeriod;
			this.predL = previousLabel;
			this.cost = cost;
			this.aircraft = aircraft;
			this.waitTime = 0;
			this.previousEdge = previousEdge;
		}
		
		public boolean dominates(Label that) { // section 4.3 of Ravizza2013
			// TODO also need to check restrictions on outgoing edges
			return (this.IL.getA() <= that.IL.getA()) && (this.IL.getB() >= that.IL.getB());
		}
		
		public double getCost() {
			return cost;
		}
		
		public void setWaitTime(double waitTime) {
			this.waitTime = waitTime;
		}
		
		@SuppressWarnings("unused")
		public double getWaitTime() {
			return waitTime;
		}
		
		//revised by XW
		// work backwards from current label to get route (or forwards for a "backwards" routing)
		public Route constructRoute(boolean backwards, Aircraft a) {
			LinkedList<Route.EdgeReservation> edgeReservations = new LinkedList<Route.EdgeReservation>();
			LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
			Label l = this;
			nodeVisits.addFirst(new Route.NodeVisit(l.vL, l.IL));
			double edgeBeginTime = Long.MAX_VALUE;
			double edgeEndTime = Long.MAX_VALUE;
			while (l.predL != null) { // work back until we reach that start, where there's no previous label
				// add edge connecting current node to previous - note: code to retrieve edge from graph returns an array, but just get first element as the graph currently only ever has one edge between a pair of vertices
				Edge edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(l.predL.vL, l.vL).toArray()[0]);
				//Node t1 = l.predL.vL;
				//Node t2 = l.vL;
//				double time = taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge)).getProbableTime();
//				double time = 1000;
				if (!backwards) {
					// start time is earliest arrival at previous node, end time is earliest arrival at current node
					edgeBeginTime = l.predL.IL.a;
					edgeEndTime = l.IL.a;
					/* stefan's way
					if (l == this) {
						edgeEndTime = this.IL.getA();
						edgeBeginTime = Math.min(edgeEndTime - time, l.predL.IL.getB());
					} else {
						edgeEndTime = edgeBeginTime;
						edgeBeginTime = Math.min(l.IL.getA() - time, l.predL.IL.getB());
					}
					*/
				} else { // backwards routing
					//548100.9856440146 edge 561
					//if (edge.getNodeA().getxCoordinate() == 548070.0628829137 )

					// start time is latest arrival at current node, end time is latest arrival at previous node
					edgeBeginTime = l.IL.b;
					edgeEndTime = l.predL.IL.b;
					/* stefan's way
					if (l == this) {
						edgeBeginTime = this.IL.getB();
						edgeEndTime = Math.max(edgeBeginTime + time, l.predL.IL.getA());
					} else {
						edgeBeginTime = edgeEndTime;
						edgeEndTime = Math.max(l.IL.getB() + time, l.predL.IL.getA());
					}
					*/
				
				}
				
				Route.EdgeReservation e = new Route.EdgeReservation(edge, new TimePeriod(edgeBeginTime, edgeEndTime), 0, a);
				
				//xw add wait time
				if (!backwards) {
					double waitime = 0;
					if (l.predL.previousEdge != null)
						waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTime(e.getEdge().getName(), l.predL.previousEdge.getName(), aircraft.getType(), "1").getProbableTime();
					else  waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTime(e.getEdge().getName(), "-1", aircraft.getType(), "1").getProbableTime();
					
					if (waitime > 0) {
						e.setWaitTime((long)waitime);
					}
				}
				else
				{
				 //waiting? yes if traversal was longer than expected
					double waitime = 0;
					if (l.predL.previousEdge != null)
						waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTimeUsingNextEdge(e.getEdge().getName(), l.predL.previousEdge.getName(), aircraft.getType(), "1").getProbableTime();
					else  waitime = (edgeEndTime - edgeBeginTime) - ((LookupTaxiTimeEstimator)taxiTimeEstimator).estimateTimeUsingNextEdge(e.getEdge().getName(), "-1", aircraft.getType(), "1").getProbableTime();
					
					if (waitime > 0) {
					e.setWaitTime((long)waitime);
				}
				}

					
				if (!backwards) {
					edgeReservations.addFirst(e);
				} else {
					edgeReservations.addLast(e);
				}
			
				// add to node visits
				NodeVisit nv = new Route.NodeVisit(l.predL.vL, l.predL.IL);
				
				if (!backwards) {
					nodeVisits.addFirst(nv);
				} else {
					nodeVisits.addLast(nv);
				}
				
				// set current node to previous
				l = l.predL;
			}
			
			
			 //revise wait time bug, added XW
			if (backwards) {
				double[] BugsValue = new double[(edgeReservations.size())];
				int BugsIDCountt = 0;
				for (Route.EdgeReservation er: edgeReservations)
				{
					if(er.getWaitTime()>0)
					{
						BugsValue[BugsIDCountt] = er.getWaitTime();
					}
					BugsIDCountt++;
				}
				for (int BugsIDCount=0; BugsIDCount<edgeReservations.size(); BugsIDCount++)
				{
					if(BugsValue[BugsIDCount]>0)
					{					
						Route.EdgeReservation temp = new Route.EdgeReservation(edgeReservations.get(BugsIDCount).getEdge(), new TimePeriod(edgeReservations.get(BugsIDCount).getTimePeriod().getA().modal(), edgeReservations.get(BugsIDCount).getTimePeriod().getB().modal() - BugsValue[BugsIDCount]), 0, a);																	
						edgeReservations.get(BugsIDCount).setWaitTime(0);
						edgeReservations.set(BugsIDCount, temp);
						//arrange the wait itme AS LATE AS POSSIBLE
						boolean BoolMove = true;	
						for (int j=BugsIDCount+1; j<edgeReservations.size(); j++)
						{					
							for (TimeWindow Fj_eL : edgeReservations.get(j).getEdge().getSetOfSortedTimeWindows()) 		
							{
								if( Fj_eL.getEndTime().modal() >= (edgeReservations.get(j).getTimePeriod().getB().modal() - BugsValue[BugsIDCount])  && Fj_eL.getStartTime().modal() <= (edgeReservations.get(j).getTimePeriod().getA().modal()-BugsValue[BugsIDCount]))
									{
										temp = new Route.EdgeReservation(edgeReservations.get(j).getEdge(), new TimePeriod(edgeReservations.get(j).getTimePeriod().getA().modal()- BugsValue[BugsIDCount], edgeReservations.get(j).getTimePeriod().getB().modal()-BugsValue[BugsIDCount]), 0, a);												
										double PreWaitTime = edgeReservations.get(j).getWaitTime();
										edgeReservations.set(j, temp);
										edgeReservations.get(j).setWaitTime((long)PreWaitTime);
										break;
									}
								// have to wait at previous edge
								else if (Fj_eL.getStartTime().modal() > edgeReservations.get(j).getTimePeriod().getA().modal() - BugsValue[BugsIDCount])
									{
										temp = new Route.EdgeReservation(edgeReservations.get(j-1).getEdge(), new TimePeriod(edgeReservations.get(j-1).getTimePeriod().getA().modal(), edgeReservations.get(j-1).getTimePeriod().getB().modal()+BugsValue[BugsIDCount]), 0, a);												
										double PreWaitTime = edgeReservations.get(j-1).getWaitTime();
										edgeReservations.set(j-1, temp);
										edgeReservations.get(j-1).setWaitTime((long) BugsValue[BugsIDCount]+ (long)PreWaitTime);
										BoolMove = false;break;
									}
							}	
							if (!BoolMove) 
								break;
						}
						if (BoolMove)//last edge has to wait
						{
							temp = new Route.EdgeReservation(edgeReservations.get(edgeReservations.size()-1).getEdge(), new TimePeriod(edgeReservations.get(edgeReservations.size()-1).getTimePeriod().getA().modal(), edgeReservations.get(edgeReservations.size()-1).getTimePeriod().getB().modal()+BugsValue[BugsIDCount]), 0, a);												
							edgeReservations.set(edgeReservations.size()-1, temp);
							edgeReservations.get(edgeReservations.size()-1).setWaitTime((long)BugsValue[BugsIDCount]);
							BoolMove = false;break;
						}
						
//						temp = new Route.EdgeReservation(edgeReservations.get(BugsIDCount+1).getEdge(), new TimePeriod(edgeReservations.get(BugsIDCount+1).getTimePeriod().getA().modal()- BugsValue[BugsIDCount], edgeReservations.get(BugsIDCount+1).getTimePeriod().getB().modal() ), a);												
//						edgeReservations.set(BugsIDCount+1, temp);
//						edgeReservations.get(BugsIDCount+1).setWaitTime((long)BugsValue[BugsIDCount]);
					}					
				}
			}
			
			Route r = new Route(edgeReservations, nodeVisits);
			return r;
		}
		
		
		
				
		@Override
		public String toString() {
			return "Label[vL="+this.vL.getName()+",IL="+this.IL+",cost="+this.cost+",prevE="+(this.previousEdge!=null?this.previousEdge.getName():"null")+"]";
		}
	}
	
	/**NB infinity times are represented by Long.MAX_VALUE*/
	public static class TimePeriod {
		private double a;
		private double b;
		public TimePeriod(double a, double b) {
			this.a = a;
			this.b = b;
		}
		
		public double getA() {
			return a;
		}
		
		public double getB() {
			return b;
		}
		
		public double getDuration() {
			return Math.abs(b - a);
		}
		
		@Override
		public String toString() {
			return "TP[" + a + "-" + b + "," + sdf.format(a) + "-" + sdf.format(b) + "]";
		}
	}

	@Override
	public void setOutEndTimes(PrintStream outEndTimes) {
		this.outEndTimes = outEndTimes;
	}
	
	private void printlnSafelyToOutEndTimes(String s) {
		synchronized (this.outEndTimes) {
			this.outEndTimes.println(s);
		}
	}


}
