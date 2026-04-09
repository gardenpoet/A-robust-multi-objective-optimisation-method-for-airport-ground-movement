

In this work, we aim to proactively address both the taxi time and fuel consumption uncertainties for airport ground movement optimisation. 

This research paper was submitted to the Transportation Research Part C and received major revision decision(19/11/2025). 

ABSTRACT: As air traffic demand continues to grow, airport ground movement optimisation faces increasing challenges related to safety and environmental concerns, necessitating robust and flexible optimisation methods. This paper proposes a multi-objective chance-constrained programming model that
explicitly incorporates uncertainties in taxiing time and fuel consumption using a Monte Carlo simulation method based on the Follow-the-Greens guidance system. Building on this model, a novel airport multi-objective A* based on chance-constrained programming (CCP-AMOA*) algorithm is developed to sequentially allocate robust, Pareto-optimal taxi routes through three key modules: candidate route generation, route selection, and time window updates. In the route selection, varying confidence levels for the two objectives control the level of conservatism under uncertainties, while preferences allow flexible prioritisation, enabling context-aware decision-making. Benchmark experiments at Manchester Airport reveal that uncertainties affect different parts of the taxiway network unevenly. Comparative analyses show that several proposed CCP-AMOA* algorithms outperform deterministic baselines by generating flimsily robust efficient solutions, reducing economic costs, and minimising total delay. Further results indicate that adjusting confidence levels significantly influences the trade-off between taxiing time and fuel consumption, with longer routes providing enhanced robustness via greater temporal and spatial buffers. 

There is a notes-Sandy.txt file, which was created by Sandy for the fuzzy paper (A fuzzy approach to addressing uncertainty in Airport Ground Movement optimisation). As the program for this work is developed based on Sandy's code for the fuzzy paper, we also keep this note for reference.

======== How to run the program ========
1. Check input data: 
	a) Aircraft and airport network with different densities: .\Code\AirportOperationsToLinAndShef\DenseData_FromPublicForFuzzy. Note we only use data for one day. 
	b) For single objective, taxi time for each edge under various scenarios: .\Code\AirportOperationsToLinAndShef\data. Inside this folder, this bunch of data is generated from the MAN_extra_Rav_edgeIDs.txt,  MAN_extra_Rav_times_triangles.txt, MAN_extra_Rav_nextEdges_times_triangles.txt and MAN_extra_Rav_nextEdges_edgeIDs.txt (these four files are also used as input) using the script in scenario_generation.ipynb; For bi-objective, taxiing time and fuel consumption for each edge under various scenarios are from those json files. 

2. Import the program project: We use Eclipse IDE to load the program project by including the folder .\Code\AirportOperationsToLinAndShef. Note the libs in .\Code\Fuzzy_lib should be added. The main function is .\Code\AirportOperationsToLinAndShef\src\qpptwfuzzy\test.java. When the test.java can be successfully run without errors, the project importing is completed.

3. Export the .jar file from the loaded project and name it as run.jar.

4. Run the program with command: java -Xmx16G -jar run.jar 1.1 0 0.3 moccp 0 30 10 0.5 0.5 0.3 0 1 (for method moccp_0.5_0.5). The twelve parameters are a) airport density (0.8 - 1.3), b) speed uncertainty (not used), c) uncertainty level (0.1 - 0.5), d) routing method (amoa, moccp), e) buffer speed (0 always), f) number of repeats of the variable speed runs (fixed as 30 in this work), g) repeat seed (fixed as 10 in this work), h) confidence level 1 (0.5, 0.8, 1), i) confidence level 2 (0.5, 0.8, 1), j) uncertainty level, the value should be the same as c), k) preference 1 (0-1), l) preference 2 (0-1).
 