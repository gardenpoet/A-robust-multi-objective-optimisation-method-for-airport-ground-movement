package ccp;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;

//import com.sun.tools.javac.util.List;
import java.util.List;
import java.util.Random;

import fuzzySets.MembershipFn;
import qpptwfuzzy.Aircraft;
import qpptwfuzzy.AircraftStore;
import qpptwfuzzy.LookupTaxiTimeEstimator;
import qpptwfuzzy.QPPTWOriginal;
import qpptwfuzzy.Route;
import qpptwfuzzy.TaxiTimeEstimator;
import qpptwfuzzy.TaxiwayGraph;
import qpptwfuzzy.TimeWindow;
import qpptwfuzzy.Aircraft.Type;
import qpptwfuzzy.Edge;
import qpptwfuzzy.Route.EdgeReservation;
import qpptwfuzzy.Route.NodeVisit;
import qpptwfuzzy.TaxiTimeEstimator.TimeEstimate;


public class CCPalgorithm extends qpptwfuzzy.QPPTWOriginal{
	
	private final int nbScenarios = 15;
	private QPPTWOriginal[] vec_qpptw = new QPPTWOriginal[nbScenarios];
	private double conflevel;
	private double uncertainLevel;
	
	private HashMap<Aircraft,List<Route>> ACroutesMap= new HashMap<Aircraft,List<Route>>(); // record routes for each aircraft in every scenario
	private HashMap<Aircraft,List<Route>> BestACroutesMap= new HashMap<Aircraft,List<Route>>(); // record routes for each aircraft in every scenario
	
	
	public CCPalgorithm(TaxiwayGraph taxiwayGraph, TaxiTimeEstimator taxiTimeEstimator, double confidencelevel, double uncertainLevel, double earlistTime, double latestTime) {
		super(taxiwayGraph,taxiTimeEstimator);	
		this.uncertainLevel = uncertainLevel;
		
		//TaxiTimeEstimator[] vec_taxiTimeEstimator = GetCCPtaxiTimeEstimator(taxiTimeEstimator);
		for(int i=0; i<nbScenarios; i++) {
			
			TaxiwayGraph tg = new TaxiwayGraph();
			String gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.0_GM.txt";
			tg.readDataFileAndInitialise(gmFile, 0, 100000000L, 60);
			tg.initialiseTimeWindows(earlistTime - 7*24*60*60*1000, latestTime + 7*24*60*60*1000); // add a week of padding either end
			TaxiTimeEstimator tte = null;
			if (this.nbScenarios == 1) // for debug
			{
				tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "MAN_extra_Rav_times_triangles.txt");
				((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "MAN_extra_Rav_nextEdges_times_triangles.txt");				
				//tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
				//tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
				//((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "data/MAN_extra_Rav_nextEdges_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");				
			}
			else tte = GetCCPtaxiTimeEstimator2(i);
			//TaxiTimeEstimator tte = GetCCPtaxiTimeEstimator(i);
			tg.calcEdgeMinimumTaxiTimes(tte);
			this.vec_qpptw[i] = new QPPTWOriginal(tg,tte);
			//this.vec_qpptw[i] = new QPPTWOriginal(tg,GetCCPtaxiTimeEstimator(i));
		}
		this.conflevel = confidencelevel;
	}
	
	
	//CCP allocate method
	public Route allocateRoute(Aircraft aircraft, boolean backwards, String operatingMode) {
		
		Route[] vec_route = new Route[this.nbScenarios];
		for(int i=0; i<this.nbScenarios; i++)
		{
			vec_route[i] = vec_qpptw[i].allocateRoute(aircraft,  backwards,  operatingMode);	
		}
		// select the best route over CCP model
//		double testwaittime = vec_route[0].getTotalWaitTime();
//		if (testwaittime>0)
//		{
//			 int aaaa = 10;
//			 for (Route.EdgeReservation er: vec_route[0].getEdgeReservations()){
//				 {
//					 if (er.getWaitTime()>0)
//					 {System.out.println("edge: " + er.getEdge().getName());
//					 System.out.println("waittime: " + er.getWaitTime());
//					 System.out.println("transit: " + er.getTimePeriod().getA().modal() + "  " + er.getTimePeriod().getB().modal());
//					 for (TimeWindow Fj_eL : er.getEdge().getSetOfSortedTimeWindows()) {
//						 System.out.println("TW: [ " + Fj_eL.getStartTime().modal() + ", " + Fj_eL.getEndTime().modal() + " ]");
//					 }
//					 }
//				 }
//			 }
//			 System.out.println("============");
//			 Route selected_route_adjusted = vec_qpptw[0].DebugConstructRouteCCP(vec_route[0], backwards, aircraft, operatingMode);
//				testwaittime = selected_route_adjusted.getTotalWaitTime();
//				if (testwaittime>0)
//				{
//					 for (Route.EdgeReservation er: selected_route_adjusted.getEdgeReservations()){
//						 {
//							 if (er.getWaitTime()>0)
//							 {System.out.println("edge: " + er.getEdge().getName());
//							 System.out.println("waittime: " + er.getWaitTime());
//							 for (TimeWindow Fj_eL : er.getEdge().getSetOfSortedTimeWindows()) {
//								 System.out.println("TW: [ " + Fj_eL.getStartTime().modal() + ", " + Fj_eL.getEndTime().modal() + " ]");
//							 }
//							 }
//						 }
//						
//					 }
//				}
//				
//				 System.out.println("============");
//		}
		
		
			
		Route selected_route = GetBestRoute(vec_route, aircraft,  backwards,  operatingMode);
		
		ArrayList<Route> routes_in_senarios = new ArrayList<Route>();
		for (int i=0; i<this.nbScenarios; i++)
		{
			//System.out.println("adjust route in Scenarios: "+ i);
			Route selected_route_adjusted = vec_qpptw[i].ConstructRouteCCP(selected_route, backwards, aircraft, operatingMode);		
			routes_in_senarios.add(selected_route_adjusted);
//			int iii=0;
//			for (Route.EdgeReservation er: selected_route_adjusted.getEdgeReservations())
//			{
//				System.out.println("route: " + selected_route_adjusted.getEdges().get(iii).getName());
//				iii++;
//				System.out.println("er: " + er.getTimePeriod().getA() + "  "+er.getTimePeriod().getB());
//			}
			vec_qpptw[i].readjustTimeWindows(selected_route_adjusted, aircraft);
//			for (Edge e : selected_route_adjusted.getEdges()) {
//				System.out.println("edge: " + e.getName());
//				for (TimeWindow Fj_e : e.getSetOfSortedTimeWindows().toArray(new TimeWindow[e.getSetOfSortedTimeWindows().size()])) { // convert to array so we can modify the set
//					System.out.println(Fj_e.getStartTime().modal() + " " + Fj_e.getEndTime().modal() + " " + (Fj_e.getEndTime().modal()  - Fj_e.getStartTime().modal()));
//			}
//			}
			//this.readjustTimeWindows(selected_route_adjusted, aircraft); 
			// no difference. only depends on the linked pointer in the input route. ConstructRouteCCP() can adjust the pointer
		}
		ACroutesMap.put(aircraft,routes_in_senarios); 
		selected_route = this.ConstructRouteCCP(selected_route, backwards, aircraft, operatingMode);
		return selected_route;		
	}
	

	

