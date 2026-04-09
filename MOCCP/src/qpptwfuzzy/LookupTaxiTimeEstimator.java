package qpptwfuzzy;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.exc.StreamReadException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DatabindException;
import com.fasterxml.jackson.databind.ObjectMapper;

import qpptwfuzzy.Aircraft.Type;
import qpptwfuzzy.LookupFuelCostEstimator.CachedEstimate;
import autotaxiways.ProcessGraphForTTE;

/**
 * wraps an output file from matlab TTE model
 * two files:
 * input to MATLAB is a file as output by autotaxiways.ProcessGraphForTTE.java
 * output from MATLAB, times in one column (or three columns if going for triangular fcns)
 * that is:
 * type distance angle_error distance_long opMode log_distance log_angle 0 0 0 0 0 0 0 0 previousEdgeID currentEdgeID);
 * (0s are traffic levels: teID is id of edge)
 */
public class LookupTaxiTimeEstimator extends TaxiTimeEstimator {
	private static final boolean REPORT_MISSES = true;
	private static final long MISS_PENALTY = 86400 * 1000; // add on a day to any edge we don't have a time for (this will prevent wrapping/overflow that we'd get using MAX_VALUE)
	
	/**in the event that any of the trangular times have a zero lower bound, this is a maximum speed, to compute a minimal non-zero time for edges*/
	private static final double MAX_SPEED_MS = 30;
	
	/**
	 * the estimates. keys are previousEdgeIDs, then current edgeID on inner Map, then mode and ac type on innermost Map 
	 */
	private Map<String, Map<String, Map<String, CachedEstimate>>> lookupTable;
	
	/**
	 * optional extra set of estimates for backwards routing. same structure as lookupTable: keys are nextEdgeIDs, then current edgeID on inner Map, then mode and ac type on innermost Map 
	 */
	private Map<String, Map<String, Map<String, CachedEstimate>>> lookupTableNextEdges;
	
	private Map<String, Double> minEdgeTimes;
	
	private static final String INMIF_SEPARATOR = ProcessGraphForTTE.SEPARATOR;
	private static final String INMOF_SEPARATOR = "\\s+"; // matlab uses whitespace
	
	private static final String NULL_EDGE_ID = "-1";
	
	private static final String MODE_AC_TYPE_SEPARATOR = "-";
	
	private static final Map<Aircraft.Type, String> typeMap = new HashMap<>();
	static {
		typeMap.put(Type.DEPARTURE, "0");
		typeMap.put(Type.ARRIVAL, "1");
		typeMap.put(Type.OTHER, "2");
	}
	
	public LookupTaxiTimeEstimator(String matlabInputFile, String matlabOutputFile) {
		super(Method.EUCLIDEAN);
		
		// create maps
		this.lookupTable = new HashMap<>();
		this.minEdgeTimes = new HashMap<>();
		this.lookupTableNextEdges = null;
		
		// load data
//		readData(this.lookupTable, this.minEdgeTimes, matlabInputFile, matlabOutputFile);
		if (matlabInputFile != null && !matlabInputFile.trim().isEmpty()) {
		readData2(this.lookupTable, this.minEdgeTimes, matlabInputFile, matlabOutputFile); }    //Jiaxing
		
		// comparing some prev / current edge pairs
//		String a = "305", b = "306";
//		System.out.println("A "+this.estimateTime(a,b,Type.ARRIVAL,"1"));
//		System.out.println("B "+this.estimateTime(a,b,Type.DEPARTURE,"1"));
//		System.out.println("C "+this.estimateTime(b,a,Type.ARRIVAL,"1"));
//		System.out.println("D "+this.estimateTime(b,a,Type.DEPARTURE,"1"));
//		System.exit(0);
	}
	
