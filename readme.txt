

In this work, we aim to proactively address both the taxi time and fuel consumption uncertainties for airport ground movement optimisation. 

This research paper was submitted to the Transportation Research Part C, received major revision decision(19/11/2025), and was accepted on 08/04/2026. 

ABSTRACT: As air traffic demand continues to grow, airport ground movement optimisation faces increasing challenges related to safety and environmental concerns, necessitating robust and flexible optimisation methods. This paper proposes a multi-objective chance-constrained programming model that
explicitly incorporates uncertainties in taxiing time and fuel consumption using a Monte Carlo simulation method based on the Follow-the-Greens guidance system. Building on this model, a novel airport multi-objective A* based on chance-constrained programming (CCP-AMOA*) algorithm is developed to sequentially allocate robust, Pareto-optimal taxi routes through three key modules: candidate route generation, route selection, and time window updates. In the route selection, varying confidence levels for the two objectives control the level of conservatism under uncertainties, while preferences allow flexible prioritisation, enabling context-aware decision-making. Benchmark experiments at Manchester Airport reveal that uncertainties affect different parts of the taxiway network unevenly. Comparative analyses show that several proposed CCP-AMOA* algorithms outperform deterministic baselines by generating flimsily robust efficient solutions, reducing economic costs, and minimising total delay. Further results indicate that adjusting confidence levels significantly influences the trade-off between taxiing time and fuel consumption, with longer routes providing enhanced robustness via greater temporal and spatial buffers. 


====== MC =====

To conduct MC simulation, there are Python programs to process the speed profiles (segment-level), providing input for MC simulation, and MATLAB program to conduct the MC simulation and augmentation, providing benchmarks for evaluating the methods.

====== MOCCP =====
To run MOCCP algorithms, there is one Java program. Please refer to the README file in the folder MOCCP for implemental details.


===== Results and visualisation =======
The experimental results obtained using the HPC cluster are collected and plotted (using Python) in Visualisation files. 