	public Route GetBestRoute(Route[] vec_route, Aircraft aircraft, boolean backwards, String operatingMode) {		
		// to be added		
		Route selected_route = vec_route[0];
		//how to evaluate a route in the graph
		double route_best_taxitime_confi = EvaluateRouteConfiProfit( vec_route[0],aircraft, backwards,  operatingMode);
		//ArrayList<Route> RoutesSet = new ArrayList<Route>();
		ArrayList<List<Edge>> RoutesSet = new ArrayList<List<Edge>>();
		RoutesSet.add(selected_route.getEdges());
		//RoutesSet.add(selected_route);
		//RoutesSet.add(null);
		for(int i=1; i<this.nbScenarios; i++)
		{
			//compare current route with previous ones.
			if (RoutesSet.contains(vec_route[i].getEdges()))
				{
				continue;
				//System.out.println("same route!!");
				}
			else RoutesSet.add(vec_route[i].getEdges());			
			// calculate taxi time for current route which is different from previous ones
			//System.out.println("Route ID: "+i);	
			double route_taxitime = EvaluateRouteConfiProfit( vec_route[i],aircraft, backwards,  operatingMode);	
			if (route_taxitime < route_best_taxitime_confi)
			{
				route_best_taxitime_confi = route_taxitime;
				selected_route = vec_route[i];
			}
		}
		
		//System.out.println(RoutesSet.size()); // output number of generated candidate routes 
		return selected_route;		
	}
	
	public double EvaluateRouteConfiProfit(Route route, Aircraft aircraft, boolean backwards, String operatingMode){
		// calculate the CCP taxi time
		double[] taxitime = new double[this.nbScenarios];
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
		}
		Arrays.sort(taxitime);
		double indexdouble = (double)this.nbScenarios * ( this.conflevel);
		if (indexdouble == 0 ) return taxitime[0];
		return taxitime[(int) Math.ceil(indexdouble)-1];
		
	}
 
	//public TaxiTimeEstimator GetCCPtaxiTimeEstimator(TaxiTimeEstimator taxiTimeEstimator, int sceanrio_index) {		
	public TaxiTimeEstimator GetCCPtaxiTimeEstimator(int sceanrio_index) {					
		// to be added	
		sceanrio_index = sceanrio_index + 1;
		//TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("data/MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
		TaxiTimeEstimator tte = new LookupTaxiTimeEstimator("MAN_extra_Rav_edgeIDs.txt", "data/MAN_extra_Rav_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
		((LookupTaxiTimeEstimator)tte).readNextEdgeTimes("MAN_extra_Rav_nextEdges_edgeIDs.txt", "data/MAN_extra_Rav_nextEdges_times_triangles_un_"+ String.valueOf(this.uncertainLevel)+ "_sc_"+String.valueOf(sceanrio_index) +".txt");
		
		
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
							slot_taxitime = slot_taxitime + EvaluateRouteConfiProfit(a.getRoute(), a, a.getType() == Type.DEPARTURE, "1");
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
							total_rerouted_time += EvaluateRouteConfiProfit(a.getRoute(), a, a.getType() == Type.DEPARTURE, "1");
													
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


	



