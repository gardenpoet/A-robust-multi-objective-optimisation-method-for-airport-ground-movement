package fuzzySets;

import java.util.List;

public class CoGApproximation implements MembershipFnMetric {
	private int numberOfSteps;
	
	public CoGApproximation(int numberOfSteps) {
		this.numberOfSteps = numberOfSteps;
	}
	
	@Override
	// essentially just a weighted mean over the membership function
	public double compute(MembershipFn m, double alpha) {
		// alpha = 1, just return modal value
		// alpha = 0, full uncertainty (anything between 0 and 1 is partial uncertainty)
		if (alpha < 0) {
			alpha = 0;
		} else if (alpha >= 1) {
			return m.modal();
		}
		
		if (m.lowerBound() == m.upperBound()) { // crisp?
			return m.lowerBound();
		}
		
		double maxValue = m.maxValueWithMembership(alpha);
		double range = maxValue - m.minValueWithMembership(alpha);
		double stepSize = range / (numberOfSteps-1);
		
		//double[] values = new double[this.numberOfSteps];
		double sumValues = 0;
		double sumMemberships = 0;
		double currentValue = m.minValueWithMembership(alpha);
		for (int i = 0; i < this.numberOfSteps; i++) {
			double membership = m.membership(currentValue);
						
			sumValues += (currentValue * membership);
			sumMemberships += membership;
			
			currentValue += Math.min(stepSize, maxValue);
		}

		return sumValues / sumMemberships;
	}
	
	public double computeForList(List<MembershipFn> fns, double alpha) {
		// alpha = 1, just return mean modal value
		// alpha = 0, full uncertainty (anything between 0 and 1 is partial uncertainty)
		if (alpha < 0) {
			alpha = 0;
		} else if (alpha >= 1) {
			double total = 0;
			for (MembershipFn fn : fns) {
				total += fn.modal();
			}
			return total / fns.size();
		}
		
		double maxValue = Double.NEGATIVE_INFINITY;
		double minValue = Double.POSITIVE_INFINITY;
		for (MembershipFn fn : fns) {
			maxValue = Math.max(maxValue, fn.maxValueWithMembership(alpha));
			minValue = Math.min(minValue, fn.minValueWithMembership(alpha));
		}
		
		if (minValue == maxValue) {
			return minValue;
		}
		
		double range = maxValue - minValue;
		double stepSize = range / (numberOfSteps-1);
		
		//double[] values = new double[this.numberOfSteps];
		double sumValues = 0;
		double sumMemberships = 0;
		double currentValue = minValue;
		for (int i = 0; i < this.numberOfSteps; i++) {
			for (MembershipFn fn : fns) {
				double membership = fn.membership(currentValue);
						
				sumValues += (currentValue * membership);
				sumMemberships += membership;
			}
			
			currentValue += Math.min(stepSize, maxValue);
		}

		return sumValues / sumMemberships;
	}
}
