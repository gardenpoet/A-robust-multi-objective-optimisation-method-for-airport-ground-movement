package qpptwfuzzy;

import java.io.PrintStream;


public interface QPPTWGeneric {
	public void setOutEndTimes(PrintStream outEndTimes);
//	public boolean allocateRoutes(Collection<Aircraft> aircrafts, String operatingMode);
	public Route allocateRoute(Aircraft aircraft, boolean backwards, String operatingMode);
	public void readjustTimeWindows(Route route, Aircraft aircraft);
	
	public Aircraft[] PostRerouting( Aircraft[] toRoute,AircraftStore as);
	public Route[] allocateRoute2(Aircraft aircraft, boolean backwards, String operatingMode);
}