	public LookupTaxiTimeEstimator(
	        Map<String, Map<String, Map<String, CachedEstimate>>> lookupTable,
	        Map<String, Double> minEdgeTimes) {
	    super(Method.EUCLIDEAN);
	    this.lookupTable = lookupTable;
	    this.minEdgeTimes = minEdgeTimes;
	    this.lookupTableNextEdges = null;
	}

	
	/**load in a pair of files (same as main data) with next-edge times rather than previous-edge ones, suitable for backwards routing*/
	public void readNextEdgeTimes(String matlabInputFile, String matlabOutputFile) {
		this.lookupTableNextEdges = new HashMap<>();
//		readData(this.lookupTableNextEdges, this.minEdgeTimes, matlabInputFile, matlabOutputFile);
		readData2(this.lookupTableNextEdges, this.minEdgeTimes, matlabInputFile, matlabOutputFile);     //Jiaxing
	}
	
	private static void readData(Map<String, Map<String, Map<String, CachedEstimate>>> lookupTableToPopulate, Map<String, Double> minEdgeTimesToUpdate, String matlabInputFile, String matlabOutputFile) {
		try {
			BufferedReader inMIF = new BufferedReader(new FileReader(matlabInputFile));
			BufferedReader inMOF = new BufferedReader(new FileReader(matlabOutputFile));
			
			String lineMIF;
			while ((lineMIF = inMIF.readLine()) != null) {
				String lineMOF = inMOF.readLine(); // files should be same length so will throw exception if they're not!
				
				// get edge IDs
				String[] colsMIF = lineMIF.split(INMIF_SEPARATOR);
				
				// last two cols are prev and current edge IDs
				String prevEdgeID = colsMIF[colsMIF.length - 2];
				String curEdgeID = colsMIF[colsMIF.length - 1];
				
				// type and mode are cols 0 and 4 respectively
				String type = colsMIF[0];
				String mode = colsMIF[4];
				
				// get times
				String[] colsMOF = lineMOF.trim().split(INMOF_SEPARATOR);
				
				// times in file are in minutes - convert to milliseconds!
				final double scale = 60000;
				CachedEstimate ce;
				if (colsMOF.length == 1) {
					ce = new CachedEstimate(Double.parseDouble(colsMOF[0]) * scale);
				} else if (colsMOF.length == 3) {
					double[] values = {Double.parseDouble(colsMOF[0]) * scale, Double.parseDouble(colsMOF[1]) * scale, Double.parseDouble(colsMOF[2]) * scale};
					final double minTime = (Double.parseDouble(colsMIF[1]) / MAX_SPEED_MS) * 1000; // colsMIF[1] is distance/edge length, *1000 to get milliseconds 

					//System.out.println();
					//ArrayTools.dump(values);
					for (int i = 0; i < values.length; i++) {
						if (values[i] > minTime) {
							int dd = 1;
						}
						values[i] = Math.max(values[i], minTime);
					}
					//ArrayTools.dump(values);
					
					ce = new CachedEstimate(values[0], values[1], values[2]);
				} else {
					inMIF.close();
					inMOF.close();
					throw new Exception("Times must be either 1 or 3 values. Found " + colsMOF.length + ": " + lineMOF);
				}
				
				// for previous and current edge ID
				Map<String, Map<String, CachedEstimate>> prevEdgeMap = lookupTableToPopulate.get(prevEdgeID);
				if (prevEdgeMap == null) {
					prevEdgeMap = new HashMap<>();
					lookupTableToPopulate.put(prevEdgeID, prevEdgeMap);
				}
				
				Map<String, CachedEstimate> curEdgeMap = prevEdgeMap.get(curEdgeID);
				if (curEdgeMap == null) {
					curEdgeMap = new HashMap<>();
					prevEdgeMap.put(curEdgeID, curEdgeMap);
				}
				
				curEdgeMap.put(type + MODE_AC_TYPE_SEPARATOR + mode, ce);
				
				Double existingMin = minEdgeTimesToUpdate.get(curEdgeID);
				if ((existingMin == null) || (ce.lb < existingMin.doubleValue())) {
					minEdgeTimesToUpdate.put(curEdgeID, ce.lb);
				}
			}
			
			inMIF.close();
			inMOF.close();
		} catch (Exception e) {
			System.err.println(LookupTaxiTimeEstimator.class.getName() + ": Problem reading the cached taxi time estimate files!");
			e.printStackTrace();
		}
	}
	
