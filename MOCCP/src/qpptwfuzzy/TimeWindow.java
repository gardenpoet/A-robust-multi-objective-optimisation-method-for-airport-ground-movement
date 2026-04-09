package qpptwfuzzy;

import java.text.SimpleDateFormat;
import java.util.Comparator;

import fuzzySets.MembershipFn;
import fuzzySets.MembershipFnMetric;

/**immutable representation of a time-window*/
public final class TimeWindow {
	private static final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yy-HH:mm:ss"); // for debugging
	
	/**earliest time that can be allocated (inclusive)*/
	private final MembershipFn startTime;
	
	/**latest time that can be allocated (inclusive)*/
	private final MembershipFn endTime;
	
	public TimeWindow (MembershipFn start, MembershipFn end) {
//		if ((start.lowerBound() == end.lowerBound()) && (start.modal() == end.modal()) && (start.upperBound() == end.upperBound())) {
//			throw new Error("Start and End are exactly equal: " + sdf.format(start.lowerBound()) + " | " + sdf.format(start.modal()) + " | " + sdf.format(start.upperBound()));
//		}          // Jiaxing
		
		this.startTime = start;
		this.endTime = end;
	}
	
	/*split a time interval into two new ones, separated by the specified reserved period*/
	/* this assumes that new period is within current. not ideal. replaced by code in edge class
	private TimeWindow[] split(long startOfReservedPeriod, long endOfReservedPeriod) {
		TimeWindow[] rval = {
				new TimeWindow(this.startTime, startOfReservedPeriod - 1),
				new TimeWindow(endOfReservedPeriod + 1, this.endTime)
		};
		
		return rval;
	}
	*/
	
	public MembershipFn getStartTime() {
		return startTime;
	}
	
	public MembershipFn getEndTime() {
		return endTime;
	}
	
	/**compares based on startTimes*/
	public static class StartTimeComparator implements Comparator<TimeWindow> {
		private MembershipFnMetric metric;
		
		public StartTimeComparator(MembershipFnMetric metric) {
			this.metric = metric;
		}
		
		@Override
		public int compare(TimeWindow a, TimeWindow b) {
			return (int)(Math.signum(this.metric.compute(a.getStartTime(), 1) - this.metric.compute(b.getStartTime(), 1)));
		}
	}
	
	@Override
	public String toString() {
		return "TimeWindow:" + this.startTime + "-" + this.endTime + " (" + Tests.formatMembershipFnAsDates(this.startTime) + "-" + Tests.formatMembershipFnAsDates(this.endTime) + ")";
	}
}