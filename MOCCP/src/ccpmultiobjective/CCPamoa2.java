package ccpmultiobjective;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;

//import com.sun.tools.javac.util.List;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import fuzzySets.MembershipFn;
import qpptwfuzzy.Aircraft;
import qpptwfuzzy.AircraftStore;
import qpptwfuzzy.LookupTaxiTimeEstimator;
import qpptwfuzzy.AMOA;
import qpptwfuzzy.Route;
import qpptwfuzzy.TaxiTimeEstimator;
import qpptwfuzzy.FuelCostEstimator;
import qpptwfuzzy.LookupFuelCostEstimator;
import qpptwfuzzy.LookupHeuristic;
import qpptwfuzzy.TaxiwayGraph;
import qpptwfuzzy.TimeWindow;
import qpptwfuzzy.Aircraft.Type;
import qpptwfuzzy.Edge;
import qpptwfuzzy.Route.EdgeReservation;
import qpptwfuzzy.Route.NodeVisit;
import qpptwfuzzy.TaxiTimeEstimator.TimeEstimate;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;


public class CCPamoa2 extends qpptwfuzzy.AMOA{
	
	private final int nbScenarios = 1;
	private AMOA[] vec_qpptw = new AMOA[nbScenarios+1];
	private double conflevel;
	private double conflevel2;
	private double uncertainLevel;
	
