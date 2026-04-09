package qpptwfuzzy;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.TreeMap;

import org.jgrapht.Graphs;
import org.jgrapht.alg.DijkstraShortestPath;
import org.jgrapht.graph.WeightedMultigraph;

import qpptwfuzzy.Node.Type;
import fuzzySets.TriangularMembershipFn;

public class TaxiwayGraph {
	private WeightedMultigraph<Node,Edge> graph;
	private Map<String,Node> nodes;
	private Map<String,Edge> edges;
	
	/**runway objects - each contains a list of edges representing a runway; indexed by runway name e.g. 06/30*/
	private Map<String, Runway> runways;
	
	/**stand nodes indexed by stand name*/
	private Map<String, Node> standNodes;
	
	public TaxiwayGraph() {
		this.graph = new WeightedMultigraph<Node, Edge>(Edge.class);
		this.nodes = new HashMap<String, Node>();
		this.edges = new HashMap<String, Edge>();
	}
	
	public void readDataFileAndInitialise(String filename, long timeperiodStart, long timePeriodEnd, double thresholdDistanceMetresForEdgeConflicts) {
		this.readData(filename);
		this.initialiseTimeWindows(timeperiodStart, timePeriodEnd);
		for (Edge e : this.edges.values()) {
			e.determineConflictingEdges(this.edges.values(), thresholdDistanceMetresForEdgeConflicts);
		}
	}
	
	public void calcEdgeMinimumTaxiTimes(TaxiTimeEstimator te) {
		for (Edge e : this.edges.values()) {
			e.setMinTaxiTime(te.getMinEdgeTime(e));
		}
	}
	
	/**reset time windows for all edges to the specified period
	 * TODO somewhere - maybe not here but during routing? - we'll need to reserve timeslots for takeoffs on aircraft crossing edges
	 * Also need to reserve timeslots for aircraft parked on stands that have taxiways crossing them - so look for pairs of AC that are on the same
	 * stand (or departures/arrivals with no pair) and reserve accordingly
	 * */
	public void initialiseTimeWindows(double startTime, double endTime) {
		for (Edge e : this.edges.values()) {
			e.setInitialTimePeriod(new TriangularMembershipFn(startTime, startTime, startTime) , new TriangularMembershipFn(endTime, endTime, endTime));
		}
	}
	
	/**is a move of a specified aircraft from edge 1 to edge 2 allowed (maybe there's too tight an angle? Or something else?)
	 * currently unimplemented - always returns true*/
	public boolean isMoveLegal(Edge from, Edge to, Aircraft a) {
		return true; // currently no logic implemented here
	}
	
	
	public List<Edge> getDijkstraShortestPathBetweenNodes(Node from, Node to) {
		DijkstraShortestPath<Node, Edge> dsp = new DijkstraShortestPath<Node, Edge>(this.graph, from, to);
		return dsp.getPathEdgeList();
	}

