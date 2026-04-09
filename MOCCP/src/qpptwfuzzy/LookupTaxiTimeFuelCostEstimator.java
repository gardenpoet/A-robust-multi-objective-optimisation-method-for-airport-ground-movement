package qpptwfuzzy;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import qpptwfuzzy.Aircraft.Type;
import autotaxiways.ProcessGraphForTTE;

public class LookupTaxiTimeFuelCostEstimator extends TaxiTimeEstimator {
	public LookupTaxiTimeFuelCostEstimator(Method method) {
		super(method);
		// TODO Auto-generated constructor stub
	}

	private static final boolean REPORT_MISSES = false;
	private static final long MISS_PENALTY = 86400 * 1000; // add on a day to any edge we don't have a time for (this will prevent wrapping/overflow that we'd get using MAX_VALUE)
	
	/**in the event that any of the trangular times have a zero lower bound, this is a maximum speed, to compute a minimal non-zero time for edges*/
	private static final double MAX_SPEED_MS = 30;
	
	
}