	private static void readData2(Map<String, Map<String, Map<String, CachedEstimate>>> lookupTableToPopulate, Map<String, Double> minEdgeTimesToUpdate, String matlabInputFile, String matlabOutputFile) {
			TaxiwayGraph tg = new TaxiwayGraph();
			String gmFile = "DenseData_FromPublicForFuzzy/MANC_1day_1.0_GM.txt";
			tg.readDataFileAndInitialise(gmFile, 0, 100000000L, 60);
			// Use Jackson's ObjectMapper to read JSON files.
	        ObjectMapper objectMapper = new ObjectMapper();
	        if ("53".equals(matlabOutputFile)) {
	        	int dd = 1;
	        }
	        try {
	        	// Parsing JSON into a Java HashMap
	        	HashMap<String, Object> javaMap = objectMapper.readValue(new File(matlabInputFile), HashMap.class);
	        	Object val = javaMap.get("x" + matlabOutputFile);
	        	if ("x53".equals(val)) {
	        	    // Do something if val equals "x53"
	        	    System.out.println("val is x53");
	        	}
	        	if (val instanceof HashMap) {
	        		HashMap<String, Object> row = (HashMap<String, Object>) val;
	                for (String key : row.keySet()) {
	                	String prevEdgeID;
		                String curEdgeID;
	                	String[] parts = key.substring(1).split("_");
	                	if (parts.length == 3) {
	                		prevEdgeID = "-1";
	                		curEdgeID = parts[2];
	                	}else {
		                prevEdgeID = parts[0];
		                curEdgeID = parts[1];}
	                	String type;
		                if (matlabInputFile.charAt(0) != 'A') {
		                	type = typeMap.get(Type.DEPARTURE);
		                }else {type = typeMap.get(Type.ARRIVAL);}
		                String mode = "1";
		                String values = (String) row.get(key);
		                // 去掉方括号
		                values = values.substring(1, values.length() - 1);
		                // 按逗号分割
		                String[] parts2 = values.split(",");
		                // 转换为 double 数组
		                double[] numbers = new double[parts2.length];
		                for (int i = 0; i < parts2.length; i++) {
		                    numbers[i] = Double.parseDouble(parts2[i].trim()); // trim() 去掉可能的空格
		                }
		                double length = tg.getEdges().get(curEdgeID).getLength();
		                double taxitime = numbers[1];
		                double fuelconsumption = numbers[2];
		                final double scale = 1000;
		                final double minTime = (length / MAX_SPEED_MS) * 1000;
		                double[] vals = {taxitime*scale, taxitime*scale, taxitime*scale};
		                for (int l = 0; l < vals.length; l++) {
							vals[l] = Math.max(vals[l], minTime);
						}
		                if (prevEdgeID == "-1") {
		                	int ddd = 1;
		                }
		                CachedEstimate ce;
						ce = new CachedEstimate(vals[0], vals[1], vals[2]);
						// for previous and current edge ID
						Map<String, Map<String, CachedEstimate>> prevEdgeMap = lookupTableToPopulate.get(prevEdgeID);
						if (prevEdgeMap == null) {
							prevEdgeMap = new HashMap<>();
							lookupTableToPopulate.put(prevEdgeID, prevEdgeMap);
						}
						
						Map<String, CachedEstimate> curEdgeMap = prevEdgeMap.get(curEdgeID);
						if (curEdgeMap == null) {
							curEdgeMap = new HashMap<>();
							prevEdgeMap.put(curEdgeID, curEdgeMap);
						}
						
						curEdgeMap.put( type + MODE_AC_TYPE_SEPARATOR + mode, ce);
						
						Double existingMin = minEdgeTimesToUpdate.get(curEdgeID);
						if ((existingMin == null) || (ce.lb < existingMin.doubleValue())) {
							minEdgeTimesToUpdate.put(curEdgeID, ce.lb);
						}
	                }
	            }	
	            }
	        catch (IOException e) {
	                e.printStackTrace();
		     	} 
	  
		}
	