	/**read data from GM file and initialise*/
	private void readData(String filename) {
		try {
			BufferedReader in = new BufferedReader(new FileReader(filename));
			
			int stage = -1; // stage 0=nodes,1=edges,2=aircraft
			Map<String,Integer> indices = new HashMap<String,Integer>(); // somewhere to keep column indices
			String line;
			while ((line = in.readLine()) != null) {
				//System.out.println(line);
				if (line.startsWith("%SECTION%")) {
					if (line.contains("Nodes")) {
						stage = 0;
					} else if (line.contains("Edges")) {
						stage = 1;
					} else if (line.contains("Aircraft")) { // this is done elsewhere at the moment
						stage = 2;
					} else {
						stage = -1; // ignore other data
					}
				} else if (line.startsWith("%FIELDS%")) {
					indices.clear();
					String[] headings = line.split(";");
					for (int i = 0; i < headings.length; i++) {
						indices.put(headings[i], i);
					}
				} else if (line.startsWith("%DESCRIPTION%")) {
					/*do nothing?*/
				} else if (line.startsWith("%")) {
					/*do nothing?*/
				} else { // a data line
					String[] cols = line.split(";");
					
					if (stage == 0) { // nodes
						String id = cols[indices.get("node_id")];
						
						double lat = 0;
						double lon = 0;
						if (indices.containsKey("lon")) {
							lon = Double.parseDouble(cols[indices.get("lon")]);
						}
						if (indices.containsKey("lat")) {
							lat = Double.parseDouble(cols[indices.get("lat")]);
						}
						Node n = new Node(id, lat, lon);
						if (indices.containsKey("specification")) {
							String spec = cols[indices.get("specification")];
							if (spec.equals("runway")) {
								n.setType(Type.RUNWAY);
							} else if (spec.equals("holding_point")){
								n.setType(Type.HOLDING_POINT);
							} else if (spec.equals("intermediate")) {
								n.setType(Type.INTERMEDIATE);
							} else if (spec.equals("gate")) {
								n.setType(Type.STAND);
							}
						}
						if(indices.containsKey("name")) {
							String name = cols[indices.get("name")];
							if ((name != null) && !name.isEmpty()) {
								n.setMetaName(name);
							}
						}
						
						this.nodes.put(id, n);
						this.graph.addVertex(n);
					} else if (stage == 1) { // edges
						int specCol = indices.get("specification");
						if (cols[specCol].equals("taxiway") || cols[specCol].equals("gate")) { // ignore runways! we're only interested in taxiways and edges leading to gates
							String id = cols[indices.get("edge_id")];
							Node source = nodes.get(cols[indices.get("start_node")]);
							Node destination = nodes.get(cols[indices.get("end_node")]);
							double length;
							if (indices.containsKey("length")) {
								length = Double.parseDouble(cols[indices.get("length")]);
							} else {
								length = Util.distance(source, destination);
							}
							Edge te = new Edge(id, length);
							te.setNodeA(source);
							te.setNodeB(destination);
	
							/* currently ignore taxi times in file
							if (indices.containsKey("traversal_time")) {
								String[] ts = cols[indices.get("traversal_time")].replace("[", "").replace("]", "").split(",");
								double[] times = new double[ts.length];
								for (int i = 0; i < times.length; i++) {
									times[i] = Double.parseDouble(ts[i]);
								}
								te.setTraversalTimes(times);
							} else {
								te.setTraversalTimes(new double[]{1});
							}
							*/
							this.edges.put(id, te);
							this.graph.addEdge(source, destination, te);
							this.graph.setEdgeWeight(te, length);
						} // end of check for taxiway/gate edges
					} // end of edge parse block
				}
			} // end of loop over file
			
			in.close();
		} catch (IOException e) {
			e.printStackTrace();
			System.exit(1);
		}
		
		this.runways = locateRunways(this.nodes.values());
		this.standNodes = locateStandNodes();
	}
	
	public Map<String, Edge> getEdges() {
		return edges;
	}
	
	public Map<String, Node> getNodes() {
		return nodes;
	}
	
	private Map<String, Node> locateStandNodes() {
		Map<String, Node> rval = new TreeMap<String, Node>();
		for (Entry<String, Node> e : this.nodes.entrySet()) {
			if (e.getValue().getType() == Type.STAND) {
				rval.put(e.getValue().getMetaName(), e.getValue());
			}
		}
		
		return rval;
	}
	
	public Map<String, Node> getStandNodes() {
		return standNodes;
	}
	
	/**
	 * runway name should be e.g. 05 or 23R (not the slash notation like 05/23) 
	 * @return null if not found*/
	public Node getRunwayEntranceNodeByName(String name) {
		for (Runway runway : this.runways.values()) {
			if (runway.getName1().equalsIgnoreCase(name)) {
				return runway.getEntranceNodes1().get(0);
			} else if (runway.getName2().equalsIgnoreCase(name)) {
				return runway.getEntranceNodes2().get(0);
			}
		}
		
		return null;
	}
	
