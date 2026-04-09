package qpptwfuzzy;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
//import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import qpptwfuzzy.Aircraft.Type;
//import qpptwfuzzy.Route.EdgeReservation;
import qpptwfuzzy.Route.NodeVisit;
import qpptwfuzzy.TaxiTimeEstimator.TimeEstimate;
import SBUtils.ArrayTools;
import ccp.CCPalgorithm; //xw
import ccpmultiobjective.CCPamoa;  //Jiaxing
import ccpmultiobjective.CCPamoa2;  //Jiaxing
import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Icon;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.KmlFactory;
import de.micromata.opengis.kml.v_2_2_0.LineString;
import de.micromata.opengis.kml.v_2_2_0.ListItemType;
import de.micromata.opengis.kml.v_2_2_0.Placemark;
import de.micromata.opengis.kml.v_2_2_0.Style;
import de.micromata.opengis.kml.v_2_2_0.TimeSpan;
import fuzzySets.MembershipFn;
import fuzzySets.MembershipFnMetric;
import fuzzySets.YagerApproximation;

public class Tests {
	

	private static final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'"); // for XML / KML writing of times for animation
	@SuppressWarnings("unused")
	private static final SimpleDateFormat sdfBrief = new SimpleDateFormat("dd/MM HH:mm");
	private static final SimpleDateFormat sdfHMS = new SimpleDateFormat("dd/MM/yy HH:mm:ss");
	private static final SimpleDateFormat sdfHMSFrc = new SimpleDateFormat("dd/MM/yy HH:mm:ss.SSS");
	private static final double MAX_ACC = 0.98;
    private static final double CONSTANT_FUEL_FLOW = 0.0858;
    private static final double HOLD_FUEL_FLOW = 0.0762;
    private static final double ACC_FUEL_FLOW = 0.3041;
    private static final double MAX_SPEED_MS = 15.43;
    
	private static double uncertaintylevel;
	private static double confidencelevel;
	
	private static void SetConfiLevel(double confi)
	{
		confidencelevel = confi;
	}
	
	private static void SetUnLevel(double un)
	{
		uncertaintylevel = un;
	}
	
	public static void main(String[] args) {
		// always, if running from console, pass arguments
		if (args.length > 0) {
			run(args);
		} else {
			System.out.println("QPPTW GMFile SpeedUncertainty0-1 FuzzyUncertainty0-1 fuzzy|crisp BufferSpeedM/S RepeatCount RepeatSeed");
			
			//args = new String[0]; // default for single runs
			//args = new String[] {null, "0", Double.toString(0.3), "crisp", "0", "1", "10"};
			//gmFile, speeduncertainty(useless), uncertainty, method, bufferspeed, nbrepeat,seednb
			//args = new String[] {null, "0", Double.toString(0.3), "ccp", "0", "1", "10"};
			//args = new String[] {null, "0", Double.toString(0.3), "fuzzy"};
			
			System.out.println("Now running with: " + ArrayTools.toString(args));
			
			for (int i=0; i<1; i++)
			{
				for (int insUn=1; insUn <6; insUn ++)
				{
					double confi = 0;
					switch (i) {
					case 0: confi = 0.5; break;
					case 1: confi = 0.8; break;
					case 2: confi = 1.0; break;
					//case 3: confi = 0.9; break;
					//case 4: confi = 0.95; break;
					//case 5: confi = 1; break;
					}
					//confi = 0.5;
					SetConfiLevel(confi);
					double un = 0.1*insUn;
					un = Math.round(0.1 * insUn * 10) / 10.0;
					//un = 0.1;
					SetUnLevel(un);
					//gmFile, speeduncertainty(useless), uncertainty, method, bufferspeed, nbrepeat,seednb
					// NOTE: the second parameter speeduncertainty is USELESS!
					args = new String[] {"1.0", "0", Double.toString(un), "ccp", "0", "30", "10", Double.toString(confi), Double.toString(un)};
					run(args);
				}
			}

		}
	}
	
