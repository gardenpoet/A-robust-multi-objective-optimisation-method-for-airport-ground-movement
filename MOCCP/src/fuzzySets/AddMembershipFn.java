package fuzzySets;

import qpptwfuzzy.Util;
import SBUtils.Maths;
import bak.pcj.map.DoubleKeyDoubleMap;

public class AddMembershipFn extends MembershipFn {
	private final MembershipFn a;
	private final TriangularMembershipFn b;
	private final double lowerBound, upperBound, modal, lowerRange, upperRange;
	private final boolean aLowerIsCrisp, aUpperIsCrisp, bLowerIsCrisp, bUpperIsCrisp;
	//private Map<Double,Double> minValueWithMembershipCache;
	//private Map<Double,Double> maxValueWithMembershipCache;
	private DoubleKeyDoubleMap minValueWithMembershipCache;
	private DoubleKeyDoubleMap maxValueWithMembershipCache;
	private final int resolutionXDecimalPlaces = 2; // this limits the content of the cache by rounding x in calls to min/maxValueWithMembership(x)
	
	public AddMembershipFn (MembershipFn a, TriangularMembershipFn b) {
		this.a = a;
		this.b = b;
		this.lowerBound = a.lowerBound() + b.lowerBound();
		this.upperBound = a.upperBound() + b.upperBound();
		this.modal = a.modal() + b.modal();
		this.lowerRange = this.modal - this.lowerBound;
		this.upperRange = this.upperBound - this.modal;
		
		this.aLowerIsCrisp = a.modal() == a.upperBound();
		this.aUpperIsCrisp = a.lowerBound() == a.modal();
		this.bLowerIsCrisp = b.modal() == b.upperBound();
		this.bUpperIsCrisp = b.lowerBound() == b.modal();
		
		//this.minValueWithMembershipCache = new HashMap<>();
		//this.maxValueWithMembershipCache = new HashMap<>();
		this.minValueWithMembershipCache = new bak.pcj.map.DoubleKeyDoubleChainedHashMap();
		this.maxValueWithMembershipCache = new bak.pcj.map.DoubleKeyDoubleChainedHashMap();
	}
	
	@Override
	public double membership(double x) {
		// we're adding a triangular function to "any other" function
		// in order to check a value, we subtract the triangular value from x,
		// and compute membership on the reduced value
		
		// in practice:
		// Given two numbers ABC and DEF (assumes 1 nearly-triangular number, which is what we'll have, and 1 actually triangular one)
		// added number is A+D,B+E,C+F
		// if in interval A+D,B+E (before joint modal)
		// then work out how far in the interval of A+D,B+E we are
		// and get equivalent x in AB
		// call membership() on ABC with that x
		// (we can do this because adding a triangle simply stretches the existing shape horizontally)
		
		if ((x <= this.lowerBound) || (x >= this.upperBound)) { // out of bounds
			return 0;
		} else if (x < this.modal) {
			if (this.aLowerIsCrisp) { // if the left fn was crisp, then we'll look at the right fn (if left is crisp we can easily subtract its values, just as we do with the right fn the rest of the time)
				double xInB = x - this.a.lowerBound(); 
				return this.b.membership(xInB);
			} else {
				double xInA;
				if (this.bLowerIsCrisp) { // if DE is crisp, just subtract D from X to get position within "a" 
					xInA = x - this.b.lowerBound(); 
				} else {
					double prop = (x - this.lowerBound) / this.lowerRange;
					xInA = (prop * (this.a.modal() - this.a.lowerBound())) + this.a.lowerBound();
				}
			
				return this.a.membership(xInA);
			}
		} else if (x > this.modal) {
			if (this.aUpperIsCrisp) {
				double xInB = x - this.a.upperBound();
				return this.b.membership(xInB);
			} else {
				double xInA;
				if (this.bUpperIsCrisp) {
					xInA = x - this.b.upperBound();
				} else {
					double prop = (x - this.modal) / this.upperRange;
					xInA = (prop * (this.a.upperBound() - this.a.modal())) + this.a.modal();
				}
				
				return this.a.membership(xInA);
			}
		} else { // modal value
			return 1;
		}
	}

	@Override
	public double minValueWithMembership(double x) {
//		Double d = this.minValueWithMembershipCache.get(x);
//		if (d == null) {
//			d = this.a.minValueWithMembership(x) + this.b.minValueWithMembership(x);
//			this.minValueWithMembershipCache.put(x, d);
//		}
		x = roundX(x);
		double d;
		if (this.minValueWithMembershipCache.containsKey(x)) {
			d = this.minValueWithMembershipCache.get(x);
		} else {
			d = this.a.minValueWithMembership(x) + this.b.minValueWithMembership(x);
			this.minValueWithMembershipCache.put(x, d);
		}
		/* debugging - use debugger to set "go" to true if you want to step in to the following
		boolean go = false;
		if (go) {
			double a = this.a.minValueWithMembership(x);
			double b = this.b.minValueWithMembership(x);
			Util.debugPrintln(a+","+b);
		}
		*/
				
		return d;
	}

	@Override
	public double maxValueWithMembership(double x) {
//		Double d = this.maxValueWithMembershipCache.get(x);
//		if (d == null) {
//			d = this.a.maxValueWithMembership(x) + this.b.maxValueWithMembership(x);
//			this.maxValueWithMembershipCache.put(x, d);
//		}
		x = roundX(x);
		double d;
		if (this.maxValueWithMembershipCache.containsKey(x)) {
			d = this.maxValueWithMembershipCache.get(x);
		} else {
			d = this.a.maxValueWithMembership(x) + this.b.maxValueWithMembership(x);
			this.maxValueWithMembershipCache.put(x, d);
		}
		
		return d;
	}
	
	private double roundX(double x) {
		return Maths.roundDouble(x, this.resolutionXDecimalPlaces);
	}

	@Override
	public double lowerBound() {
		return this.lowerBound;
	}

	@Override
	public double upperBound() {
		return this.upperBound;
	}
	
	@Override
	public double modal() {
		return this.modal;
	}
	
	@Override
	public String toString() {
		return "AddMembershipFn[" + this.lowerBound + "," + this.modal + "," + this.upperBound + "]";
	}
}