	@Override
	/**must supply either 1 or two edges (that is, either "currentEdge" or "previousEdge"&"currentEdge")*/
	public TimeEstimate estimateTime(Node start, Node end, List<Edge> edges, Edge previousEdge, Type type, String mode) {
		String prevEdgeID = (previousEdge == null) ? NULL_EDGE_ID : previousEdge.getName();
		
		TimeEstimate rval = null;
		for (Edge curEdge : edges) {
			String curEdgeID = curEdge.getName();
			TimeEstimate curTE = estimateTime(curEdgeID, prevEdgeID, type, mode);
			if (curTE == null) {
				curTE = new TimeEstimate(MISS_PENALTY);
			}
			
			if (rval == null) {
				rval = curTE;
			} else {
				rval = rval.add(curTE);
			}
			
			prevEdgeID = curEdgeID;
		}
		
		return rval;
	}
	
	public TimeEstimate estimateTimeUsingNextEdge(List<Edge> edges, Edge nextEdge, Type type, String mode) {
		String nextEdgeID = (nextEdge == null) ? NULL_EDGE_ID : nextEdge.getName();
		
		TimeEstimate rval = null;
		for (int index = edges.size() - 1; index >= 0; index--) {
			Edge curEdge = edges.get(index);
			
			String curEdgeID = curEdge.getName();
			TimeEstimate curTE = estimateTimeUsingNextEdge(curEdgeID, nextEdgeID, type, mode);
			if (curTE == null) {
				curTE = new TimeEstimate(MISS_PENALTY);
			}
			
			if (rval == null) {
				rval = curTE;
			} else {
				rval = rval.add(curTE);
			}
			
			nextEdgeID = curEdgeID;
		}
		
		return rval;
	}
	//xw from private to public
	public TimeEstimate estimateTime(String curEdgeID, String prevEdgeID, Type type, String mode) {
	//private TimeEstimate estimateTime(String curEdgeID, String prevEdgeID, Type type, String mode) {
		//private TimeEstimate estimateTime(String curEdgeID, String prevEdgeID, Type type, String mode) {
		Map<String, Map<String, CachedEstimate>> prevEdgeMap = this.lookupTable.get(prevEdgeID);
		if (prevEdgeMap == null) {
			if (REPORT_MISSES) {
				System.err.println("Couldn't find previous edge " + prevEdgeID);
			}
			return null;
		} else {
			Map<String, CachedEstimate> curEdgeMap = prevEdgeMap.get(curEdgeID);
			
			if (curEdgeMap == null) {
				if (REPORT_MISSES) {
					System.err.println("Couldn't find current edge " + curEdgeID + ", for previous edge " + prevEdgeID);
				}
				return null;
			} else {
				String s = typeMap.get(type) + MODE_AC_TYPE_SEPARATOR + mode;
				
				CachedEstimate ce = curEdgeMap.get(s);
				
				if (ce == null) {
					if (REPORT_MISSES) {
						System.err.println("Couldn't find type/mode " + s + " for edge, " + curEdgeID + " and previous edge " + prevEdgeID);
					}
					return null;
				} else {
					return ce.toTimeEstimate();
				}
			}
		}
	}
	//xw from private to public
	public TimeEstimate estimateTimeUsingNextEdge(String curEdgeID, String nextEdgeID, Type type, String mode) {
	//private TimeEstimate estimateTimeUsingNextEdge(String curEdgeID, String nextEdgeID, Type type, String mode) {
		Map<String, Map<String, CachedEstimate>> nextEdgeMap = this.lookupTableNextEdges.get(nextEdgeID);
		if (nextEdgeMap == null) {
			if (REPORT_MISSES) {
				System.err.println("Couldn't find next edge " + nextEdgeID);
			}
			return null;
		} else {
			Map<String, CachedEstimate> curEdgeMap = nextEdgeMap.get(curEdgeID);
			
			if (curEdgeMap == null) {
				if (REPORT_MISSES) {
					System.err.println("Couldn't find current edge " + curEdgeID + ", for next edge " + nextEdgeID);
				}
				return null;
			} else {
				String s = typeMap.get(type) + MODE_AC_TYPE_SEPARATOR + mode;
				
				CachedEstimate ce = curEdgeMap.get(s);
				
				if (ce == null) {
					if (REPORT_MISSES) {
						System.err.println("Couldn't find type/mode " + s + " for edge, " + curEdgeID + " and next edge " + nextEdgeID);
					}
					return null;
				} else {
					return ce.toTimeEstimate();
				}
			}
		}
	}
	
