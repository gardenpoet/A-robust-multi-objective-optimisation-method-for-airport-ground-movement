package fuzzySets;

import SBUtils.Maths;
import bak.pcj.map.DoubleKeyDoubleMap;

public class MaxMembershipFn extends MembershipFn {
	private MembershipFn a, b;
	
	// for speed, we'll keep track of these
	private double lower;
	private double modal;
	private double upper;
	
	private DoubleKeyDoubleMap minValueWithMembershipCache;
	private DoubleKeyDoubleMap maxValueWithMembershipCache;
	private final int resolutionXDecimalPlaces = 2; // this limits the content of the cache by rounding x in calls to min/maxValueWithMembership(x)
	
	public MaxMembershipFn(MembershipFn a, MembershipFn b) {
		this.a = a;
		this.b = b;
		
		this.lower = Math.max(a.lowerBound(), b.lowerBound());
		this.upper = Math.max(a.upperBound(), b.upperBound());
		this.modal = Math.max(a.modal(), b.modal());

		this.minValueWithMembershipCache = new bak.pcj.map.DoubleKeyDoubleChainedHashMap();
		this.maxValueWithMembershipCache = new bak.pcj.map.DoubleKeyDoubleChainedHashMap();
	}
	
	@Override
	public double membership(double x) {
		// not as simple as math.max() on the constituent membership fns.
		// need to work out for both fns if we're on a rising or falling edge
		// for speed, first:
		// if this is before the lower bound of either, then return zero
		// if this is after the upper bound of both, then return zero
		// if at modal point, then return one
		// then:
		// if on rising edge:
		// 		get membership for fn A, and if the lowest value with this membership (the rising edge value)
		// 		in fn B is less than x, return membership A. Otherwise, return membership B.
		// if on falling edge:
		// 		get membership for fn A, and if the highest value with this membership (the falling edge value)
		// 		in fn B is less than x, return membership A. Otherwise, return membership B.
		if (x >= this.upper) {
			return 0.0;
		} else if (x <= this.lower) {
			return 0.0;
		} else {
			if ((x < this.a.modal()) && (x > this.b.modal())) { // if we're on the rising edge of A and falling edge of B, then we want A (B is left of A here)
				return this.a.membership(x);
			} else if ((x > this.a.modal()) && (x < this.b.modal())) { // if we're on the falling edge of A and rising edge of B, then we want B (A is left of B here)
				return this.b.membership(x);
			} else if (x < this.modal) { // both fcns are on their rising edge
				double mA = a.membership(x);
				double lowestValInB = b.minValueWithMembership(mA);
				if (x >= lowestValInB) { // the rising edge in B is to the right of the point defined by a.membership(x), so the max is B 
					return mA;
				} else {
					return b.membership(x);
				}
			} else if (x > this.modal) { // both fcns are on their falling edge
				double mA = a.membership(x);
				double highestValInB = b.maxValueWithMembership(mA);
				if (x >= highestValInB) { // the falling edge in B is to the right of the point defined by a.membership(x), so the max is B
					return mA;
				} else {
					return b.membership(x);
				}
			} else {
				return 1.0;
			}
		}
	}

	@Override
	public double minValueWithMembership(double x) {
		//return Math.max(a.minValueWithMembership(x), b.minValueWithMembership(x));
		
		x = roundX(x);
		double d;
		if (this.minValueWithMembershipCache.containsKey(x)) {
			d = this.minValueWithMembershipCache.get(x);
		} else {
			d = Math.max(a.minValueWithMembership(x), b.minValueWithMembership(x));
			this.minValueWithMembershipCache.put(x, d);
		}
		
		return d;
	}

	@Override
	public double maxValueWithMembership(double x) {
		//return Math.max(a.maxValueWithMembership(x), b.maxValueWithMembership(x));
		
		x = roundX(x);
		double d;
		if (this.maxValueWithMembershipCache.containsKey(x)) {
			d = this.maxValueWithMembershipCache.get(x);
		} else {
			d = Math.max(a.maxValueWithMembership(x), b.maxValueWithMembership(x));
			this.maxValueWithMembershipCache.put(x, d);
		}
		
		return d;
	}
	
	private double roundX(double x) {
		return Maths.roundDouble(x, this.resolutionXDecimalPlaces);
	}

	@Override
	public double lowerBound() {
		return this.lower;
	}

	@Override
	public double upperBound() {
		return this.upper;
	}
	
	@Override
	public double modal() {
		return this.modal;
	}
	
	@Override
	public String toString() {
		return "MaxMembershipFn[" + this.lower + "," + this.modal + "," + this.upper + "]";
	}
}