	@SuppressWarnings("unused")
	public static void run(String[] args) {
		
		boolean fuzzyQPPTW = args[3].equalsIgnoreCase("fuzzy");
		boolean bool_AMOA = args[3].equalsIgnoreCase("amoa");
		boolean bool_AMOA2 = args[3].equalsIgnoreCase("amoa2");
		boolean bool_QPPTW_CCP = args[3].equalsIgnoreCase("ccp");
		boolean bool_AMOA_MOCCP = args[3].equalsIgnoreCase("moccp");  //  Jiaxing
		double bufferSpeed = 0; // controls fixed padding in crisp QPPTW. This parameter is fixed as 0, as we do not conisder the taxi time buffer in the experiments.

		String gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.0_GM.txt"; // the dense data sets, with gate nodes reallocated to be on the GM file used for the fuzzy TTE
		if (args[0].equalsIgnoreCase("0.8"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_0.8_GM.txt";
		else if (args[0].equalsIgnoreCase("0.1"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_0.1_GM.txt";
		else if (args[0].equalsIgnoreCase("0.01"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_0.01_GM.txt";
		else if (args[0].equalsIgnoreCase("0.9"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_0.9_GM.txt";
		else if (args[0].equalsIgnoreCase("1.1"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.1_GM.txt";
		else if (args[0].equalsIgnoreCase("1.2"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.2_GM.txt";
		else if (args[0].equalsIgnoreCase("1.3"))
			gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.3_GM.txt";
		String outputPrefix;
		if (bool_QPPTW_CCP)  //  Jiaxing
			outputPrefix = "den"+args[0]+"_"+args[3]+"_"+args[2]+"_"+args[7];
		else if (bool_AMOA || bool_AMOA2)
			outputPrefix = "den"+ args[0]+"_"+args[3]+"_"+args[2]+"_"+args[10]+"_"+args[11];
		else if (bool_AMOA_MOCCP)
			outputPrefix = "den"+args[0]+"_"+args[3]+"_"+args[2]+"_"+args[7]+"_"+args[9]+"_"+args[10]+"_"+args[11];
		else outputPrefix = "den"+ args[0]+"_"+args[3]+"_"+args[2];
		args[0] = gmFile;
		
//		File outputPrefix = new File(outputPrefix1);
		
		final String operatingMode = "1"; // ie 2 runways (0=1 rw, 1=2 rw)
		final String arrivalRunway = "23R";
		final String departureRunway = "23L";
		final boolean includeTows = false;
		
		boolean outputSchedulingResultsDetail = true;
		boolean outputQPPTWAircraftMovementDetail = false;
		boolean outputSimulationAircraftMovementDetail = false;
		boolean writeRoutesToKML = false;
		long paddingToAddToEndsOfSimulatorRun = 15 * 60 * 1000; // 15 mins added to simulator to catch all movements
		
		// simulator config
		boolean noSimulator = false;
		long simInterval = 100;//1000; // how long between each tick in the sim
		//int simOutputEvery = 100; // how often to output progress for the first sim run
		long simTimeIntervalForKML = 10000; // how often movements updated in KML
		double simSpeedUpper = 0;//0.3; // either add up to 1,
		double simSpeedLower = 0;//-0.3; // or subtract up to 0.2 (so speed coeffs from 0.8 to 2.0) (50% chance of up or down)
		double membershipUncertainty = 0.1; // 0-0.5: we add/subtract this from 0.5 to get the range of memberships that the uncertainty can cover 
		int simRepeats = 30; // number of repeats of the variable speed runs
		if (args.length > 5) {
			simRepeats = Integer.parseInt(args[5]);
		}
		int simRepeatSeed = 10;
		if (args.length > 6) {
			simRepeatSeed = Integer.parseInt(args[6]);
		}
		if (args.length > 7) {
			SetConfiLevel(Double.parseDouble(args[7]));
		}
		if (args.length > 8) {
			SetUnLevel(Double.parseDouble(args[8]));
		}
		double preference1 = 0;
		double preference2 = 1;
		double confi2 = 0;
		if (args.length > 9) {
			confi2 = Double.parseDouble(args[9]);
		}
		if (args.length > 10) {
			preference1 = Double.parseDouble(args[10]);
		}
		if (args.length > 11) {
			preference2 = Double.parseDouble(args[11]);
		}
		// the period to select aircraft from (applied to routing and simulation)
		long start = 0, end = 1; // leave as this to get everything
		
		// for experiments, pass in via args
		if ((args.length > 0) && (args[0] != null)) { // gm file name
			gmFile = args[0];
		}
		if (args.length > 1) { // speed uncertainty
			double u = Double.parseDouble(args[1]);
			simSpeedLower = -1 * u;
			simSpeedUpper = u;
		}
		if (args.length > 2) { // fuzzy time uncertainty
			double u = Double.parseDouble(args[2]);
			membershipUncertainty = u;
		}
		if (args.length > 4) {
			double d = Double.parseDouble(args[4]);
			if (d > 0) {
				if (!fuzzyQPPTW) {
					bufferSpeed = d;
				} else {
					Util.debugPrintln("Fuzzy QPPTW not compatible with buffers. Quitting.", System.err);
					System.exit(1);
				}
			}
		}
		//String endTimesFilename = outputPrefix + "_endTimes.txt";
		
		// ============================== end of config stuff, except TTE and QPPTW class inits below =============================
		if ((membershipUncertainty < 0) || (membershipUncertainty > 0.5)) {
			System.err.println("Membership uncertainty must be in range (0, 0.5)");
			System.exit(1);
		}
		String arr = null;
		String dep = null;
		if (uncertaintylevel==0.1) {
			arr = "ARR2_aug1_javaMap.json";
			dep = "DEP2_aug1_javaMap.json";
		}
		if (uncertaintylevel==0.2) {
			arr = "ARR2_aug2_javaMap.json";
			dep = "DEP2_aug2_javaMap.json";
		}
		if (uncertaintylevel==0.3) {
			arr = "ARR2_aug3_javaMap.json";
			dep = "DEP2_aug3_javaMap.json";
		}
		if (uncertaintylevel==0.4) {
			arr = "ARR2_aug4_javaMap.json";
			dep = "DEP2_aug4_javaMap.json";
		}
		if (uncertaintylevel==0.5) {
			arr = "ARR2_aug5_javaMap.json";
			dep = "DEP2_aug5_javaMap.json";
		}
		// load
		System.out.println("Loading");
		TaxiwayGraph tg = new TaxiwayGraph();
		tg.readDataFileAndInitialise(gmFile, 0, 100000000L, 60);
		System.out.println("Loaded");

		Node startNodeForArrivals = tg.getRunwayExitNodeByName(arrivalRunway);
		Node endNodeForDepartures = tg.getRunwayEntranceNodeByName(departureRunway);
		
		AircraftStore as = new AircraftStore(tg, true);
		as.readDataFileAndResetRunwayNodes(gmFile, startNodeForArrivals, endNodeForDepartures, includeTows);
		//as.makeACTimesRelativeToEarliestTimestamp();
		System.out.println(as.getAircrafts().size() + " aircraft loaded. " + sdf.format(as.getEarliestTimestamp()) + " - " + sdf.format(as.getLatestTimestamp()));
		if ((start == 0) && (end == 1)) {
			start = (long)as.getEarliestTimestamp();
			end = (long)as.getLatestTimestamp();
//			start = end - 7*24*60*60*1000;  // for debug
		}
		System.out.println("Selecting for time period " + sdf.format(start) + " to " + sdf.format(end) + ", with uncertainty of " + simSpeedLower + " to " + simSpeedUpper + ", and membership range " + (0.5-membershipUncertainty) + "-" + (0.5+membershipUncertainty));
		System.out.println("Buffer: " + bufferSpeed + ", sim will run for " + simRepeats + " repeats, starting with seed " + simRepeatSeed);
		
		/*
		for (Aircraft a : as.getAircrafts()) {
			Util.debugPrintln(a.getType() + "\t" + a.getOriginNode().getName() + "\t" + a.getDestinationNode().getName());
		}
		System.exit(0);
		*/
		
		tg.initialiseTimeWindows(as.getEarliestTimestamp() - 7*24*60*60*1000, as.getLatestTimestamp() + 7*24*60*60*1000); // add a week of padding either end
//		tg.initialiseTimeWindows(as.getLatestTimestamp() - 7*24*60*60*1000, as.getLatestTimestamp() + 7*24*60*60*1000); // for debug
		// ======================= set taxi time estimator appropriately! ===========================
//		TaxiTimeEstimator tte = new TaxiTimeEstimator(TaxiTimeEstimator.Method.TOTAL_DISTANCE);
//		tte.setParameter(TaxiTimeEstimator.TOTAL_DISTANCE_PARAM_SPEEDMS, Double.valueOf(5));
//		TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "MAN_extra_Rav_times.txt");
//		((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "MAN_extra_Rav_nextEdges_times.txt");
		//TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_extra_Rav_edgeIDs.txt", "/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_extra_Rav_times_triangles.txt");
		//((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_extra_Rav_nextEdges_edgeIDs.txt", "/home/michal/Documents/lincoln/FuzzyQPPTW/data/MAN_extra_Rav_nextEdges_times_triangles.txt");
		TaxiTimeEstimator tte;
		FuelCostEstimator fce;
		
		if (bool_AMOA2) {
			tte = LookupTaxiTimeEstimator.createAverageEstimatorFromMultipleJsons2(arr, dep, gmFile);
			fce = LookupFuelCostEstimator.createAverageEstimatorFromMultipleJsons2(arr, dep, gmFile);
		} else {
			tte = LookupTaxiTimeEstimator.createAverageEstimatorFromMultipleJsons(arr, dep, gmFile);
			fce = LookupFuelCostEstimator.createAverageEstimatorFromMultipleJsons(arr, dep, gmFile);
		}
		
		// ======================= end TTE init =================================

	
		tg.calcEdgeMinimumTaxiTimes(tte);
		//tg.initialiseTimeWindows(as.getEarliestTimestamp() - 7*24*60*60*1000, as.getLatestTimestamp() + 7*24*60*60*1000); // add a week of padding either end
		
		
		MembershipFnMetric fuzzyMetric = new YagerApproximation(10);
		
		// ========================= Model init =========================
		
		QPPTWGeneric pureqpptw;
		TaxiwayGraph puretg = new TaxiwayGraph();
		puretg.readDataFileAndInitialise(gmFile, 0, 100000000L, 60);
		puretg.initialiseTimeWindows(as.getEarliestTimestamp() - 7*24*60*60*1000, as.getLatestTimestamp() + 7*24*60*60*1000); // add a week of padding either end

//		TaxiTimeEstimator purette = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "MAN_extra_Rav_times_triangles.txt");
//			((LookupTaxiTimeEstimator)purette).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "MAN_extra_Rav_nextEdges_times_triangles.txt");				
//			//tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
//			//tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
//			//((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "data/MAN_extra_Rav_nextEdges_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");				
//		puretg.calcEdgeMinimumTaxiTimes(purette);
//		
//		pureqpptw = new QPPTWOriginal(puretg, purette);
//		((QPPTWOriginal)pureqpptw).setBufferSpeedVariationMS(3);
		
		
		QPPTWGeneric qpptw;
		boolean CCP_QPPTW = bool_QPPTW_CCP;// xw, to test CCP
		boolean MOCCP_AMOA = bool_AMOA_MOCCP;// Jiaxing, to test MOCCP
		//fuzzyQPPTW = false;// xw, to test CCP
		if (fuzzyQPPTW) {
			
			qpptw = new QPPTWFuzzy(tg, tte, fuzzyMetric);

		} 
		else if (CCP_QPPTW){
			System.out.println("============ load CCP multi-graph =============");
			double EarliestTimestamp = as.getEarliestTimestamp();
			double LatestTimestamp = as.getLatestTimestamp();
			qpptw = new CCPalgorithm(tg, tte, confidencelevel,uncertaintylevel,EarliestTimestamp,LatestTimestamp);
			System.out.println("============ load down =============");
		}
		else if (bool_AMOA || bool_AMOA2) {
			System.out.println("============ load MOCCP multi-graph =============");
			double EarliestTimestamp = as.getEarliestTimestamp();
			double LatestTimestamp = as.getLatestTimestamp();
			double[] preference = new double[2];
			preference[0] = preference1;
			preference[1] = preference2;
			LookupHeuristic heu = new LookupHeuristic(gmFile);
			qpptw = new CCPamoa2(tg, heu, tte,fce, preference, confidencelevel,confi2, uncertaintylevel,EarliestTimestamp,LatestTimestamp);
		}
		else if (MOCCP_AMOA){
				System.out.println("============ load MOCCP multi-graph =============");
				double EarliestTimestamp = as.getEarliestTimestamp();
				double LatestTimestamp = as.getLatestTimestamp();
				double[] preference = new double[2];
				preference[0] = preference1;
				preference[1] = preference2;
				LookupHeuristic heu = new LookupHeuristic(gmFile);
				qpptw = new CCPamoa2(tg, heu, tte,fce, preference, confidencelevel,confi2, uncertaintylevel,EarliestTimestamp,LatestTimestamp);
				System.out.println("============ load down =============");
		}
		else {
			qpptw = new QPPTWOriginal(tg, tte);
			
			if (bufferSpeed > 0) {
				((QPPTWOriginal)qpptw).setBufferSpeedVariationMS(bufferSpeed);// NOTICE: the buffer would affect the results!!!
			}
		}
		// ========================= end of Model init =========================

//		PrintStream taxitimeSummaryOut = null;
//		PrintStream fuelcostSummaryOut = null;
		PrintStream schedulingresultsDetailOut = null; //added XW
		PrintStream simulatorDetailOut = null;
		PrintStream simulatorSummaryOut = null;
		PrintStream simulatorAircraftMovementsOut = null;
		boolean parallel = true;
		try {
			// To record results
			simulatorSummaryOut = new PrintStream(new FileOutputStream(outputPrefix + "_SimulatorSummary.txt"));
			if (outputSchedulingResultsDetail)
				if (parallel) {
			schedulingresultsDetailOut = new PrintStream(new FileOutputStream(outputPrefix + "_SchedulingResults.txt"));}
				else {
					schedulingresultsDetailOut = new PrintStream(new FileOutputStream(outputPrefix + "_SchedulingResults_no_parellel.txt"));
				}
//			taxitimeSummaryOut = new PrintStream(new FileOutputStream(outputPrefix + "_taxitime.txt"));
//			fuelcostSummaryOut = new PrintStream(new FileOutputStream(outputPrefix + "_fuelcost.txt"));
		} catch (IOException e) {
			System.err.println("Error opening qpptw end times file for writing:");
			e.printStackTrace();
		}
		

		
		double totalTimeRouted = 0; double totalTimeRouted2 = 0; double totalfuelcost = 0; double totalfuelcost2 = 0;double totalWaitTime = 0; int totalWaitNumber = 0; double totalDelay = 0; double largestDelay = 0; double totalDistance = 0; double totalMinimalDistance = 0; double totalMinimalTime = 0; int count = 0;
		Set<Aircraft> acSet = as.getAircraftsForTimePeriod(start, end);
		Aircraft[] toRoute = acSet.toArray(new Aircraft[acSet.size()]);
		Arrays.sort(toRoute, new Aircraft.NaturalAircraftSequenceComparator(fuzzyMetric));
		
		// to store all our computed timing data
		Map<Aircraft, AircraftTimingData> aircraftTimingData = new TreeMap<Aircraft, Tests.AircraftTimingData>(); 
		
		
		if (outputQPPTWAircraftMovementDetail) {
			System.out.println("============ Timings determined by QPPTW =============");
			System.out.println("NB - 'wait' is AC stopped because of another AC, 'delay' is that plus the extra time taken if using a longer route than necessary");
			System.out.println("ACID\tACType\tspeedCoeff\tstart\tend\ttime\tshortestRouteTime\tdelay\twait\twaitDetail\tstartNodeVisitTimePeriod\tendNodeVisitTimePeriod");
		}
		
		if (simulatorSummaryOut != null) {
			// add membership uncertainty here so we can concat all the files later
			String s = "rpt, seed, membershipUncertainty, thisSimtotalTaxiTimeMeasured, thisSimtotalFuelCost, thisSimTotalVariationOnRoutedTime, thisSimTotalVariationOnMinimumTime, thisSimTotalVariationOnRoutedTimeAdjustedForSpeed, thisSimTotalVariationOnUnimpededTime, thisSimTotalDelayOverRoutedTime, thisSimTotalDelayOverMinimumTime, thisSimTotalDelayOverRoutedTimeAdjustedForSpeed, thisSimTotalDelayOverUnimpededTime, thisSimTotalSpeedupOverRoutedTime, thisSimTotalSpeedupOverMinimumTime, thisSimTotalSpeedupOverRoutedTimeAdjustedForSpeed, thisSimTotalSpeedupOverUnimpededTime, thisCountDelayedOverRouted, thisCountDelayOverRoutedMorethan10s, thisCountDelayedOverRoutedAdjustedForSpeed, thisCountDelayOverRoutedMorethan10sAdjustedForSpeed, thisCountDelayedOverUnimpeded, thisCountDelayOverUnimpededMorethan10s, thisCountSpedupOverRouted, thisCountSpedupOverRoutedAdjustedForSpeed, thisCountSpedupOverUnimpeded, thisCountACNotStarting, thisCountACNotCompleting, thisSimNumWaits, thisCountDelayOverUnimpededMorethan30s, thisCountDelayOverMinMorethan30s, thisCountDelayOverRoutedMorethan30s, outputPrefix";
			simulatorSummaryOut.println(s);
		}

        //============ Algorithm init========================
		
		
		long[] runTimes = new long[1];
		List<Aircraft> notRouted = new ArrayList<Aircraft>();
//		PrintStream time_count = null;
		PrintStream route_record = null;
		PrintStream values_record = null;
//		PrintStream time_count2 = null;
		boolean record = true;
		PrintStream best_route_record = null;
		PrintStream best_values_record = null;
		if (record) {
		try {
//			File outputFile1;
//			File outputFile4;
//			if (parallel){
//		    outputFile1 = new File(outputPrefix + "_time_count_parallel.txt");
//		    outputFile4 = new File(outputPrefix + "_time_count2_parallel.txt");
//		    }
//			else {
//			outputFile1 = new File(outputPrefix + "_time_count_sequential.txt");
//			outputFile4 = new File(outputPrefix + "_time_count2_sequential.txt");
//			}
//			time_count = new PrintStream(new FileOutputStream(outputFile1));
		    File outputFile2 = new File(outputPrefix + "_route_record.txt");
		    route_record = new PrintStream(new FileOutputStream(outputFile2));
		    File outputFile3 = new File(outputPrefix + "_values_record.txt");
		    values_record = new PrintStream(new FileOutputStream(outputFile3));
//		    time_count2 = new PrintStream(new FileOutputStream(outputFile4));
		    File outputFile5 = new File(outputPrefix + "_best_route_record.txt");
		    best_route_record = new PrintStream(new FileOutputStream(outputFile5));
		    File outputFile6 = new File(outputPrefix + "_best_values_record.txt");
		    best_values_record = new PrintStream(new FileOutputStream(outputFile6));
		} catch (IOException e) {
		    System.err.println("Error opening time_count or route_record file for writing:");
		    e.printStackTrace();
		}}
		long routing_time = 0;
		for (int i = 0; i < runTimes.length; i++) {
			long timeAtStart = System.currentTimeMillis();
			for (Aircraft a : toRoute) {
//				System.out.println(a.getId());
				Route r;
				long timeAtStart1 = System.currentTimeMillis();
				if(MOCCP_AMOA || bool_AMOA || bool_AMOA2) {
					CCPamoa2 qpptw_ccp = (CCPamoa2) qpptw;
					r = qpptw_ccp.allocateRoutes(a, a.getType() == Type.DEPARTURE, operatingMode, route_record, values_record, best_route_record, parallel);}
				else {
					r = qpptw.allocateRoute(a, a.getType() == Type.DEPARTURE, operatingMode);
				}
				routing_time += System.currentTimeMillis()- timeAtStart1;
//				double testwaittime = r.getTotalWaitTime();
//				if (testwaittime>0)
//				{
//					 for (Route.EdgeReservation er: r.getEdgeReservations()){
//						 
//							 //if (er.getWaitTime()>0)
//							 {System.out.println("edge: " + er.getEdge().getName());
//							 System.out.println("waittime: " + er.getWaitTime());
//							 System.out.println("transit: " + er.getTimePeriod().getA().modal() + "  " + er.getTimePeriod().getB().modal() + " duration: " + er.getTimePeriod().getDuration().modal());}
//							 boolean contain = false;
//							 for (TimeWindow Fj_eL : er.getEdge().getSetOfSortedTimeWindows()) {
//								 if (Fj_eL.getStartTime().modal() == er.getTimePeriod().getA().modal() || Fj_eL.getEndTime().modal() == er.getTimePeriod().getB().modal()) 
//									 System.out.println("[BUGS HERE!!!!!!!!!!!!!]");
//								 if (Fj_eL.getStartTime().modal() <= er.getTimePeriod().getA().modal()) 
//								 System.out.println("TW: [ " + Fj_eL.getStartTime().modal() + ", " + Fj_eL.getEndTime().modal() + " ]"+ " " + (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal()));
//								 if (Fj_eL.getStartTime().modal() <= er.getTimePeriod().getA().modal() && Fj_eL.getEndTime().modal() >= er.getTimePeriod().getB().modal()) 
//								 {contain = true; break;}
//							 }
//							 if (contain)
//							 {
//								 System.out.println("Satifiy time windows!");
//							 }
//							 else  System.out.println("WRONG!!!!");
//							 }	
//							 
////							 boolean contain = false;
////							 for (TimeWindow Fj_eL : er.getEdge().getSetOfSortedTimeWindows()) {
////								 if (Fj_eL.getEndTime().modal() >= er.getTimePeriod().getB().modal()) 
////									 {System.out.println("TW: [ " + Fj_eL.getStartTime().modal() + ", " + Fj_eL.getEndTime().modal() + " ]"+ " " + (Fj_eL.getEndTime().modal() - Fj_eL.getStartTime().modal()));
////									break;}
////							 }							 
////							 System.out.println("========");
////					 } 
//				}

				if (r != null) {
					
					a.setRoute(r);
                    //update time windows
					qpptw.readjustTimeWindows(r, a);

					// this sets up the edges with the expected time for traversal assuming no obstacles
					r.updateUnimpededEdgeTimes(tte, a.getType(), operatingMode, 1.0, 0.5);
					
					totalDistance += r.getLength();
					NodeVisit startNV = r.getNodeVisits().get(0);
					NodeVisit endNV = r.getNodeVisits().get(r.getNodeVisits().size() - 1);
					
					MembershipFn startTime;
					MembershipFn endTime;
					
					if (qpptw instanceof QPPTWOriginal || qpptw instanceof CCPalgorithm || qpptw instanceof CCPamoa) {
						startTime = (a.getType() == Type.DEPARTURE) ? startNV.getTimePeriod().getB() : startNV.getTimePeriod().getA();
						endTime = (a.getType() == Type.DEPARTURE) ? endNV.getTimePeriod().getB() : endNV.getTimePeriod().getA();
					} else {
						startTime = startNV.getTimePeriod().getA(); // new means of setting up departure routes means we treat both arrs/deps the same
						endTime = endNV.getTimePeriod().getA();
					}
					
					// if it's a departure, we now want to set the pushback time
					if (a.getType() == Type.DEPARTURE) {
						a.setOriginTime(startTime);
					} else {
						a.setDestinationTime(endTime);
					}
					double time = 0;
					double fuelcost = 0;
					time = r.getTaxiTimeFuelCost()[0];
					fuelcost = r.getTaxiTimeFuelCost()[1];
//					taxitimeSummaryOut.println(time);
//					fuelcostSummaryOut.println(fuelcost);
					totalfuelcost += fuelcost;
					
					double time2 = fuzzyMetric.compute(endTime, 1) - fuzzyMetric.compute(startTime, 1);
					totalTimeRouted += time; 
					totalTimeRouted2 += time2;
					long waitTime = r.getTotalWaitTime();
					totalfuelcost2 += r.getTotalUnimpededTime()[1] + waitTime/1000*HOLD_FUEL_FLOW;
					totalWaitTime += waitTime;
					int waitNumber = r.getTotalWaitNumber();
					totalWaitNumber += waitNumber;
//					totalfuelcost += ((time-waitTime)/1000)*CONSTANT_FUEL_FLOW + waitTime/1000*HOLD_FUEL_FLOW + (r.getLength()/((time-waitTime)/1000))*ACC_FUEL_FLOW*waitNumber;
//					totalfuelcost += 100/((time-waitTime)/1000/70)*70*CONSTANT_FUEL_FLOW + waitTime/1000*HOLD_FUEL_FLOW;
					List<Edge> minPath = tg.getDijkstraShortestPathBetweenNodes(a.getOriginNode(), a.getDestinationNode());
					long minDistance = 0;
					for (Edge e : minPath) {
						minDistance += e.getLength();
					}
					totalMinimalDistance += minDistance;
					// wrong function to calculate taxi time for departure flight
//					TimeEstimate shortestRouteTime = tte.estimateTime(a.getOriginNode(), a.getDestinationNode(), minPath, null, a.getType(), operatingMode);
//					totalMinimalTime += shortestRouteTime.getProbableTime();
//					double delay = (time - shortestRouteTime.getProbableTime());
					long shortestRouteTime = (long) (minDistance/MAX_SPEED_MS *1000);
					totalMinimalTime += shortestRouteTime;
					double delay = (time - shortestRouteTime);
					TimeEstimate shortestRoutedT = new TimeEstimate(shortestRouteTime,shortestRouteTime,shortestRouteTime);
					
//					System.out.println("Aircraft "+ nbAC + "for "+ (a.getType() == Type.DEPARTURE? "departure":"arrival"));
//					System.out.println("route distance: " + r.getLength());
//					System.out.println("route taxi time: " + time);
//					System.out.println("taxi start time: " + startTime.modal());
//					System.out.println("Wait time: " + r.getTotalWaitTime());


		

					totalDelay += delay;
					
					if (delay > largestDelay) {
						largestDelay = delay;
					}
					
					AircraftTimingData atd = new AircraftTimingData();
					atd.minTime = shortestRoutedT;
					atd.routedTime = time;
					atd.minLength = minDistance;
					aircraftTimingData.put(a, atd);   //Jiaxing 09/04/2025
					
					count++;
					
					if (outputQPPTWAircraftMovementDetail) {
						String debugWaits = waitTime > 0 ? r.debugWaits() : "n/a";
						System.out.println(a.getId() + "\t" + a.getType() + "\t" + a.getSpeedCoefficient() + "\t" + startTime + "\t" + endTime + "\t" + time + "\t" + shortestRouteTime + "\t" + delay + "\t" + waitTime + "\t" + debugWaits + "\t" + a.getRoute().getNodeVisits().get(0).getTimePeriod() + "\t" + a.getRoute().getNodeVisits().get(a.getRoute().getNodeVisits().size() - 1).getTimePeriod());
					}
				} else {
					notRouted.add(a);
					System.out.println(a.getId());
				}
			}
			tg.initialiseTimeWindows(as.getEarliestTimestamp() - 24*60*60*1000, as.getLatestTimestamp() + 2*24*60*60*1000);
			runTimes[i] = System.currentTimeMillis() - timeAtStart;
		}
		
//		if (time_count != null) {
//			time_count.close();
//		}
//		
//		if (time_count2 != null) {
//			time_count2.close();
//		}
		
		if (route_record != null) {
			route_record.close();
		}
		
		if (values_record != null) {
			values_record.close();
		}
		
		if (best_route_record != null) {
			best_route_record.close();
		}
//		
		
		System.out.println("POST REROUTING START....");
		
		long runReroutTime;


		long timeAtStart = System.currentTimeMillis();
		// Reroutings
//		if (false) { // if TRUE, we will use local heuristic (see paper for definition of the local heuristic) to improve the routing results.
//		//local heuristic
//		toRoute = qpptw.PostRerouting(toRoute, as);
//		aircraftTimingData = new TreeMap<Aircraft, Tests.AircraftTimingData>(); 
//		totalTimeRouted = 0;  totalWaitTime = 0;  totalDelay = 0;  largestDelay = 0;  
//		totalDistance = 0;  totalMinimalDistance = 0;  totalMinimalTime = 0; count = 0;		
//		for (Aircraft a : toRoute) {
//			Route r = a.getRoute();
//			if (r != null) {
//				
//				a.setRoute(r);
//				r.updateUnimpededEdgeTimes(tte, a.getType(), operatingMode, 1.0, 0.5);				
//				totalDistance += r.getLength();
//				NodeVisit startNV = r.getNodeVisits().get(0);
//				NodeVisit endNV = r.getNodeVisits().get(r.getNodeVisits().size() - 1);
//				
//				MembershipFn startTime;
//				MembershipFn endTime;
//				
//				startTime = (a.getType() == Type.DEPARTURE) ? startNV.getTimePeriod().getB() : startNV.getTimePeriod().getA();
//				endTime = (a.getType() == Type.DEPARTURE) ? endNV.getTimePeriod().getB() : endNV.getTimePeriod().getA();
//				
//				// if it's a departure, we now want to set the pushback time
//				if (a.getType() == Type.DEPARTURE) {
//					a.setOriginTime(startTime);
//				} else {
//					a.setDestinationTime(endTime);
//				}
//				
//				double time = fuzzyMetric.compute(endTime, 1) - fuzzyMetric.compute(startTime, 1);
//				totalTimeRouted += time;
//				long waitTime = r.getTotalWaitTime();
//				totalWaitTime += waitTime;
//				List<Edge> minPath = tg.getDijkstraShortestPathBetweenNodes(a.getOriginNode(), a.getDestinationNode());
//				double minDistance = 0;
//				for (Edge e : minPath) {
//					minDistance += e.getLength();
//				}
//				totalMinimalDistance += minDistance;
//				// wrong function to calculate taxi time for departure flight
//				TimeEstimate shortestRouteTime = tte.estimateTime(a.getOriginNode(), a.getDestinationNode(), minPath, null, a.getType(), operatingMode);
//				totalMinimalTime += shortestRouteTime.getProbableTime();
//				double delay = (time - shortestRouteTime.getProbableTime());
//				
//				totalDelay += delay;
//				
//				if (delay > largestDelay) {
//					largestDelay = delay;
//				}
//				
//				AircraftTimingData atd = new AircraftTimingData();
//				atd.minTime = shortestRouteTime;
//				atd.routedTime = time;
//				atd.minLength = minDistance;
//				aircraftTimingData.put(a, atd);
//				
//				count++;
//			}
//		}
//		}
		runReroutTime = System.currentTimeMillis() - timeAtStart;
		
		if (schedulingresultsDetailOut != null) {
			// add membership uncertainty here so we can concat all the files later
			String s = "rpt, seed, membershipUncertainty, thisSimtotalTaxiTimeMeasured, thisSimTotalVariationOnRoutedTime, thisSimTotalVariationOnMinimumTime, thisSimTotalVariationOnRoutedTimeAdjustedForSpeed, thisSimTotalVariationOnUnimpededTime, thisSimTotalDelayOverRoutedTime, thisSimTotalDelayOverMinimumTime, thisSimTotalDelayOverRoutedTimeAdjustedForSpeed, thisSimTotalDelayOverUnimpededTime, thisSimTotalSpeedupOverRoutedTime, thisSimTotalSpeedupOverMinimumTime, thisSimTotalSpeedupOverRoutedTimeAdjustedForSpeed, thisSimTotalSpeedupOverUnimpededTime, thisCountDelayedOverRouted, thisCountDelayOverRoutedMorethan10s, thisCountDelayedOverRoutedAdjustedForSpeed, thisCountDelayOverRoutedMorethan10sAdjustedForSpeed, thisCountDelayedOverUnimpeded, thisCountDelayOverUnimpededMorethan10s, thisCountSpedupOverRouted, thisCountSpedupOverRoutedAdjustedForSpeed, thisCountSpedupOverUnimpeded, thisCountACNotStarting, thisCountACNotCompleting, thisSimNumWaits, thisCountDelayOverUnimpededMorethan30s, thisCountDelayOverMinMorethan30s, thisCountDelayOverRoutedMorethan30s, outputPrefix";
			schedulingresultsDetailOut.println(s);
			
			schedulingresultsDetailOut.println("=======================");
			schedulingresultsDetailOut.println("ConfidenceLevel1: " + confidencelevel);
			schedulingresultsDetailOut.println("ConfidenceLevel2: " + confi2);
			schedulingresultsDetailOut.println("Preference1: " + preference1);
			schedulingresultsDetailOut.println("Preference2: " + preference2);
			schedulingresultsDetailOut.println("UncertaintyLevel: " + uncertaintylevel);
			schedulingresultsDetailOut.println("Mean QPPTW run time:" + ArrayTools.mean(runTimes));
			schedulingresultsDetailOut.println("Routing time:" + routing_time);
			schedulingresultsDetailOut.println("Reroute run time:" + runReroutTime);
			schedulingresultsDetailOut.println("Entire routing run time:" + (ArrayTools.mean(runTimes)+runReroutTime));
			schedulingresultsDetailOut.println("Reroute run time:" + runReroutTime);
			schedulingresultsDetailOut.println("TTE call count:\t" + tte.getCallCount());
			schedulingresultsDetailOut.println("TTE call time:\t" + tte.getCallTime());
			schedulingresultsDetailOut.println("Total number of AC routed:\t" + count + " out of " + toRoute.length);
			schedulingresultsDetailOut.println("Total routed taxi time\t" + totalTimeRouted);
			schedulingresultsDetailOut.println("Average routed taxi time\t" + (((double)totalTimeRouted) / count));
			schedulingresultsDetailOut.println("Total wait number" + totalWaitNumber);
			schedulingresultsDetailOut.println("Average wait number" + (((double)totalWaitNumber) / count));
			schedulingresultsDetailOut.println("Total fuel consumption" + totalfuelcost);
			schedulingresultsDetailOut.println("Average fuel consumption" + (((double)totalfuelcost) / count));
			schedulingresultsDetailOut.println("Total min taxi time:\t" + totalMinimalTime);
			schedulingresultsDetailOut.println("Average min taxi time:\t" + (((double)totalMinimalTime) / count));
			schedulingresultsDetailOut.println("Total wait time:\t" + totalWaitTime);
			schedulingresultsDetailOut.println("Average wait time:\t" + (((double)totalWaitTime) / count));
			schedulingresultsDetailOut.println("Total delay over fastest possible time:\t" + totalDelay);
			schedulingresultsDetailOut.println("Average delay over fastest possible time:\t" + (((double)totalDelay) / count));
			schedulingresultsDetailOut.println("Largest single delay:\t" + largestDelay);
			schedulingresultsDetailOut.println("Total distance:\t" + totalDistance);
			schedulingresultsDetailOut.println("Total min distance:\t" + totalMinimalDistance);
			schedulingresultsDetailOut.println("Total extra distance:\t" + (totalDistance - totalMinimalDistance));
			schedulingresultsDetailOut.println("Average extra distance:\t" + (((double)(totalDistance - totalMinimalDistance)) / count));
//			if (MOCCP_AMOA){
//				schedulingresultsDetailOut.println("Total routed fuel cost:" + totalTimeRouted);
//			    schedulingresultsDetailOut.println("Average routed fuel cost:" + (((double)totalTimeRouted) / count));
//			}
			System.out.println("Not routed:" + (notRouted.isEmpty()?" (none)":""));
		}
		
		System.out.println("=======================");
		System.out.println("ConfidenceLevel: " + confidencelevel);
		System.out.println("ConfidenceLeve2: " + confi2);
		System.out.println("UncertaintyLevel: " + uncertaintylevel);
		System.out.println("Mean QPPTW run time:" + ArrayTools.mean(runTimes));
		System.out.println("Routing time:" + routing_time);
		System.out.println("TTE call count:\t" + tte.getCallCount());
		System.out.println("TTE call time:\t" + tte.getCallTime());
		System.out.println("Total number of AC routed:\t" + count + " out of " + toRoute.length);
		System.out.println("Total routed taxi time\t" + totalTimeRouted);
		System.out.println("Average routed taxi time\t" + (((double)totalTimeRouted) / count));
		System.out.println("Total wait number" + totalWaitNumber);
		System.out.println("Average wait number" + (((double)totalWaitNumber) / count));
		System.out.println("Total fuel consumption" + totalfuelcost);
		System.out.println("Average fuel consumption" + (((double)totalfuelcost) / count));
		System.out.println("Total min taxi time:\t" + totalMinimalTime);
		System.out.println("Average min taxi time:\t" + (((double)totalMinimalTime) / count));
		System.out.println("Total wait time:\t" + totalWaitTime);
		System.out.println("Average wait time:\t" + (((double)totalWaitTime) / count));
		System.out.println("Total delay over fastest possible time:\t" + totalDelay);
		System.out.println("Average delay over fastest possible time:\t" + (((double)totalDelay) / count));
		System.out.println("Largest single delay:\t" + largestDelay);
		System.out.println("Total distance:\t" + totalDistance);
		System.out.println("Total min distance:\t" + totalMinimalDistance);
		System.out.println("Total extra distance:\t" + (totalDistance - totalMinimalDistance));
		System.out.println("Average extra distance:\t" + (((double)(totalDistance - totalMinimalDistance)) / count));
		
		System.out.println("Not routed:" + (notRouted.isEmpty()?" (none)":""));
		for (Aircraft a : notRouted) {
			System.out.println(a);
		}
		
		/*
		for (Aircraft a : toRoute) {
			System.out.println(a);
			System.out.println(a.getRoute().debugRouteReadable());
		}
		*/

		if (writeRoutesToKML) {
			routeEdgesToKML(outputPrefix + "_Routes", toRoute);
		}
		
		if (noSimulator) {
			System.out.println("Done routing.");
			return;
			//System.exit(0);
		} else {
			System.out.println("Done routing. Now to simulation...");
		}
		
		

		long simStart = Math.max(0, start - paddingToAddToEndsOfSimulatorRun);
		long simEnd = end + paddingToAddToEndsOfSimulatorRun;
		
//		for (Aircraft a : toRoute) {
//			System.out.println(a + " will start at " + sdf.format(a.originTime.modal()));
//		}
		
//		System.out.println("Beginning simulation... (" + sdf.format(simStart) + "-" + sdf.format(simEnd) + ")");
//		Simulator sim = new Simulator(simStart, simEnd, simInterval, toRoute, tg, tte);
//		sim.enableDebugMessages(false);
//		sim.enableProgressOutput(true);
//		sim.setOutputProgressEvery(simOutputEvery);
//		sim.run();
//		sim.toKML(outputPrefix + "_Simulated", simTimeIntervalForKML);
//		System.out.println("Simulation complete.");
//		
//	
		long simTotalTimeMeasured = 0;
		long simTotalfuelcost = 0;
		long simTotalDelayOverMinimumTime = 0;
		long simTotalDelayOverRoutedTime = 0;
		long simTotalDelayOverRoutedTimeAdjustedForSpeed = 0;
		long simTotalDelayOverUnimpededTime = 0;
		long simTotalSpeedupOverMinimumTime = 0;
		long simTotalSpeedupOverRoutedTime = 0;
		long simTotalSpeedupOverRoutedTimeAdjustedForSpeed = 0;
		long simTotalSpeedupOverUnimpededTime = 0;
		long simTotalVariationOnRoutedTime = 0;
		long simTotalVariationOnRoutedTimeAdjustedForSpeed = 0;
		long simTotalVariationOnUnimpededTime = 0;
		long simTotalVariationOnMinimumTime = 0;
		int simTotalWaits = 0;
		long simTotalWaitTime = 0;
		int countDelayedOverRouted = 0;
		int countDelayOverRoutedMorethan10s = 0;
		int countSpedupOverRouted = 0;
		int countDelayedOverRoutedAdjustedForSpeed = 0;
		int countDelayOverRoutedMorethan10sAdjustedForSpeed = 0;
		int countSpedupOverRoutedAdjustedForSpeed = 0;
		int countDelayedOverUnimpeded = 0;
		int countDelayOverUnimpededMorethan10s = 0;
		int countSpedupOverUnimpeded = 0;
		int countACNotStarting = 0;
		int countACNotCompleting = 0;
		
		//xw added
		
		int countDelayOverUnimpededMorethan30s = 0;
		int countDelayOverRoutedMorethan30s = 0;
		int countCountDelayOverMinMorethan30s = 0;
	
		// now repeat simulator runs, with speeds varied a bit
		simTotalTimeMeasured = 0;
		simTotalDelayOverMinimumTime = 0;
		simTotalDelayOverRoutedTime = 0;
		simTotalDelayOverRoutedTimeAdjustedForSpeed = 0;
		simTotalDelayOverUnimpededTime = 0;
		simTotalSpeedupOverMinimumTime = 0;
		simTotalSpeedupOverRoutedTime = 0;
		simTotalSpeedupOverRoutedTimeAdjustedForSpeed = 0;
		simTotalSpeedupOverUnimpededTime = 0;
		simTotalVariationOnRoutedTime = 0;
		simTotalVariationOnRoutedTimeAdjustedForSpeed = 0;
		simTotalVariationOnUnimpededTime = 0;
		simTotalVariationOnMinimumTime = 0;
		simTotalWaits = 0;
		simTotalWaitTime = 0;
		countDelayedOverRouted = 0;
		countDelayOverRoutedMorethan10s = 0;
		countSpedupOverRouted = 0;
		countDelayedOverRoutedAdjustedForSpeed = 0;
		countDelayOverRoutedMorethan10sAdjustedForSpeed = 0;
		countSpedupOverRoutedAdjustedForSpeed = 0;
		countDelayedOverUnimpeded = 0;
		countDelayOverUnimpededMorethan10s = 0;
		countSpedupOverUnimpeded = 0;
		countACNotStarting = 0;
		countACNotCompleting = 0;
		int max = 60;
		int min = 31;
		ArrayList<Integer> result  = new ArrayList<>();
		for (int rpt = 0; rpt < simRepeats && result.size() < (max - min + 1); rpt++) {
			int seed = simRepeatSeed + rpt;
			Random r = new Random(seed);
			int num;
		    do {
		        num = r.nextInt(max - min + 1) + min;  // Correct range: [31, 60]
		    } while (result.contains(num));  // Ensure uniqueness
		    
		    result.add(num);
			String Scenario_num = String.valueOf(num);  //  Select one scenario randomly; Jiaxing
			TaxiTimeEstimator tte2 = new LookupTaxiTimeEstimator(arr, Scenario_num);
			((LookupTaxiTimeEstimator)tte2).readNextEdgeTimes(dep, Scenario_num);
			FuelCostEstimator fce2 = new LookupFuelCostEstimator(arr, Scenario_num);
			((LookupFuelCostEstimator)fce2).readNextEdgeCosts(dep, Scenario_num);
			
			System.out.println("Simulation repeat number:" + rpt + ", seed:" + seed);
			if (outputSimulationAircraftMovementDetail) {
				System.out.println("-------------Simulation results-------------");
				System.out.println("NB - there will be some rounding errors here due to float/long conversions - so delays have an error of up to a few 10s of ms");
				System.out.println("ACID\tspeedCoeff\tmembershipUncertainty\tstart\tend\ttime\tminTime\tvariationOnMin\troutedTime\tvariationOnRouted\troutedTimeAdjustedForSpeed\tvariationOnRTAdjustedForSpeed\tTotalUnimpededTime\tvariationOnUT\trouteLength\tminRouteLength\twaitCount");
			}
			
			// keep track of values for this repeat
			double thisSimtotalTaxiTimeMeasured = 0;
			double thisSimfuelcost = 0;
			double thisSimTotalDelayOverMinimumTime = 0;
			double thisSimTotalDelayOverRoutedTime = 0;
			double thisSimTotalDelayOverRoutedTimeAdjustedForSpeed = 0;
			double thisSimTotalDelayOverUnimpededTime = 0;
			double thisSimTotalSpeedupOverMinimumTime = 0;
			double thisSimTotalSpeedupOverRoutedTime = 0;
			double thisSimTotalSpeedupOverRoutedTimeAdjustedForSpeed = 0;
			double thisSimTotalSpeedupOverUnimpededTime = 0;
			double thisSimTotalVariationOnRoutedTime = 0;
			double thisSimTotalVariationOnRoutedTimeAdjustedForSpeed = 0;
			double thisSimTotalVariationOnUnimpededTime = 0;
			double thisSimTotalVariationOnMinimumTime = 0;
			double thisSimWaitTime = 0;
			int thisSimNumWaits = 0;
			int thisCountDelayedOverRouted = 0;
			int thisCountDelayOverRoutedMorethan10s = 0;
			int thisCountSpedupOverRouted = 0;
			int thisCountDelayedOverRoutedAdjustedForSpeed = 0;
			int thisCountDelayOverRoutedMorethan10sAdjustedForSpeed = 0;
			int thisCountSpedupOverRoutedAdjustedForSpeed = 0;
			int thisCountDelayedOverUnimpeded = 0;
			int thisCountDelayOverUnimpededMorethan10s = 0;
			int thisCountSpedupOverUnimpeded = 0;
			int thisCountACNotStarting = 0;
			int thisCountACNotCompleting = 0;
			
			//xw added
			int thisCountDelayOverUnimpededMorethan30s = 0;
			int thisCountDelayOverMinMorethan30s = 0;
			int thisCountDelayOverRoutedMorethan30s = 0;

			int ccc = 0;
			// vary AC speeds
			for (Aircraft a : toRoute) {
				a.setSpeedCoefficient(1.0 + (r.nextDouble() * (r.nextBoolean()?simSpeedUpper:simSpeedLower))); // either add up to 1, or subtract up to 0.2 (so speed coeffs from 0.8 to 2.0)

				double mu = 0.5 + (r.nextDouble() * (r.nextBoolean() ? 1 : -1 ) * membershipUncertainty); // so if membershipUncertainty is in (0,0.5), mu is in 0,1
				a.setMembershipUncertainty(mu);
					
//				double testtt = aircraftTimingData.get(a).minTime.getProbableTime();
//				TimeEstimate esss = aircraftTimingData.get(a).minTime;
//				double routedTimetest = aircraftTimingData.get(a).routedTime;
//				double testTime = Route.calcAdjustedTime(aircraftTimingData.get(a).minTime, a.getSpeedCoefficient(), a.getMembershipUncertainty());
//				
				// this sets up the edges with the expected time for traversal assuming no obstacles
				if(MOCCP_AMOA||bool_AMOA||bool_AMOA2||CCP_QPPTW) {
					a.getRoute().updateUnimpededEdgeTimes2(tte2, fce2, a.getType(), operatingMode);
				}else {
				a.getRoute().updateUnimpededEdgeTimes(tte, a.getType(), operatingMode, a.getSpeedCoefficient(), mu);   // Update unimpededEdgeTime and unimpededEdgeSpeed Jiaxing
				}
				a.setCompletedMovement(false); // starting again...
			}
			
			Simulator sim2 = new Simulator(simStart, simEnd, simInterval, toRoute, tg, tte);
			sim2.enableDebugMessages(true);
			sim2.enableJeepProgressOutput(true);
			sim2.setAircraftPositionsOut(simulatorAircraftMovementsOut);
			sim2.run();
			
			for (Aircraft a : toRoute) {
				if (a.getTimeStartedMovement() < 0) {
					thisCountACNotStarting++;
					countACNotStarting++;
				}
				if (a.getTimeCompletedMovement() < 0) {
					thisCountACNotCompleting++;
					countACNotCompleting++;
				}
				
				double journeyTime = a.getTimeCompletedMovement() - a.getTimeStartedMovement();
				
				

				
				// this probably needs calc'd in the simulator, but not all that simple to do, and possibly unnecessary.
				//long waitTime = journeyTime - tte.estimateTime(a.getOriginNode(), a.getDestinationNode(), a.getRoute().getEdges()).getProbableTime();
				
				double minTime = Route.calcAdjustedTime(aircraftTimingData.get(a).minTime, a.getSpeedCoefficient(), a.getMembershipUncertainty());
				double minLength = aircraftTimingData.get(a).minLength;
				double length = a.getRoute().getLength();
				double vel = length/(journeyTime/1000);
				int numWaits = a.getNumberOfWaits();
				double timeWait = a.getWaitTime();
//				double simfuelCost = ((journeyTime/1000-numWaits*0.1))*CONSTANT_FUEL_FLOW + numWaits*0.1*HOLD_FUEL_FLOW + numWaits*(vel/MAX_ACC)*ACC_FUEL_FLOW;
				double routedTime = aircraftTimingData.get(a).routedTime;
				double routedTimeAdjustedForSpeed = (long)(routedTime * a.getSpeedCoefficient()); //<- was a divide, but SHOULD BE A MULTIPLY! //some "routed times" are way different to totalUnimpededTimes, like 2348434 vs 653665, that's because of waits in the routed time
				double variationOnMinTime = journeyTime - minTime;
				double variationOnRoutedTime = journeyTime - routedTime;
				double variationOnRoutedTimeAdjustedForSpeed = journeyTime - routedTimeAdjustedForSpeed;
				double unimpededTime = a.getRoute().getTotalUnimpededTime()[0];
				double variationOnUnimpededTime = journeyTime - unimpededTime;
				double simfuelCost = a.getRoute().getTotalUnimpededTime()[1]+ variationOnUnimpededTime/1000*HOLD_FUEL_FLOW;
				if (journeyTime<0) {
				System.out.println("journeyTime" + journeyTime);}
				if (simfuelCost<0) {
				System.out.println("simfuelCost" + simfuelCost);}
				thisSimtotalTaxiTimeMeasured += journeyTime;
				simTotalTimeMeasured += journeyTime;
				thisSimNumWaits += numWaits;
				simTotalWaits += numWaits;
				thisSimWaitTime += variationOnUnimpededTime;
				simTotalWaitTime += variationOnUnimpededTime;
				thisSimfuelcost += simfuelCost;
				simTotalfuelcost += simfuelCost;
				
				String aircraftID = a.getId(); // Or another unique identifier

				best_values_record.printf(
				    "%s,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%.2f,%.2f%n",
				    aircraftID,
				    a.getTimeStartedMovement(),
				    a.getTimeCompletedMovement(),
				    journeyTime,
				    unimpededTime,
				    variationOnUnimpededTime,
				    length,
				    numWaits,
				    timeWait,
				    simfuelCost
				);

				
				if (journeyTime > 0) { // ignore unfinished movements
					//simTotalWaitTime += waitTime;
					thisSimTotalVariationOnMinimumTime += variationOnMinTime;
					simTotalVariationOnMinimumTime += variationOnMinTime;
					thisSimTotalVariationOnRoutedTime += variationOnRoutedTime;
					simTotalVariationOnRoutedTime += variationOnRoutedTime;
					thisSimTotalVariationOnRoutedTimeAdjustedForSpeed += variationOnRoutedTimeAdjustedForSpeed;
					simTotalVariationOnRoutedTimeAdjustedForSpeed += variationOnRoutedTimeAdjustedForSpeed;
					thisSimTotalVariationOnUnimpededTime += variationOnUnimpededTime;
					simTotalVariationOnUnimpededTime += variationOnUnimpededTime;
					if (variationOnMinTime > 0) {
						thisSimTotalDelayOverMinimumTime += variationOnMinTime;
						simTotalDelayOverMinimumTime += variationOnMinTime;
						if (variationOnMinTime > 30000) {
							thisCountDelayOverMinMorethan30s++;
							countCountDelayOverMinMorethan30s++;
						}
					}
					if (variationOnRoutedTime > 0) {
						thisSimTotalDelayOverRoutedTime += variationOnRoutedTime;
						simTotalDelayOverRoutedTime += variationOnRoutedTime;
						thisCountDelayedOverRouted++;
						countDelayedOverRouted++;
						if (variationOnRoutedTime > 10000) {
							thisCountDelayOverRoutedMorethan10s++;
							countDelayOverRoutedMorethan10s++;
						}
						if (variationOnRoutedTime > 30000) {
							thisCountDelayOverRoutedMorethan30s++;
							countDelayOverRoutedMorethan30s++;
						}
					}
					if (variationOnRoutedTimeAdjustedForSpeed > 0) {
						thisSimTotalDelayOverRoutedTimeAdjustedForSpeed += variationOnRoutedTimeAdjustedForSpeed;
						simTotalDelayOverRoutedTimeAdjustedForSpeed += variationOnRoutedTimeAdjustedForSpeed;
						thisCountDelayedOverRoutedAdjustedForSpeed++;
						countDelayedOverRoutedAdjustedForSpeed++;
						if (variationOnRoutedTimeAdjustedForSpeed > 10000) {
							thisCountDelayOverRoutedMorethan10sAdjustedForSpeed++;
							countDelayOverRoutedMorethan10sAdjustedForSpeed++;
						}
					}
					if (variationOnUnimpededTime > 0) {
						thisSimTotalDelayOverUnimpededTime += variationOnUnimpededTime;
						simTotalDelayOverUnimpededTime += variationOnUnimpededTime;
						thisCountDelayedOverUnimpeded++;
						countDelayedOverUnimpeded++;
						if (variationOnUnimpededTime > 10000) {
							thisCountDelayOverUnimpededMorethan10s++;
							countDelayOverUnimpededMorethan10s++;
						}
						if (variationOnUnimpededTime > 30000) {
							thisCountDelayOverUnimpededMorethan30s++;
							countDelayOverUnimpededMorethan30s++;
						}
					}
					if (variationOnMinTime < 0) {
						thisSimTotalSpeedupOverMinimumTime += variationOnMinTime;
						simTotalSpeedupOverMinimumTime += variationOnMinTime;
					}
					if (variationOnRoutedTime < 0) {
						thisSimTotalSpeedupOverRoutedTime += variationOnRoutedTime;
						simTotalSpeedupOverRoutedTime += variationOnRoutedTime;
						thisCountSpedupOverRouted++;
						countSpedupOverRouted++;
					}
					if (variationOnRoutedTimeAdjustedForSpeed < 0) {
						thisSimTotalSpeedupOverRoutedTimeAdjustedForSpeed += variationOnRoutedTimeAdjustedForSpeed;
						simTotalSpeedupOverRoutedTimeAdjustedForSpeed += variationOnRoutedTimeAdjustedForSpeed;
						thisCountSpedupOverRoutedAdjustedForSpeed++;
						countSpedupOverRoutedAdjustedForSpeed++;
					}
					if (variationOnUnimpededTime < 0) {
						thisSimTotalSpeedupOverUnimpededTime += variationOnUnimpededTime;
						simTotalSpeedupOverUnimpededTime += variationOnUnimpededTime;
						thisCountSpedupOverUnimpeded++;
						countSpedupOverUnimpeded++;
					}
				}
				
				if (outputSimulationAircraftMovementDetail) {
					System.out.println(a.getId() + "\t" + a.getSpeedCoefficient() + "\t" + a.getMembershipUncertainty() + "\t" + a.getTimeStartedMovement() + "\t" + a.getTimeCompletedMovement() + "\t" + journeyTime + "\t" + minTime + "\t" + variationOnMinTime + "\t" + routedTime + "\t" + variationOnRoutedTime + "\t" + routedTimeAdjustedForSpeed + "\t" + variationOnRoutedTimeAdjustedForSpeed + "\t" + unimpededTime + "\t" + variationOnUnimpededTime + "\t" + length + "\t" + minLength + "\t" + numWaits);
				}
				if (simulatorDetailOut != null) {
					simulatorDetailOut.print(rpt + "\t" + seed + "\t"); // add sim repeat num. next line is just a copy of the System.out.println() above
					simulatorDetailOut.println(a.getId() + "\t" + a.getSpeedCoefficient() + "\t" + a.getMembershipUncertainty() + "\t" + a.getTimeStartedMovement() + "\t" + a.getTimeCompletedMovement() + "\t" + journeyTime + "\t" + minTime + "\t" + variationOnMinTime + "\t" + routedTime + "\t" + variationOnRoutedTime + "\t" + routedTimeAdjustedForSpeed + "\t" + variationOnRoutedTimeAdjustedForSpeed + "\t" + unimpededTime + "\t" + variationOnUnimpededTime + "\t" + length + "\t" + minLength + "\t" + numWaits);
				}
			} // this sim aircraft loop
			
			if (best_route_record != null) {
				best_route_record.close();
			}
			
			if (writeRoutesToKML) {
				sim2.toKML(outputPrefix + "_Simulated_rpt" + rpt + "_seed" + seed, simTimeIntervalForKML);
			}
			

			// TODO
			if (simulatorSummaryOut != null) {
				// add membership uncertainty here so we can concat all the files later
				String s = ArrayTools.toString(new Object[] {rpt, seed, membershipUncertainty, thisSimtotalTaxiTimeMeasured, thisSimfuelcost, thisSimTotalVariationOnRoutedTime, thisSimTotalVariationOnMinimumTime, thisSimTotalVariationOnRoutedTimeAdjustedForSpeed, thisSimTotalVariationOnUnimpededTime, thisSimTotalDelayOverRoutedTime, thisSimTotalDelayOverMinimumTime, thisSimTotalDelayOverRoutedTimeAdjustedForSpeed, thisSimTotalDelayOverUnimpededTime, thisSimTotalSpeedupOverRoutedTime, thisSimTotalSpeedupOverMinimumTime, thisSimTotalSpeedupOverRoutedTimeAdjustedForSpeed, thisSimTotalSpeedupOverUnimpededTime, thisCountDelayedOverRouted, thisCountDelayOverRoutedMorethan10s, thisCountDelayedOverRoutedAdjustedForSpeed, thisCountDelayOverRoutedMorethan10sAdjustedForSpeed, thisCountDelayedOverUnimpeded, thisCountDelayOverUnimpededMorethan10s, thisCountSpedupOverRouted, thisCountSpedupOverRoutedAdjustedForSpeed, thisCountSpedupOverUnimpeded, thisCountACNotStarting, thisCountACNotCompleting, thisSimNumWaits, thisCountDelayOverUnimpededMorethan30s, thisCountDelayOverMinMorethan30s, thisCountDelayOverRoutedMorethan30s, outputPrefix}, "\t");
				simulatorSummaryOut.println(s);
			}
		} // sim repeat loop 
		count *= simRepeats;
		System.out.println("-----------sim results:varied times------------");
		System.out.println("Total simulated taxi time\t" + (simTotalTimeMeasured / simRepeats));
		System.out.println("Average simulated taxi time\t" + ((double)simTotalTimeMeasured / count));
		System.out.println("Total simulated fuel consumption\t" + (simTotalfuelcost / simRepeats));
		System.out.println("Average simulated fuel consumption\t" + ((double)simTotalfuelcost / count));
		System.out.println("Total simulated variation on routed time\t" + (simTotalVariationOnRoutedTime / simRepeats));
		System.out.println("Average simulated variation on routed time\t" + ((double)simTotalVariationOnRoutedTime / count));
		System.out.println("Total simulated variation on minimum time\t" + (simTotalVariationOnMinimumTime / simRepeats));
		System.out.println("Average simulated variation on minimum time\t" + ((double)simTotalVariationOnMinimumTime/ count));
		System.out.println("Total simulated variation on routed time adjusted for speed\t" + (simTotalVariationOnRoutedTimeAdjustedForSpeed / simRepeats));
		System.out.println("Average simulated variation on routed time adjusted for speed\t" + ((double)simTotalVariationOnRoutedTimeAdjustedForSpeed / count));
		System.out.println("Total simulated variation on unimpeded time\t" + (simTotalVariationOnUnimpededTime / simRepeats));
		System.out.println("Average simulated variation on unimpeded time\t" + ((double)simTotalVariationOnUnimpededTime / count));
		System.out.println("Total simulated delay over routed time\t" + (simTotalDelayOverRoutedTime / simRepeats)); // time if speed was as expected
		System.out.println("Average simulated delay over routed time\t" + ((double)simTotalDelayOverRoutedTime / count));
		System.out.println("Total simulated delay over minimum time\t" + (simTotalDelayOverMinimumTime / simRepeats));
		System.out.println("Average simulated delay over minimum time\t" + ((double)simTotalDelayOverMinimumTime / count));	
		System.out.println("Total simulated delay over routed time adjusted for speed\t" + (simTotalDelayOverRoutedTimeAdjustedForSpeed / simRepeats));
		System.out.println("Average simulated delay over routed time adjusted for speed\t" + ((double)simTotalDelayOverRoutedTimeAdjustedForSpeed / count));
		System.out.println("Total simulated delay over unimpeded time\t" + (simTotalDelayOverUnimpededTime / simRepeats)); // time if speed was as expected
		System.out.println("Average simulated delay over unimpeded time\t" + ((double)simTotalDelayOverUnimpededTime / count));
		System.out.println("Total simulated speedup over routed time\t" + (simTotalSpeedupOverRoutedTime / simRepeats));
		System.out.println("Average simulated speedup over routed time\t" + ((double)simTotalSpeedupOverRoutedTime / count));
		System.out.println("Total simulated speedup over minimum time\t" + (simTotalSpeedupOverMinimumTime / simRepeats));
		System.out.println("Average simulated speedup over minimum time\t" + ((double)simTotalSpeedupOverMinimumTime / count));
		System.out.println("Total simulated speedup over routed time adjusted for speed\t" + (simTotalSpeedupOverRoutedTimeAdjustedForSpeed / simRepeats));
		System.out.println("Average simulated speedup over routed time adjusted for speed\t" + ((double)simTotalSpeedupOverRoutedTimeAdjustedForSpeed / count));
		System.out.println("Total simulated speedup over unimpeded time\t" + (simTotalSpeedupOverUnimpededTime / simRepeats));
		System.out.println("Average simulated speedup over unimpeded time\t" + ((double)simTotalSpeedupOverUnimpededTime / count));
		System.out.println("Total simulated wait time\t" + simTotalWaitTime / simRepeats);
		System.out.println("Average simulated wait time\t" + simTotalWaitTime / count);
		System.out.println("Total number of waits\t" + simTotalWaits / simRepeats);
		System.out.println("Average number of waits\t" + ((double)simTotalWaits / count));
		
		//xw added
		System.out.println("Aircraft delayed more than 30s over routed time:\t" + ((double)countDelayOverRoutedMorethan30s++) / simRepeats);
		System.out.println("Aircraft delayed more than 30s over min time:\t" + ((double)countCountDelayOverMinMorethan30s++) / simRepeats);
		System.out.println("Aircraft delayed more than 30s over unimpeded time:\t" + ((double)countDelayOverUnimpededMorethan30s++) / simRepeats);
		
		
		System.out.println("Aircraft delayed over routed time:\t" + ((double)countDelayedOverRouted) / simRepeats);
		System.out.println("Aircraft delayed more than 10s over routed time:\t" + ((double)countDelayOverRoutedMorethan10s) / simRepeats);
		System.out.println("Aircraft delayed over routed time adjusted for speed:\t" + ((double)countDelayedOverRoutedAdjustedForSpeed) / simRepeats);
		System.out.println("Aircraft delayed more than 10s over routed time adjusted for speed:\t" + ((double)countDelayOverRoutedMorethan10sAdjustedForSpeed) / simRepeats);
		System.out.println("Aircraft delayed over unimpeded time:\t" + ((double)countDelayedOverUnimpeded) / simRepeats);
		System.out.println("Aircraft delayed more than 10s over unimpeded time:\t" + ((double)countDelayOverUnimpededMorethan10s) / simRepeats);
		System.out.println("Aircraft sped up over routed time:\t" + ((double)countSpedupOverRouted) / simRepeats);
		System.out.println("Aircraft sped up over routed time adjusted for speed:\t" + ((double)countSpedupOverRoutedAdjustedForSpeed) / simRepeats);
		System.out.println("Aircraft sped up over unimpeded time:\t" + ((double)countSpedupOverUnimpeded) / simRepeats);
		System.out.println("Aircraft not starting:\t" + countACNotStarting);
		System.out.println("Aircraft not completing:\t" + countACNotCompleting);
				
		if (simulatorDetailOut != null) {
			simulatorDetailOut.close();
		}
		if (simulatorSummaryOut != null) {
			simulatorSummaryOut.close();
		}
		if (simulatorAircraftMovementsOut != null) {
			simulatorAircraftMovementsOut.close();
		}
		
		System.out.println("All done.");
		
	}

	@SuppressWarnings("unused")
	private static void graphNodesAndEdgesToKML(String filePrefix, TaxiwayGraph tg) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		final Document documentEdges = document.createAndAddDocument().withName(filePrefix + "Edges").withOpen(true);
		final Document documentNodes = document.createAndAddDocument().withName(filePrefix + "Nodes").withOpen(true);

		final Style styleNode = documentNodes.createAndAddStyle().withId("placemarkStyleNodes");
		styleNode.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ffff7777").withScale(1);
		final Style styleNodeRunway = documentNodes.createAndAddStyle().withId("placemarkStyleNodesRunway");
		styleNodeRunway.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ff77ff77").withScale(1);
		final Style styleNodeStand = documentNodes.createAndAddStyle().withId("placemarkStyleNodesStand");
		styleNodeStand.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ff7777ff").withScale(1);
		final Style styleNodeHP = documentNodes.createAndAddStyle().withId("placemarkStyleNodesHP");
		styleNodeHP.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ff77ffff").withScale(1);

		final Style styleEdge = documentEdges.createAndAddStyle().withId("linestyleEdges");
		styleEdge.createAndSetLineStyle().withColor("550000ff").withWidth(4.0d);

		for (Edge te : tg.getEdges().values()) {
			String style = "#linestyleEdges";
			
			LineString ls = documentEdges.createAndAddPlacemark().withName("E"+te.getName()).withStyleUrl(style)
					.createAndSetLineString(); //.withExtrude(true); //.withTessellate(true);

			ls.addToCoordinates(te.getNodeA().getLatLonCoordinate().getLng() + "," + te.getNodeA().getLatLonCoordinate().getLat() + ",0");
			ls.addToCoordinates(te.getNodeB().getLatLonCoordinate().getLng() + "," + te.getNodeB().getLatLonCoordinate().getLat() + ",0");
		}

		for (Node tn : tg.getNodes().values()) {
			String type = "";
			if (tn.getType() == Node.Type.STAND) {
				type = "Stand";
			} else if (tn.getType() == Node.Type.RUNWAY) {
				type = "Runway";
			} else if (tn.getType() == Node.Type.HOLDING_POINT) {
				type = "HP";
			}
			
			Placemark p = documentNodes.createAndAddPlacemark().withName("N"+tn.getName()).withStyleUrl("#placemarkStyleNodes"+type);
			p.createAndSetPoint().addToCoordinates(tn.getLatLonCoordinate().getLng(), tn.getLatLonCoordinate().getLat());
		}

		try {
			String filename = filePrefix + "_GM.kml";
			if (kml.marshal(new File(filename))) {
				System.out.println(filename + " written successfully");
			} else {
				System.out.println(filename + " not written");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	private static void routeEdgesToKML(String filePrefix, Aircraft[] aircrafts) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		final Document documentRoutes = document.createAndAddDocument().withName(filePrefix + "Routes").withOpen(true);
		final Document documentNodes = document.createAndAddDocument().withName(filePrefix + "Nodes").withOpen(true);
		
		// add a liststyle to hide the individual placemarks from the list (speeds thing up a bit)
		documentNodes.createAndAddStyle().createAndSetListStyle().setListItemType(ListItemType.CHECK_HIDE_CHILDREN);
		
		// generate a style node for each aircraft
		Style[] stylesNode = new Style[aircrafts.length];
		Random rnd = new Random(10);
		for (int i = 0; i < stylesNode.length; i++) {
			int r = ((1 + rnd.nextInt(2)) * 128) - 1; // done like this so we get bigger differences in colour
			int g = ((1 + rnd.nextInt(2)) * 128) - 1;
			int b = ((1 + rnd.nextInt(2)) * 128) - 1;
			String strR = (r < 16 ? "0" : "") + Integer.toHexString(r); // add leading 0 to string if needed
			String strG = (g < 16 ? "0" : "") + Integer.toHexString(g);
			String strB = (b < 16 ? "0" : "") + Integer.toHexString(b);
			//System.out.println("ff " + " "+strB + " "+strG + " "+strR);
			
			stylesNode[i] = documentNodes.createAndAddStyle().withId("placemarkStyleNodes" + i);
			stylesNode[i].createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ff" + strB + strG + strR).withScale(1);
		}
		
		final Style styleEdge = documentRoutes.createAndAddStyle().withId("linestyleEdges");
		styleEdge.createAndSetLineStyle().withColor("5500ffff").withWidth(4.0d);

		for (int i = 0; i < aircrafts.length; i++) {
			Aircraft aircraft = aircrafts[i];
			List<NodeVisit> nodeVisits = aircraft.getRoute().getNodeVisits();
			String style = "#linestyleEdges";

			String name = aircraft.getId() + " " + (aircraft.getType()==Type.DEPARTURE?"Dep " + formatMembershipFnAsDates(aircraft.getDestinationTime()):(aircraft.getType()==Type.ARRIVAL?"Arr ":"Tow ") + formatMembershipFnAsDates(aircraft.getOriginTime()));
			LineString ls = documentRoutes.createAndAddPlacemark().withName(name).withStyleUrl(style)
					.createAndSetLineString(); //.withExtrude(true); //.withTessellate(true);
			int nodeVisitNumber = 0;
			for (int j = 0; j < nodeVisits.size(); j++) {
				NodeVisit nv = nodeVisits.get(j);
				ls.addToCoordinates(nv.getNode().getLatLonCoordinate().getLng() + "," + nv.getNode().getLatLonCoordinate().getLat() + ",0");
				//ls.addToCoordinates(e.getNodeA().getLonCoordinate() + "," + e.getNodeA().getLatCoordinate() + ",0");
				//ls.addToCoordinates(e.getNodeB().getLonCoordinate() + "," + e.getNodeB().getLatCoordinate() + ",0");
				
				// TODO might replace this with a line showing range of possible positions somehow
				String wait = "";//nv.getWaitPeriod() > 0 ? ", wait: " + nv.getWaitPeriod() : "";
				Placemark p = documentNodes.createAndAddPlacemark().withName("A"+aircraft.getId()+"-"+(nodeVisitNumber++) +wait).withStyleUrl("#placemarkStyleNodes"+i);
				p.createAndSetPoint().addToCoordinates(nv.getNode().getLatLonCoordinate().getLng(), nv.getNode().getLatLonCoordinate().getLat());
				TimeSpan ts = p.createAndSetTimeSpan();
				
				// catch MAX_VALUEs, hangovers from the routing algorithm
				double timeA, timeB;
				// commented out DEPARTURE block - we're not using backwards routing here, so we always have start times on nodes
//				if (aircraft.getType() == Type.DEPARTURE) { // for departures, we care about end times for nodes (latest time at node)
//					timeA = nv.getTimePeriod().getB().modal();
//					//long timeB = nv.getTimePeriod().getB();// not B - that's just the end of the time window
//					timeB = ((j + 1) < nodeVisits.size()) ? nodeVisits.get(j + 1).getTimePeriod().getB().modal() : timeA + 10000; // usually, just make the node appear until the next node's time; at end, make it linger for 10s 
//				} else { // for arrivals/others, we care about start times for nodes (earliest time at node)
					timeA = nv.getTimePeriod().getA().modal();
					//long timeB = nv.getTimePeriod().getB();// not B - that's just the end of the time window
					timeB = ((j + 1) < nodeVisits.size()) ? nodeVisits.get(j + 1).getTimePeriod().getA().modal() : timeA + 10000; // usually, just make the node appear until the next node's time; at end, make it linger for 10s
//				}
				if (timeA < Long.MAX_VALUE) {
					ts.setBegin(sdf.format(new Date((long)timeA)));
				}
				if (timeB < Long.MAX_VALUE) {
					ts.setEnd(sdf.format(new Date((long)timeB)));
				}
				//System.out.println(sdf.format(new Date(timeA)) + "---"+sdf.format(new Date(timeB)));
			}
		}

		try {
			String filename = filePrefix + "_GM.kml";
			if (kml.marshal(new File(filename))) {
				System.out.println(filename + " written successfully");
			} else {
				System.out.println(filename + " not written");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	@SuppressWarnings("unused")
	private static void standNeighbourSetsToKML(String filePrefix, List<Node> standNodes) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		Document[] documents = new Document[standNodes.size()];
		for (int i = 0; i < documents.length; i++) {
			documents[i] = document.createAndAddDocument().withName(filePrefix + standNodes.get(i).getMetaName()).withOpen(true);
		}
		
		final Style styleNode = document.createAndAddStyle().withId("placemarkStyleNodes");
		styleNode.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ffff7777").withScale(1);
		final Style styleNodeNeighbour = document.createAndAddStyle().withId("placemarkStyleNeighbour");
		styleNodeNeighbour.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ff77ff77").withScale(1);
		
		for (int i = 0; i < documents.length; i++) {
			// add for the stand
			Placemark p = documents[i].createAndAddPlacemark().withName(standNodes.get(i).getMetaName()).withStyleUrl("#placemarkStyleNodes");
			p.createAndSetPoint().addToCoordinates(standNodes.get(i).getLatLonCoordinate().getLng(), standNodes.get(i).getLatLonCoordinate().getLat());
			
			// add for each neighbour
			for (Node tn : standNodes.get(i).getNeighbours()) {
				Placemark p2 = documents[i].createAndAddPlacemark().withName(tn.getMetaName()).withStyleUrl("#placemarkStyleNeighbour");
				p2.createAndSetPoint().addToCoordinates(tn.getLatLonCoordinate().getLng(), tn.getLatLonCoordinate().getLat());
			}
		}

		try {
			String filename = filePrefix + "_GM_StandNeighbours.kml";
			if (kml.marshal(new File(filename))) {
				System.out.println(filename + " written successfully");
			} else {
				System.out.println(filename + " not written");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	@SuppressWarnings("unused")
	private static void edgeNeighbourSetsToKML(String filePrefix, List<Edge> edges) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		Document[] documents = new Document[edges.size()];
		for (int i = 0; i < documents.length; i++) {
			documents[i] = document.createAndAddDocument().withName("E" + edges.get(i).getName() + "Neighbours").withOpen(false);
		}
		
		final Style styleEdge = document.createAndAddStyle().withId("linestyleEdges");
		styleEdge.createAndSetLineStyle().withColor("ff0000ff").withWidth(4.0d);
		final Style styleNeighbour = document.createAndAddStyle().withId("linestyleNeighbours");
		styleNeighbour.createAndSetLineStyle().withColor("ffff0000").withWidth(4.0d);
		
		for (int i = 0; i < documents.length; i++) {
			// add for the edge
			Edge e = edges.get(i);
			
			// add for each neighbour (current edge is included in neighbour set)
			for (Edge en : e.getConflictingEdges()) {
				LineString ls = documents[i].createAndAddPlacemark().withName("E" + en.getName()).withStyleUrl((e!=en)?"#linestyleNeighbours":"#linestyleEdges").createAndSetLineString();
				ls.addToCoordinates(en.getNodeA().getLatLonCoordinate().getLng() + "," + en.getNodeA().getLatLonCoordinate().getLat() + ",0");
				ls.addToCoordinates(en.getNodeB().getLatLonCoordinate().getLng() + "," + en.getNodeB().getLatLonCoordinate().getLat() + ",0");
			}
		}

		try {
			String filename = filePrefix + "_GM_EdgeNeighbours.kml";
			if (kml.marshal(new File(filename))) {
				System.out.println(filename + " written successfully");
			} else {
				System.out.println(filename + " not written");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	private static class AircraftTimingData {
		/**as assigned by QPPTW*/
		public double routedTime;
		/**determined by Djikstra+TTE*/
		public TimeEstimate minTime;
		/**determined by Djikstra*/
		public double minLength;
	}
	
	public static String formatMembershipFnAsDates(MembershipFn m) {
		// anything less than 0s is counted as "null" (ie -1) to stop it showing as 1970ish
		return "[" + 
				((m.lowerBound() < 0) ? "null" : sdfHMS.format((long)(m.lowerBound()))) + " | " + 
				((m.modal() < 0) ? "null" : sdfHMS.format((long)(m.modal()))) + " | " + 
				((m.upperBound() < 0) ? "null" : sdfHMS.format((long)(m.upperBound()))) + "]";
	}
	
	public static String formatMembershipFnAsDatesWithFractions(MembershipFn m) {
		// anything less than 0s is counted as "null" (ie -1) to stop it showing as 1970ish
		return "[" + 
				((m.lowerBound() < 0) ? "null" : sdfHMSFrc.format((long)(m.lowerBound()))) + " | " + 
				((m.modal() < 0) ? "null" : sdfHMSFrc.format((long)(m.modal()))) + " | " + 
				((m.upperBound() < 0) ? "null" : sdfHMSFrc.format((long)(m.upperBound()))) + "]";
	}
}