	/**
	 * runway name should be e.g. 05 or 23R (not the slash notation like 05/23) 
	 * @return null if not found*/
	public Node getRunwayExitNodeByName(String name) {
		for (Runway runway : this.runways.values()) {
			if (runway.getName1().equalsIgnoreCase(name)) {
				return runway.getEntranceNodes2().get(0);
			} else if (runway.getName2().equalsIgnoreCase(name)) {
				return runway.getEntranceNodes1().get(0);
			}
		}
		
		return null;
	}
	
	public WeightedMultigraph<Node, Edge> getGraph() {
		return graph;
	}
	
	/**get the groups that each stand belongs to - all stands within the specified distance along the taxiways*/
	public void determineAndSetStandGroups(double maxDistance) {
		for (Node currentNode : this.getStandNodes().values()) {
			List<Node> neighbours = new ArrayList<Node>();
			
			// traverse the graph, try every route until we reach a stand or run beyond the maxDistance
			checkForNeighbours(neighbours, null, currentNode, 0, maxDistance);
			
			currentNode.setNeighbours(neighbours);
		}
	}
	
	/**
	 * @param neighbours - list to add neighbours to if found
	 * @param previousNode - last node travelled from to reach here
	 * @param nodeToCheck - node to inspect for neighbours
	 * @param distanceToNodeToCheck
	 * @param maxDistance
	 */
	private void checkForNeighbours(List<Node> neighbours, Node previousNode, Node nodeToCheck, double distanceToNodeToCheck, double maxDistance) {
		// for all possible neighbours of this node
		for (Edge e : this.graph.edgesOf(nodeToCheck)) {
			Node n = Graphs.getOppositeVertex(this.graph, e, nodeToCheck);
			
			if ((n != previousNode) && (distanceToNodeToCheck + e.getLength() < maxDistance)) { // don't go back, and don't go along edges that exceed max distance
				// if a stand, add to list of neighbours for start node
				if (n.getType() == Type.STAND) {
					neighbours.add(n);
				}
				
				// either way, now look for neighbours of this new node
				checkForNeighbours(neighbours, nodeToCheck, n, distanceToNodeToCheck + e.getLength(), maxDistance);
			}
		}
	}
	
	private Map<String, Runway> locateRunways(Collection<Node> nodes) {
		Map<String, Runway> runways = new TreeMap<String, Runway>();
		
		for (Node tn : nodes) {
			if (tn.getType() == Node.Type.RUNWAY) {
				String name = tn.getMetaName();
				
				if ((name != null) && !name.isEmpty()) {
					Runway runway = runways.get(name);
					if (runway == null) {
						runway = new Runway(name);
						runways.put(name, runway);
					}
					runway.addNode(tn);
				}
			}
		}
		
		for (Runway r : runways.values()) {
			r.determineEntranceNodes();
		}
		
		return runways;
	}
	
	public class Runway {
		private String name; // e.g. 05L/23R
		private String name1; // e.g. 05L
		private String name2; // e.g. 23R
		private Set<Node> nodes;
		private List<Node> entranceNodes1; // these are entrance nodes for 05L, also exit nodes for 23R, in order of increasing distance from the start of 05L
		private List<Node> entranceNodes2; // these are entrance nodes for 23R, also exit nodes for 05L, in order of increasing distance from the start of 23R
		private List<Double> distances1; // distance that each node in entranceNodes1 is from start of runway
		private List<Double> distances2; // distance that each node in entranceNodes2 is from start of runway
		
		public Runway(String name) {
			this.name = name;
			String[] split = name.split("[/\\\\-]");
			this.name1 = split[0].trim();
			this.name2 = split[1].trim();
			
			this.nodes = new HashSet<>();
			this.entranceNodes1 = null;
			this.entranceNodes2 = null;
		}
		
