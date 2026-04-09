package misc;

import java.util.ArrayList;
import java.util.List;

public class PreProcessTaxiTimes {

	/**
	 * read a GM file, output all possible edge-edge transitions, with associated data
	 * also adds a product of other factors (e.g. time of day, runway travelled to etc).
	 * 
	 * You'll need to pick this up and strip out the predecessor edge column before passing to matlab
	 * The need to match up the matlab output with the rows in this
	 * 
	 * <p>output columns:
	 * <ul>Predecessor Edge
	 * <li>Edge
	 * <li>type: ARR/DEP (2)
	 * <li>gate (block) hour  (24)
	 * <li>runway hour  (24)
	 * <li>rwy_day (7)
	 * <li>distance
	 * <li>angle
	 * <li>angle error
	 * <li>shortest path
	 * <li>distance_gate
	 * <li>distance_long
	 * <li>distance_else
	 * <li>rwy_num (2)
	 * <li>operation_mode (2)
	 * <li>other_moving_ac - always zero here
	 * <li>log_distance
	 * <li>log_angle
	 * <li>log_shortest_path
	 * <li>log_distance_gate
	 * <li>log_distance_long
	 * <li>log_distance_else
	 * </ul>
	 */
	public static void main(String[] args) {
		// TODO Auto-generated method stub

		
		// this contains the other columns and their values
		List<Double> otherColumns = new ArrayList<>();
		
	}

}
