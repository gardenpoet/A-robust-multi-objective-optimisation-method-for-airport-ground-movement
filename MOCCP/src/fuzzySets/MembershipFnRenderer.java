package fuzzySets;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import qpptwfuzzy.Util;
import SBUtils.Maths;

public class MembershipFnRenderer extends JFrame {
	private static final long serialVersionUID = 2700858983491978449L;
	private List<MembershipFn> functions;
	private final double increment = 0.01;
	private int width = 400;
	private int height = 300;
	private Color[] colors;
	private final boolean valuesAreDates;
	private final int groupSize;
	private int roundPlaces;
	
	private static final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy-HH:mm:ss");
	
	public MembershipFnRenderer(List<MembershipFn> fcns) {
		this(fcns, false);
	}
	
	public MembershipFnRenderer(List<MembershipFn> fcns, boolean valuesAreDates) {
		this(fcns, valuesAreDates, 1);
	}
	
	/**
	 * @param fcns
	 * @param valuesAreDates
	 * @param groupSize - groups of n fcns are coloured the same
	 */
	public MembershipFnRenderer(List<MembershipFn> fcns, boolean valuesAreDates, int groupSize) {
		this.valuesAreDates = valuesAreDates;
		this.functions = fcns;
		this.groupSize = groupSize;
		this.roundPlaces = 5;
		
		// TODO generate these automatically depending on number needed
		this.colors = new Color[] {
			Color.RED,
			Color.BLUE,
			Color.YELLOW,
			Color.GREEN,
			Color.BLACK,
			Color.ORANGE,
			Color.PINK,
			Color.CYAN
		};
		
		initUI();
	}
	
	/**how many decimal places to round labels to?*/
	public void setRoundPlaces(int roundPlaces) {
		this.roundPlaces = roundPlaces;
	}

	private void initUI() {
		setTitle("Simple Java 2D example");

		add(new Surface());

		setSize(width, height);
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setLocationRelativeTo(null);
	}