	private HashMap<Aircraft,List<Route>> ACroutesMap= new HashMap<Aircraft,List<Route>>(); // record routes for each aircraft in every scenario
	private HashMap<Aircraft,List<Route>> BestACroutesMap= new HashMap<Aircraft,List<Route>>(); // record routes for each aircraft in every scenario
	private double[] preference;
	
	
	public CCPamoa2(TaxiwayGraph taxiwayGraph, LookupHeuristic lookupHeuristic, TaxiTimeEstimator taxiTimeEstimator, FuelCostEstimator fuelCostEstimator, double[] preference, double confidencelevel, double confidencelevel2, double uncertainLevel, double earlistTime, double latestTime) {
		super(taxiwayGraph,lookupHeuristic, taxiTimeEstimator, fuelCostEstimator);	
		this.uncertainLevel = uncertainLevel;
		String gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.0_GM.txt";
		LookupHeuristic heu = new LookupHeuristic(gmFile);
		//TaxiTimeEstimator[] vec_taxiTimeEstimator = GetCCPtaxiTimeEstimator(taxiTimeEstimator);
		for(int i=0; i<nbScenarios; i++) {
			TaxiwayGraph tg = new TaxiwayGraph();
			tg.readDataFileAndInitialise(gmFile, 0, 100000000L, 60);
			tg.initialiseTimeWindows(earlistTime - 7*24*60*60*1000, latestTime + 7*24*60*60*1000); // add a week of padding either end
			TaxiTimeEstimator tte = null;
			FuelCostEstimator fce = null;
			if (this.nbScenarios == 1) // for debug
			{
				tte = taxiTimeEstimator;
				fce = fuelCostEstimator;
			}
			else {
				tte = GetCCPtaxiTimeEstimator2(i);
				fce = GetCCPfuelCostEstimator2(i);
			}
			
			//TaxiTimeEstimator tte = GetCCPtaxiTimeEstimator(i);
			tg.calcEdgeMinimumTaxiTimes(tte);
			this.vec_qpptw[i] = new AMOA(tg,heu,tte,fce);
			//this.vec_qpptw[i] = new QPPTWOriginal(tg,GetCCPtaxiTimeEstimator(i));
		}
	
		//TaxiTimeEstimator tte = GetCCPtaxiTimeEstimator(i);
		TaxiwayGraph tg = new TaxiwayGraph();
		tg.readDataFileAndInitialise(gmFile, 0, 100000000L, 60);
		tg.initialiseTimeWindows(earlistTime - 7*24*60*60*1000, latestTime + 7*24*60*60*1000); // add a week of padding either end
		tg.calcEdgeMinimumTaxiTimes(taxiTimeEstimator);
		this.vec_qpptw[this.nbScenarios] = new AMOA(tg,heu,taxiTimeEstimator,fuelCostEstimator);
		this.conflevel = confidencelevel;
		this.conflevel2 = confidencelevel2;
		this.preference = preference;
	}
	
	
	//MOCCP allocate method
	public Route allocateRoutes(Aircraft aircraft, boolean backwards, String operatingMode,  PrintStream route_count, PrintStream values_count, PrintStream best_record, boolean useParallel) {
		Route[][] vec_route = new Route[this.nbScenarios][];
		if (useParallel == false) {
			long [] timeCount = new long [this.nbScenarios];
			for(int i=0; i<this.nbScenarios; i++)
			{
				long timeAtStart = System.currentTimeMillis();
				vec_route[i] = vec_qpptw[i].allocateRoute4(aircraft,  backwards,  operatingMode);
//				timeCount[i] = System.currentTimeMillis()-timeAtStart;
			}
//			time_count.println(Arrays.toString(timeCount));
			}
		else {
			long timeAtStart = System.currentTimeMillis();
			ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
	
			List<Future<Route[]>> futures = new ArrayList<>();
	
			for (int i = 0; i < nbScenarios; i++) {
			    final int index = i;
			    futures.add(executor.submit(() -> {
			        return vec_qpptw[index].allocateRoute4(aircraft, backwards, operatingMode);  // 返回的是 Route[]
			    }));
			}
	
			// collect results
			for (int i = 0; i < nbScenarios; i++) {
			    try {
			        vec_route[i] = futures.get(i).get();  // 保存 Route[] 到 vec_route[i]
			    } catch (Exception e) {
			        e.printStackTrace();
			    }
		}
		executor.shutdown();
//		time_count.println(System.currentTimeMillis()-timeAtStart);
//		System.out.println("computational time in parallel: " + (System.currentTimeMillis()-timeAtStart));
		}
		// select the best route over CCP model
		Route selected_route = GetBestRoute(vec_route, aircraft,  backwards,  operatingMode, route_count, values_count);
		StringBuilder routeLine_best = new StringBuilder();
		List<Route.EdgeReservation> ers = selected_route.getEdgeReservations();
        for (int j = 0; j < ers.size(); j++) {
            routeLine_best.append(ers.get(j).getEdge().getName());
            if (j < ers.size() - 1) {
            	routeLine_best.append(",");
            }
        }
        best_record.println(routeLine_best.toString());
//		System.out.println(selected_route.getTaxiTimeFuelCost()[0]);
		if (selected_route != null) {
			List<Route> routes_in_scenarios = useParallel
		            ? new CopyOnWriteArrayList<Route>()  // Thread-safe for parallel execution
		            : new ArrayList<Route>();
		        if (useParallel) {
		        	long timeAtStart = System.currentTimeMillis();
		        	final Route routeFinal = selected_route;
		            IntStream.range(0, this.nbScenarios).parallel().forEach(i -> {
		                Route adjustedRoute = vec_qpptw[i].ConstructRouteCCP(routeFinal, backwards, aircraft, operatingMode);
		                vec_qpptw[i].readjustTimeWindows(adjustedRoute, aircraft);
		                routes_in_scenarios.add(adjustedRoute);
		            });
//		            time_count2.println(System.currentTimeMillis()-timeAtStart);
		        }
		        else {
		        	long [] timeCount = new long [this.nbScenarios];
		            for (int i = 0; i < this.nbScenarios; i++) {
		            	long timeAtStart = System.currentTimeMillis();
		                Route adjustedRoute = vec_qpptw[i].ConstructRouteCCP(selected_route, backwards, aircraft, operatingMode);
		                vec_qpptw[i].readjustTimeWindows(adjustedRoute, aircraft);
		                timeCount[i] = System.currentTimeMillis()-timeAtStart;
		                routes_in_scenarios.add(adjustedRoute);
		            }
//		            time_count2.println(Arrays.toString(timeCount));
		        }
		ACroutesMap.put(aircraft,routes_in_scenarios); 
		selected_route = vec_qpptw[this.nbScenarios].ConstructRouteCCP(selected_route, backwards, aircraft, operatingMode);}
		return selected_route;		
	}
	

	

