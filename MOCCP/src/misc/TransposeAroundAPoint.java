package misc;

import java.io.File;
import java.io.IOException;

import uk.me.jstott.jcoord.LatLng;
import uk.me.jstott.jcoord.UTMRef;
import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Icon;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.KmlFactory;
import de.micromata.opengis.kml.v_2_2_0.Placemark;
import de.micromata.opengis.kml.v_2_2_0.Style;

public class TransposeAroundAPoint {

	public static void main(String[] args) {
		LatLng startPoint = new LatLng(55.9481,-3.3674);
		double stepWidthMetres = 20;
		int maxStepsOut = 3;
		
		coordsToKML("TransposeTest", coordsAroundAPoint(startPoint, maxStepsOut, stepWidthMetres));
	}
	
	/**original point is first item in returned array*/
	public static LatLng[] coordsAroundAPoint(LatLng origin, int maxStepsOut, double stepWidthMetres) {
		int centreX = 0;
		int centreY = 0;
		
		LatLng[] coords = new LatLng[(maxStepsOut * 2 + 1) * (maxStepsOut * 2 + 1)];
		int pointer = 0;
		coords[pointer++] = origin;
		UTMRef utmStart = origin.toUTMRef();
		
		for (int currentStep = 1; currentStep <= maxStepsOut; currentStep++) {
			for (int currentSide = 0; currentSide < 4; currentSide++) { // 0 top, 1 right, 2 bottom, 3 left
				for (int point = (0 - currentStep) + 1; point <= currentStep; point++) { // start halfway back from middle of this side, plus 1 to leave room for previous side
					//System.out.println(currentStep + "," + currentSide + "," + point);
					
					int x, y;
					switch (currentSide) {
						case 0: // top
							x = centreX + point;
							y = centreY + currentStep;
						break;
						case 1: // right
							x = centreX + currentStep;
							y = centreY - point;
						break;
						case 2: // bottom
							x = centreX - point;
							y = centreY - currentStep;
						break;
						default: // left
							x = centreX - currentStep;
							y = centreY + point;
						break;
					}
					
					//System.out.println(x + "," + y);
					
					UTMRef utm = new UTMRef(utmStart.getEasting() + (x * stepWidthMetres / 1), utmStart.getNorthing() + (y * stepWidthMetres / 1), utmStart.getLatZone(), utmStart.getLngZone());
					coords[pointer++] = utm.toLatLng();
				}
			}
		}
		
		return coords;
	}
	
	/**@return a 2D array, each element is an array of transposed points; first element is original track, later ones are increasing distance from it*/
	public static LatLng[][] coordsAroundPoints(LatLng[] originTrail, int maxStepsOut, double stepWidthMetres) {
		LatLng[][] rval1 = new LatLng[originTrail.length][];
		for (int i = 0; i < originTrail.length; i++) {
			rval1[i] = coordsAroundAPoint(originTrail[i], maxStepsOut, stepWidthMetres);
		}
		
		LatLng[][] rval2 = new LatLng[rval1[0].length][originTrail.length];
		for (int i = 0; i < originTrail.length; i++) {
			for (int j = 0; j < rval2.length; j++) {
				rval2[j][i] = rval1[i][j];
			}
		}
		
		return rval2;
	}
	
	private static void coordsToKML(String filePrefix, LatLng[] coords) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		
		final Style styleNode = document.createAndAddStyle().withId("placemarkStyleNodes");
		styleNode.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ffff7777").withScale(1);
		
		for (int i = 0; i < coords.length; i++) {
			// add for the stand
			Placemark p = document.createAndAddPlacemark().withName(Integer.toString(i)).withStyleUrl("#placemarkStyleNodes");
			p.createAndSetPoint().addToCoordinates(coords[i].getLng(), coords[i].getLat());
		}

		try {
			String filename = filePrefix + ".kml";
			if (kml.marshal(new File(filename))) {
				System.out.println(filename + " written successfully");
			} else {
				System.out.println(filename + " not written");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
