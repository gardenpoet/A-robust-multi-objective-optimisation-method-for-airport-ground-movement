package fuzzySets;

public class SubtractMembershipFn extends MembershipFn {
	private MembershipFn a;
	private TriangularMembershipFn b;
	private double lowerBound, upperBound, modal, lowerRange, upperRange;
	private boolean bLowerIsCrisp, bUpperIsCrisp;
	
	public SubtractMembershipFn (MembershipFn a, TriangularMembershipFn b) {
		this.a = a;
		this.b = b;
		this.lowerBound = a.lowerBound() - b.upperBound(); // the lower bound of the subtracted MF is the lower bound of A, minus the largest value in B, which is B's upper bound (this also applies in later references to this.b)
		this.upperBound = a.upperBound() - b.lowerBound(); // likewise this.upperBound is A.upperBound minus the smallest value in B, the lower bound
		this.modal = a.modal() - b.modal(); // of course, the middle value is still the middle from both
		this.lowerRange = this.modal - this.lowerBound;
		this.upperRange = this.upperBound - this.modal;
		this.bLowerIsCrisp = b.modal() == b.upperBound();
		this.bUpperIsCrisp = b.lowerBound() == b.modal();
		
		if ((this.lowerBound > this.modal) || (this.lowerBound > this.upperBound) || (this.modal > this.upperBound)) {
			System.err.println(this.toString() + " : bounds error!");
		}
	}
	
	@Override
	public double membership(double x) {
		// we're subtracting a triangular function from "any other" function
		// in order to check a value, we add the triangular value to x,
		// and compute membership on the reduced value
		
		// in practice:
		// Given two numbers ABC and DEF (assumes 1 nearly-triangular number, which is what we'll have, and 1 actually triangular one)
		// subtracted number is A-D,B-E,C-F
		// if in interval A-D,B-E (before joint modal)
		// then work out how far in the interval of A-D,B-E we are
		// and get equivalent x in AB
		// call membership() on ABC with that x
		// (we can do this because subtracting a triangle simply squashes the existing shape horizontally)
		
		if ((x <= this.lowerBound) || (x >= this.upperBound)) { // out of bounds
			return 0;
		} else if (x < this.modal) {
			double xInA;
			if (this.bLowerIsCrisp) { // if DE is crisp, just add D to X to get position within "a" 
				xInA = x + this.b.upperBound(); 
			} else {
				double prop = (x - this.lowerBound) / this.lowerRange;
				xInA = (prop * (this.a.modal() - this.a.lowerBound())) + this.a.lowerBound();
			}
			
			return this.a.membership(xInA);
		} else if (x > this.modal) {
			double xInA;
			if (this.bUpperIsCrisp) {
				xInA = x + this.b.lowerBound();
			} else {
				double prop = (x - this.modal) / this.upperRange;
				xInA = (prop * (this.a.upperBound() - this.a.modal())) + this.a.modal();
			}
			
			return this.a.membership(xInA);
		} else { // modal value
			return 1;
		}
	}

	@Override
	public double minValueWithMembership(double x) {
		return this.a.minValueWithMembership(x) - this.b.maxValueWithMembership(x);
	}

	@Override
	public double maxValueWithMembership(double x) {
		return this.a.maxValueWithMembership(x) - this.b.minValueWithMembership(x);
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
		return "SubtractMembershipFn[" + this.lowerBound + "," + this.modal + "," + this.upperBound + "]";
	}
}