	public Route GetBestRoute(Route[][] vec_route, Aircraft aircraft, boolean backwards, String operatingMode, PrintStream route_count, PrintStream values_count) {		
	    Route selected_route = null;
	    double[] route_best_confi = {86400000, 86400000 * 0.202};
	    ArrayList<List<Edge>> RoutesSet = new ArrayList<>();
	    ArrayList<Route> RoutesSet2 = new ArrayList<>();

	    double time_max = Double.NEGATIVE_INFINITY;
	    double time_min = Double.POSITIVE_INFINITY;
	    double fuel_max = Double.NEGATIVE_INFINITY;
	    double fuel_min = Double.POSITIVE_INFINITY;

	    // First pass to determine the min and max values for time and fuel
	    for (int k = 0; k < this.nbScenarios; k++) {
//	    	List<Object> mixedList_k = new ArrayList<>();
//	    	ArrayList<List<Edge>> RoutesSet_k = new ArrayList<>();
//        	ArrayList<double[]> Profit_k = new ArrayList<>();
	    	StringBuilder routeLine = new StringBuilder();
	        StringBuilder valuesLine = new StringBuilder();
	        if (vec_route[k]!=null) {
	        for (int l = 0; l < vec_route[k].length; l++) {
	        	Route route = vec_route[k][l];
	            List<Route.EdgeReservation> ers = route.getEdgeReservations();
	            for (int j = 0; j < ers.size(); j++) {
	                routeLine.append(ers.get(j).getEdge().getName());
	                if (j < ers.size() - 1) {
	                	routeLine.append(",");
	                }
	            }
	            double[] taxitime_fuelcost_k = this.vec_qpptw[k].CalTaxiTimeCCP(vec_route[k][l], backwards, aircraft,operatingMode);
	            valuesLine.append(String.format("%.2f,%.2f", taxitime_fuelcost_k[0], taxitime_fuelcost_k[1]));
	            if (l < vec_route[k].length - 1) {
	            	routeLine.append(";");  
	            	valuesLine.append(";");
	            }
	        	double[] route_taxitime_fuelcost = EvaluateRouteConfiProfit(vec_route[k][l], aircraft, backwards, operatingMode);
	        	
//	        	RoutesSet_k.add(vec_route[k][l].getEdges());
//	        	Profit_k.add(taxitime_fuelcost_k);
	            if (!RoutesSet.contains(vec_route[k][l].getEdges())) {
	                RoutesSet.add(vec_route[k][l].getEdges());
	                RoutesSet2.add(vec_route[k][l]);
	                time_max = Math.max(time_max, route_taxitime_fuelcost[0]);
	                time_min = Math.min(time_min, route_taxitime_fuelcost[0]);
	                fuel_max = Math.max(fuel_max, route_taxitime_fuelcost[1]);
	                fuel_min = Math.min(fuel_min, route_taxitime_fuelcost[1]);
	            }
	        }
	      
	     // Write both lines
	        route_count.println(routeLine.toString());
	        values_count.println(valuesLine.toString());
	    }}
	    for (int k1 = 0; k1 < this.nbScenarios; k1++) {
            StringBuilder line = new StringBuilder();

            for (Route route : RoutesSet2) {
                double[] values = this.vec_qpptw[k1].CalTaxiTimeCCP(route, backwards, aircraft, operatingMode);
                line.append(String.format("%.2f,%.2f;", values[0], values[1]));
            }

            // Remove trailing semicolon
            if (line.length() > 0 && line.charAt(line.length() - 1) == ';') {
                line.deleteCharAt(line.length() - 1);
            }

//            valuesOut.println(line.toString()); // One line per scenario
        }
	    // Second pass to select the best route
	    if (!RoutesSet2.isEmpty()) {
	    for (int i = 0; i < RoutesSet2.size(); i++) {
            double[] route_taxitime_fuelcost = EvaluateRouteConfiProfit(RoutesSet2.get(i), aircraft, backwards, operatingMode);
            
            // Avoid division by zero in normalization
            double normalized_time = (time_max == time_min) ? 0 : (route_taxitime_fuelcost[0] - time_min) / (time_max - time_min);
            double normalized_fuel = (fuel_max == fuel_min) ? 0 : (route_taxitime_fuelcost[1] - fuel_min) / (fuel_max - fuel_min);
            
            double score = normalized_time * this.preference[0] + normalized_fuel * this.preference[1];

            // Calculate the score of the best route configuration
            double best_normalized_time = (time_max == time_min) ? 0 : (route_best_confi[0] - time_min) / (time_max - time_min);
            double best_normalized_fuel = (fuel_max == fuel_min) ? 0 : (route_best_confi[1] - fuel_min) / (fuel_max - fuel_min);
            double best_score = best_normalized_time * this.preference[0] + best_normalized_fuel * this.preference[1];

            if (score <= best_score) {
                route_best_confi = route_taxitime_fuelcost;
                selected_route = RoutesSet2.get(i);
            }
	        
	    }}
	  
	    return selected_route;		
	}