	@Override
	/**this has to override the superclass implementation, because that doesn't recognise multiple values for modes/types*/
	public long getMinEdgeTime(Edge e) {
		// it's possible that there is no time for this edge - if it's not likely to be used in routes
		// so check for null, and if it is null, return MAX_VALUE: this will rule it out of routes altogether
		Double d = this.minEdgeTimes.get(e.getName());
		if (d !=null) {
			return this.minEdgeTimes.get(e.getName()).longValue();
		} else {
			//System.out.println("No min time for edge " + e.toString() + ", assigning MISS_PENALTY");
			return MISS_PENALTY;
		}
	}
	
	/*
	@Override
	public double getDistanceTravelledInTime(Aircraft a, long timeInMilliseconds) {
		// TODO Auto-generated method stub
		return super.getDistanceTravelledInTime(a, timeInMilliseconds);
	}
	*/
	
	public static class CachedEstimate {
//		static {
//			System.err.println("WARNING: LookupTTE using crisp or approximate times for debugging. Change toTimeEstimate() back!");
//		}
		
		public boolean crisp;
		public double lb;
		public double modal;
		public double ub;
		
		public CachedEstimate(double modal) {
			this.crisp = true;
			this.modal = this.lb = this.ub = modal;
		}
		
		public CachedEstimate(double lb, double modal, double ub) {
			this.crisp = false;
			this.lb = lb;
			this.modal = modal;
			this.ub = ub;
		}
		
		public TimeEstimate toTimeEstimate() {
			return new TimeEstimate((long)this.lb, (long)this.modal, (long)this.ub);
			//return new TimeEstimate((long)this.modal, (long)this.modal, (long)this.modal);
			//return new TimeEstimate((long)((this.lb + this.modal) / 2), (long)this.modal, (long)((this.ub + this.modal) / 2));
		}
		
		@Override
		public String toString() {
			if (this.crisp) {
				return "CachedEstimate["+this.modal+"]";
			} else {
				return "CachedEstimate["+this.lb+"," +this.modal+","+this.ub+"]";
			}
		}
	}
	
	public static LookupTaxiTimeEstimator createAverageEstimatorFromMultipleJsons(String arrJsonPath, String depJsonPath, String gmPath){
	    LookupTaxiTimeEstimator estimator = new LookupTaxiTimeEstimator("", "");

	    // Arrival: build lookupTable (arrival only)
	    LookupTaxiTimeEstimator arrivalEstimator = createEstimatorFromJson(arrJsonPath, gmPath, true);
	    estimator.lookupTable = arrivalEstimator.lookupTable;
	    estimator.minEdgeTimes = arrivalEstimator.minEdgeTimes;

	    // Departure: build lookupTableNextEdges (departure only)
	    LookupTaxiTimeEstimator departureEstimator = createEstimatorFromJson(depJsonPath, gmPath, false);
	    estimator.lookupTableNextEdges = departureEstimator.lookupTableNextEdges;

	    return estimator;
	}

	public static LookupTaxiTimeEstimator createAverageEstimatorFromMultipleJsons2(String arrJsonPath, String depJsonPath, String gmPath){
	    LookupTaxiTimeEstimator estimator = new LookupTaxiTimeEstimator("", "");

	    // Arrival: build lookupTable (arrival only)
	    LookupTaxiTimeEstimator arrivalEstimator = createEstimatorFromJson2(arrJsonPath, gmPath, true);
	    estimator.lookupTable = arrivalEstimator.lookupTable;
	    estimator.minEdgeTimes = arrivalEstimator.minEdgeTimes;

	    // Departure: build lookupTableNextEdges (departure only)
	    LookupTaxiTimeEstimator departureEstimator = createEstimatorFromJson2(depJsonPath, gmPath, false);
	    estimator.lookupTableNextEdges = departureEstimator.lookupTableNextEdges;

	    return estimator;
	}
	
