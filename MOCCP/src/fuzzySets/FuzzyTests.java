package fuzzySets;

import java.util.Arrays;

public class FuzzyTests {

	public static void main(String[] args) {
		TriangularMembershipFn t = new TriangularMembershipFn(35, 50, 61);
		TriangularMembershipFn t2 = new TriangularMembershipFn(1, 1, 1);
		TriangularMembershipFn t3 = new TriangularMembershipFn(1, 2, 3);
		AddMembershipFn addT2T3 = new AddMembershipFn(t2, t3);

		System.out.println(t2);
		System.out.println(t3);
		System.out.println(addT2T3);
		System.out.println(addT2T3.membership(2.5));
		System.out.println(addT2T3.membership(3.5));
		
//		System.out.println(t.getmLowerModal());
//		System.out.println(t.getcLowerModal());
//		System.out.println(t.getmModalUpper());
//		System.out.println(t.getcModalUpper());
		
//		YagerApproximation y = new YagerApproximation(10);
//		System.out.println(y.compute(t, 1));
//		System.out.println(y.compute(t, 0.8));
//		System.out.println(y.compute(t, 0.6));
//		System.out.println(y.compute(t, 0.4));
//		System.out.println(y.compute(t, 0.2));
//		System.out.println(y.compute(t, 0));
		
//		CoGApproximation cog = new CoGApproximation(100);
//		System.out.println(cog.computeForList(Arrays.asList(new MembershipFn[]{t2,t3}), 0));
//		System.out.println(MembershipFnSampler.getMembershipsAsString(10, t2));
	}
}