		public void addNode(Node tn) {
			this.nodes.add(tn);
		}
		
		public void determineEntranceNodes() {
			// figure out which nodes are at the ends
			// if this is a 00/18 RW, then the first node is the one with smallest latitude
			// otherwise, the first node is the one with the smallest longitude
			boolean compareLat = name.contains("00") || name.contains("18");
			
			this.entranceNodes1 = new ArrayList<>();
			this.entranceNodes2 = new ArrayList<>();
			this.distances1 = new ArrayList<>();
			this.distances2 = new ArrayList<>();
			
			double lowestValue = Double.POSITIVE_INFINITY;
			double highestValue = Double.NEGATIVE_INFINITY;
			Node end1 = null;
			Node end2 = null;
			for (Node n : nodes) {
				if ((compareLat ? n.getLatLonCoordinate().getLat() : n.getLatLonCoordinate().getLng()) < lowestValue) {
					end1 = n;
					lowestValue = n.getLatLonCoordinate().getLng();
				}
				if ((compareLat ? n.getLatLonCoordinate().getLat() : n.getLatLonCoordinate().getLng()) > highestValue) {
					end2 = n;
					highestValue = n.getLatLonCoordinate().getLng();
				}
			}
			
			// now, for each node, which end is it closest to?
			for (Node tn : nodes) {
				if (tn.getType() == Node.Type.RUNWAY) { // only add runway nodes
					// only add nodes that touch non-runway edges
					if (isNodeOnTaxiway(tn)) {
						double tnFromDistance1 = Util.distance(tn, end1);
						double tnFromDistance2 = Util.distance(tn, end2);
						
						if (tnFromDistance1 < tnFromDistance2) {
							if (!entranceNodes1.contains(tn)) {
								entranceNodes1.add(tn);
								distances1.add(tnFromDistance1);
							}
						} else {
							if (!entranceNodes2.contains(tn)) {
								entranceNodes2.add(tn);
								distances2.add(tnFromDistance2);
							}
						}
					}
				}
			}
			
			// finally, sort the lists of nodes
			for (int i = 0; i < entranceNodes1.size(); i++) {
				for (int j = 0; j < entranceNodes1.size(); j++) {
					if (i != j) {
						if (distances1.get(j) > distances1.get(i)) {
							Collections.swap(entranceNodes1, i, j);
							Collections.swap(distances1, i, j);
						}
					}
				}
			}
			for (int i = 0; i < entranceNodes2.size(); i++) {
				for (int j = 0; j < entranceNodes2.size(); j++) {
					if (i != j) {
						if (distances2.get(j) > distances2.get(i)) {
							Collections.swap(entranceNodes2, i, j);
							Collections.swap(distances2, i, j);
						}
					}
				}
			}

//			Util.debugPrintln("1:" + ArrayTools.toString(entranceNodes1.toArray(), ","));
//			Util.debugPrintln("1:" + ArrayTools.toString(distances1.toArray(), ","));
//			Util.debugPrintln("2:" + ArrayTools.toString(entranceNodes2.toArray(), ","));
//			Util.debugPrintln("2:" + ArrayTools.toString(distances2.toArray(), ","));
		} // end of determineEntranceNodes() method
		
		private boolean isNodeOnTaxiway(Node n) {
			for (Edge e : graph.edgesOf(n)) {
				if (e.isTaxiway()) {
					return true;
				}
			}
			
			return false;
		}
		
		public String getName() {
			return name;
		}
		
		public String getName1() {
			return name1;
		}
		
		public String getName2() {
			return name2;
		}
		
		public List<Node> getEntranceNodes1() {
			return entranceNodes1;
		}
		
		public List<Node> getEntranceNodes2() {
			return entranceNodes2;
		}
		
		public Set<Node> getNodes() {
			return nodes;
		}
	} // end of runway subclass
}
