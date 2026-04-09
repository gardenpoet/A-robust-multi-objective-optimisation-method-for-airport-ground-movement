import json
import math

import numpy as np
import pandas as pd

from gm_parse import gm_parser1
from multi_objective.Speed_profiles.database import readDbase


def get_edge(x):
    for edge in edges:
        if (edge[0] == x):
            return edge

def angle(x1, y1, x2, y2, x3, y3):
    ##    print x1,y1,x2,y2,x3,y3
    angle = 0.0
    x1 = float(x1)
    x2 = float(x2)
    y1 = float(y1)
    y2 = float(y2)
    x3 = float(x3)
    y3 = float(y3)
    x12 = (x1 - x2) ** 2
    y12 = (y1 - y2) ** 2
    length12 = math.sqrt(x12 + y12)

    x23 = (x2 - x3) ** 2
    y23 = (y2 - y3) ** 2
    length23 = math.sqrt(x23 + y23)

    x13 = (x1 - x3) ** 2
    y13 = (y1 - y3) ** 2

    length13 = math.sqrt(x13 + y13)

    term = (length13 * length13 - length12 * length12 - length23 * length23) / (-2.0 * length12 * length23)

    if (term < -1):
        term = -1

    if (term > 1):
        term = 1

    angle = math.pi - math.acos(term);
    a = math.degrees(angle)

    return math.degrees(angle)



def get_angle(x, y):
    edge1 = get_edge(x)
    edge2 = get_edge(y)
    # print 'edge', edge1, edge2
    if edge1 is None:
        dd = 1
    if xnodes[edge1[1]] != xnodes[edge2[1]] and xnodes[edge1[1]] != xnodes[edge2[2]]:
        node1 = xnodes[edge1[1]]
        node2 = xnodes[edge1[2]]
    else:
        node1 = xnodes[edge1[2]]
        node2 = xnodes[edge1[1]]

    node3 = xnodes[edge2[1]]
    if node3 == node1 or node3 == node2:
        node3 = xnodes[edge2[2]]
    # print node1, node2, node3
    return angle(node1[1], node1[2], node2[1], node2[2], node3[1], node3[2])

nodes, edges = gm_parser1('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MANC_1day_0.8_GM.txt')
xnodes = {}
for node in nodes:
    xnodes[node[0]] = node

nodesGate = [node[0] for node in nodes if node[6] == 'gate']
nodesRunway = [node[0] for node in nodes if node[6] == 'runway']

edgesGate = [edge[0] for edge in edges if edge[1] in nodesGate or edge[2] in nodesGate]

edgesGroup1 = {}

gmfile1 = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MAN_extra_Rav_edgeIDs.txt'
file_arrival = open(gmfile1,"r")
for line in file_arrival:
    line = line.strip()
    parts = line.split()
    pre_edge = parts[-2]
    edge = parts[-1]
    length = parts[1]
    if pre_edge == '-1':
        if edge in edgesGate:
            type = 'holding'
        else:
            type = 'straight'
    elif get_angle(pre_edge, edge) >= 30:
        type = 'turning'
    else:
        type = 'straight'
    key = pre_edge + '_' + edge
    value = [length, type]
    edgesGroup1[key] = value
    with open("edgesGroup1.json", "w") as json_file:
        json.dump(edgesGroup1, json_file)

edgesGroup2 = {}

gmfile2 = 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MAN_extra_Rav_nextEdges_edgeIDs.txt'
file_departure = open(gmfile2,"r")
for line in file_departure:
    line = line.strip()
    parts = line.split()
    pre_edge = parts[-2]
    edge = parts[-1]
    length = parts[1]
    if pre_edge == '-1':
        if edge in edgesGate:
            type = 'breakaway'
        else:
            type = 'straight'
    elif get_angle(pre_edge, edge) >= 30:
        type = 'turning'
    else:
        type = 'straight'
    key = pre_edge + '_' + edge
    value = [length, type]
    edgesGroup2[key] = value
    with open("edgesGroup2.json", "w") as json_file:
        json.dump(edgesGroup2, json_file)