	public Route GetBestRoute2(Route[][] vec_route, Aircraft aircraft, boolean backwards, String operatingMode, PrintStream route_count, PrintStream values_count, PrintStream valuesOut) {		
	    Route selected_route = null;
	    double[] route_best_confi = {86400000, 86400000 * 0.202};
	    ArrayList<List<Edge>> RoutesSet = new ArrayList<>();
	    ArrayList<Route> RoutesSet2 = new ArrayList<>();

	    double time_max = Double.NEGATIVE_INFINITY;
	    double time_min = Double.POSITIVE_INFINITY;
	    double fuel_max = Double.NEGATIVE_INFINITY;
	    double fuel_min = Double.POSITIVE_INFINITY;

	    // First pass to determine the min and max values for time and fuel
	    for (int k = 0; k < this.nbScenarios; k++) {
//	    	List<Object> mixedList_k = new ArrayList<>();
//	    	ArrayList<List<Edge>> RoutesSet_k = new ArrayList<>();
//        	ArrayList<double[]> Profit_k = new ArrayList<>();
	    	StringBuilder routeLine = new StringBuilder();
	        StringBuilder valuesLine = new StringBuilder();
	        if (vec_route[k]!=null) {
	        for (int l = 0; l < vec_route[k].length; l++) {
	        	Route route = vec_route[k][l];
	        	if (route != null){
	            List<Route.EdgeReservation> ers = route.getEdgeReservations();
	            for (int j = 0; j < ers.size(); j++) {
	                routeLine.append(ers.get(j).getEdge().getName());
	                if (j < ers.size() - 1) {
	                	routeLine.append(",");
	                }
	            }
	            double[] taxitime_fuelcost_k = this.vec_qpptw[k].CalTaxiTimeCCP(vec_route[k][l], backwards, aircraft,operatingMode);
	            valuesLine.append(String.format("%.2f,%.2f", taxitime_fuelcost_k[0], taxitime_fuelcost_k[1]));
	            if (l < vec_route[k].length - 1) {
	            	routeLine.append(";");  
	            	valuesLine.append(";");
	            }
	        	double[] route_taxitime_fuelcost = EvaluateRouteConfiProfit(vec_route[k][l], aircraft, backwards, operatingMode);
	        	
//	        	RoutesSet_k.add(vec_route[k][l].getEdges());
//	        	Profit_k.add(taxitime_fuelcost_k);
	            if (!RoutesSet.contains(vec_route[k][l].getEdges())) {
	                RoutesSet.add(vec_route[k][l].getEdges());
	                RoutesSet2.add(vec_route[k][l]);
	                time_max = Math.max(time_max, route_taxitime_fuelcost[0]);
	                time_min = Math.min(time_min, route_taxitime_fuelcost[0]);
	                fuel_max = Math.max(fuel_max, route_taxitime_fuelcost[1]);
	                fuel_min = Math.min(fuel_min, route_taxitime_fuelcost[1]);
	            }
	        }
	        }
	      
	     // Write both lines
	        route_count.println(routeLine.toString());
	        values_count.println(valuesLine.toString());
	    }}
	    for (int k1 = 0; k1 < this.nbScenarios; k1++) {
            StringBuilder line = new StringBuilder();

            for (Route route : RoutesSet2) {
                double[] values = this.vec_qpptw[k1].CalTaxiTimeCCP(route, backwards, aircraft, operatingMode);
                line.append(String.format("%.2f,%.2f;", values[0], values[1]));
            }

            // Remove trailing semicolon
            if (line.length() > 0 && line.charAt(line.length() - 1) == ';') {
                line.deleteCharAt(line.length() - 1);
            }

            valuesOut.println(line.toString()); // One line per scenario
        }
	    // Second pass to select the best route
	    if (!RoutesSet2.isEmpty()) {
	    for (int i = 0; i < RoutesSet2.size(); i++) {
            double[] route_taxitime_fuelcost = EvaluateRouteConfiProfit(RoutesSet2.get(i), aircraft, backwards, operatingMode);
            
            // Avoid division by zero in normalization
            double normalized_time = (time_max == time_min) ? 0 : (route_taxitime_fuelcost[0] - time_min) / (time_max - time_min);
            double normalized_fuel = (fuel_max == fuel_min) ? 0 : (route_taxitime_fuelcost[1] - fuel_min) / (fuel_max - fuel_min);
            
            double score = Math.max(Math.abs(normalized_time - this.preference[0]), Math.abs( normalized_fuel - this.preference[1]));

            // Calculate the score of the best route configuration
            double best_normalized_time = (time_max == time_min) ? 0 : (route_best_confi[0] - time_min) / (time_max - time_min);
            double best_normalized_fuel = (fuel_max == fuel_min) ? 0 : (route_best_confi[1] - fuel_min) / (fuel_max - fuel_min);
            double best_score = Math.max(Math.abs(best_normalized_time - this.preference[0]), Math.abs(best_normalized_fuel - this.preference[1]));

            if (score <= best_score) {
                route_best_confi = route_taxitime_fuelcost;
                selected_route = RoutesSet2.get(i);
            }
	        
	    }}
	  
	    return selected_route;		
	}

	
	public double[] EvaluateRouteConfiProfit(Route route, Aircraft aircraft, boolean backwards, String operatingMode){
		// calculate the CCP taxi time and CCP fuel consumption-Jiaxing
		double[] taxitime = new double[this.nbScenarios];
		double[] fuelcost = new double[this.nbScenarios];
		double[] values = new double[2];
		double startTime,endTime;
		//double[] testtaxitime = new double[this.nbScenarios];
		for (int i=0; i<this.nbScenarios; i++)
		{	//System.out.println("Scenarios ID: "+i);	
//			Route adjustRoute = this.vec_qpptw[i].ConstructRouteCCP(route, backwards, aircraft,operatingMode);
//			NodeVisit startNV = adjustRoute.getNodeVisits().get(0);
//			NodeVisit endNV = adjustRoute.getNodeVisits().get(adjustRoute.getNodeVisits().size() - 1);			
//			startTime = (aircraft.getType() == Type.DEPARTURE) ? startNV.getTimePeriod().getB().modal() : startNV.getTimePeriod().getA().modal();
//			endTime = (aircraft.getType() == Type.DEPARTURE) ? endNV.getTimePeriod().getB().modal() : endNV.getTimePeriod().getA().modal();
//			taxitime[i] = endTime - startTime;
		
		taxitime[i] = this.vec_qpptw[i].CalTaxiTimeCCP(route, backwards, aircraft,operatingMode)[0];
		fuelcost[i] = this.vec_qpptw[i].CalTaxiTimeCCP(route, backwards, aircraft, operatingMode)[1];
		}
		Arrays.sort(taxitime);
		Arrays.sort(fuelcost);
		double indexdouble1 = (double)this.nbScenarios * ( this.conflevel);
		double indexdouble2 = (double)this.nbScenarios * ( this.conflevel2);
		if (indexdouble1 == 0 ) {
			values[0] = taxitime[0];
		}else {
			values[0] = taxitime[(int) Math.ceil(indexdouble1)-1];
		}
		if (indexdouble2 == 0 ) {
			values[1] = fuelcost[0];
		}else {
			values[1] = fuelcost[(int) Math.ceil(indexdouble2)-1];
		}
		return values;
		
	}
 
