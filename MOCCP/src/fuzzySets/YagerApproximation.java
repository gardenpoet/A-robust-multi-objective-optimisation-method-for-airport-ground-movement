package fuzzySets;

public class YagerApproximation implements MembershipFnMetric {
	private int numberOfSteps;
	
	/**note - this doesn't get the same value as the Petrovic paper, apparently always slightly high*/
	public YagerApproximation(int numberOfSteps) {
		this.numberOfSteps = numberOfSteps;
	}
	
	@Override
	public double compute(MembershipFn m, double alpha) {
		// alpha = 1, just return modal value
		// alpha = 0, full uncertainty (anything between 0 and 1 is partial uncertainty)
		if (alpha < 0) {
			alpha = 0;
		} else if (alpha >= 1) {
			return m.modal();
		}
		
		double uncertainty = Math.min(1, 1 - alpha); // this catches any double precision rounding issues
		
		// get value at each membership level
		// we need to do this for the lower and upper halves separately, then combine later
		
		double stepSize = uncertainty / numberOfSteps;
		
		double[] valuesLower = new double[this.numberOfSteps];
		double[] valuesUpper = new double[this.numberOfSteps];
		double membershipLevel = alpha + stepSize;
		for (int i = 0; i < this.numberOfSteps; i++) {
			valuesLower[i] = m.minValueWithMembership(membershipLevel);
			valuesUpper[i] = m.maxValueWithMembership(membershipLevel);
			
			membershipLevel = Math.min(1, membershipLevel + stepSize);
		}
		
		// now get area under lines
		double lower = 0;
		double upper = 0;
		
		// alter the stepsize here so it's as if it had been calculated for alpha=0
		// (that is, pretend that we'd actually taken an alpha cut)
		stepSize = 1.0 / numberOfSteps;
		for (int i = 0; i < this.numberOfSteps; i++) {
			lower += stepSize * valuesLower[i];
			upper += stepSize * valuesUpper[i];
		}
		
		return (lower + upper) / 2;
	}
}
