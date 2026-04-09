package fuzzySets;

public class MembershipFnComparisons {
	public static boolean overlap(MembershipFn a, MembershipFn b) {
		return !((a.upperBound() < b.lowerBound()) ||
				a.lowerBound() > b.upperBound());
	}
	
	public static boolean overlapAtAlpha(MembershipFn a, MembershipFn b, double alpha) {
		return !((a.maxValueWithMembership(alpha) < b.minValueWithMembership(alpha)) ||
				a.minValueWithMembership(alpha) > b.maxValueWithMembership(alpha));
	}
	
	/**increments is the precision for shape checking (number of alpha cuts to check for equality)
	 * tolerance should be a tiny number, just to catch precision/rounding errors*/
	public static boolean similarShapesEqualBounds(MembershipFn a, MembershipFn b, int increments, double tolerance) {
		if (Math.abs(a.lowerBound() - b.lowerBound()) > tolerance)  {
			return false;
		} else if (Math.abs(a.modal() - b.modal()) > tolerance)  {
			return false;
		} else if (Math.abs(a.upperBound() - b.upperBound()) > tolerance)  {
			return false;
		} else {
			double increment = 1.0 / (increments + 1);
			double alpha = increment;
			
			for (int i = 0; i < increments; i++) {
				if (Math.abs(a.minValueWithMembership(alpha) - b.minValueWithMembership(alpha)) > tolerance) { // quick check for the fns being roughly the same shapes
					return false;
				} else if (Math.abs(a.minValueWithMembership(alpha) - b.minValueWithMembership(alpha)) > tolerance) {
					return false;
				}	
			}
		}
		
		return true; 
	}
}