	//public TaxiTimeEstimator GetCCPtaxiTimeEstimator(TaxiTimeEstimator taxiTimeEstimator, int sceanrio_index) {		
	public TaxiTimeEstimator GetCCPtaxiTimeEstimator(int scenario_index) {					
		// to be added	
		scenario_index = scenario_index + 1;
		//TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("data/MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
		TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(scenario_index) +".txt");
		((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "data/MAN_extra_Rav_nextEdges_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(scenario_index) +".txt");
		
		
		return tte;		
	}
	
	public TaxiTimeEstimator GetCCPtaxiTimeEstimator2(int scenario_index) {					
		// to be added
		String arr = null;
		String dep = null;
		if (uncertainLevel==0.1) {
			arr = "ARR2_aug1_javaMap.json";
			dep = "DEP2_aug1_javaMap.json";
		}
		if (uncertainLevel==0.2) {
			arr = "ARR2_aug2_javaMap.json";
			dep = "DEP2_aug2_javaMap.json";
		}
		if (uncertainLevel==0.3) {
			arr = "ARR2_aug3_javaMap.json";
			dep = "DEP2_aug3_javaMap.json";
		}
		if (uncertainLevel==0.4) {
			arr = "ARR2_aug4_javaMap.json";
			dep = "DEP2_aug4_javaMap.json";
		}
		if (uncertainLevel==0.5) {
			arr = "ARR2_aug5_javaMap.json";
			dep = "DEP2_aug5_javaMap.json";
		}
		String scenario_ind = String.valueOf(scenario_index + 1);
		//TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("data/MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
		TaxiTimeEstimator tte = new LookupTaxiTimeEstimator(arr, scenario_ind);
		((LookupTaxiTimeEstimator)tte).readNextEdgeTimes(dep, scenario_ind);
		
		
		return tte;		
	}
	
	public FuelCostEstimator GetCCPfuelCostEstimator2(int scenario_index) {					
		// to be added	
		String arr = null;
		String dep = null;
		if (uncertainLevel==0.1) {
			arr = "ARR2_aug1_javaMap.json";
			dep = "DEP2_aug1_javaMap.json";
		}
		if (uncertainLevel==0.2) {
			arr = "ARR2_aug2_javaMap.json";
			dep = "DEP2_aug2_javaMap.json";
		}
		if (uncertainLevel==0.3) {
			arr = "ARR2_aug3_javaMap.json";
			dep = "DEP2_aug3_javaMap.json";
		}
		if (uncertainLevel==0.4) {
			arr = "ARR2_aug4_javaMap.json";
			dep = "DEP2_aug4_javaMap.json";
		}
		if (uncertainLevel==0.5) {
			arr = "ARR2_aug5_javaMap.json";
			dep = "DEP2_aug5_javaMap.json";
		}
		String scenario_ind = String.valueOf(scenario_index + 1);
		//TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("data/MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
		FuelCostEstimator fce = new LookupFuelCostEstimator(arr, scenario_ind);
		((LookupFuelCostEstimator)fce).readNextEdgeCosts(dep, scenario_ind);
		
		return fce;		
	}
	
	public Aircraft[] PostRerouting( Aircraft[] toRoute,AircraftStore as ) {	
		

		long timeAtStart = System.currentTimeMillis();
		
		double beta = 1;
		boolean BoolDebug = false;
		double slot_duration = 300 * 1000; // slot duration 5 or 15 min
		double sche_start_time = as.getEarliestTimestamp();
		double sche_end_time = as.getLatestTimestamp(); 
		double sche_duration = sche_end_time - sche_start_time;
		int slot_max_index = (int) Math.ceil(sche_duration / slot_duration);
		int[] vec_nb_a = new int[slot_max_index];
		ArrayList<ArrayList<String>> vec_airID_list= new ArrayList<ArrayList<String>>();
		for (int i = 0; i < slot_max_index ; i++ )
		{
			vec_nb_a[i] = 0;
			ArrayList<String> airID_list = new ArrayList<String>();
			for (Aircraft a : toRoute) { 
				if ( a.originTime.modal() > sche_start_time+(i+1)*slot_duration || a.destinationTime.modal() < sche_start_time+i*slot_duration)
					continue;
				else {airID_list.add(a.getId()) ;vec_nb_a[i]++;}
			}
			vec_airID_list.add(airID_list);
		}
		
		int max_slot_nb = Arrays.stream(vec_nb_a).max().getAsInt();
		int nb_threshold = 2; // we will rearrange this slot in which the nb of aircraft is not less than 5
		for (int i = max_slot_nb; i >= nb_threshold; i--)
		{
			long runReroutTime = System.currentTimeMillis() - timeAtStart;
			if (runReroutTime > 500 * 1000) // run time exceeds 500 seconds
				return toRoute;
			
			for (int j=0; j< vec_nb_a.length; j++ ) {
				if (vec_nb_a[j] == i) // consider current slot with i aircraft
				{
					if (BoolDebug) System.out.println("========= Slot "+ j + " with " + i + " AC =======");
					if (BoolDebug) System.out.println("Remove TWs...");
					double slot_taxitime = 0;
					double slot_waittime = 0;
					double[] vec_waittime = new double[i];
					int waitcount = 0;
					ArrayList<Aircraft> slot_ac_list = new ArrayList<Aircraft>();
					//rearrange these aircraft in current slot, trying to improve the entire scheduling results.
					BestACroutesMap = ACroutesMap;
					for (Aircraft a :  toRoute)
					{
						if (vec_airID_list.get(j).contains(a.getId()))// consider all aircraft within current slot
						{
							//record total taxi time for previous scheduling routes
							slot_ac_list.add(a);
							slot_waittime = slot_waittime + a.getRoute().getTotalWaitTime();
							vec_waittime[waitcount] = a.getRoute().getTotalWaitTime(); waitcount ++;
							slot_taxitime = slot_taxitime + EvaluateRouteConfiProfit(a.getRoute(), a, a.getType() == Type.DEPARTURE, "1")[0];
							//remove previous scheduled routes for each aircraft, including the occupied TWs.					
							for (int sc_index=0; sc_index<this.nbScenarios; sc_index++)
							{
								
								Route route_adjusted = BestACroutesMap.get(a).get(sc_index);
								vec_qpptw[sc_index].RelaxTimeWindows(route_adjusted);
							}													
						}
					}
					if (BoolDebug) System.out.println("TWs removed...");
					//in the loop, randomly arrange the aircraft ordering and apply the routing algorithm. (the ordering may be related to the aircraft wait time)				
					double best_routed_time = slot_taxitime;
					int max_nb_evol = 10;
					for (int nb_evol = 0; nb_evol < max_nb_evol; nb_evol++) {
						if (BoolDebug) System.out.println("Attempt " + nb_evol + " for imporving");
						//if (BoolDebug) System.out.println("Calculating current CCP taxi time...");
						double total_rerouted_time = 0;
						Route[] temproutes  = new Route[slot_ac_list.size()];
						
						int[] randomindex = randomCommon(0, slot_ac_list.size()-1);
						double temptotaltaxitime = slot_taxitime;
						int[] selectionindex = new int[waitcount];
						for (int ACcount = 0;  ACcount < waitcount; ACcount++)
						{
							double randomnb =  beta * temptotaltaxitime * Math.random();
							if (ACcount == waitcount-1) randomnb = beta * temptotaltaxitime;
							vec_waittime[randomindex[ACcount]] = vec_waittime[randomindex[ACcount]] + randomnb;
							temptotaltaxitime = temptotaltaxitime - randomnb;
							
							selectionindex[ACcount] = ACcount;
						}
						
						for (int iii = 0; iii < waitcount; iii++)
							  for (int jjj = 0; j < waitcount - 1 - iii; jjj++)
							      if (vec_waittime[jjj + 1] < vec_waittime[jjj]) {
							           double temp = vec_waittime[jjj + 1];
							           vec_waittime[jjj + 1] = vec_waittime[jjj];
							           vec_waittime[jjj] = temp;
							                     
							           int index = selectionindex[jjj + 1];
							           selectionindex[jjj + 1] = selectionindex[jjj];
							           selectionindex[jjj] = index;
							   }
						randomindex = selectionindex;
						
						
						for (int acindex = 0; acindex < slot_ac_list.size(); acindex++)
						{
							//if (BoolDebug) System.out.println(" ===Calculating AC" + acindex +"...");
							Aircraft a = slot_ac_list.get(randomindex[acindex]);
							//a = slot_ac_list.get(acindex);
							Route r = allocateRoute(a, a.getType() == Type.DEPARTURE, "1");	// the TWs have been readjusted within this function				
							temproutes[randomindex[acindex]] = r;
							total_rerouted_time += EvaluateRouteConfiProfit(a.getRoute(), a, a.getType() == Type.DEPARTURE, "1")[0];
													
							Route route_adjusted = ACroutesMap.get(a).get(0);
						}
						
						//check the results and select the best reroutes for these aircraft
						if (total_rerouted_time < best_routed_time)
						{
							if (BoolDebug) System.out.println("Best CCP taxi time decreased from " + best_routed_time + " to " + total_rerouted_time + "!!!");
							best_routed_time = total_rerouted_time;
							for (int acindex = 0; acindex < slot_ac_list.size(); acindex++)
							{
								slot_ac_list.get(acindex).setRoute(temproutes[acindex]);
								BestACroutesMap.put(slot_ac_list.get(acindex), ACroutesMap.get(slot_ac_list.get(acindex)));
							}										
						} else {if (BoolDebug) System.out.println("Best CCP taxi time reamins as " + best_routed_time + " while current one is " + total_rerouted_time);}
						// RelaxTimeWindows();
						for (int rindex = 0; rindex < slot_ac_list.size(); rindex++)
						{
							for (int sc_index=0; sc_index<this.nbScenarios; sc_index++)
							{
								Route route_adjusted = ACroutesMap.get(slot_ac_list.get(rindex)).get(sc_index);
								//Route route_adjusted = vec_qpptw[sc_index].ConstructRouteCCP(slot_ac_list.get(rindex).getRoute(), slot_ac_list.get(rindex).getType() == Type.DEPARTURE, slot_ac_list.get(rindex), "1");
								vec_qpptw[sc_index].RelaxTimeWindows(route_adjusted);
							}								
							//RelaxTimeWindows(slot_ac_list.get(rindex).getRoute());
						}		
					}
					
					
					//re-adjust the TW in line with the best results.
					for (int acindex = 0; acindex < slot_ac_list.size(); acindex++)
					{
						for (int sc_index=0; sc_index<this.nbScenarios; sc_index++)
						{
							Route route_adjusted = BestACroutesMap.get(slot_ac_list.get(acindex)).get(sc_index);
							//Route route_adjusted = vec_qpptw[sc_index].ConstructRouteCCP(slot_ac_list.get(acindex).getRoute(), slot_ac_list.get(acindex).getType() == Type.DEPARTURE, slot_ac_list.get(acindex), "1");
							vec_qpptw[sc_index].readjustTimeWindows(route_adjusted, slot_ac_list.get(acindex));;
						}							
						//readjustTimeWindows(slot_ac_list.get(acindex).getRoute(), slot_ac_list.get(acindex));
					}			
					ACroutesMap = BestACroutesMap;
				}
			}
		}
		
		return toRoute;
	}
	

	public static int[] randomCommon(int min, int max) {
        
		int n = max -min + 1;
		int len = n;

        int[] source = new int[len];
        for (int i = min; i < min + len; i++) {
            source[i - min] = i;
        }

        int[] result = new int[n];
        Random rd = new Random();
        int index = 0;
        for (int i = 0; i < result.length; i++) {
            index = Math.abs(rd.nextInt() % len--);
            result[i] = source[index];
            source[index] = source[len];
        }
        return result;
    }
	
	
	
//	public void readjustTimeWindows(Route route, Aircraft aircraft) {
//		for (int i=0; i<this.nbScenarios; i++)
//		{
//			vec_qpptw[i].readjustTimeWindows(route,  aircraft);
//		}
//	}
	
}


	





