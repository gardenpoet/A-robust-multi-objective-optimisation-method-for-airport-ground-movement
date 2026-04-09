package qpptwfuzzy;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Collection;
import java.util.concurrent.TimeUnit;

import uk.me.jstott.jcoord.LatLng;
import autotaxiways.TaxiEdge;
import autotaxiways.TaxiNode;
import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Icon;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.KmlFactory;
import de.micromata.opengis.kml.v_2_2_0.LineString;
import de.micromata.opengis.kml.v_2_2_0.Placemark;
import de.micromata.opengis.kml.v_2_2_0.Style;

public class Util {
	private static final double DISTANCE_THRESHOLD_FOR_ZERO_M = 0.1; // equal LatLng value can return distances that are non-zero
	
	/**@return distance in metres between two nodes*/
	public static double distance(Node node1, Node node2) {
		//return distance(node1.getLatCoordinate(), node1.getLonCoordinate(), node2.getLatCoordinate(), node2.getLonCoordinate());
		return distance(node1.getLatLonCoordinate(), node2.getLatLonCoordinate());
	}
	
	/**@return distance in metres between two lat/lon pairs*/
	public static double distance(LatLng llFrom, LatLng llTo) {
//		LatLng llFrom = new LatLng(lat1, lon1);
//		LatLng llTo = new LatLng(lat2, lon2);
		double d = llFrom.distance(llTo) * 1000;
		if (d < DISTANCE_THRESHOLD_FOR_ZERO_M) {
			d = 0;
		}
		
		return d;
	}
	
	public static String getLocation() {
		return getLocation(2);
	}
	
	/**
	 * @param depth 2 for external things, 3 for internal to this class
	 */
	private static String getLocation(int depth) {
		return "(" + Thread.currentThread().getStackTrace()[depth].getFileName() + ":" + Thread.currentThread().getStackTrace()[depth].getLineNumber() + ")";
	}
	
	public static void debugPrintln() {
		debugPrintlnInternal("");
	}
	
	public static void debugPrintln(double d) {
		debugPrintlnInternal(Double.toString(d));
	}
	
	public static void debugPrintln(int i) {
		debugPrintlnInternal(Integer.toString(i));
	}
	
	public static void debugPrintln(Object o) {
		debugPrintlnInternal((o != null) ? o.toString() : "null");
	}
	
	public static void debugPrintlnInternal(String s) {
		System.out.println(getLocation(4) + " " + s);
	}
	
	public static void debugPrintln(String s) {
		System.out.println(getLocation(3) + " " + s);
	}
	
	public static void debugPrintln(String s, PrintStream out) {
		out.println(getLocation(3) + " " + s);
	}
	
	public static String millisToHHMMSS(long millis) {
		return String.format("%02d:%02d:%02d", 
			    TimeUnit.MILLISECONDS.toHours(millis),
			    TimeUnit.MILLISECONDS.toMinutes(millis) - 
			    TimeUnit.HOURS.toMinutes(TimeUnit.MILLISECONDS.toHours(millis)),
			    TimeUnit.MILLISECONDS.toSeconds(millis) - 
			    TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(millis)));
	}
	
    public static void nodesAndEdgesToKML(String filePrefix, Collection<Node> nodes, Collection<Edge> edges) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		final Document documentEdges = document.createAndAddDocument().withName(filePrefix + "Edges").withOpen(true);
		final Document documentNodes = document.createAndAddDocument().withName(filePrefix + "Nodes").withOpen(true);
		final Style styleOSM = documentNodes.createAndAddStyle().withId("placemarkStyle");
		styleOSM.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ffff7777").withScale(1);
		
		final Style styleTaxiway = documentEdges.createAndAddStyle().withId("linestyleEdge");
		styleTaxiway.createAndSetLineStyle()
		.withColor("550000ff")
		.withWidth(4.0d);

		if (edges != null) {
			for (Edge te : edges) {
				String style = "#linestyleEdge";
				
				LineString ls = documentEdges.createAndAddPlacemark().withName(te.getName() + "["+te.getLength()+"]").withStyleUrl(style).createAndSetLineString();
				ls.addToCoordinates(te.getNodeA().getLatLonCoordinate().getLng(), te.getNodeA().getLatLonCoordinate().getLat());
				ls.addToCoordinates(te.getNodeB().getLatLonCoordinate().getLng(), te.getNodeB().getLatLonCoordinate().getLat());
			}
		}
		
		if (nodes !=null) {
			for (Node tn : nodes) {
				String meta = (tn.getMetaName() != null) && (!tn.getMetaName().isEmpty()) ? " (" + tn.getMetaName() + ")" : "";
				Placemark p = documentNodes.createAndAddPlacemark().withName(tn.getName() + meta).withStyleUrl("#placemarkStyle");
				p.createAndSetPoint().addToCoordinates(tn.getLatLonCoordinate().getLng(), tn.getLatLonCoordinate().getLat());
			}
		}
		
		try {
			kml.marshal(new File(filePrefix + ".kml"));
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
