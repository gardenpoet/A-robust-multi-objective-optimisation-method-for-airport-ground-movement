package fuzzySets;

/**
 * QPPTW needs a concept of infinite times; this is a simple way to achieve it
 */
public class InfinityMembershipFn extends TriangularMembershipFn {
	private InfinityMembershipFn() {
		super(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
	}
	
	private static final InfinityMembershipFn instance = new InfinityMembershipFn();
	
	public static InfinityMembershipFn getInstance() {
		return instance;
	}
}