	private static LookupTaxiTimeEstimator createEstimatorFromJson(String jsonPath, String gmPath, boolean isArrival){
	    TaxiwayGraph tg = new TaxiwayGraph();
	    tg.readDataFileAndInitialise(gmPath, 0, 100000000L, 60);

	    ObjectMapper mapper = new ObjectMapper();
	    Map<String, Map<String, Object>> allRuns = null;
		try {
			allRuns = mapper.readValue(
			    new File(jsonPath), new TypeReference<Map<String, Map<String, Object>>>() {}
			);
		} catch (StreamReadException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (DatabindException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

	    Map<String, Map<String, Map<String, List<Double>>>> valuesByEdge = new HashMap<>();
	    final double scale = 1000;

	    for (int run = 1; run <= 30; run++) {
	        Map<String, Object> runData = allRuns.get('x' + String.valueOf(run));
	        if (runData == null) continue;

	        for (Map.Entry<String, Object> entry : runData.entrySet()) {
	            String edgeKey = entry.getKey();
	            String[] parts = edgeKey.substring(1).split("_");
	            
	            if (parts.length==3) {
	            	int dddddd = 1;
	            }

	            String prevEdgeID = (parts.length == 3) ? "-1" : parts[0];
	            String curEdgeID = (parts.length == 3) ? parts[2] : parts[1];

	            String mode = "1";
	            String type = isArrival ? typeMap.get(Type.ARRIVAL) : typeMap.get(Type.DEPARTURE);
	            String fullKey = type + MODE_AC_TYPE_SEPARATOR + mode;

	            // Parse the value, which is a JSON list string like "[0.1, 23.4, 1.6]"
	            String raw = entry.getValue().toString();
	            raw = raw.substring(1, raw.length() - 1);
	            String[] tokens = raw.split(",");
	            double taxitime = Double.parseDouble(tokens[1].trim()) * scale;

	            valuesByEdge
	                .computeIfAbsent(prevEdgeID, k -> new HashMap<>())
	                .computeIfAbsent(curEdgeID, k -> new HashMap<>())
	                .computeIfAbsent(fullKey, k -> new java.util.ArrayList<>())
	                .add(taxitime);
	        }
	    }

	    Map<String, Map<String, Map<String, CachedEstimate>>> lookupTable = new HashMap<>();
	    Map<String, Map<String, Map<String, CachedEstimate>>> lookupTableNextEdges = new HashMap<>();
	    Map<String, Double> minEdgeTimes = new HashMap<>();

	    for (String prevEdge : valuesByEdge.keySet()) {
	        for (String curEdge : valuesByEdge.get(prevEdge).keySet()) {
	            for (String key : valuesByEdge.get(prevEdge).get(curEdge).keySet()) {
	                List<Double> vals = valuesByEdge.get(prevEdge).get(curEdge).get(key);
	                if (vals.isEmpty()) continue;

	                double sum = 0, min = Double.MAX_VALUE, max = Double.MIN_VALUE;
	                for (double v : vals) {
	                    sum += v;
	                    if (v < min) min = v;
	                    if (v > max) max = v;
	                }
	                double avg = sum / vals.size();

	                CachedEstimate ce = new CachedEstimate(min, avg, max);

	                if (isArrival) {
	                    lookupTable
	                        .computeIfAbsent(prevEdge, k -> new HashMap<>())
	                        .computeIfAbsent(curEdge, k -> new HashMap<>())
	                        .put(key, ce);

	                    minEdgeTimes.merge(curEdge, min, Math::min);
	                } else {
	                    // For departure, populate lookupTableNextEdges (edges reachable from prevEdge)
	                    lookupTableNextEdges
	                        .computeIfAbsent(prevEdge, k -> new HashMap<>())
	                        .computeIfAbsent(curEdge, k -> new HashMap<>())
	                        .put(key, ce);
	                }
	            }
	        }
	    }

	    LookupTaxiTimeEstimator estimator = new LookupTaxiTimeEstimator("", "");
	    if (isArrival) {
	        estimator.lookupTable = lookupTable;
	        estimator.minEdgeTimes = minEdgeTimes;
	    } else {
	        estimator.lookupTableNextEdges = lookupTableNextEdges;
	    }
	    return estimator;
	}

	private static LookupTaxiTimeEstimator createEstimatorFromJson2(String jsonPath, String gmPath, boolean isArrival){
	    TaxiwayGraph tg = new TaxiwayGraph();
	    tg.readDataFileAndInitialise(gmPath, 0, 100000000L, 60);

	    ObjectMapper mapper = new ObjectMapper();
	    Map<String, Map<String, Object>> allRuns = null;
		try {
			allRuns = mapper.readValue(
			    new File(jsonPath), new TypeReference<Map<String, Map<String, Object>>>() {}
			);
		} catch (StreamReadException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (DatabindException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

	    Map<String, Map<String, Map<String, List<Double>>>> valuesByEdge = new HashMap<>();
	    final double scale = 1000;

	    for (int run = 1; run <= 30; run++) {
	        Map<String, Object> runData = allRuns.get('x' + String.valueOf(run));
	        if (runData == null) continue;

	        for (Map.Entry<String, Object> entry : runData.entrySet()) {
	            String edgeKey = entry.getKey();
	            String[] parts = edgeKey.substring(1).split("_");
	            
	            if (parts.length==3) {
	            	int dddddd = 1;
	            }

	            String prevEdgeID = (parts.length == 3) ? "-1" : parts[0];
	            String curEdgeID = (parts.length == 3) ? parts[2] : parts[1];

	            String mode = "1";
	            String type = isArrival ? typeMap.get(Type.ARRIVAL) : typeMap.get(Type.DEPARTURE);
	            String fullKey = type + MODE_AC_TYPE_SEPARATOR + mode;

	            // Parse the value, which is a JSON list string like "[0.1, 23.4, 1.6]"
	            String raw = entry.getValue().toString();
	            raw = raw.substring(1, raw.length() - 1);
	            String[] tokens = raw.split(",");
	            double taxitime = Double.parseDouble(tokens[1].trim()) * scale;

	            valuesByEdge
	                .computeIfAbsent(prevEdgeID, k -> new HashMap<>())
	                .computeIfAbsent(curEdgeID, k -> new HashMap<>())
	                .computeIfAbsent(fullKey, k -> new java.util.ArrayList<>())
	                .add(taxitime);
	        }
	    }

	    Map<String, Map<String, Map<String, CachedEstimate>>> lookupTable = new HashMap<>();
	    Map<String, Map<String, Map<String, CachedEstimate>>> lookupTableNextEdges = new HashMap<>();
	    Map<String, Double> minEdgeTimes = new HashMap<>();

	    for (String prevEdge : valuesByEdge.keySet()) {
	        for (String curEdge : valuesByEdge.get(prevEdge).keySet()) {
	            for (String key : valuesByEdge.get(prevEdge).get(curEdge).keySet()) {
	                List<Double> vals = valuesByEdge.get(prevEdge).get(curEdge).get(key);
	                if (vals.isEmpty()) continue;

	                double min = Double.MAX_VALUE, max = Double.MIN_VALUE;
	                for (double v : vals) {
	                    if (v < min) min = v;
	                    if (v > max) max = v;
	                }

	                // Use worst-case value (max) as the representative value
	                CachedEstimate ce = new CachedEstimate(min, max, max);


	                if (isArrival) {
	                    lookupTable
	                        .computeIfAbsent(prevEdge, k -> new HashMap<>())
	                        .computeIfAbsent(curEdge, k -> new HashMap<>())
	                        .put(key, ce);

	                    minEdgeTimes.merge(curEdge, min, Math::min);
	                } else {
	                    // For departure, populate lookupTableNextEdges (edges reachable from prevEdge)
	                    lookupTableNextEdges
	                        .computeIfAbsent(prevEdge, k -> new HashMap<>())
	                        .computeIfAbsent(curEdge, k -> new HashMap<>())
	                        .put(key, ce);
	                }
	            }
	        }
	    }

	    LookupTaxiTimeEstimator estimator = new LookupTaxiTimeEstimator("", "");
	    if (isArrival) {
	        estimator.lookupTable = lookupTable;
	        estimator.minEdgeTimes = minEdgeTimes;
	    } else {
	        estimator.lookupTableNextEdges = lookupTableNextEdges;
	    }
	    return estimator;
	}

}
