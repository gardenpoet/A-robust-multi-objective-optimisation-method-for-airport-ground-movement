package fuzzySets;

import bak.pcj.map.DoubleKeyDoubleChainedHashMap;
import bak.pcj.map.DoubleKeyDoubleMap;

public abstract class MembershipFn {
	/**@return the specified value's membership of the fn*/
	public abstract double membership(double x);
	
	/**@return the lowest value with the specified membership
	 * @throws IllegalArgumentException if value is <0 or >1*/
	public abstract double minValueWithMembership(double x);
	
	/**@return the highest value with the specified membership
	 * @throws IllegalArgumentException if value is <0 or >1*/
	public abstract double maxValueWithMembership(double x);
	
	/**@return a lower bound for this membership function (or Double.NEGATIVE_INFINITY if one doesn't exist)*/
	public abstract double lowerBound();
	
	/**@return an upper bound for this membership function (or Double.POSITIVE_INFINITY if one doesn't exist)*/
	public abstract double upperBound();
	
	/**@return a single point representing the modal value of this function (assumes there will only be one - but not necessarily a triangular function)*/
	public abstract double modal();
	
	private static MembershipFnMetric metric = null;
	private DoubleKeyDoubleMap cachedMetricValues = new DoubleKeyDoubleChainedHashMap();
	
	public static void setMetric(MembershipFnMetric metric) {
		MembershipFn.metric = metric;
	}
	
	public double getMetricValue(double alpha) {
		if (metric == null) {
			throw new IllegalStateException("Metric not initialised!");
		}
		
		if (!this.cachedMetricValues.containsKey(alpha)) {
			double value = metric.compute(this, alpha);
			this.cachedMetricValues.put(alpha, value);
			return value;
		} else {
			return this.cachedMetricValues.get(alpha);
		}
	}
	
	
}
