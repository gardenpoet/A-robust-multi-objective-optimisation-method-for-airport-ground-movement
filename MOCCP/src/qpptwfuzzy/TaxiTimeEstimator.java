package qpptwfuzzy;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fuzzySets.TriangularMembershipFn;
import qpptwfuzzy.Aircraft.Type;
import qpptwfuzzy.Edge;
import qpptwfuzzy.Node;

public class TaxiTimeEstimator {
	public enum Method {/**simply crow-flies distance*/EUCLIDEAN, /**total distance*/TOTAL_DISTANCE}
	
	public static final String TOTAL_DISTANCE_PARAM_SPEEDMS = "TOTAL_DISTANCE_PARAM_SPEEDMS";
	
	private Method method;
	//private TaxiwayGraph taxiwayGraph;
	private Map<String, Object> parameters;
	private long callCount;
	private long callTime;
	
	public TaxiTimeEstimator(Method method) {
		this.method = method;
		this.parameters = new HashMap<String, Object>();
		this.callCount = 0;
		this.callTime = 0;
	}
	
	/**
	 * returns time in milliseconds to travel from start to end
	 * @param edges is only required by some methods - these are the edges to be traversed and time estimated
	 * @param previousEdge is only required by some methods - this edge precedes the content of edges, and is not to be included in the time calc
	 * */
	public TimeEstimate estimateTime(Node start, Node end, List<Edge> edges, Edge previousEdge, Type type, String mode) {
		this.callCount++;
		
		TimeEstimate rval;
		//long startTime = System.currentTimeMillis();
		if (method == Method.TOTAL_DISTANCE) {
			rval = totalDistance(edges);
		} else {
			// default method is euclidean
			rval = euclideanEstimate(start, end);
		}
		
		// artificial fuzziness
		rval = new TimeEstimate((long)(0.9 * rval.probableTime), rval.getProbableTime(), (long)(1.2 * rval.probableTime));
		
		//this.callTime += (System.currentTimeMillis() - startTime);
		
		return rval;
	}
	
	public long getMinEdgeTime(Edge e) {
		return estimateTime(e.getNodeA(), e.getNodeB(), Collections.singletonList(e), null, null, null).lowerBound;
	}

	private TimeEstimate totalDistance(List<Edge> edges) {
		// NB original method was to sum distance then calc time.
		// we're pretty much always going to get rounding errors that way
		// thanks to the mixing of doubles and longs. Possibly better / more
		// consistent approach would be to calc time for each edge, convert to ms
		// and sum those.
		double speed = (Double)getParameter(TOTAL_DISTANCE_PARAM_SPEEDMS);
//		double distance = 0;
		long time = 0;
		for (Edge e : edges) {
//			distance += e.getLength();
			time += (long)((e.getLength() / speed) * 1000);
		}
		
//		double speed = (Double)getParameter(TOTAL_DISTANCE_PARAM_SPEEDMS);
//		double timeInSeconds = distance / speed;
//		TimeEstimate te = new TimeEstimate((long)(timeInSeconds * 1000));
		TimeEstimate te = new TimeEstimate(time);
		
		return te;
	}
	
	private TimeEstimate euclideanEstimate(Node start, Node end) {
		//double speed = 33; // about 33 m/s avg (10 came out at about 1/3 true taxi times)
		double speed = (Double)getParameter(TOTAL_DISTANCE_PARAM_SPEEDMS);
		
		double distance = Util.distance(start.getLatLonCoordinate(), end.getLatLonCoordinate());
		double timeInSeconds = distance / speed;
		
		TimeEstimate te = new TimeEstimate((long)(timeInSeconds * 1000));
		
		return te;
	}
	
	/**used by the simulator; doesn't work for the more complex time estimators (where it will revert to simple distance=speed*time)
	 * aircraft supplied in case type matters
	 * */
	/*
	public double getDistanceTravelledInTime(Aircraft a, long timeInMilliseconds) {
		double speed = (Double)getParameter(TOTAL_DISTANCE_PARAM_SPEEDMS);
		speed *= a.getSpeedCoefficient();
		double timeInSeconds = ((double)timeInMilliseconds) / 1000;
		double distance = speed * timeInSeconds;
		
		return distance;
	}
	*/
	
	/**set a parameter - what did you expect?*/
	public void setParameter(String param, Object value) {
		this.parameters.put(param, value);
	}
	
	private Object getParameter(String paramName) {
		Object o = this.parameters.get(paramName);
		if (o == null) {
			System.err.println("TaxiTimeEstimator: " + paramName + " undefined!");
			System.exit(1);
		}
		
		return o;
	}
	
	public long getCallCount() {
		return callCount;
	}
	
	public long getCallTime() {
		return callTime;
	}
	
	/**wraps up an estimation of travel time (in milliseconds) - currently just a probable time with the addition of lower and upper bounds*/
	public static class TimeEstimate {
		private final long probableTime;
		private final long lowerBound;
		private final long upperBound;
		private final boolean crisp;
		
		protected TimeEstimate(long probableTime) {
			this(probableTime, probableTime, probableTime);
		}
		
		protected TimeEstimate(long lowerBound, long probableTime, long upperBound) {
			this.lowerBound = lowerBound;
			this.probableTime = probableTime;
			this.upperBound = upperBound;
			this.crisp = (this.lowerBound==this.probableTime)&&(this.probableTime==this.upperBound);
		}
		
		public TriangularMembershipFn asTriangularMembershipFn() {
			return new TriangularMembershipFn(lowerBound, probableTime, upperBound);
		}
		
		/**milliseconds*/
		public long getProbableTime() {
			return probableTime;
		}
		
		public long getLowerBound() {
			return lowerBound;
		}
		
		public long getUpperBound() {
			return upperBound;
		}
		
		public TimeEstimate add(TimeEstimate toAdd) {
			if (this.crisp) {
				if (toAdd.crisp) {
					return new TimeEstimate(this.probableTime + toAdd.probableTime);
				} else {
					return new TimeEstimate(toAdd.lowerBound + this.probableTime, toAdd.probableTime + this.probableTime, toAdd.upperBound + this.probableTime);
				}
			} else {
				if (toAdd.crisp) {
					return new TimeEstimate(this.lowerBound + toAdd.probableTime, this.probableTime + toAdd.probableTime, this.upperBound + toAdd.probableTime);
				} else {
					return new TimeEstimate(toAdd.lowerBound + this.lowerBound, toAdd.probableTime + this.probableTime, toAdd.upperBound + this.upperBound);
				}
			}
		}
		
		@Override
		public String toString() {
			if (this.crisp) {
				return "TimeEstimate["+this.probableTime+"]";
			} else {
				return "TimeEstimate["+this.lowerBound+"," +this.probableTime+","+this.upperBound+"]";
			}
		}
	}
}
