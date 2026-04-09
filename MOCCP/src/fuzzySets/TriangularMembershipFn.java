package fuzzySets;

/**
 * Triangular function, three values: lower, modal, upper
 * Can have lower == modal or modal == upper or both to have crisp parts to function 
 * @throws IllegalArgumentException if values are not lower <= modal <= upper*/
public class TriangularMembershipFn extends MembershipFn {
	private double lower;
	private double modal;
	private double upper;
	
	// for speed in later calcs, keep the equations of the lines AB and BC
	private double mLowerModal;
	private double cLowerModal;
	private double mModalUpper;
	private double cModalUpper;
	private boolean lowerIsCrisp;
	private boolean upperIsCrisp;
	
	public TriangularMembershipFn(double lower, double modal, double upper) {
		this(lower, modal, upper, true);
	}
	
	/**be careful with this one! this shouldn't normally be used, hence the different method for creation*/
	public static TriangularMembershipFn getInstanceWithoutBoundsCheck(double lower, double modal, double upper) {
		return new TriangularMembershipFn(lower, modal, upper, false);
	}
	
	private TriangularMembershipFn(double lower, double modal, double upper, boolean checkBounds) {
		if (checkBounds && ((lower > modal) || (modal > upper))) {
			throw new IllegalArgumentException("Args must have lower <= modal <= upper, but were: " + lower + "," + modal + "," + upper);
		}
		
		this.lower = lower;
		this.modal = modal;
		this.upper = upper;
		
		// work out equations of straight lines
		// y coords for ends of lines are 0 and 1
    	this.mLowerModal = 1.0 / (this.modal - this.lower);
    	this.cLowerModal = 0.0 - (this.mLowerModal * this.lower);
    	this.mModalUpper = -1.0 / (this.upper - this.modal);
    	this.cModalUpper = 1.0 - (this.mModalUpper * this.modal);
    	
    	this.lowerIsCrisp = lower == modal;
    	this.upperIsCrisp = modal == upper;
	}
	
	/**create a Triangular fcn using the lower,model and upper of another fcn*/
	public TriangularMembershipFn(MembershipFn other) {
		this(other.lowerBound(), other.modal(), other.upperBound());
	}
	
	
	@Override
	public double membership(double x) {
		if ((x < this.lower) || (!this.lowerIsCrisp && (x == this.lower))) {
			return 0.0;
		} else if ((x > this.upper) || (!this.upperIsCrisp && (x == this.upper))) {
			return 0.0;
		} else if (x < this.modal) {
			return (this.mLowerModal * x) + this.cLowerModal;
		} else if (x > this.modal) {
			return (this.mModalUpper * x) + this.cModalUpper;
		} else {
			return 1.0;
		}
	}
	
	@Override
	public double minValueWithMembership(double y) {
		if ((y < 0) || (y > 1)) {
			throw new IllegalArgumentException("Membership must be 0 <= x <= 1");
		}
		
		// this will be on the line before the modal value
		// x = (y-c)/m
		if (lowerIsCrisp) {
			return this.lower;
		} else {
			return (y - this.cLowerModal) / this.mLowerModal;
		}
	}


	@Override
	public double maxValueWithMembership(double y) {
		if ((y < 0) || (y > 1)) {
			throw new IllegalArgumentException("Membership must be 0 <= x <= 1");
		}
		
		// this will be on the line after the modal value
		// x = (y-c)/m
		if (upperIsCrisp) {
			return this.upper;
		} else {
			return (y - this.cModalUpper) / this.mModalUpper;
		}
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

	public double getmLowerModal() {
		return mLowerModal;
	}

	public double getcLowerModal() {
		return cLowerModal;
	}

	public double getmModalUpper() {
		return mModalUpper;
	}

	public double getcModalUpper() {
		return cModalUpper;
	}
	
	@Override
	public String toString() {
		return "TriangularMembershipFn[" + this.lower + "," + this.modal + "," + this.upper + "]";
	}
}
