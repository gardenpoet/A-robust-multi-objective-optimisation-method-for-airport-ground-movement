package qpptwfuzzy;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
//import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap ;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import qpptwfuzzy.Aircraft.Type;

public class LookupHeuristic {
    private static final double MAX_SPEED_MS = 30;
    private static final double IDLE_FUEL_FLOW = 0.202;
    private static final double PENALTY_VALUE = 86400 * 1000;
    private static final String arrivalRunway = "23R";
    private static final String departureRunway = "23L";
    private TaxiwayGraph tg;

    public LookupHeuristic(String filename) {
        this.tg = new TaxiwayGraph();
        this.loadData(filename);
    }

    private void loadData(String filename) {
        tg.readDataFileAndInitialise(filename, 0, 100000000L, 60);
    }
}