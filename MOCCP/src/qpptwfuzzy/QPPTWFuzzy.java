package qpptwfuzzy;

import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import org.jgrapht.util.FibonacciHeap;
import org.jgrapht.util.FibonacciHeapNode;

import qpptwfuzzy.Aircraft.Type;
import qpptwfuzzy.Route.EdgeReservation;
import qpptwfuzzy.Route.NodeVisit;
import SBUtils.Maths;
import fuzzySets.AddMembershipFn;
import fuzzySets.CoGApproximation;
import fuzzySets.InfinityMembershipFn;
import fuzzySets.MaxMembershipFn;
import fuzzySets.MembershipFn;
import fuzzySets.MembershipFnComparisons;
import fuzzySets.MembershipFnMetric;
import fuzzySets.MembershipFnSampler;
import fuzzySets.MinMembershipFn;
import fuzzySets.SubtractMembershipFn;
import fuzzySets.TriangularMembershipFn;
import fuzzySets.YagerApproximation;

//TODO: add shortest path cache? - too much refectoring needed! In this project, TaxiwayGraphs have no concept of runways
//Also sessions? - needed for swap heuristic - design decision: omit for now
		
public class QPPTWFuzzy implements QPPTWGeneric {
	private static final boolean REPORT_TW_FITTING_PROBLEMS = false;
	private static final boolean CHECK_TW_ORDER = false;
	private static final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy-HH:mm:ss"); // for debugging
	public static final String ENDTIMESOUT_SEPARATOR = ",";
	private static final int numThreads = 1;//Runtime.getRuntime().availableProcessors(); // one thread - seems to be some kind of bug with multiple! :(
	
	private TaxiwayGraph taxiwayGraph;
	private TaxiTimeEstimator taxiTimeEstimator;
	
	/**expressed as a multiple of the estimated travel time for an edge*/
	private double bufferTimeAfterProportionate;
	/**in milliseconds*/
	private long bufferTimeAfterFixed;
	
	private MembershipFnMetric metricForDominance;
	
	private PrintStream outEndTimes;
	
	public QPPTWFuzzy(TaxiwayGraph taxiwayGraph, TaxiTimeEstimator taxiTimeEstimator, MembershipFnMetric metricForDominance) {
		this.taxiwayGraph = taxiwayGraph;
		this.taxiTimeEstimator = taxiTimeEstimator;
		this.bufferTimeAfterFixed = 0;
		this.metricForDominance = metricForDominance;
		this.outEndTimes = System.out;
		
		MembershipFn.setMetric(metricForDominance);
	}
	
