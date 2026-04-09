package qpptwfuzzy;

import java.util.List;

import uk.me.jstott.jcoord.LatLng;
import uk.me.jstott.jcoord.UTMRef;

public class Node {
	public enum Type { 
		STAND,
		RUNWAY,
		INTERMEDIATE,
		HOLDING_POINT
	}
	
	/**true location*/
	private final LatLng latLngCoordinate;
	
	/**coord for display*/
	private double xCoordinate;
	/**coord for display*/
	private double yCoordinate;
	
	/**if a stand or runway, this is the name of that (if known)*/
	private String metaName;
	
	/**id from GM file*/
	private final String name;
	
	private Type type;
	
	/**nearby nodes that would conflict with this one during a pushback*/
	private List<Node> neighbours;
	
	public Node(String name, double latCoordinate, double lonCoordinate) {
		this(name, latCoordinate, lonCoordinate, 0, 0);
		
		UTMRef utm = this.latLngCoordinate.toUTMRef();
		this.xCoordinate = utm.getEasting();
		this.yCoordinate = utm.getNorthing();
		
		this.neighbours = null; // default is no neighbours
	}
	
	public Node(String name, double latCoordinate, double lonCoordinate, double xCoordinate, double yCoordinate) {
		this.name = name;
		this.latLngCoordinate = new LatLng(latCoordinate, lonCoordinate);
		this.xCoordinate = xCoordinate;
		this.yCoordinate = yCoordinate;
		this.metaName = "";
		this.type = Type.INTERMEDIATE;
		
	}
	
	public void setMetaName(String metaName) {
		this.metaName = metaName;
	}

	public LatLng getLatLonCoordinate() {
		return latLngCoordinate;
	}

	public double getxCoordinate() {
		return xCoordinate;
	}

	public double getyCoordinate() {
		return yCoordinate;
	}

	public String getMetaName() {
		return metaName;
	}

	public String getName() {
		return name;
	}
	
	public void setType(Type type) {
		this.type = type;
	}
	
	public Type getType() {
		return type;
	}
	
	public void setNeighbours(List<Node> neighbours) {
		this.neighbours = neighbours;
	}
	
	public List<Node> getNeighbours() {
		return neighbours;
	}
	
	public double[] toLatLonArray() {
		return new double[] {this.latLngCoordinate.getLat(), this.latLngCoordinate.getLng()};
	}
	
	@Override
	public String toString() {
		StringBuffer buf = new StringBuffer();
		buf.append("Node_[");
		buf.append(this.getName());
		buf.append("(");
		buf.append(this.getMetaName());
		buf.append(")_");
		buf.append(this.getLatLonCoordinate());
		buf.append("]");
		
		return buf.toString();
	}
}
