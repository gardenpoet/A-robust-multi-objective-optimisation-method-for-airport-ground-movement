package fuzzySets;

import SBUtils.Maths;

public class MembershipFnSampler {
	/**@return a 2D array of {value,membership} pairs at an increment level determined by the number of steps*/
	public static double[][] getMemberships(int numberOfSteps, MembershipFn fn) {
		double lb = fn.lowerBound();
		double ub = fn.upperBound();
		double stepSize = (ub - lb) / (numberOfSteps-1);
		
		double currentValue = lb;
		double[][] rval = new double[numberOfSteps][2];
		for (int i = 0; i < numberOfSteps; i++) {
			rval[i][0] = currentValue;
			rval[i][1] = fn.membership(currentValue);
			currentValue = (i == (numberOfSteps - 2)) ? ub : currentValue + stepSize; // for last step, we always want upper bound (not an approximation caused by precision erro)
		}
		
		return rval;
	}
	
	/**
	 * @param subTractThisFromAllValues amount to subtract from all values (not memberships) - good for reducing timestamps to sensible ranges
	 * @param rounding <0 for no rounding, otherwise memberships will be rounded to this many decimal places
	 * @return String in format value1=membership1;value2=membership2;value3=membership3
	 */
	public static String getMembershipsAsString(int numberOfSteps, MembershipFn fn, double subTractThisFromAllValues, int rounding) {
		double[][] memberships = getMemberships(numberOfSteps, fn);
		
		StringBuffer buf = new StringBuffer();
		boolean first = true;
		for (double[] membership : memberships) {
			if (first) {
				first = false;				
			} else {
				buf.append(';');
			}
			
			buf.append(membership[0] - subTractThisFromAllValues);
			buf.append('=');
			buf.append((rounding < 0) ? membership[1] : Maths.roundDouble(membership[1], rounding));
		}
		
		return buf.toString();
	}
}
