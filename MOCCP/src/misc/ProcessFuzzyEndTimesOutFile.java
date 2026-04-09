package misc;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import qpptwfuzzy.QPPTWFuzzy;
import SBUtils.Maths;

// writes to png file for each AC plots of the end times (blue) and durations (red) with an indication of the chosen one. Also outputs the metrics (CoG)
public class ProcessFuzzyEndTimesOutFile {
	private static final SimpleDateFormat sdfHMS = new SimpleDateFormat("dd/MM HH:mm:ss");
	
	public static void main(String[] args) {
		String filename = "c:/sb/AirportOperations/MANFlights_20111029_GM.txt_endTimes.txt";
		//String filename = "MANFlights_20111029_GM.txt_reduced_endTimes.txt";
		String outFilenameStyle = "EndTimesImages/#ID#.png"; // must contain #ID#
		int imgHeight = 1000;
		int imgWidth = 1000;
		int border = 30;
		int rowPadding = 13;
		int numAlphas = 11;
		int fontSize = 11;
		int barWidth = 2;
		int chosenBarWidth = 2;
		int rowsPerAlpha = 2;
		
		// =========== end of config =============
		int drawableHeight = imgHeight - (border * 2);
		int drawableWidth = imgWidth - (border * 2);
		int numRows = numAlphas * rowsPerAlpha;
		int rowHeight = (drawableHeight / (numRows)) - rowPadding; // numRows * 2: endTimes and duration
		int alphaHeight = (rowHeight + rowPadding) * rowsPerAlpha;
		int minX = border;
		int maxX = drawableWidth - border;
		int midX = (minX + maxX) / 2;
		int minY = border;
		
		try {
			BufferedReader in = new BufferedReader(new FileReader(filename));
			
			String lastACID = "";
			List<String[]> rowsForCurrentAC = new ArrayList<String[]>();
			String line;
			while ((line = in.readLine()) != null) {
				//  aircraftNum,alpha,chosen01,durationCoG,endTimeCoG,startTime,endFn,assessRouteFns
				String[] cols = line.split(QPPTWFuzzy.ENDTIMESOUT_SEPARATOR);
				
				// currently not caring about last AC - just looking for summary!
				if (!cols[0].equals(lastACID) && !lastACID.isEmpty()) {
					String alphaChosen = "";
					
					// open an image to write to
					// TYPE_INT_ARGB specifies the image format: 8-bit RGBA packed
					// into integer pixels
					BufferedImage bi = new BufferedImage(imgWidth, imgHeight, BufferedImage.TYPE_INT_ARGB);
					Graphics2D ig2 = bi.createGraphics();
					Font font = new Font("Arial", Font.BOLD, fontSize);
					ig2.setFont(font);
					
					// loop over all the rows first to convert to doubles and
					// get the limits for the plots (ie min time and max time)
					double[][][] endTimesValues = new double[rowsForCurrentAC.size()][][]; // 3D array: rows,times,[0=value,1=membership]
					double[][][] durationValues = new double[rowsForCurrentAC.size()][][]; // 3D array: times,[0=value,1=membership]
					double minTime = Double.POSITIVE_INFINITY;
					double maxTime = Double.NEGATIVE_INFINITY;
					for (int i = 0; i < rowsForCurrentAC.size(); i++) {
						String[] row = rowsForCurrentAC.get(i);
						String assessRouteFns = row[7];
						String[] strFns = assessRouteFns.split(";");
						endTimesValues[i] = new double[strFns.length][2];
						for (int j = 0; j < strFns.length; j++) {
							String[] fn = strFns[j].split("=");
							endTimesValues[i][j][0] = Double.parseDouble(fn[0]);
							endTimesValues[i][j][1] = Double.parseDouble(fn[1]);
							minTime = Math.min(minTime, endTimesValues[i][j][0]);
							maxTime = Math.max(maxTime, endTimesValues[i][j][0]);
							//if (endTimesValues[i][j][0]>800000) System.out.println(lastACID + " row " + i + ": " + endTimesValues[i][j][0] +","+ endTimesValues[i][j][1]);
						}
						
						String endFn = row[6];
						strFns = endFn.split(";");
						durationValues[i] = new double[strFns.length][2];
						for (int j = 0; j < strFns.length; j++) {
							String[] fn = strFns[j].split("=");
							durationValues[i][j][0] = Double.parseDouble(fn[0]);
							durationValues[i][j][1] = Double.parseDouble(fn[1]);
							minTime = Math.min(minTime, durationValues[i][j][0]);
							maxTime = Math.max(maxTime, durationValues[i][j][0]);
							//if (durationValues[i][j][0]>800000) System.out.println(lastACID + " row " + i + ": " + durationValues[i][j][0]+","+durationValues[i][j][1]);
						}
					}
					
					// plot values for this AC
					// then render for each alpha
					// use the alpha to set the y-coords
					String acID = "Unknown";
					for (int i = 0; i < rowsForCurrentAC.size(); i++) {
						String[] row = rowsForCurrentAC.get(i);
						acID = row[0];
						String alpha = row[1];
						boolean chosen = row[2].contains("1");
						String durationCoG = row[3];
						String endTimeCoG = row[4];
						String startTime = row[5];
						durationCoG = sdfHMS.format((long)Double.parseDouble(durationCoG));
						endTimeCoG = sdfHMS.format((long)Double.parseDouble(endTimeCoG));
						startTime = sdfHMS.format((long)Double.parseDouble(startTime));
						
						if (chosen) {
							alphaChosen = alpha;
						}
						
						double dblAlpha = Double.parseDouble(alpha);
						int yForDuration = minY + (int)((drawableHeight - alphaHeight) * dblAlpha);
						int yForEndTimes = yForDuration + rowHeight + rowPadding;
						
						// plot axis and alpha value
						ig2.setPaint(Color.BLACK);
						ig2.drawString("AC " + acID, midX, fontSize);
						ig2.drawRect(minX, yForDuration, drawableWidth, rowHeight);
						ig2.drawString(("a=" + Maths.roundDouble(dblAlpha, 2) + " dur, start: " + startTime + ", CoG: " + durationCoG), midX, yForDuration);
						ig2.drawRect(minX, yForEndTimes, drawableWidth, rowHeight);
						ig2.drawString(("a=" + Maths.roundDouble(dblAlpha, 2) + " ETs, start: " + startTime + ", CoG: " + endTimeCoG), midX, yForEndTimes);
						ig2.drawString(Double.toString(minTime), minX, yForDuration);
						ig2.drawString(Double.toString(maxTime), maxX, yForDuration);
						
						if (chosen) {
							ig2.setPaint(Color.YELLOW);
							ig2.fillRect(minX - chosenBarWidth, yForDuration, chosenBarWidth, alphaHeight - rowPadding);
						}
						
						// duration
						ig2.setPaint(Color.RED);
						for (int j = 0; j < durationValues[i].length; j++) {
							int x = (int)(minX + (drawableWidth * ((durationValues[i][j][0] - minTime) / maxTime)));
							int height = (int)(rowHeight * durationValues[i][j][1]);
							ig2.fillRect(x, yForDuration + rowHeight - height, barWidth, height);
						}
						
						// end times
						ig2.setPaint(Color.BLUE);
						for (int j = 0; j < endTimesValues[i].length; j++) {
							/*
							if (endTimesValues[i][j][0]>800000)  {
								System.out.println("Time: " + endTimesValues[i][j][0] + ", m:" + endTimesValues[i][j][1]);
								System.out.println("Reduced: " + (endTimesValues[i][j][0] - minTime));
								System.out.println("Fraction: " + ((endTimesValues[i][j][0] - minTime) / (maxTime - minTime)));
							}
							*/
							
							int x = (int)(minX + (drawableWidth * ((endTimesValues[i][j][0] - minTime) / (maxTime - minTime))));
							int height = (int)(rowHeight * endTimesValues[i][j][1]);
							ig2.fillRect(x, yForEndTimes + rowHeight - height, barWidth, height);
						}
						
						// output stats?
						//System.out.println("rendering: " + alpha);
					}
					
					// output image for current AC
					String outputFilename = outFilenameStyle.replace("#ID#", acID);
					ImageIO.write(bi, "PNG", new File(outputFilename));
					System.out.println(lastACID + ": " + alphaChosen);
					
					// finally, prepare for next AC
					rowsForCurrentAC.clear();
				}
				
				rowsForCurrentAC.add(cols);
				lastACID = cols[0];
			}
			
			in.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

}
