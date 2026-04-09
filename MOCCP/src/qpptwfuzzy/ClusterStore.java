package qpptwfuzzy;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * uses Java collections hashset and hashmap so items must have equals() and hashCode() methods implemented correctly
 * (unless you want the default behaviour for those)
 * this class is not thread-safe: safety must be ensured externally
 * @author sbr
 *
 * @param <T>
 */
public class ClusterStore<T> {
	private Map<T, Cluster> itemClusters;
	
	private Set<Cluster> clusters;
	
	public ClusterStore() {
		this.itemClusters = new HashMap<>();
		this.clusters = new HashSet<>();
	}
	
	/**
	 * add the specified item. Don't bother if the item is already stored
	 * @param item
	 */
	public void addItem(T item) {
		if (!this.itemClusters.containsKey(item)) {
			Cluster c = new Cluster();
			c.addItem(item);
			this.itemClusters.put(item, c);
			this.clusters.add(c);
		}
	}
	
	/**
	 * Take two items:
	 *  if they are in the same cluster, do nothing
	 *  if they are in different clusters, merge those clusters
	 * @param item1
	 * @param item2
	 * @throws IllegalArgumentException if either item is not in a cluster
	 */
	public void mergeClustersForItems(T item1, T item2) {
		Cluster cluster1 = this.itemClusters.get(item1);
		Cluster cluster2 = this.itemClusters.get(item2);
		
		if (cluster1 == null) {
			throw new IllegalArgumentException("Cluster not found for item 1");
		} else if (cluster2 == null) {
			throw new IllegalArgumentException("Cluster not found for item 2");
		}
		
		if (!cluster1.equals(cluster2)) {
			mergeClusters(cluster1, cluster2);
		}
	}
	
	// internal - merge clusters
	// everything in cluster2 is moved into cluster1, and cluster2 is deleted
	private void mergeClusters(Cluster cluster1, Cluster cluster2) {
		// take all items in cluster2 and put into cluster1
		for (T item : cluster2.getItems()) {
			cluster1.addItem(item);
			this.itemClusters.put(item, cluster1);	
		}
		
		this.clusters.remove(cluster2);
	}
	
	// get all clusters
	public Set<Cluster> getClusters() {
		return Collections.unmodifiableSet(this.clusters);
	}
	
	private static long nextClusterSeqno = 0;
	public class Cluster {
		private final long seqno;;
		private Set<T> items;
		
		public Cluster() {
			this.seqno = nextClusterSeqno++;
			this.items = new HashSet<>();
		}
		
		public Set<T> getItems() {
			return Collections.unmodifiableSet(this.items);
		}
		
		public void addItem(T item) {
			this.items.add(item);
		}
		
		public boolean equals(Object that) {
			return this.seqno == ((ClusterStore<?>.Cluster)that).seqno;
		}
		
		@Override
		public int hashCode() {
			return Long.valueOf(seqno).hashCode();
		}
		
		@Override
		public String toString() {
			return "Cluster@" + this.seqno + "[" + items.toString() + "]";
		}
	}
	
	public static void main(String[] args) {
		ClusterStore<String> cs = new ClusterStore<>();
		
		cs.addItem("A");
		cs.addItem("B");
		cs.addItem("C");
		cs.addItem("D");
		
		System.out.println(cs.clusters);
		
		cs.mergeClustersForItems("A", "C");
		
		System.out.println(cs.clusters);
	}
}
