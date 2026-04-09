package misc;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import uk.me.jstott.jcoord.LatLng;
import uk.me.jstott.jcoord.UTMRef;
import SBUtils.Maths;
import autotaxiways.AutoTaxiways;
import de.micromata.opengis.kml.v_2_2_0.Boundary;
import de.micromata.opengis.kml.v_2_2_0.Coordinate;
import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Feature;
import de.micromata.opengis.kml.v_2_2_0.Geometry;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.LineString;
import de.micromata.opengis.kml.v_2_2_0.LinearRing;
import de.micromata.opengis.kml.v_2_2_0.Pair;
import de.micromata.opengis.kml.v_2_2_0.Placemark;
import de.micromata.opengis.kml.v_2_2_0.Point;
import de.micromata.opengis.kml.v_2_2_0.Polygon;
import de.micromata.opengis.kml.v_2_2_0.Style;
import de.micromata.opengis.kml.v_2_2_0.StyleMap;
import de.micromata.opengis.kml.v_2_2_0.StyleSelector;
import de.micromata.opengis.kml.v_2_2_0.StyleState;

public class KmlToPng {

	public static void main(String[] args) {
		String inFile = "C:\\sb\\Dropbox\\current_pubs_and_pres\\DataSetsSummary\\figures-source\\SnappingStage6_selected.kml";
		String outFile = "C:\\sb\\Dropbox\\current_pubs_and_pres\\DataSetsSummary\\figures-source\\SnappingStage6_selected.png";
		int width = 1000;
		int lineThickness = 6;
		int pointSize = 24;
		int pointInnerSize = 6;
		int fontSize = 24;
		int boundary = 20; // border around whole image
		int xOffsetForLabels = 5 + (pointSize / 2);
		int yOffsetForLabels = 6;
		String[] nameStartsToRemove = {"SnappedPoint_"}; // points with names starting with any of these strings will be removed
		String[] patternsToStrip = {"Original_","SnappedPoint_","SnappedEdge_"}; // delete these from the names of points
		Map<String,int[]> xyOffsetsForSpecificLabels = new HashMap<String,int[]>();
		
		// for SnappingStage0_selected
//		xyOffsetsForSpecificLabels.put("Org", new int[]{xOffsetForLabels-10,yOffsetForLabels-17});
		// for SnappingStage0_selected_all and SnappingStage2_selected and SnappingStage3_selected
//		xyOffsetsForSpecificLabels.put("0", new int[]{0,pointSize+5});
//		xyOffsetsForSpecificLabels.put("1", new int[]{0,pointSize+5});
//		xyOffsetsForSpecificLabels.put("2", new int[]{0,pointSize+5});
//		xyOffsetsForSpecificLabels.put("3", new int[]{0,pointSize+5});
//		xyOffsetsForSpecificLabels.put("4", new int[]{0,pointSize+5});
//		xyOffsetsForSpecificLabels.put("5", new int[]{0,pointSize+5});
//		xyOffsetsForSpecificLabels.put("6", new int[]{-pointSize,0});
//		xyOffsetsForSpecificLabels.put("7", new int[]{-pointSize-2,0});
//		xyOffsetsForSpecificLabels.put("8", new int[]{-pointSize,0});
//		xyOffsetsForSpecificLabels.put("9", new int[]{-pointSize,0});
//		xyOffsetsForSpecificLabels.put("11", new int[]{-xOffsetForLabels,8-pointSize});
//		xyOffsetsForSpecificLabels.put("13", new int[]{-xOffsetForLabels+fontSize/2,8-pointSize});
//		xyOffsetsForSpecificLabels.put("14", new int[]{xOffsetForLabels+fontSize/2,yOffsetForLabels});
		// for SnappingStage6_selected
		xyOffsetsForSpecificLabels.put("3", new int[]{-pointSize,yOffsetForLabels});
		xyOffsetsForSpecificLabels.put("4", new int[]{-pointSize,yOffsetForLabels});
		xyOffsetsForSpecificLabels.put("6", new int[]{-pointSize,0});
		xyOffsetsForSpecificLabels.put("8", new int[]{-pointSize,0});
		
		Kml kml = Kml.unmarshal(new File(inFile), false);
		Document document = (Document)(kml.getFeature());
		List<Feature> features = document.getFeature();

		double minEasting = Double.POSITIVE_INFINITY;
		double maxEasting = Double.NEGATIVE_INFINITY;
		double minNorthing = Double.POSITIVE_INFINITY;
		double maxNorthing = Double.NEGATIVE_INFINITY;
		
		List<Placemark> placemarks = new ArrayList<Placemark>();
		List<List<UTMRef>> coordsForPlacemarks = new ArrayList<List<UTMRef>>();
		for (Feature f : features) {
			if ((f.isVisibility() == null) || (f.isVisibility())) {
				//System.out.println("Parsing:" + f.getName());
				
				if (f instanceof Placemark) {
					List<LatLng> coords = parseGeometry(((Placemark)f).getGeometry());
					//System.out.println("coords:" + coords.size());
					placemarks.add((Placemark)f);
					List<UTMRef> l = new ArrayList<UTMRef>();
					coordsForPlacemarks.add(l);
					
					for (LatLng ll : coords) {
						UTMRef utm = ll.toUTMRef();
						l.add(utm);
						if (utm.getEasting() < minEasting) {
							minEasting = utm.getEasting();
						}
						if (utm.getEasting() > maxEasting) {
							maxEasting = utm.getEasting();
						}
						if (utm.getNorthing() < minNorthing) {
							minNorthing = utm.getNorthing();
						}
						if (utm.getNorthing() > maxNorthing) {
							maxNorthing = utm.getNorthing();
						}
					}
				}
			}
		}
		
		int height = (int)(width * ((maxNorthing - minNorthing) / (maxEasting - minEasting))) + 1;
		
		try {
			// TYPE_INT_ARGB specifies the image format: 8-bit RGBA packed
			// into integer pixels
			BufferedImage bi = new BufferedImage((2*boundary)+width, (2*boundary)+height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D ig2 = bi.createGraphics();
			Font font = new Font("TimesRoman", Font.BOLD, fontSize);
			ig2.setFont(font);
//			String message = "www.java2s.com!";
//			FontMetrics fontMetrics = ig2.getFontMetrics();
//			int stringWidth = fontMetrics.stringWidth(message);
//			int stringHeight = fontMetrics.getAscent();
//			ig2.setPaint(Color.black);
//			ig2.drawString(message, (width - stringWidth) / 2, height / 2 + stringHeight / 4);
//			
//			ig2.setStroke(new BasicStroke(thickness));
//			ig2.drawLine(10, 10, 30, 30);

			// do lines first, then points, for clarity
			for (int points = 2; points >= 1; points--) {
				placemarksLoop:
				for (int i = 0; i < placemarks.size(); i++) {
					Placemark p = placemarks.get(i);
					List<UTMRef> coords = coordsForPlacemarks.get(i);
					Style s = findStyle(document, p.getStyleUrl());
					
					// ignore if the name of this placemark is in the ignore list
					String placemarkName = p.getName();
					for (String str : nameStartsToRemove) {
						if (placemarkName.startsWith(str)) {
							continue placemarksLoop;
						}
					}
					
					for (String str : patternsToStrip) {
						placemarkName = placemarkName.replaceAll(str, "");
					}
					
					if (points == 1 && coords.size() == 1) {
						// count whether any previously-plotted points are already in this spot
						int clashCount = 0;
						for (int j = 0; j < i; j++) {
							if (coordsForPlacemarks.get(j).size() == 1) {
								//System.out.println(i + "," + j + ":" + AutoTaxiways.distance(coordsForPlacemarks.get(j).get(0).toLatLng(), coords.get(0).toLatLng()));
								if (AutoTaxiways.distance(coordsForPlacemarks.get(j).get(0).toLatLng(), coords.get(0).toLatLng()) < 1) { // conflict detected at less than 1m
									clashCount++;
								}
							}
						}
						
						int x1 = boundary + (int)(Maths.normalise(coords.get(0).getEasting(), minEasting, maxEasting)*width);
						int y1 = boundary + height-(int)(Maths.normalise(coords.get(0).getNorthing(), minNorthing, maxNorthing)*height);
						
						//ig2.setStroke(new BasicStroke(pointThickness));
						ig2.setPaint(parseColor(s.getIconStyle().getColor()));
						ig2.fillOval(x1 - (pointSize / 2), y1 - (pointSize / 2), pointSize, pointSize);

						ig2.setPaint(Color.BLACK);
						ig2.fillOval(x1 - (pointInnerSize / 2), y1 - (pointInnerSize / 2), pointInnerSize, pointInnerSize);
						
						int[] offsets = xyOffsetsForSpecificLabels.get(placemarkName);
						if (offsets == null) {
							offsets = new int[] {xOffsetForLabels, yOffsetForLabels};
						}
						
						System.out.println(placemarkName + " clashes with " + clashCount + " other");
						ig2.drawString(((clashCount > 0) ? "," : "") + placemarkName, x1 + offsets[0] + (clashCount * (fontSize / 2)) - 2, y1 + offsets[1]);
					} else if (points == 2 && coords.size() == 2) {
						ig2.setPaint(parseColor(s.getLineStyle().getColor()));
						ig2.setStroke(new BasicStroke(lineThickness));
						int x1 = boundary + (int)(Maths.normalise(coords.get(0).getEasting(), minEasting, maxEasting)*width);
						int y1 = boundary + height-(int)(Maths.normalise(coords.get(0).getNorthing(), minNorthing, maxNorthing)*height);
						int x2 = boundary + (int)(Maths.normalise(coords.get(1).getEasting(), minEasting, maxEasting)*width);
						int y2 = boundary + height-(int)(Maths.normalise(coords.get(1).getNorthing(), minNorthing, maxNorthing)*height);
						
						ig2.drawLine(x1, y1, x2, y2);
					}
				}
			}
			
			ImageIO.write(bi, "PNG", new File(outFile));
		} catch (IOException ie) {
			ie.printStackTrace();
		}
		
		System.out.println("Done");
	}
	
	private static Color parseColor(String s) {
		//System.out.println(s);
		return new Color(Integer.parseInt(s.substring(6, 8), 16), Integer.parseInt(s.substring(4, 6), 16), Integer.parseInt(s.substring(2, 4), 16));
	}
	
	private static Style findStyle(Document d, String url) {
		url = url.replace("#", "");
		for (StyleSelector styleSelector : d.getStyleSelector())
		{
			//System.out.println(styleSelector.getId());
		    if (styleSelector.getId().equals(url)) {
		    	if (styleSelector instanceof Style) {
		    		return (Style)styleSelector;
		    	} else {
		    		//System.out.println("xxx");
		    		for (Pair p : ((StyleMap)styleSelector).getPair()) {
			    		//System.out.println("checking pair " + p + " " + p.getKey());
			    		if (p.getKey() == StyleState.NORMAL) {
			    			//System.out.println(url + "-->" + p.getStyleUrl());
							return (findStyle(d, p.getStyleUrl()));
						}
		    		}
				}
			}
		}
		
		return null;
	}
	
	/**@return list of LatLng coords*/
	private static List<LatLng> parseGeometry(Geometry geometry) {
		List<LatLng> rval = new ArrayList<LatLng>();
		if(geometry != null) {
	        if(geometry instanceof Polygon) {
	            Polygon polygon = (Polygon) geometry;
	            Boundary outerBoundaryIs = polygon.getOuterBoundaryIs();
	            if(outerBoundaryIs != null) {
	                LinearRing linearRing = outerBoundaryIs.getLinearRing();
	                if(linearRing != null) {
	                    List<Coordinate> coordinates = linearRing.getCoordinates();
	                    if(coordinates != null) {
	                        for(Coordinate coordinate : coordinates) {
	                            rval.add(parseCoordinate(coordinate));
	                        }
	                    }
	                }
	            }
	        } else if (geometry instanceof Point) {
	        	List<Coordinate> coordinates = ((Point)geometry).getCoordinates();
	        	for(Coordinate coordinate : coordinates) {
	        		 rval.add(parseCoordinate(coordinate));
	        	}
	        } else if (geometry instanceof LineString) {
	        	List<Coordinate> coordinates = ((LineString)geometry).getCoordinates();
	        	for(Coordinate coordinate : coordinates) {
	        		 rval.add(parseCoordinate(coordinate));
	        	}
	        }
	    }
		
		return rval;
	}
	
	private static LatLng parseCoordinate(Coordinate coordinate) {
	    if(coordinate != null) {
//	        System.out.println("Longitude: " +  coordinate.getLongitude());
//	        System.out.println("Latitude : " +  coordinate.getLatitude());
//	        System.out.println("Altitude : " +  coordinate.getAltitude());
//	        System.out.println("");
	    	return new LatLng(coordinate.getLatitude(), coordinate.getLongitude());
	    }
	    
	    return null;
	}
}