	public static void main(String[] args) {
		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				MembershipFn a = new TriangularMembershipFn(1, 5, 6);
				MembershipFn b = new TriangularMembershipFn(2, 3, 4);
				MembershipFn c = new TriangularMembershipFn(3, 4, 9);
				MembershipFn crisp = new TriangularMembershipFn(1, 1, 1);
				MembershipFn dMax = new MaxMembershipFn(a, c);
				MembershipFn dMin = new MinMembershipFn(a, c);
				MembershipFn d = new MaxMembershipFn(a, b);
				MembershipFn e = new MinMembershipFn(d, c);
				MembershipFn f = new AddMembershipFn(e, (TriangularMembershipFn)a);
				MembershipFn g = new SubtractMembershipFn(c, (TriangularMembershipFn)a);
				MembershipFn aAddCrisp = new AddMembershipFn(a, (TriangularMembershipFn)crisp);
				
				List<MembershipFn> fcns = new ArrayList<MembershipFn>(10);
				//fcns.add(new TriangularMembershipFn(0, 6, 8));
				//fcns.add(new TriangularMembershipFn(5, 7, 9));
				//fcns.add(new MaxMembershipFn(new TriangularMembershipFn(1, 5, 6), new TriangularMembershipFn(2, 3, 4)));
				
//				fcns.add(a);
				fcns.add(b);
				fcns.add(c);
//				fcns.add(dMax);
//				fcns.add(e);
//				fcns.add(f);
				fcns.add(g);
//				fcns.add(crisp);
//				fcns.add(aAddCrisp);
				
				MembershipFnRenderer sk = new MembershipFnRenderer(fcns);
				sk.setVisible(true);
				
				for (double dbl = 0; dbl <= 10; dbl+=0.01) {
					System.out.println(dbl + "\t" + aAddCrisp.membership(dbl));
				}
			}
		});
	}
	
	private class Surface extends JPanel {
		private static final long serialVersionUID = 1252365606671998706L;

		private void doDrawing(Graphics g) {
	        Graphics2D g2d = (Graphics2D) g;
	        
	        double lb = Double.POSITIVE_INFINITY;
	        double ub = Double.NEGATIVE_INFINITY;
	        Color[] assignedColors = new Color[functions.size()];
	        int colNo = 0;
	        int fcnNo = 0;
	        for (MembershipFn m : functions) {
	        	lb = Math.min(lb, m.lowerBound());
	        	ub = Math.max(ub, m.upperBound());
	        	assignedColors[fcnNo++] = colors[colNo];
	        	//Util.debugPrintln("colour of " + m + ":" + colors[colNo]);
	        	if ((fcnNo % groupSize) == 0) {
	        		colNo++;
	        	}
	        	if (colNo >= colors.length) {
	        		colNo = 0;
	        	}
	        }
	        
	        // determine the labels for the x-axis here so we can set the borders to align with them
	        String[] xLabels = new String[Math.max(2, (int)(g2d.getClipBounds().width / (MembershipFnRenderer.this.valuesAreDates ? 200 : 100)))]; // assume xtics will be about 100 pixels apart (for doubles, make it 200 for dates)
	        for (int i = 0; i < xLabels.length; i++) {
	        	double value;
	        	if (i == 0) {
	        		value = lb;
	        	} else if (i == xLabels.length - 1) {
	        		value = ub;
	        	} else {
	        		value = lb + (i * ((ub - lb) / (xLabels.length - 1)));
	        	}
	        	
		        if (MembershipFnRenderer.this.valuesAreDates) {
		            xLabels[i] = sdf.format(value);
		        } else {
		        	xLabels[i] = Double.toString(Maths.roundDouble(value, roundPlaces));
		        }
	        }
	        
	        // this ensures that the label will fit
	        int rightMostLabelWidth = g2d.getFontMetrics().stringWidth(xLabels[xLabels.length - 1]);

	        // these borders are for the rendering area within the g2d
	        int borderTop = 10;
	        int borderLeft = 20;
	        int borderRight = 20 + rightMostLabelWidth;
	        int borderBottom = 30;
	        int xMin = g2d.getClipBounds().x + borderLeft;
	        int xMax = g2d.getClipBounds().x + g2d.getClipBounds().width - borderRight;
	        int yMin = g2d.getClipBounds().y + borderTop;
	        int yMax = g2d.getClipBounds().height - (g2d.getClipBounds().y + borderBottom);
	        int internalWidth = xMax - xMin;
	        int internalHeight = yMax - yMin;
	        int xLabelsOffset = 20;
	        int xTicsSize = 5;
	        
	        // TODO sort colours for each MF later
	        for (double membershipLevel = 0.0; membershipLevel <= 1.0; membershipLevel += increment) {
	        	for (int mNo = 0; mNo < functions.size(); mNo++) {
	        		MembershipFn m = functions.get(mNo);
	        		
	        		// normalise ranges first!
	        		double minValue = (m.minValueWithMembership(membershipLevel) - lb) / (ub - lb);
	        		double maxValue = (m.maxValueWithMembership(membershipLevel) - lb) / (ub - lb);
	        		
	        		//Util.debugPrintln("ML " + membershipLevel + ", lb=" + lb + ", min=" + sdf.format(m.minValueWithMembership(membershipLevel)) + ", " + sdf.format(m.maxValueWithMembership(membershipLevel)));
	        		
	        		int x1 = xMin + (int)(minValue * internalWidth);
	        		int x2 = Math.max(1, (int)((maxValue - minValue) * internalWidth)); // actually the width, make at least 1 to catch crisp fcns
	        		int y1 = yMax - (int)(membershipLevel * internalHeight);
	        		int y2 = (int)(increment * internalHeight) + 1; // actually the height, +1 to fix rounding errors causing gaps
	        		
	        		//System.out.println(m.minValueWithMembership(membershipLevel)+","+m.maxValueWithMembership(membershipLevel)+","+minValue+","+maxValue+","+x1+","+y1+","+x2+","+y2);
	        		g2d.setColor(assignedColors[mNo]);
	        		g2d.fillRect(x1, y1, x2, y2);
	        	}
	        }

	        // draw labels and tics
	        g2d.setColor(Color.BLACK);
	        for (int i = 0; i < xLabels.length; i++) {
	        	int x = xMin + ((i * internalWidth) / (xLabels.length - 1));
	        	
	        	g2d.drawLine(x, yMax+1, x, yMax+xTicsSize);
	        	g2d.drawString(xLabels[i], x, yMax + xLabelsOffset);
	        }
	        
	        //for (int i = 1; i < (xMax - xMin)) // TODO add some increments
	    }
	
	    @Override
	    public void paintComponent(Graphics g) {
	        super.paintComponent(g);
	        doDrawing(g);
	    }
	}
}