	public void setOutEndTimes(PrintStream outEndTimes) {
		this.outEndTimes = outEndTimes;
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
	
	public Route allocateRoute(Aircraft aircraft, boolean backwards, String operatingMode) {
		// debug: first departure AC, take a look at the reservations on a key edge
		/*
		if (aircraft.getType() == Type.DEPARTURE) {
			Edge e = this.taxiwayGraph.getEdges().get("497");
			
			List<MembershipFn> tws = new ArrayList<>();			
			for (TimeWindow tw : e.getSetOfSortedTimeWindows()) {
				tws.add(tw.getStartTime());
				tws.add(tw.getEndTime());
				
				Util.debugPrintln(tw.toString());
			}
			
			MembershipFnRenderer sk = new MembershipFnRenderer(tws, true, 2);
			sk.setVisible(true);
			new MembershipFnRenderer(tws.subList(0, 1), true, 2).setVisible(true);
			new MembershipFnRenderer(tws.subList(1, 2), true, 2).setVisible(true);
			new MembershipFnRenderer(tws.subList(2, 3), true, 2).setVisible(true);
			new MembershipFnRenderer(tws.subList(3, 4), true, 2).setVisible(true);
			try {
				Thread.sleep(1000 * 60 * 60);
			} catch (InterruptedException ex) {}
		}
		*/
		
		// loop over several alphas
		//  Generated routes then compared (need to add method to compute fuzzy finish time given route and fuzzy time windows)
		final boolean localDebug = false;
		//final boolean localDebug = aircraft.getId().contains("961");
		final boolean localDebugVerbose = false;
		
		if (localDebug) Util.debugPrintln("============= Now routing: " + aircraft + " ==================");
		double increment = 0.1;
		int numIncrements = 11;
		Route rval = null;
		double best = Double.POSITIVE_INFINITY;
		double bestAlpha = 0;
		CoGApproximation cog = new CoGApproximation(100);
		AllocationJob[] allocationJobs = new AllocationJob[numIncrements];
		List<Integer> allocationJobIndices = new ArrayList<Integer>(numIncrements);
		for (int i = 0; i < numIncrements; i++) {
			double alpha = Math.min(1, i * increment);
			alpha = Maths.roundDouble(alpha, (int)(Math.ceil(Math.log10(numIncrements) + 0.1)) + 2); // round to remove any double precision gremlins: 3dp for up to 10 increments, 4 for 100, 5 for 1000... etc
			allocationJobs[i] = new AllocationJob(aircraft, alpha, backwards, operatingMode);
			allocationJobIndices.add(i);
		}
		
		AllocationThread[] allocationThreads = new AllocationThread[numThreads];
		for (int i = 0; i < numThreads; i++) {
			allocationThreads[i] = new AllocationThread(allocationJobs, allocationJobIndices);
			allocationThreads[i].start();
		}
		for (int i = 0; i < numThreads; i++) {
			try {
				allocationThreads[i].join();
			} catch (InterruptedException e) {}
		}
		
		for (int i = 0; i < numIncrements; i++) {
			Route r = allocationJobs[i].getRoute();
			if (r == null) {
				if (localDebug) Util.debugPrintln("No route found at alpha " + Maths.roundDouble(allocationJobs[i].alpha,2) + ".");
				continue;
			}
			
			MembershipFn start = r.getStartTime();
			MembershipFn end = r.getEndTime();
			TriangularMembershipFn duration = new TriangularMembershipFn(end.lowerBound() - start.upperBound(), end.modal() - start.modal(), end.upperBound() - start.lowerBound());
			double durationCoG = cog.compute(duration, 0);
			
			if (localDebugVerbose) Util.debugPrintln(Maths.roundDouble(allocationJobs[i].alpha,2) + ":\n" + r.debugRouteReadable());
			if (localDebug) Util.debugPrintln(Maths.roundDouble(allocationJobs[i].alpha,2) + ":\t" + start + "\t" + end + "\t" + duration + "\t" + durationCoG);
			
//			String edges = "";
//			for (Edge e : r.getEdges()) {
//				edges += e.getName() + " ";
//			}
//			Util.debugPrintln(Maths.roundDouble(allocationJobs[i].getAlpha(),2) + ":\t" + edges);
			List<MembershipFn> endTimesForRoute = getEndTimesForRoute(r);
			double endTimeCoG = cogForTimes(endTimesForRoute);
			
			// choose?
			boolean chosen = false;
//			if (durationCoG < best) {
//				rval = r;
//				best = durationCoG;
//				chosen = true;
//			}
			if (endTimeCoG < best) {
				rval = r;
				best = endTimeCoG;
				chosen = true;
				bestAlpha = allocationJobs[i].getAlpha();
			}
			
			// write out to text file
			// aircraftNum,alpha,chosen01,durationCoG,endTimeCoG,startTime,endFn,assessRouteFns
			// where Fns are given in 0.1s increments, of time=membership: t1=mem1;t2=mem2 etc
			String endTimesString = "";
			boolean first = true;
			for (MembershipFn endTime : endTimesForRoute) {
				endTimesString += (first?"":";") + MembershipFnSampler.getMembershipsAsString(100, endTime, start.lowerBound(), 2);
				first = false;
			}
			//printlnSafelyToOutEndTimes(aircraft.getId() + ENDTIMESOUT_SEPARATOR + allocationJobs[i].getAlpha() + ENDTIMESOUT_SEPARATOR + (chosen?1:0) + ENDTIMESOUT_SEPARATOR + durationCoG + ENDTIMESOUT_SEPARATOR + endTimeCoG + ENDTIMESOUT_SEPARATOR + start.lowerBound() + ENDTIMESOUT_SEPARATOR + MembershipFnSampler.getMembershipsAsString(10, end, start.lowerBound(), 2) + ENDTIMESOUT_SEPARATOR + endTimesString);
		}
		
//		Util.debugPrintln(aircraft);
//		Util.debugPrintln(rval.debugRouteReadable());
//		Util.debugPrintln();
		
		if (localDebug) Util.debugPrintln(rval != null ? "Route successfully found: best was with alpha " + bestAlpha : "No route found over any alphas");
		
		return rval;
	}
	
	private static class AllocationThread extends Thread {
		private List<Integer> indicesToProcess;
		private AllocationJob[] allocationJobs;
		private static int NEXTTHREADNUM = 0;
		
		public AllocationThread(AllocationJob[] allocationJobs, List<Integer> indices) {
			super("AllocationThread "+(NEXTTHREADNUM++)+", jobs " + Arrays.toString(indices.toArray()));
			this.allocationJobs = allocationJobs;
			this.indicesToProcess = indices;
		}
		
		public Integer getNextIndex() {
			Integer i = null;
			synchronized (this.indicesToProcess) {
				if (!this.indicesToProcess.isEmpty()) {
					i = this.indicesToProcess.remove(0);
				}
			}
			
			return i;
		}
		
		@Override
		public void run() {
			Integer index;
			while ((index = getNextIndex()) != null) {
				allocationJobs[index.intValue()].process();
			}
		}
	}
	
	private class AllocationJob {
		private final double alpha;
		private Route route;
		private Aircraft aircraft;
		private final boolean backwards;
		private final String operatingMode;
		
		public AllocationJob(Aircraft aircraft, double alpha, boolean backwards, String operatingMode) {
			this.alpha = alpha;
			this.aircraft = aircraft;
			this.route = null;
			this.backwards = backwards;
			this.operatingMode = operatingMode;
		}
		
		public void process() {
			//Util.debugPrintln("AllocationJob.Process()... aircraft=" + this.aircraft + ", alpha=" + this.alpha + ", opMode=" + this.operatingMode);
			if (backwards) {
				route = allocateRouteWithLatestStartTime(aircraft, alpha, operatingMode);
			} else {
				route = allocateRouteAtAlpha(aircraft, false, alpha, operatingMode);
			}
			//Util.debugPrintln("Route: " + route);
		}
		
		@SuppressWarnings("unused")
		public Aircraft getAircraft() {
			return aircraft;
		}
		
		public double getAlpha() {
			return alpha;
		}
		
		public Route getRoute() {
			return route;
		}
		
		@SuppressWarnings("unused")
		public boolean isBackwards() {
			return backwards;
		}
	}
	
	public Aircraft[] PostRerouting( Aircraft[] toRoute,AircraftStore as ) {	
		return toRoute;
	}
	
	/**for a backwards-routed AC, route forwards, making start time earlier until we find a route which arrives on time*/
	private Route allocateRouteWithLatestStartTime(Aircraft aircraft, double alpha, String operatingMode) {
		final boolean localDebug = false;//aircraft.getType() == Type.DEPARTURE;//.getId().contains("961");
		//final boolean localDebug = false;//aircraft.getId().contains("1056");
		if (localDebug) Util.debugPrintln("\n=========================\nBisection starting for " + aircraft + ", alpha=" + alpha);
		
		// work out shortest possible time of departure from origin and start with that
		List<Edge> shortestPath = this.taxiwayGraph.getDijkstraShortestPathBetweenNodes(aircraft.getOriginNode(), aircraft.getDestinationNode());
		if (localDebug) {
			Util.nodesAndEdgesToKML("Debug1056ShortestPath", Collections.<Node>emptySet(), shortestPath);
			//System.exit(0);
		}
		
		double shortestTime = this.taxiTimeEstimator.estimateTime(aircraft.getOriginNode(), aircraft.getDestinationNode(), shortestPath, null, aircraft.getType(), operatingMode).getLowerBound();
		shortestTime -= (30*1000); // actually, start 30s later than that: Dijkstra's alg above uses single weights for edges so may not find the quickest path
		
		final double originalStartTime = aircraft.getDestinationTime().modal() - shortestTime;
		double startTime = originalStartTime;
		
		// bisection
		// try to route the ac
		// if we can do it within the time, bank the route, and try starting later (half as much as we last jumped back by)
		// if we can't, try starting earlier (jump back the amount we were late by)
		double lastJumpBack = 0;
		double lastChangeToJumpBack = 0;
		
		if (localDebug) Util.debugPrintln("ShortestTime=" + Util.millisToHHMMSS((long)shortestTime) + ", originalStartTime=" + sdf.format(originalStartTime));
		
		MembershipFn endTime;
		Route currentRoute;
		Route lastSuccessfulRoute = null;
		int count = 0;
		final int limit = 20; // max number of iterations to refine start time once a route is found
		final double maxJumpBackMS = 1000*60*60*3; // 12 hours - max amount to subtract from initial start time
		double lateBy;
		
		startTimeSearchLoop:
		do {
			if (localDebug) Util.debugPrintln("\ncount: " + count + ", found any route yet? " + (lastSuccessfulRoute != null));
			if (localDebug) Util.debugPrintln("Start time: " + sdf.format(startTime) + ", target end time: " + sdf.format(aircraft.getDestinationTime().modal()));
			
			// update start time
			aircraft.setOriginTime(new TriangularMembershipFn(startTime, startTime, startTime));
			
			// route the AC
			currentRoute = allocateRouteAtAlpha(aircraft, false, alpha, operatingMode);
			
			if (currentRoute == null) {
				if (localDebug) Util.debugPrintln("Couldn't find a route for " + aircraft + " at alpha:" + alpha + " count:" + count + ", jumpBack:" + lastJumpBack + ", start:" + sdf.format(aircraft.getOriginTime().modal()));
				
				// couldn't find a route at all: make start time 10 mins earlier and try again
				lastChangeToJumpBack = 1000 * 60 * 10;
				lastJumpBack = lastJumpBack + lastChangeToJumpBack;
				startTime = originalStartTime - lastJumpBack;
				
				continue startTimeSearchLoop;
			}
			
			// if it doesn't finish before the required completion time then try again, starting a bit earlier
			endTime = currentRoute.getEdgeReservations().get(currentRoute.getEdgeReservations().size() - 1).getTimePeriod().b;
			
			if (localDebug) Util.debugPrintln("End time: " + sdf.format(endTime.upperBound()) + ", target was: " + sdf.format(aircraft.getDestinationTime().modal()));
			
			// potentially how late are we?
			lateBy = endTime.upperBound() - aircraft.getDestinationTime().modal(); // UB, assumes worst-case/latest arrival time
			
			// if we're late then make start time earlier and try again
			if (lateBy > 0) {
				if (localDebug) Util.debugPrintln(((lateBy > 0) ? "Late by: " : "Early by") + Math.abs(lateBy));
				if (lastSuccessfulRoute == null) { // not found a route yet? big jump back
					lastChangeToJumpBack = lateBy;
					lastJumpBack += lastChangeToJumpBack;
					startTime = originalStartTime - lastJumpBack;
					if (localDebug) Util.debugPrintln("A: Subtracting " + lateBy + " from start time, total jump back now: " + lastJumpBack);
				} else { // we have found a successful route already, but in trying to reduce earliness, we've made it late again. Jump back, but not as far as last time
					lastChangeToJumpBack = Math.abs(lastChangeToJumpBack) / 2; // ie increase jumpBack
					lastJumpBack += lastChangeToJumpBack;
					startTime = originalStartTime - lastJumpBack;
					if (localDebug) Util.debugPrintln("B: Adding " + (lateBy / 2) + " to start time, total jump back now: " + lastJumpBack);
				}
			} else if (lateBy < 0) { // not late? try starting a little later to see if we can trim down the start time
				if (localDebug) Util.debugPrintln("C: Success. Early by: " + -lateBy);
				lastChangeToJumpBack = Math.min(-Math.abs(lastJumpBack / 2), lateBy); // reduce jumpBack, but don't reduce by more than the amount that we're early, or we'll probably be late again!
				lastJumpBack += lastChangeToJumpBack; // jump forward by half the amount that we were early (ie reduce jumpBack)
				startTime = originalStartTime - lastJumpBack;
				if (localDebug) Util.debugPrintln("C: Adding " + lastChangeToJumpBack + " to start time, total jump back now: " + lastJumpBack);
				
				lastSuccessfulRoute = currentRoute;
			} else { // bang on time. terminate.
				if (localDebug) Util.debugPrintln("D: Perfectly on time.");
				lastSuccessfulRoute = currentRoute;
				break startTimeSearchLoop;
			}
			
			if (lastSuccessfulRoute != null) {
				count++; // only increment count once we've found at least one good route
			}
		} while (((lastSuccessfulRoute == null) || (count < limit)) && (lastJumpBack < maxJumpBackMS)); // keep going until we find a route, and have refined it "limit" times, but if we're going back a long time, might as well stop.
		
		if (localDebug) Util.debugPrintln("Completed bisection. " + ((lastSuccessfulRoute!=null)?"Route found":"No route found"));
		
		return lastSuccessfulRoute;
	}
	
	/**
	 * The core QPPTW algorithm. Allocate a conflict-free route to the specified aircraft.
	 * (algorithm 1 in Ravizza2013) 
	 * 
	 * does not alter the timewindows of edges or add the route to the AC.
	 * 
	 * @param backwards - departures are routed from end to start - set true for this to happen
	 *  (note: backwards routing seems disfunctional: possly to do with SubtractMembershipFns)
	 */
	public Route allocateRouteAtAlpha(Aircraft aircraft, boolean backwards, double alpha, String operatingMode) {
		final boolean DEBUG = false;//aircraft.getId().contains("961");
		final boolean DEBUG_PROGRESS = false;//aircraft.getId().contains("961");
		if (DEBUG_PROGRESS) Util.debugPrintln("Allocating for AC " + aircraft);
		
		// init
		Node s_i = aircraft.getOriginNode(); // source node
		Node t_i = aircraft.getDestinationNode(); // terminal node
		TriangularMembershipFn time_i = !backwards ? new TriangularMembershipFn(aircraft.getOriginTime()) : new TriangularMembershipFn(aircraft.getDestinationTime()); // initial time
		
		// line 1
		FibonacciHeap<Label> H = new FibonacciHeap<Label>(); // JGraphT FibonacciHeap - elements are wrapped in FibonacciHeapNode objects, which contain a key (heap is sorted according to the key values) 
		
		// line 2 - might be more efficient to store these in the Node objects
		Map<Node,Set<Label>> Lvs = new HashMap<Node,Set<Label>>();
		for (Node n : this.taxiwayGraph.getNodes().values()) {
			Set<Label> s = new HashSet<Label>();
			Lvs.put(n, s);
		}
		
		Label L;
		if (!backwards) {
			// line 3
			double cost = time_i.getMetricValue(alpha);
			L = new Label(s_i, new TimePeriod(time_i, InfinityMembershipFn.getInstance(), InfinityMembershipFn.getInstance()), null, cost, aircraft, null);
		} else {
			// line 3 - for backwards, cost function is negative (we want latest possible start times), time_i is the desired end time of the route
			double cost = -time_i.getMetricValue(alpha);
			L = new Label(t_i, new TimePeriod(new TriangularMembershipFn(0, 0, 0), time_i, time_i), null, cost, aircraft, null);
		}

		// line 4
		L.associatedNode = new FibonacciHeapNode<QPPTWFuzzy.Label>(L);
		H.insert(L.associatedNode, L.getCost());
		
		// line 5 - add label to source or terminal node as appropriate
		Lvs.get(!backwards ? s_i : t_i).add(L);
		
		// line 6
		while (!H.isEmpty()) {
			// line 7 - take the minimal element from the heap (that is, the label with the earliest possible start time)
			L = H.removeMin().getData();
			L.associatedNode = null; // this shows that L is no longer in the heap so we won't try to delete it at line 29
			
			if (DEBUG_PROGRESS) {
				Util.debugPrintln("Processing label with cost=" + L.cost + ", node=" + L.vL.getName() + ", depth=" + L.depth);
			}
			
			// line 8
			if ((!backwards && (L.vL == t_i)) || (backwards && (L.vL == s_i))) { // this label represents a route to the target
				// line 9
				Route R = L.constructRoute(backwards, aircraft, operatingMode);
				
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
					
					if (DEBUG) Util.debugPrintln("----EDGE " + e + "-------------");
					// line 12 - for each time-window
					timeWindowLoop:
					for (TimeWindow Fj_eL : e.getSetOfSortedTimeWindows()) {
						if (DEBUG) Util.debugPrintln("TW:" + Fj_eL);
						// line 13
						/*Expand labels for edges where time intervals overlap*/
						
						// line 14 - does this time window start before the label ends?
						if (Fj_eL.getStartTime().minValueWithMembership(alpha) > L.IL.b.maxValueWithMembership(alpha)) { // that is, window starts after this label ends 
							// line 15
							if (DEBUG) Util.debugPrintln("BREAK");
							break timeWindowLoop; /*if not, consider the next outgoing edge*/
						} 
						
						// line 16 - does this time window end before the label starts? 
						if (Fj_eL.getEndTime().maxValueWithMembership(alpha) < L.IL.a.minValueWithMembership(alpha)) { 
							// line 17
							if (DEBUG) Util.debugPrintln("CONT");
							continue timeWindowLoop; /*if so, consider the next time-window*/
						}
						
						//if (DEBUG) Util.debugPrintln("***");
						
						// line 18 - time of entry to edge (either the time of arrival, or the start of the time-window, whichever is latest)
						//long time_in = Math.max(L.IL.a, Fj_eL.getStartTime());
						MembershipFn time_in;
						//if (MembershipFnComparisons.overlapAtAlpha(Fj_eL.getStartTime(), L.IL.a, alpha)) {
						if (MembershipFnComparisons.overlap(Fj_eL.getStartTime(), L.IL.a)) {
							time_in = new MaxMembershipFn(Fj_eL.getStartTime(), L.IL.a);
						//} else if (Fj_eL.getStartTime().maxValueWithMembership(alpha) < L.IL.a.minValueWithMembership(alpha)) { // that is, the window starts before the arrival time
						} else if (Fj_eL.getStartTime().upperBound() < L.IL.a.lowerBound()) { // that is, the window starts before the arrival time
							time_in = L.IL.a; // time_in is the arrival time
						} else { // otherwise, the arrival time is before the window starts
							time_in = Fj_eL.getStartTime(); // make time_in the start of the window
						}
						
						// line 19
						/*a^j_eL > a_L => waiting*/
						//long waitTime = 0;
						//if (Fj_eL.getStartTime() > L.IL.a) {
						//	//Util.debugPrintln(aircraft + " waiting on edge " + e.getName());
						//	waitTime = Fj_eL.getStartTime() - L.IL.a;
						//}
						
						// line 20 - earliest possible time that edge will be exited
						TriangularMembershipFn duration = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), L.previousEdge, aircraft.getType(), operatingMode).asTriangularMembershipFn();
						MembershipFn time_out = new AddMembershipFn(time_in, duration);
						
						if (DEBUG) Util.debugPrintln("time in:" + time_in + ", time out:" + time_out + ", start:" + Fj_eL.getStartTime());
						
						// line 21 - if the exit time is within the time-window (allowing for buffer time), then expand the route
						if ((time_out.maxValueWithMembership(alpha) + bufferTimeAfter(aircraft.getOriginNode(), L.vL, e)) <= Fj_eL.getEndTime().minValueWithMembership(alpha)) {
							// line 22 - get the node that the current edge leads to.
							Node u = (e.getNodeA() != L.vL) ? e.getNodeA() : e.getNodeB();
							
							// line 23 - make a new label
							// covers time period of time_out (earliest arrival time at node) to Fj_eL.getEndTime() (latest arrival time, the end of the window)
							Label LDash = new Label(u, new TimePeriod(time_out, Fj_eL.getEndTime(), duration), L, time_out.getMetricValue(alpha), aircraft, e);
							//LDash.setWaitTime(waitTime);
							
							// line 24
							/*dominance check*/
							
							// line 25
							Set<Label> Lu = Lvs.get(u);
							for (Label lHat : Lu.toArray(new Label[Lu.size()])) { // copy to array so we can remove labels from the set within the loop
								// line 26
								if (lHat.dominates(LDash, alpha)) {
									// line 27
									continue timeWindowLoop; /*next time window*/
								}
								
								// line 28
								if (LDash.dominates(lHat, alpha)) {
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
							LDash.associatedNode = new FibonacciHeapNode<QPPTWFuzzy.Label>(LDash);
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
					
					// line 12 - for each time-window
					TimeWindow[] timeWindows = e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()]);
					timeWindowLoop:
					for (TimeWindow Fj_eL : timeWindows) {
						// line 13
						/*Expand labels for edges where time intervals overlap*/

						// line 14 - does this time window start before the label ends?
						// with FW, need to check that TW starts before the latest possible time that we can be at this edge (IL.a)
						// also need to check that TW ends after the earliest possible time that we can be at this edge (IL.b - which can be +inf)
						// with BW, need to check the same things. BUT IL.b is the "fixed" time, and IL.a is the one which could be -inf
						// however, this seems to be okay. It means we'll possibly look at more than one TW per edge, but one of these
						// will dominate and be chosen
						if (Fj_eL.getStartTime().minValueWithMembership(alpha) > L.IL.b.maxValueWithMembership(alpha)) {
							// line 15
							break timeWindowLoop; /*if TW starts after the label ends, consider the next outgoing edge*/
						}
						
						// line 16 - does this time window end before the label starts?
						if (Fj_eL.getEndTime().maxValueWithMembership(alpha) < L.IL.a.minValueWithMembership(alpha)) { // that is, window starts after this label ends
							// line 17
							continue timeWindowLoop; /*if TW ends before the label starts, consider the next time-window*/
						}
						
						// line 18 - time of exit from edge (either the time of departure, or the end of the time-window, whichever is earliest)
						MembershipFn time_out;
						if (MembershipFnComparisons.overlapAtAlpha(L.IL.b, Fj_eL.getEndTime(), alpha)) {
							Util.debugPrintln("AAA");
							time_out = new MinMembershipFn(L.IL.b, Fj_eL.getEndTime()); // TODO this was a, I think it should be b...
						} else if (Fj_eL.getEndTime().minValueWithMembership(alpha) > L.IL.b.maxValueWithMembership(alpha)) { // that is, the window ends after the departure time
							Util.debugPrintln("BBB");
							time_out = L.IL.b;
						} else { // otherwise, the arrival time is when the window ends
							Util.debugPrintln("CCC");
							time_out = Fj_eL.getEndTime();
						}
						
//						MembershipFn time_in;
//						if (MembershipFnComparisons.overlapAtAlpha(Fj_eL.getStartTime(), L.IL.a, alpha)) {
//							time_in = new MaxMembershipFn(Fj_eL.getStartTime(), L.IL.a);
//						} else if (Fj_eL.getStartTime().maxValueWithMembership(alpha) < L.IL.a.minValueWithMembership(alpha)) { // that is, the window starts before the arrival time
//							time_in = L.IL.a;
//						} else { // otherwise, the arrival time is after the window starts
//							time_in = Fj_eL.getStartTime();
//						}
						
						// line 19
						/*a^j_eL > a_L => waiting*/
						//long waitTime = 0;
						//if (Fj_eL.getEndTime() < L.IL.b) {
						//	//Util.debugPrintln(aircraft + " waiting on edge " + e.getName() + "," + sdf.format(Fj_eL.getEndTime()) +","+ sdf.format(L.IL.b) + "\t\t" + sdf.format(aircraft.getDestinationScheduledTime()));
						//	waitTime = L.IL.b - Fj_eL.getEndTime();
						//}
												
						// line 20 - earliest possible time that edge will be entered
						TriangularMembershipFn duration = this.taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), L.previousEdge, aircraft.getType(), operatingMode).asTriangularMembershipFn();
						MembershipFn time_in = new SubtractMembershipFn(time_out, duration);
						
						Util.debugPrintln("Time_out:" + Tests.formatMembershipFnAsDates(time_out));
						Util.debugPrintln("Time_in:" + Tests.formatMembershipFnAsDates(time_in));
						Util.debugPrintln("Duration:" + duration);
						
						//Util.debugPrintln("21-" + e + ":" + time_in + ">" + time_out + " --- " + Fj_eL.getStartTime() + " wait:"+waitTime);
						
						// line 21 - if the entry time is within the time-window, then expand the route
						if ((time_in.minValueWithMembership(alpha) - bufferTimeAfter(aircraft.getOriginNode(), L.vL, e)) >= Fj_eL.getStartTime().maxValueWithMembership(alpha)) {
							// line 22 - get the node that the current edge leads to.
							Node u = (e.getNodeA() != L.vL) ? e.getNodeA() : e.getNodeB();
							
							// line 23 - make a new label
							// covers time period of Fj_eL.getStartTime() (earliest arrival time, beginning of the window) to time_in (earliest entry time to edge)
							// for backwards routing, time is inverse
							Label LDash = new Label(u, new TimePeriod(Fj_eL.getStartTime(), time_in, duration), L, -time_in.getMetricValue(alpha), aircraft, e);
							//LDash.setWaitTime(waitTime);
							
							if (LDash.IL.b.lowerBound() > LDash.predL.IL.b.lowerBound()) {
								Util.debugPrintln("New label is out of order");
								Util.debugPrintln("pr-4:" + Tests.formatMembershipFnAsDates(LDash.predL.predL.predL.predL.IL.b));
								Util.debugPrintln("pr-3:" + Tests.formatMembershipFnAsDates(LDash.predL.predL.predL.IL.b));
								Util.debugPrintln("pr-2:" + Tests.formatMembershipFnAsDates(LDash.predL.predL.IL.b));
								Util.debugPrintln("prev:" + Tests.formatMembershipFnAsDates(LDash.predL.IL.b));
								Util.debugPrintln("this:" + Tests.formatMembershipFnAsDates(LDash.IL.b));
								Util.debugPrintln("TW:" + Tests.formatMembershipFnAsDates(Fj_eL.getStartTime()) + " - " + Tests.formatMembershipFnAsDates(Fj_eL.getEndTime()));
								Util.debugPrintln("TWs:");
								debugTimeWindows(e.getSetOfSortedTimeWindows());
								System.exit(4);
							}
								
							
							// line 24
							/*dominance check*/
							
							// line 25
							Set<Label> Lu = Lvs.get(u);
							for (Label lHat : Lu.toArray(new Label[Lu.size()])) { // copy to array so we can remove labels from the set within the loop
								// line 26
								if (lHat.dominates(LDash, alpha)) {
									// line 27
									continue timeWindowLoop; /*next time window*/
								}
								
								// line 28
								if (LDash.dominates(lHat, alpha)) {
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
							LDash.associatedNode = new FibonacciHeapNode<QPPTWFuzzy.Label>(LDash);
							H.insert(LDash.associatedNode, LDash.getCost());
							
							// line 32
							Lu.add(LDash);
						} // end of line 21 if
					} // end of line 12 if
				} // end of line 11 for
			} // end of forwards/backwards block
		} // end of line 6 while
		
		// line 33
		return null;
	}
	
