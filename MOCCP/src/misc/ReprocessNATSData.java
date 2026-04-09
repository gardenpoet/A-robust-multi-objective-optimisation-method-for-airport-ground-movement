package misc;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import SBUtils.ArrayTools;
import SBUtils.Geography;
import SBUtils.Maths;
import de.micromata.opengis.kml.v_2_2_0.Document;
import de.micromata.opengis.kml.v_2_2_0.Icon;
import de.micromata.opengis.kml.v_2_2_0.Kml;
import de.micromata.opengis.kml.v_2_2_0.KmlFactory;
import de.micromata.opengis.kml.v_2_2_0.Placemark;
import de.micromata.opengis.kml.v_2_2_0.Style;

public class ReprocessNATSData {

	public static void main(String[] args) {
		// load the NATS data sets, reprocess with some random noise, generate file for upload to OSM
		String inFile = "c:\\sb\\AirportOperations\\1310310657_MANGateLocations_manualAdditions2.txt";
		String kmlDebugFile = "NATS_Reprocessing";
		
		double amountToVaryLatBy = 0.000007;
		double amountToVaryLonBy = 0.000015;

		List<double[]> pointsOriginal = new ArrayList<double[]>();
		List<double[]> pointsUpdated = new ArrayList<double[]>();
		
		Random random = new Random(10);
		
		try {
			BufferedReader in = new BufferedReader(new FileReader(inFile));
			//PrintStream out = new PrintStream(new FileOutputStream(outFile));
			
			String line;
			while ((line = in.readLine()) != null) {
				String[] cols = line.split("\t");
				String[] strCoords = cols[1].split(" ");
				if (strCoords.length == 2) {
					double[] dblCoords = Geography.latLonToDecimal(strCoords[0].trim(), strCoords[1].trim());
					
					pointsOriginal.add(dblCoords);
					
					double[] updated = Arrays.copyOf(dblCoords, dblCoords.length);
					updated[0] += (amountToVaryLatBy * (2 * random.nextDouble() - 1));
					updated[1] += (amountToVaryLonBy * (2 * random.nextDouble() - 1));
					updated[0] = Maths.roundDouble(updated[0], 5);
					updated[1] = Maths.roundDouble(updated[1], 5);
					
					System.out.println(ArrayTools.toString(dblCoords) + " ---> " + ArrayTools.toString(updated));
					
					pointsUpdated.add(updated);
				}
			}
			
			in.close();
			
			pointsToKML(kmlDebugFile, pointsOriginal, pointsUpdated);
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	
	private static void pointsToKML(String filePrefix, List<double[]> pointsOriginal, List<double[]> pointsUpdated) {
		final Kml kml = KmlFactory.createKml();
		final Document document = kml.createAndSetDocument().withName(filePrefix).withOpen(true);
		final Document documentOriginal = document.createAndAddDocument().withName(filePrefix + "Original").withOpen(true);
		final Document documentUpdated = document.createAndAddDocument().withName(filePrefix + "Updated").withOpen(true);
		
		Style styleOriginal = documentOriginal.createAndAddStyle().withId("placemarkStyleOriginal");
		styleOriginal.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ffff0000").withScale(1);
		Style styleUpdated = documentUpdated.createAndAddStyle().withId("placemarkStyleUpdated");
		styleUpdated.createAndSetIconStyle().withIcon(new Icon().withHref("http://www.google.com/mapfiles/marker.png")).withColor("ff0000ff").withScale(1);
		
		for (int i = 0; i < pointsOriginal.size(); i++) {
			Placemark pO = documentOriginal.createAndAddPlacemark().withName("O-" + Integer.toString(i)).withStyleUrl("#placemarkStyleOriginal");
			pO.createAndSetPoint().addToCoordinates(pointsOriginal.get(i)[1], pointsOriginal.get(i)[0]);
			
			Placemark p1 = documentUpdated.createAndAddPlacemark().withName("R-" + Integer.toString(i)).withStyleUrl("#placemarkStyleUpdated");
			p1.createAndSetPoint().addToCoordinates(pointsUpdated.get(i)[1], pointsUpdated.get(i)[0]);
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