	/**
	 * Update the time-windows in the taxiway graph according to the specified route
	 * algorithm 2 in Ravizza2013
	 * Aircraft needed so we can track which aircraft caused a time window to be trimmed and detect which ones are blocking others
	 * 
	 * Note: in original QPPTW, the route has been determined given the TWs.
	 * This means that we just need to delete/amend any TWs that cover the reserved period.
	 * This is important because the presence of conflicting edges mean that we may update
	 * the time windows for a given edge more than once, and sometimes we'll have already
	 * deleted the TWs for a given edge due to movements on its neighbours. The algorithm just
	 * ignores TWs that don't match with the reservation. However, here we have a problem.
	 * We are allocating fuzzy timings. We *could* just overwrite the existing timewindows
	 * as in the original approach. However, if a reservation partially covers the end of a TW,
	 * we may also want to consider that the aircraft will arrive too late to catch this TW,
	 * and will hang on to the next one. To do this we can just reduce the next TW. We can't though,
	 * if it's already been extended. Can we?
	 * */
	@SuppressWarnings("unused")
	public void readjustTimeWindows(Route route, Aircraft aircraft) {
		// line 1
		reservationLoop:
		for (EdgeReservation currentReservation_f : route.getEdgeReservations()) {
			// line 2
			conflictingEdgeLoop:
			for (Edge e : currentReservation_f.getEdge().getConflictingEdges()) { // conflicting edges set also includes the edge itself
				// line 3
				timeWindowLoop:
				for (TimeWindow currentTimeWindow_Fj_e : e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()])) { // convert to array so we can modify the set
					// line 4
					if (currentReservation_f.getTimePeriod().getB().upperBound() <= currentTimeWindow_Fj_e.getStartTime().lowerBound()) { // that is, this reservation definitely finishes before the TW's start time
						// line 5
						continue conflictingEdgeLoop;/*time-window is too late*/
					}
					
					// having reached here, the reservation ends after the time window starts (for at least some a-cuts)
					// so, first we need to check whether the reservation starts before this TW ends
					
					// line 6
					if (currentReservation_f.getTimePeriod().getA().upperBound() < currentTimeWindow_Fj_e.getEndTime().lowerBound()) { // the reservation starts before this TW ends, at least sometimes
						// line 7
						/*otherwise, time-window is too early*/

						// we've found the right TW. For at least some a-cuts:
						//   - the reservation finished after the TW starts (line 4 check)
						//   - the reservation starts before the TW finishes (line 6 check)
						
						// do the start times overlap?
						boolean startsOverlap = MembershipFnComparisons.overlap(currentReservation_f.getTimePeriod().getA(), currentTimeWindow_Fj_e.getStartTime());
						
						// first up, calc the fuzzy start time, which is the max (TW start time, R start time)
						MembershipFn actualStartTime;
						if (startsOverlap) {
							actualStartTime = new MaxMembershipFn(currentTimeWindow_Fj_e.getStartTime(), currentReservation_f.getTimePeriod().getA());
						} else {
							actualStartTime = currentReservation_f.getTimePeriod().getA();
						}
						// the end time might need adjusted
						MembershipFn actualEndTime;
						if (startsOverlap) {
							actualEndTime = new AddMembershipFn(actualStartTime, currentReservation_f.getTimePeriod().getDuration());
						} else {
							actualEndTime = currentReservation_f.getTimePeriod().getB();
						}
						
						// the actual end time, given the actual start time, shouldn't be wholly after the end of this TW
						// because the lowerBound of the actualStart (and hence the LB of the actualEnd) should be unaltered.
						// flag up an error if this occurs
						if (REPORT_TW_FITTING_PROBLEMS && actualEndTime.lowerBound() > currentTimeWindow_Fj_e.getEndTime().upperBound()) {
							Util.debugPrintln("Adjusted reservation doesn't fit in TW: (AC"+aircraft.getId()+") " + actualEndTime.lowerBound() + "\t" + currentTimeWindow_Fj_e.getEndTime().upperBound(), System.err);
							//System.err.println(actualEndTime.lowerBound() - currentTimeWindow_Fj_e.getEndTime().upperBound());
							//System.exit(1);
						}
						
						boolean endsOverlap = MembershipFnComparisons.overlap(actualEndTime, currentTimeWindow_Fj_e.getEndTime());
						
						// now adjust the time windows.
						// remove on either side if we'll end up with a tiny one (uses upper/lower bounds on membership functions to get the largest possible space remaining)
						// if the actualEndTime overlaps the TW endTime then we'll need to call the endTimeFixer()
						// which pushes the end time of the reservation following this TW out
						// (that is, it finds the start time of the next TW and pushes that)
						// if this happens then we'll write off the gap at the end too. TODO
						// currently this is ignored in the interests of simplicity...
//						if (endsOverlap) {
//							endTimeFixer(e.getSetOfSortedTimeWindows(), currentTimeWindow_Fj_e, newEndTime);
//						}
						
						boolean localDebug = false;
						
						if (localDebug) {
							Util.debugPrintln("TW Start:          " + Tests.formatMembershipFnAsDates(currentTimeWindow_Fj_e.getStartTime()));
							Util.debugPrintln("TW End:            " + Tests.formatMembershipFnAsDates(currentTimeWindow_Fj_e.getEndTime()));
							Util.debugPrintln("Reservation Start: " + Tests.formatMembershipFnAsDates(currentReservation_f.getTimePeriod().getA()));
							Util.debugPrintln("Reservation End:   " + Tests.formatMembershipFnAsDates(currentReservation_f.getTimePeriod().getB()));
							Util.debugPrintln("Actual/upd res st: " + Tests.formatMembershipFnAsDates(actualStartTime));
							Util.debugPrintln("Actual/upd res et: " + Tests.formatMembershipFnAsDates(actualEndTime));
							Util.debugPrintln("Res duration:      " + currentReservation_f.getTimePeriod().getDuration());
						}
				
						// line 8 - remove window if it would become too short to be useful
						if (actualStartTime.lowerBound() < currentTimeWindow_Fj_e.getStartTime().lowerBound() + e.getMinTaxiTime()) { // the reservation starts less than the min taxi time after the start of the window
							if (localDebug) Util.debugPrintln("AAA");
							// line 9
							if (endsOverlap || (currentTimeWindow_Fj_e.getEndTime().upperBound() - e.getMinTaxiTime() < actualEndTime.upperBound())) { // the reservation ends less than the min taxi time before the end of the window
								if (localDebug) Util.debugPrintln("DELETE");
								// reaching here means that the reservation only just fits in the window, and will leave tiny (or no)
								// gaps either side which both need removed
								
								// line 10 - delete the window
								e.getSetOfSortedTimeWindows().remove(currentTimeWindow_Fj_e);
							
							// line 11 - the reservation ends more than the min taxi time before the end of the window
							} else {
								if (localDebug) Util.debugPrintln("SHORTEN START");
								// reaching here means that there is a tiny/no gap at the start, but lots of room at the end
								
								// line 12
								/*shorten start time of window - TimeWindow objects are immutable, so delete the old one and add a new one*/
								
								// line 13
								TimeWindow tw = new TimeWindow(actualEndTime, currentTimeWindow_Fj_e.getEndTime());
								e.getSetOfSortedTimeWindows().remove(currentTimeWindow_Fj_e);
								e.getSetOfSortedTimeWindows().add(tw);
							}
							
						// line 14
						} else { // reservation starts more than the min taxi time after the start of the window
							if (localDebug) Util.debugPrintln("BBB");
//							Util.debugPrintln("E:" + endsOverlap);
							
							// line 15 - reservation ends less than the min taxi time before the end of the window
							if (endsOverlap || (currentTimeWindow_Fj_e.getEndTime().upperBound() - e.getMinTaxiTime() < actualEndTime.upperBound())) {
								if (localDebug) Util.debugPrintln("SHORTEN END");
								// line 16
								/*shorten end of time-window*/
								
								// line 17 - delete old and create new
								TimeWindow tw = new TimeWindow(currentTimeWindow_Fj_e.getStartTime(), actualEndTime);
								e.getSetOfSortedTimeWindows().remove(currentTimeWindow_Fj_e);
								e.getSetOfSortedTimeWindows().add(tw);
								
							// line 18 - reservation splits window into two chunks, both larger than the min taxi time
							} else {
								if (localDebug) Util.debugPrintln("SPLIT");
								// line 19
								/*split time-window*/
								
								// line 20
								TimeWindow tw1 = new TimeWindow(currentTimeWindow_Fj_e.getStartTime(), actualStartTime);
								
								// line 21
								TimeWindow tw2 = new TimeWindow(actualEndTime, currentTimeWindow_Fj_e.getEndTime());
								
								e.getSetOfSortedTimeWindows().remove(currentTimeWindow_Fj_e);
								e.getSetOfSortedTimeWindows().add(tw1);
								e.getSetOfSortedTimeWindows().add(tw2);
							}
							
							// Can't remember for certain, but for this I think:
							//  - TWs sorted using the metric
							//  - but we also need to check that they've not got overlapping start times...
//							if (checkTimeWindows(e.getSetOfSortedTimeWindows())) {
//								Util.debugPrintln("Problem with time windows in readjustTimeWindows:");
//								Util.debugPrintln("Aircraft: " + aircraft);
//								Util.debugPrintln("Edge: " + e);
//								debugTimeWindows(e.getSetOfSortedTimeWindows());
//								System.exit(5);
//							}
						} // end of line 8 if
					} // end of line 6 if - "else" the reservation starts after timewindow finishes (time window is too early, so try another)
				} // end of line 3 for
			} // end of line 2 for
		} // end of line 1 for
	}
	
	/**
	 * tries to set the specified TW's startTime to the newly specified one
	 * if this causes a collision with that TW's end, then it will be deleted and the next TW 
	 * will also be fixed etc...
	 */
	private void endTimeFixer(List<TimeWindow> timeWindows, int indexToFix, MembershipFn newStartTime) {
		TimeWindow tw = timeWindows.get(indexToFix);
		
		// if the new time causes the start+end times to overlap just delete this TW
		if (MembershipFnComparisons.overlap(newStartTime, tw.getEndTime())) {
			timeWindows.remove(indexToFix);
		} else if (newStartTime.lowerBound() > tw.getEndTime().upperBound()) { // if the new start time is after the end time, we'll delete this one, and update the next TW if one exists
			timeWindows.remove(indexToFix);
			
			// if there is another TW
			if (indexToFix < timeWindows.size()) {
				// how much of a difference was there?
				TriangularMembershipFn difference = new TriangularMembershipFn(newStartTime.lowerBound() - tw.getEndTime().modal(), newStartTime.modal() - tw.getEndTime().lowerBound(), newStartTime.upperBound() - tw.getEndTime().upperBound());
				
				endTimeFixer(timeWindows, indexToFix, new AddMembershipFn(timeWindows.get(indexToFix).getStartTime(), difference));
			}
		} else { // otherwise, the just just shortens the existing TW
			TimeWindow replacement = new TimeWindow(newStartTime, tw.getEndTime());
			timeWindows.set(indexToFix, tw);
		}
	}
	
	/**how long should the buffer after an edge be?
	 * @param start and current - needed if heuristically deciding buffer time based on distance from journey start
	 * @param e - the edge if calculating time proportionate to edge length
	 * @return pad time in milliseconds
	 */
	private long bufferTimeAfter(Node start, Node current, Edge e) {
		// fixed padding time per edge
		return this.bufferTimeAfterFixed;
//		
		// padding time proportionate to edge length
//		long time = taxiTimeEstimator.estimateTime(e.getNodeA(), e.getNodeB(), Arrays.asList(new Edge[]{e})).getProbableTime();
//		return (long)(time * 0.2);
		
		// padding time proportionate to total distance so far (Euclidean for speed)
//		TaxiTimeEstimator tte = new TaxiTimeEstimator(TaxiTimeEstimator.Method.EUCLIDEAN);
//		tte.setParameter(TaxiTimeEstimator.TOTAL_DISTANCE_PARAM_SPEEDMS, Double.valueOf(10));
//		long time = tte.estimateTime(start, current, Arrays.asList(new Edge[0])).getProbableTime();
//		return (long)(time * 0.2);
	}
	
	private class Label {
		/**vertex reached*/
		private final Node vL;
		
		/**times that aircraft could reach this */
		private final TimePeriod IL;
		
		/**previous label on the route*/
		private final Label predL;
		
		/** not in the paper, but helpful to keep this separate */
		private final double cost;
		
		private FibonacciHeapNode<Label> associatedNode;
		
		private final Aircraft aircraft;
		
		private long waitTime;
		
		/**last edge used to reach this label*/
		private final Edge previousEdge;
		
		private final int depth;
		
		public Label(Node vertex, TimePeriod timePeriod, Label previousLabel, double cost, Aircraft aircraft, Edge previousEdge) {
			this.vL = vertex;
			this.IL = timePeriod;
			this.predL = previousLabel;
			this.cost = cost;
			this.aircraft = aircraft;
			this.waitTime = 0;
			this.previousEdge = previousEdge;
			
			if (previousLabel == null) {
				this.depth = 0;
			} else {
				this.depth = previousLabel.depth + 1;
			}
		}
		
		public boolean dominates(Label that, double alpha) { // section 4.3 of Ravizza2013
			// TODO also need to check restrictions on outgoing edges
			double thisA = this.IL.a.getMetricValue(alpha);
			double thatA = that.IL.a.getMetricValue(alpha);
			double thisB = this.IL.b.getMetricValue(alpha);
			double thatB = that.IL.b.getMetricValue(alpha);
			
			return (thisA <= thatA) && (thisB >= thatB);
		}
		
		public double getCost() {
			return cost;
		}
		
		public void setWaitTime(long waitTime) {
			this.waitTime = waitTime;
		}
		
		public long getWaitTime() {
			return waitTime;
		}
		
		// work backwards from current label to get route (or forwards for a "backwards" routing)
		public Route constructRoute(boolean backwards, Aircraft a, String operatingMode) {
			LinkedList<Route.EdgeReservation> edgeReservations = new LinkedList<Route.EdgeReservation>();
			LinkedList<Route.NodeVisit> nodeVisits = new LinkedList<Route.NodeVisit>();
			Label l = this;
			nodeVisits.addFirst(new Route.NodeVisit(l.vL, l.IL));
			MembershipFn edgeBeginTime = InfinityMembershipFn.getInstance();
			MembershipFn edgeEndTime = InfinityMembershipFn.getInstance();
			while (l.predL != null) { // work back until we reach that start, where there's no previous label
				// add edge connecting current node to previous - note: code to retrieve edge from graph returns an array, but just get first element as the graph currently only ever has one edge between a pair of vertices
				Edge edge = (Edge)(taxiwayGraph.getGraph().getAllEdges(l.predL.vL, l.vL).toArray()[0]);
				TriangularMembershipFn duration = taxiTimeEstimator.estimateTime(edge.getNodeA(), edge.getNodeB(), Collections.singletonList(edge), l.predL.previousEdge, a.getType(), operatingMode).asTriangularMembershipFn();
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
				
				if (edgeBeginTime.lowerBound() > edgeEndTime.lowerBound()) {
					Util.debugPrintln("Begin time is after end time: " + (backwards?"backwards":"forwards"));
					Util.debugPrintln(Tests.formatMembershipFnAsDates(edgeBeginTime));
					Util.debugPrintln(Tests.formatMembershipFnAsDates(edgeEndTime));
					new fuzzySets.MembershipFnRenderer(Arrays.asList(new MembershipFn[]{edgeBeginTime, edgeEndTime})).setVisible(true);
					new fuzzySets.MembershipFnRenderer(Arrays.asList(new MembershipFn[]{edgeEndTime, edgeBeginTime})).setVisible(true);
					while(true) {
						Thread.yield();
					}
					//System.exit(3);
				}
				
//				double durationLBs = edgeEndTime.lowerBound() - edgeBeginTime.upperBound();
//				double durationMods = edgeEndTime.modal() - edgeBeginTime.modal();
//				double durationUBs = edgeEndTime.upperBound() - edgeBeginTime.lowerBound();
//				TriangularMembershipFn duration = new TriangularMembershipFn(durationLBs, durationMods, durationUBs); // reduce fcn for duration to triangle (for simplicity)
				Route.EdgeReservation e = new Route.EdgeReservation(edge, new TimePeriod(edgeBeginTime, edgeEndTime, duration), a);
				
				// waiting? yes if traversal was longer than expected
				//long waitTime = (e.getTimePeriod().b - e.getTimePeriod().a) - taxiTimeEstimator.estimateTime(l.predL.vL, l.vL, Arrays.asList(new Edge[]{e.getEdge()})).getProbableTime();
				// as a result of later debugging, l.getWaitTime() will produce the same value
//				long waitTime = (edgeEndTime - edgeBeginTime) - time;
//				if (waitTime > 0) {
//					e.setWaitTime(waitTime);
//				}
				//TODO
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
			
			Route r = new Route(edgeReservations, nodeVisits);
			return r;
		}
	}
	
	/**NB infinity times are represented by InfinityMembershipFns*/
	public static class TimePeriod {
		private MembershipFn a;
		private MembershipFn b;
		private TriangularMembershipFn duration; // this is kept for ease of processing if end time needs adjusted
		public TimePeriod(MembershipFn a, MembershipFn b, TriangularMembershipFn duration) {
			this.a = a;
			this.b = b;
			this.duration = duration;
		}
		
		public TimePeriod(QPPTWOriginal.TimePeriod originalTP) {
			this(new TriangularMembershipFn(originalTP.getA(), originalTP.getA(), originalTP.getA()),
				 new TriangularMembershipFn(originalTP.getB(), originalTP.getB(), originalTP.getB()),
				 new TriangularMembershipFn(originalTP.getDuration(), originalTP.getDuration(), originalTP.getDuration()));
		}
		
		public TimePeriod(AMOA.TimePeriod originalTP) {
			this(new TriangularMembershipFn(originalTP.getA(), originalTP.getA(), originalTP.getA()),
				 new TriangularMembershipFn(originalTP.getB(), originalTP.getB(), originalTP.getB()),
				 new TriangularMembershipFn(originalTP.getDuration(), originalTP.getDuration(), originalTP.getDuration()));
		}
		
		public MembershipFn getA() {
			return a;
		}
		
		public MembershipFn getB() {
			return b;
		}
		
		public TriangularMembershipFn getDuration() {
			return duration;
		}
		

		
		@Override
		public String toString() {
			return "TP[" + Tests.formatMembershipFnAsDates(a) + "-" + Tests.formatMembershipFnAsDates(b) + ",]";
		}
	}
	
	private List<MembershipFn> getEndTimesForRoute(Route r) {
		// NB crucial issue here with departures is that the routing was backwards, so uncertainty grew towards the pushback time
		// in practice, it grows in the opposite direction, which is what we'll pick up here!
		// loop over all edges
		// check time windows for each edge
		// build up a set of arrival/departure times for each edge
		// figure out centre of gravity on final set of arrival times
		
		// for arrivals and departures, pick modal as start time and figure out likely times from there
		//  - edge reservation times aren't so good as they result from QPPTW times
		double time = r.getEdgeReservations().get(0).getTimePeriod().getA().modal();
		MembershipFn startTimeForRoute = new TriangularMembershipFn(time, time, time);
		List<MembershipFn> startTimesForCurrentEdge = new ArrayList<MembershipFn>();
		List<MembershipFn> endTimesForCurrentEdge = new ArrayList<MembershipFn>();
		startTimesForCurrentEdge.add(startTimeForRoute);

		final boolean localDebug = false;
		final boolean localDebugTidying = false;
		
		for (int i = 0; i < r.getEdgeReservations().size(); i++) {
			//localDebug = (startTimesForCurrentEdge.size() > 1);
			if (localDebug) Util.debugPrintln("Edge:" + i + ", " + startTimesForCurrentEdge.size() + " start times");
			
			if (startTimesForCurrentEdge.size() > 500) {
				Util.debugPrintln("Too many start times:" + startTimesForCurrentEdge.size() + ", for ER " + (i+1) + " of " + r.getEdgeReservations().size() + ", " + r.getEdgeReservations().get(i));
				Util.debugPrintln("TWsPrev:");
				for (TimeWindow tw : r.getEdgeReservations().get(i-1).getEdge().getSetOfSortedTimeWindows()) {
					Util.debugPrintln(Tests.formatMembershipFnAsDates(tw.getStartTime()) + " - " + Tests.formatMembershipFnAsDates(tw.getEndTime()));
				}
				Util.debugPrintln("TWsThis:");
				for (TimeWindow tw : r.getEdgeReservations().get(i).getEdge().getSetOfSortedTimeWindows()) {
					Util.debugPrintln(Tests.formatMembershipFnAsDates(tw.getStartTime()) + " - " + Tests.formatMembershipFnAsDates(tw.getEndTime()));
				}
				
				Util.debugPrintln("start times:");
				for (int ii = 0; ii < startTimesForCurrentEdge.size(); ii++) {
					MembershipFn mf = startTimesForCurrentEdge.get(ii);
					Util.debugPrintln(ii + "\t" + Tests.formatMembershipFnAsDatesWithFractions(mf));
				}
				System.exit(2);
			}
			
			EdgeReservation currentReservation = r.getEdgeReservations().get(i);
//			Util.debugPrintln("ER " + i + ":" + currentReservation + ", start times:" + startTimesForCurrentEdge.size());
			
			// for each start time on this edge, work out the end time(s)
			// given the fuzzy transit time and the existing time windows
			for (MembershipFn currentStartTime : startTimesForCurrentEdge) {
//				Util.debugPrintln("Start time: " + currentStartTime);
				if (localDebug) Util.debugPrintln("======Start time Loop========== : " + Tests.formatMembershipFnAsDates(currentStartTime));
				
				// what's the end time?
				MembershipFn currentEndTime = new AddMembershipFn(currentStartTime, currentReservation.getTimePeriod().getDuration());
				//if (localDebug) Util.debugPrintln("End time: " + sdf.format((long)currentStartTime.lowerBound()) + "-" + sdf.format((long)currentStartTime.modal()) + "-" + sdf.format((long)currentStartTime.upperBound()));
				
				if (CHECK_TW_ORDER) {
					if (localDebug) Util.debugPrintln("Checking TWs...");
					checkTimeWindows(currentReservation.getEdge().getSetOfSortedTimeWindows());
					if (localDebug) Util.debugPrintln("Checking TWs done.");
				}
				
				// skip through the time windows until we get one that ends after this reservation begins
				loopOverTimeWindows:
				for (TimeWindow timeWindow : currentReservation.getEdge().getSetOfSortedTimeWindows()) {
					if (localDebug) Util.debugPrintln("TW :" + timeWindow);
					if (currentStartTime.lowerBound() > timeWindow.getEndTime().upperBound()) { // if this TW finishes before the current start time, skip on
						if (localDebug) Util.debugPrintln("...not matched");
						continue loopOverTimeWindows;
					}
					if (localDebug) Util.debugPrintln("...found matching TW");
					
					boolean startsCompletelyAfterTimeWindowStart = (currentStartTime.lowerBound() > timeWindow.getStartTime().upperBound());
					//boolean endsCompletelyBeforeTimeWindowEnd = (currentEndTime.upperBound() < timeWindow.getEndTime().lowerBound());
					//if (localDebug) Util.debugPrintln("starts after TW / ends before TW:" + startsCompletelyAfterTimeWindowStart + "/" + endsCompletelyBeforeTimeWindowEnd);
					
					if (!startsCompletelyAfterTimeWindowStart) { // if we start during the range of start times for the time window then update start time to reflect this
						currentStartTime = new MaxMembershipFn(currentStartTime, timeWindow.getStartTime());
						
						// we've updated the start time, so update the end time
						currentEndTime = new AddMembershipFn(currentStartTime, currentReservation.getTimePeriod().getDuration());
						
						if (localDebug) Util.debugPrintln("Updated start time and end time to: " + Tests.formatMembershipFnAsDates(currentStartTime) + " - " + Tests.formatMembershipFnAsDates(currentEndTime));
					}
					
					// if current end time is out of the timeWindow, then look at the next one
					if (currentEndTime.lowerBound() > timeWindow.getEndTime().upperBound()) {
						if (localDebug) Util.debugPrintln("Didn't fit; trying next window");
						continue loopOverTimeWindows;
					}
					
					// the reservation will now start completely within the time window
					
					// does this fit completely into the time window? If so, end time can remain unaltered. Just add to set and finish.
					boolean endsCompletelyBeforeTimeWindowEnd = currentEndTime.upperBound() < timeWindow.getEndTime().lowerBound();
					if (endsCompletelyBeforeTimeWindowEnd) {
						if (localDebug) Util.debugPrintln("Fits in window.");
						endTimesForCurrentEdge.add(currentEndTime);
						if (localDebug) Util.debugPrintln("End times now:" + endTimesForCurrentEdge.size());
						break loopOverTimeWindows;
					} else {
						if (localDebug) Util.debugPrintln("Trimming");
						if (localDebug) Util.debugPrintln("Res end:\t" + currentEndTime);
						if (localDebug) Util.debugPrintln("TW end:\t" + timeWindow.getEndTime());
						
						// otherwise we only partially fit into the current TW. Add current cutoff to set
						// then create a new start time based on the next time window and continue looking for time windows that it'll fit into
						// simplest way is to take mid point of crossover period (TODO much better would be a subtraction or something)
						// (also take modal of endTime for timeWindow - we want to be sure that the cutoff is within the TW's endTime period)
						// this method gives 0,1,0 membership to all the new time periods, whereas some (most?) will be 0,<1,0
						double cutoffPoint = Math.min(((currentEndTime.upperBound() + timeWindow.getEndTime().lowerBound()) / 2), timeWindow.getEndTime().modal());
						if (localDebug) Util.debugPrintln("Cutoff:\t" + cutoffPoint);
						
						// trim end time to cutoff, and add the the list of possible end times for the edge
						currentEndTime = new MinMembershipFn(currentEndTime, new TriangularMembershipFn(cutoffPoint, cutoffPoint, cutoffPoint));
						endTimesForCurrentEdge.add(currentEndTime);
						if (localDebug) Util.debugPrintln("New end:\t" + currentEndTime);
						
						// push start time to after this TW's end time, and continue looping over time windows.
						// the next iteration will adjust the start so that it lies within that iteration's TW
						double ub = timeWindow.getEndTime().upperBound();
						currentStartTime = new TriangularMembershipFn(ub, ub, ub);
						if (localDebug) Util.debugPrintln("New start:\t" + currentStartTime);
					}
				} // end of loopOverTimeWindows
			} // end of loop over startTimesForCurrentEdge
			
			// the end times for this are the start times for the next one...
			startTimesForCurrentEdge = endTimesForCurrentEdge;
			endTimesForCurrentEdge = new ArrayList<MembershipFn>();
			
			// finally, tidy up any duplicates
			if (localDebugTidying) Util.debugPrintln("tidying:" + currentReservation.getEdge());
			tidyStartTimes(startTimesForCurrentEdge, localDebugTidying);
		} // end of loop over edge reservations
		
		return startTimesForCurrentEdge;
	}
	
	private static double cogForTimes(List<MembershipFn> times) {
		// now times contains the possible times of arrival at the destination
		// these will probably be quite messy
		// calc centre of gravity
		CoGApproximation c = new CoGApproximation(1000);
		double cOG = c.computeForList(times, 0);
		
		// compare with startTime
		// ...
//		Util.debugPrintln("============END TIMES============");
//		Util.debugPrintln("End edge time:" + r.getEdgeReservations().get(r.getEdgeReservations().size() - 1).getTimePeriod().b);
//		for (MembershipFn time : times) {
//			Util.debugPrintln(time);
//		}
//		Util.debugPrintln("============//END TIMES============");
		
		// TODO compare this method with just taking the CoG of the endTime-startTime
		
		
		return cOG;
	}
	
	/**look for duplicate start times, and overlapping ones*/
	// rewritten this:
	// we need to cluster times together
	// so need a structure that can store clusters of times
	// each time can be in only one cluster
	// (essentially looking for min span trees in a paetiall connected graph of times)
	// so we start with all times in a cluster of one
	// if we find that two times overlap, their clusters are merged
	// repeat until we have merged as much as we can
	// then merge all times: modal times are aggregated together, min + max taken for LB / UB
	private void tidyStartTimes(List<MembershipFn> startTimes, boolean debugTidying) {
		final int startSize = startTimes.size();
		
		final double TINY = 1000; // as long as shape is within 1s we'll be happy
		final int INCREMENTS = 4;
		SortedSet<Integer> indicesToRemove = new TreeSet<Integer>();
		List<MembershipFn> fnsToAdd = new ArrayList<MembershipFn>();
		
		// first, put all the times into individual clusters
		ClusterStore<MembershipFn> clusterStore = new ClusterStore<>();
		for (MembershipFn m : startTimes) {
			clusterStore.addItem(m);
		}
		
		// first pass, compare all and merge clusters as needed
		for (int i = 0; i < startTimes.size(); i++) {
			for (int j = 0; j < startTimes.size(); j++) {
				MembershipFn fi = startTimes.get(i);
				MembershipFn fj = startTimes.get(j);
				
				// duplicates, or
				// they are not duplicates, but it's worth removing overlapping times still
				// if they have similar modal times, than just make a new triangular fn
				// covering both old fns: min(LBs) and max(UBs)
				if ((MembershipFnComparisons.similarShapesEqualBounds(fi, fj, INCREMENTS, TINY)) ||
						(Math.abs(fi.modal() - fj.modal()) < TINY)) {
					clusterStore.mergeClustersForItems(fi, fj);
				}
			}
		}
		
		// second pass, generate new start times, one per cluster
		startTimes.clear();
		for (ClusterStore<MembershipFn>.Cluster cluster : clusterStore.getClusters()) {
			// get lowest lb, highest ub and mean modal
			double lb = Double.POSITIVE_INFINITY;
			double ub = Double.NEGATIVE_INFINITY;
			double modal = 0;
			
			for (MembershipFn m : cluster.getItems()) {
				lb = Math.min(lb, m.lowerBound());
				ub = Math.max(ub, m.upperBound());
				modal += m.modal();
			}
			
			modal /= cluster.getItems().size();
			
			// occasionally due to rounding, these are out of order, so rearrange
			double[] d = {lb, modal, ub};
			Arrays.sort(d);
			
			startTimes.add(new TriangularMembershipFn(d[0], d[1], d[2]));
		}

		if (debugTidying) Util.debugPrintln(counter++ + " tidyStartTimes(): start " + startSize + ", end " + startTimes.size() + ", deleted " + indicesToRemove.size() + ", added " + fnsToAdd.size());
	}
	static int counter = 0;
	
	// original implementation:
//	/**look for duplicate start times, and overlapping ones*/
//	// TODO
//	// rewriting this:
//	// we need to cluster times together
//	// so need a structure that can store clusters of times
//	// each time can be in only one cluster
//	// (essentially looking for min span trees in a paetiall connected graph of times)
//	// so we start with all times in a cluster of one
//	// if we find that two times overlap, their clusters are merged
//	// repeat until we have merged as much as we can
//	// then merge all times: modal times are aggregated together, min + max taken for LB / UB
//	private static void tidyStartTimes(List<MembershipFn> startTimes) {
//		final int startSize = startTimes.size();
//		
//		final double TINY = 1000; // as long as shape is within 1s we'll be happy
//		final int INCREMENTS = 4;
//		SortedSet<Integer> indicesToRemove = new TreeSet<Integer>();
//		List<MembershipFn> fnsToAdd = new ArrayList<MembershipFn>();
//		for (int i = 0; i < startTimes.size(); i++) {
//			for (int j = 0; j < startTimes.size(); j++) {
//				if ((j != i) && !indicesToRemove.contains(i) && !indicesToRemove.contains(j)) {
//					MembershipFn fi = startTimes.get(i);
//					MembershipFn fj = startTimes.get(j);
//					if (MembershipFnComparisons.similarShapesEqualBounds(fi, fj, INCREMENTS, TINY)) {
//						indicesToRemove.add(j);
//					}
//					
//					// they are not duplicates, but it's worth removing overlapping times still
//					// if they have similar modal times, than just make a new triangular fn
//					// covering both old fns: min(LBs) and max(UBs)
//					if (Math.abs(fi.modal() - fj.modal()) < TINY) {
//						indicesToRemove.add(i);
//						indicesToRemove.add(j);
//						fnsToAdd.add(new TriangularMembershipFn(Math.min(fi.lowerBound(), fj.lowerBound()), (fi.modal()+fj.modal())/2.0, Math.max(fi.upperBound(), fj.upperBound())));
//					}
//				}
//			}
//		} 
//		
//		Integer[] indicesToRemoveArr = indicesToRemove.toArray(new Integer[indicesToRemove.size()]);
//		for (int i = indicesToRemoveArr.length - 1; i >= 0; i--) {
//			startTimes.remove(indicesToRemoveArr[i].intValue());
//		}
//		
//		// add merged times
//		startTimes.addAll(fnsToAdd);
//		
//		lots of toAdd fns - so check these for similarity. I guess we need to be more clever with these.
//		Util.debugPrintln("tidyStartTimes(): start " + startSize + ", end " + startTimes.size() + ", deleted " + indicesToRemove.size() + ", added " + fnsToAdd.size());
//	}
	
	// timeWindows is sorted in order of the metric (Yager) on the start times, but sometimes 
	private static boolean checkTimeWindows(SortedSet<TimeWindow> timeWindows) {
		boolean problem = false;
		double lastTime = Double.NEGATIVE_INFINITY;
		TimeWindow prev = null;
		for (TimeWindow timeWindow : timeWindows) {
			if (timeWindow.getStartTime().lowerBound() <= lastTime) {
			//if (timeWindow.getStartTime().lowerBound() <= lastTime) { // only really a problem if TW1's lower bound is after TW2's
				Util.debugPrintln("TW COLLISION:" + Tests.formatMembershipFnAsDates(timeWindow.getStartTime()) + " is after " + Tests.formatMembershipFnAsDates(prev.getStartTime()) + " metrics:" + new YagerApproximation(100).compute(timeWindow.getStartTime(), 1) + " / " + new CoGApproximation(100).compute(prev.getStartTime(), 1));
//				MembershipFnRenderer sk = new MembershipFnRenderer(Arrays.asList(new MembershipFn[]{timeWindow.getStartTime(), prev.getStartTime()}), true);
//				sk.setVisible(true);
//				MembershipFnRenderer sk2 = new MembershipFnRenderer(Arrays.asList(new MembershipFn[]{prev.getStartTime(), timeWindow.getStartTime()}), true);
//				sk2.setVisible(true);
//				MembershipFnRenderer sk3 = new MembershipFnRenderer(Arrays.asList(new MembershipFn[]{timeWindow.getStartTime()}), true);
//				sk3.setVisible(true);
//				MembershipFnRenderer sk4 = new MembershipFnRenderer(Arrays.asList(new MembershipFn[]{prev.getStartTime()}), true);
//				sk4.setVisible(true);
//				try {
//					Thread.sleep(1000*60*60);
//				} catch (InterruptedException e){}
//				problem = true;
			}
			
			lastTime = timeWindow.getStartTime().lowerBound(); // only LBs wrong way round
			//lastTime = timeWindow.getEndTime().upperBound(); // any overlap is bad
			prev = timeWindow;
		}
		
		return problem;
	}
	
	private static void debugTimeWindows(SortedSet<TimeWindow> timeWindows) {
		for (TimeWindow timeWindow : timeWindows) {
			Util.debugPrintln(Tests.formatMembershipFnAsDates(timeWindow.getStartTime()) + "->" + Tests.formatMembershipFnAsDates(timeWindow.getEndTime()));
		}
	}
	
	private void printlnSafelyToOutEndTimes(String s) {
		synchronized (this.outEndTimes) {
			this.outEndTimes.println(s);
		}
	}

	@Override
	public Route[] allocateRoute2(Aircraft aircraft, boolean backwards, String operatingMode) {
		// TODO Auto-generated method stub
		return null;
	}

	
//	private static double cogForSetOfStartTime(List<MembershipFn> startTimes>) {
//		// essentially just a weighted mean over the membership function
//
//			// alpha = 1, just return modal value
//			// alpha = 0, full uncertainty (anything between 0 and 1 is partial uncertainty)
//			if (alpha < 0) {
//				alpha = 0;
//			} else if (alpha >= 1) {
//				return m.modal();
//			}
//			
//			double maxValue = m.maxValueWithMembership(alpha);
//			double range = maxValue - m.minValueWithMembership(alpha);
//			double stepSize = range / (numberOfSteps-1);
//			
//			//double[] values = new double[this.numberOfSteps];
//			double sumValues = 0;
//			double sumMemberships = 0;
//			double currentValue = m.minValueWithMembership(alpha);
//			for (int i = 0; i < this.numberOfSteps; i++) {
//				double membership = m.membership(currentValue);
//							
//				sumValues += (currentValue * membership);
//				sumMemberships += membership;
//				
//				currentValue += Math.min(stepSize, maxValue);
//			}
//
//			return sumValues / sumMemberships;
//		}
//
//	}
}
