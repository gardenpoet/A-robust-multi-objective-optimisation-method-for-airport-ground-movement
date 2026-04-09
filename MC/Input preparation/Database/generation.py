# Coded by Jiaxing 08/2024
# For generating the edge speed profiles database based on the MAN airport layout
import copy
import json
import math

import numpy as np
import pandas as pd

from gm_parse import gm_parser1
from multi_objective.Speed_profiles.database import readDbase

def buildEdgeSuccessors(edges):
    EdgeSuccessors = {}
    for edge1 in edges:
        for edge2 in edges:
            if edge1 == edge2:
                continue
            if edge1[1] in edge2[1:3] or edge1[2] in edge2[1:3]:
                if edge1[0] in EdgeSuccessors:
                    EdgeSuccessors[edge1[0]].append(edge2)
                else:
                    EdgeSuccessors[edge1[0]]=[edge2]
    return EdgeSuccessors

def expandSegments_kqpptw(startingEdge, nodes, edges, predecessorNode, edgeSuccessors):
    def get_successor(edge, edges):
        return [e for e in edges if (edge[1] in e[1:3] or edge[2] in e[1:3]) and e[0] != edge[0]]

    def angle(x1, y1, x2, y2, x3, y3):
        # print x1,y1,x2,y2,x3,y3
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

        return math.degrees(angle)

    #
    def get_edge(x):
        for edge in edges:
            if (edge[0] == x):
                return edge

    def get_angle(x, y):

        edge1 = get_edge(x)
        edge2 = get_edge(y)
        if xnodes[edge1[1]] != xnodes[edge2[1]] and xnodes[edge1[1]] != xnodes[edge2[2]]:
            node1 = xnodes[edge1[1]]
            node2 = xnodes[edge1[2]]
        else:
            node1 = xnodes[edge1[2]]
            node2 = xnodes[edge1[1]]

        node3 = xnodes[edge2[1]]
        if node3 == node1 or node3 == node2:
            node3 = xnodes[edge2[2]]
        ##    print node1, node2, node3
        return angle(node1[1], node1[2], node2[1], node2[2], node3[1], node3[2])

    def successor(edge, edgeSuccessors, examined=[]):
        '''returns adjaccent edges to argument edge which are not in examined list'''

        successors2 = []
        for edge2 in edgeSuccessors[edge[0]]:

            if edge == edge2:
                continue
            if edge[2] in edge2[1:3]:
                if edge2[0] not in examined:
                    #                print 'succ', edge, edge2
                    if edge[2] == edge2[1]:
                        successors2.append([edge2[0], edge2[1], edge2[2], edge2[3], edge2[4], edge2[5]])
                    else:
                        successors2.append([edge2[0], edge2[2], edge2[1], edge2[3], edge2[4], edge2[5]])
        # if successors!=successors2:
        # print 'exception', edge, successors, successors2
        return successors2

    def expandSegment(edge, examined=[], result=[], buf=[], turns30=[]):
        examined.append(edge[0])
        # print 'result', result, 'examined', examined
        # print 'successors', edge, successor(edge, edgeSuccessors,examined)
        successors = successor(edge, edgeSuccessors, examined)
        if len(successors) == 0:
            # deadend, end segment
            result.append([edge])
        for succ in successors:
            # print 'angle',edge, succ, angle(xnodes[edge[1]][1], xnodes[edge[1]][2], xnodes[edge[2]][1], xnodes[edge[2]][2], xnodes[succ[2]][1], xnodes[succ[2]][2])
            if succ not in examined and angle(xnodes[edge[1]][1], xnodes[edge[1]][2], xnodes[edge[2]][1],
                                              xnodes[edge[2]][2], xnodes[succ[2]][1], xnodes[succ[2]][2]) < 30:
                # print 'not_turn', edge, succ
                buf.append([edge, succ])
                # print 'buf', buf

                expandSegment(succ, examined, result, buf, turns30)
            elif (angle(xnodes[edge[1]][1], xnodes[edge[1]][2], xnodes[edge[2]][1], xnodes[edge[2]][2],
                        xnodes[succ[2]][1], xnodes[succ[2]][2]) >= 30) and succ not in examined:
                # print 'turn', edge, succ, isTurn(turns,succ[0])
                # print 'tbuf', buf
                result.append([edge, succ])
                # turns30.append(succ[0])

        return result, buf, turns30

    def route(input, start, end, output=[]):
        # print 'start', start, 'end', end
        if start == end:
            # print 'start==end'
            # print 'output', output
            return output
        else:
            for pred in input:
                # print 'pred', pred, start, end
                if pred[1] == end:
                    predecessor = pred[0]
            output.append(predecessor)
            route(input, start, predecessor, output)
        # output.reverse()
        return output

    edges[:] = [e for e in edges if e[5] != 'runway']

    xnodes = {}
    for node in nodes:
        xnodes[node[0]] = node
    xedges = {}
    for edge in edges:
        xedges[edge[0]] = edge

    # check for turn
    if predecessorNode != None:
        # print 'angle', predecessorNode,startingEdge, angle(xnodes[predecessorNode][1], xnodes[predecessorNode][2], xnodes[startingEdge[1]][1], xnodes[startingEdge[1]][2], xnodes[startingEdge[2]][1], xnodes[startingEdge[2]][2])
        # judge whether it's a turn segment
        if angle(xnodes[predecessorNode][1], xnodes[predecessorNode][2], xnodes[startingEdge[1]][1],
                 xnodes[startingEdge[1]][2], xnodes[startingEdge[2]][1], xnodes[startingEdge[2]][2]) >= 30:
            # segments,buff,turns30=expandSegment(startingEdge,examined = [], result = [],buf=[startingEdge], turns30=[])
            return [[startingEdge]], [startingEdge[0]]
    segments, buff, turns30 = expandSegment(startingEdge, examined=[], result=[], buf=[startingEdge], turns30=[])
    # check if this is a deadend gate
    if len(segments) == 0 and startingEdge[5] == 'gate':
        # print 'xxx'
        return [[startingEdge]], turns30
    reversed_segments = []
    for seg in segments:
        s = route(buff, startingEdge, seg[0], output=[seg[0]])
        s.reverse()
        if s not in reversed_segments:
            reversed_segments.append(s)
        # print 'x',edgex, seg[0], s
        # print 'starts', s[0], 'ends', s[-1], 'len', sum([float(e[4]) for e in s])
    return reversed_segments, turns30

def writeSegments_kqpptw(nodes, edges, turns, edgeSuccessors):
    xnodes = {}
    for node in nodes:
        xnodes[node[0]] = node

    def get_successor(edge, edges):
        return [e for e in edges if (edge[1] in e[1:3] or edge[2] in e[1:3]) and e[0] != edge[0]]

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

    def get_edge(x):
        for edge in edges:
            if (edge[0] == x):
                return edge

    def successor(edge, edgeSuccessors, examined=[]):
        '''returns adjaccent edges to argument edge which are not in examined list'''
        successors = []
        successors2 = []
        for edge2 in edgeSuccessors[edge[0]]:

            if edge == edge2:
                continue
            if edge[2] in edge2[1:3]:
                if edge2[0] not in examined:
                    #                print 'succ', edge, edge2
                    if edge[2] == edge2[1]:
                        successors2.append([edge2[0], edge2[1], edge2[2], edge2[3], edge2[4], edge2[5]])
                    else:
                        successors2.append([edge2[0], edge2[2], edge2[1], edge2[3], edge2[4], edge2[5]])
        # if successors!=successors2:
        # print 'exception', edge, successors, successors2
        return successors2

    segmentsDict = {}
    for edge1 in edges:
        for edge2 in edges:
            if edge1 == edge2:
                continue

            if edge1[1] in edge2[1:3] or edge1[2] in edge2[1:3]: # if two edges connect with each other
                # Find edges with an angle of more than 30, then the segment will be expanded from their connection point.
                if get_angle(edge1[0], edge2[0]) >= 30:
                    # print 'angle',edge1[0],edge2[0]
                    for succ in successor(edge1, edgeSuccessors):
                        predNode = edge1[1]
                        # print 'succ', succ, predNode
                        # segment:[edgeID, nodeID, nodeID......]
                        segments1, trns1 = expandSegments_kqpptw(succ, nodes, edges, predNode, edgeSuccessors)
                        segmentsDict[succ[1] + 'x' + succ[2] + 'x' + predNode] = (segments1, trns1)
                        # 'succ[1] + 'x' + succ[2] + 'x' + predNode' might correspond to multiple segments with different length, which is devided by the intersections in the segment
                    edgex1 = [edge1[0], edge1[2], edge1[1], edge1[3], edge1[4], edge1[5]]
                    for succ in successor(edgex1, edgeSuccessors):
                        predNode = edgex1[1]
                        # print 'succ2', succ, predNode
                        segments2, trns2 = expandSegments_kqpptw(succ, nodes, edges, predNode, edgeSuccessors)
                        segmentsDict[succ[1] + 'x' + succ[2] + 'x' + predNode] = (segments2, trns2)

                    for succ in successor(edge2, edgeSuccessors):
                        predNode = edge2[1]
                        # print 'succ3', succ, predNode
                        segments3, trns3 = expandSegments_kqpptw(succ, nodes, edges, predNode, edgeSuccessors)
                        segmentsDict[succ[1] + 'x' + succ[2] + 'x' + predNode] = (segments3, trns3)

                    edgex2 = [edge2[0], edge2[2], edge2[1], edge2[3], edge2[4], edge2[5]]
                    for succ in successor(edgex2, edgeSuccessors):
                        predNode = edgex2[1]
                        # print 'succ4', succ, predNode
                        segments4, trns4 = expandSegments_kqpptw(succ, nodes, edges, predNode, edgeSuccessors)
                        segmentsDict[succ[1] + 'x' + succ[2] + 'x' + predNode] = (segments4, trns4)
    countt = 0
    for i, edge in enumerate(edges):
        segments = []
        # print i, 'of', len(edges), len(segments), edge
        if edge[1] in nodesGate or edge[2] in nodesGate or edge[1] in nodesRunway or edge[2] in nodesRunway:
            if edge[1] in nodesGate or edge[2] in nodesGate:
                countt += 1
            predNode = None
            if edge[2] in nodesGate or edge[2] in nodesRunway:
                edge = [edge[0], edge[2], edge[1], edge[3], edge[4], edge[5]]
            segments1, trns1 = expandSegments_kqpptw(edge, nodes, edges, predNode, edgeSuccessors)
            segments.extend(segments1)
            segmentsDict[edge[0]] = {}
            # by forward node, i.e. 2nd one
            segmentsDict[edge[1] + 'x' + edge[2] + 'x' + str(predNode)] = (segments1, trns1)

    # print 'segments', len(segmentsDict)
    return segmentsDict

def updateSegmentsDict(segmentDict, file_edge, file_time):
    lookup_taxi_time = {}
    # open the two files
    with open(file_edge, 'r', encoding='utf-8') as file1, open(file_time, 'r', encoding='utf-8') as file2:
        # Use zip to iterate through each line of both files at the same time
        for line1, line2 in zip(file1, file2):
            # Remove line breaks at the end of a line
            line1 = line1.strip()
            line1 = line1.split('\t')
            prevEdgeID = line1[-2]
            currentEdgeID = line1[-1]
            lengthEdge = float(line1[1])
            # edges = (prevEdgeID, currentEdgeID)
            type = line1[0]
            mode = line1[4]
            line2 = line2.strip()
            line2 = line2.split('\t')
            lb = max(float(line2[0])*60, lengthEdge / 15.43)
            modal = max(float(line2[1])*60, lengthEdge / 15.43)
            ub = max(float(line2[2])*60, lengthEdge / 15.43)
            taxi_times = [lb, modal, ub]
            lookup_taxi_time[currentEdgeID] = taxi_times
    for key, value in segmentDict.copy().items():
        if isinstance(value, tuple) and len(value) > 0:
            seg = value[0]
            for k in range(len(seg)):
                taxi_time = [0, 0, 0]
                for j in range(len(seg[k])):
                    val = seg[k][j]
                    if val[0] in lookup_taxi_time:
                        taxi_time = [taxi_time[i] + lookup_taxi_time[val[0]][i] for i in range(len(taxi_time))]
                    else:
                        taxi_time = [a + 86400 for a in taxi_time]
                segmentDict[key][0][k].append(taxi_time)
            iii = 1
        else:
            print(f'Key: {key} does not have a list as value')

    return segmentDict
def calculateSP(sp):
    a3 = 0.98
    initial_speed = sp[0]
    end_speed = sp[1]
    a1 = sp[2]
    d1 = sp[3]
    d2 = sp[4]
    d4 = sp[5]
    d3 = sp[6]
    a2 = sp[7]
    if a1 == 0.0:
        t1 = 0.0
    else:
        t1 = (-2 * initial_speed + math.sqrt(4 * (initial_speed ** 2) + 8 * a1 * d1)) / (2 * a1)
    # find out the highest speed when reaching the end of the first phase
    sp_f = initial_speed + a1 * t1
    # t2
    t2 = d2 / sp_f
    # t3
    if a2 == 0.0 and d3 == 0.0:
        t3 = 0

    elif a2 == 0.0 and d3 != 0.0:

        cs = initial_speed + a1 * t1 + a2 * t2
        t3 = d3 / cs

    else:

        # for calculate purpose
        abs1 = 4 * (sp_f ** 2) - 8 * a2 * d3
        if (abs(abs1) < 0.01):
            abs1 = 0.0

        t3 = (2 * sp_f - math.sqrt(abs1)) / (2 * a2)

    # t4
    sp_f4 = sp_f - a2 * t3

    if (a3 == 0.0 and d4 == 0.0):

        t4 = 0.0

    elif (a3 == 0.0 and d4 != 0.0):

        # //% speed from last phase
        ls = initial_speed + a1 * t1 - a2 * t3
        t4 = d4 / ls

    elif end_speed == 0.0:
        # last segment, a/c will stop

        t4 = sp_f4 / a3

    else:

        # //% for calculate purpose

        abs1 = 4 * ((sp_f4 ** 2)) - 8 * a3 * d4
        if (abs(abs1) < 0.01):
            abs1 = 0.0

        t4 = (2 * sp_f4 - math.sqrt(abs1)) / (2 * a3)

    # //% time
    t = t1 + t2 + t3 + t4

    # generate time and velocity information
    time_stamps = []
    velocities = []
    time_step = 0.05
    ttt = 0
    # first phase
    t = np.arange(ttt, ttt + round(t1 / time_step) * time_step, time_step)
    time_stamps.extend(t)
    velocities.extend(initial_speed + a1 * (t - ttt))

    # second phase
    t = np.arange(ttt + round(t1 / time_step) * time_step, ttt + round(t1 / time_step) * time_step + round(t2 / time_step) * time_step,
                  time_step)
    time_stamps.extend(t)
    velocities.extend([initial_speed + a1 * t1] * len((t - ttt)))  # uniform velocity

    # third phase
    v2 = initial_speed + a1 * t1
    t = np.arange(ttt + round(t1 / time_step) * time_step + round(t2 / time_step) * time_step,
                  ttt + round(t1 / time_step) * time_step + round(t2 / time_step) * time_step + round(t3 / time_step) * time_step,
                  time_step)
    time_stamps.extend(t)
    velocities.extend(initial_speed + a1 * t1 - a2 * (t - (t1 + t2 + ttt)))

    # fourth phase
    v3 = v2 - a2 * t3
    t = np.arange(
        ttt + round(t1 / time_step) * time_step + round(t2 / time_step) * time_step + round(t3 / time_step) * time_step,
        ttt + round(t1 / time_step) * time_step + round(t2 / time_step) * time_step + round(
            t3 / time_step) * time_step + round(
            t4 / time_step) * time_step, time_step)
    time_stamps.extend(t)
    velocities.extend(v3 - a3 * (t - (t1 + t2 + t3 + ttt)))

    ttt = ttt + round(t1 / time_step) * time_step + round(t2 / time_step) * time_step + round(t3 / time_step) * time_step + round(
        t4 / time_step) * time_step
    time_stamps.append(
        round(t1 / time_step) * time_step + round(t2 / time_step) * time_step + round(t3 / time_step) * time_step + round(
            t4 / time_step) * time_step)
    velocities.append(v3 - a3 * t4)
    speed_profile = [time_stamps, velocities]

    # Convert to DataFrame
    df = pd.DataFrame(speed_profile).T  # Transpose to get time_stamps and velocities in columns
    df.columns = ['time_stamps', 'velocities']  # Set column names

    # Ensure 'time_stamps' is strictly increasing
    def check_strictly_increasing(series):
        return series.is_monotonic_increasing and series.is_unique

    # Check and clean data
    if not check_strictly_increasing(df['time_stamps']):
        # Find indices where time_stamps are not strictly increasing
        non_monotonic_indices = df.index[df['time_stamps'].diff() <= 0].tolist()

        # Remove rows with non-monotonic time_stamps
        df_cleaned = df.drop(non_monotonic_indices).reset_index(drop=True)
    else:
        df_cleaned = df
    speed_profile_cleaned = df_cleaned.T.values.tolist()

    return speed_profile_cleaned

nodes, edges = gm_parser1('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MANC_1day_0.8_GM.txt')
nodesGate = [node[0] for node in nodes if node[6] == 'gate']
nodesRunway = [node[0] for node in nodes if node[6] == 'runway']
edges2 = [e for e in edges if e[5] != 'runway']
# edgeSuccessors = buildEdgeSuccessors(edges2)
# segmentDict = writeSegments_kqpptw(nodes,edges2,[],edgeSuccessors)  # for arrival aircraft
# segmentDict2 = copy.deepcopy(segmentDict)  # for departure aircraft
# segmentDict_ARR2 = updateSegmentsDict(segmentDict, 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MAN_extra_Rav_edgeIDs.txt', 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MAN_extra_Rav_times_triangles.txt')
# segmentDict_DEP2 = updateSegmentsDict(segmentDict2, 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MAN_extra_Rav_nextEdges_edgeIDs.txt', 'C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Airport_layout/MAN_extra_Rav_nextEdges_times_triangles.txt')
# # save the dictionary to a JSON file
# with open("segmentDict_ARR2.json", "w") as json_file:
#     json.dump(segmentDict_ARR2, json_file)
# with open("segmentDict_DEP2.json", "w") as json_file:
#     json.dump(segmentDict_DEP2, json_file)

# assume the weight_category of the aircraft is medium.
weight_category_dict = {
    '1': 'heavy',
    '2': 'medium'
}
seg_type_dict = {
    '0': 'breakaway',
    '1': 'hold',
    '2': 'straight',
    '3': 'turn'
}
weight_category = weight_category_dict['2']
# load the speed profile database
dbases = {'medium':{'straight':readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_medium.txt'),'breakaway':readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_breakaway_medium.txt'),'hold': readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_hold2_medium.txt')}}
dbases['heavy'] = {'straight': readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_heavy.txt'),'breakaway':readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_breakaway_heavy.txt'), 'hold': readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_hold2_heavy.txt')}
# load the segment database
with open("segmentDict_ARR2.json", "r") as json_file:
    segmentDict_ARR = json.load(json_file)
with open("segmentDict_DEP2.json", "r") as json_file:
    segmentDict_DEP = json.load(json_file)

count = 0
# for key, value in segmentDict_ARR.copy().items():
#     if isinstance(value, list) and len(value) > 0:
#         seg = value[0]
#         turn_if = value[1]
#         if turn_if != [] and seg[0][0][1] not in nodesGate and seg[0][0][2] not in nodesGate:
#             seg_type = seg_type_dict['3']
#             lenthSeg = float(seg[0][0][4])
#             speed = 5.14
#             # generate time and velocity information
#             time_stamps = []
#             velocities = []
#             time_step = 0.05
#             ttt = 0
#             t = np.arange(ttt, ttt + round(lenthSeg / speed / time_step) * time_step,
#                           time_step)
#             time_stamps.extend(t)
#             velocities.extend([speed] * len((t - ttt)))  # uniform velocity
#             speed_profile = [time_stamps, velocities]
#             segmentDict_ARR[key][0][0].append(speed_profile)
#             segmentDict_ARR[key][0][0].append(seg_type)
#         else:
#             for k in range(len(seg)):
#                 seg_type = seg_type_dict['2']   # 0: breakaway segment (segment if initial speed equals zero and aircraft departures); 1: hold segment (segment if end speed equals zero); 2: straight segment
#                 lenthSeg = 0
#                 initial_node = seg[k][0][1]
#                 end_node = seg[k][-2][2]
#                 initial_speed = 5.14
#                 end_speed = 5.14
#                 tt_refer = seg[k][-1][1]
#                 # if end_node in nodesRunway or initial_node in nodesGate:
#                 #     # it's a segment for departure aircraft
#                 #     continue
#                 if end_node in nodesGate:
#                     seg_type = seg_type_dict['1']  # hold
#                     end_speed = 0
#                     count += 1
#                 for j in range(len(seg[k])):
#                     if len(seg[k][j]) > 4:  # exclude the taxi time element
#                         lenthSeg += float(seg[k][j][4])
#                 dbase = dbases[weight_category][seg_type]
#                 try:
#                     dbEntry = dbase[round(lenthSeg)]
#                 except KeyError:
#                     try:
#                         dbEntry = dbase[round(lenthSeg + 1)]
#                     except KeyError:
#                         try:
#                             dbEntry = dbase[round(lenthSeg - 1)]
#                         except KeyError:
#                             dbEntry = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
#                             continue
#                 solCount = 10
#                 tt = dbEntry[0]
#                 sp = [initial_speed, end_speed, dbEntry[3 * solCount], dbEntry[4 * solCount], dbEntry[5 * solCount], dbEntry[6 * solCount], dbEntry[7 * solCount], dbEntry[8 * solCount]]
#                 for l in range(9):
#                     if abs(tt_refer-dbEntry[l+1]) <= abs(tt_refer-tt):
#                         tt = dbEntry[l+1]
#                         sp = [initial_speed, end_speed, dbEntry[3 * solCount + l], dbEntry[4 * solCount + l], dbEntry[5 * solCount + l],
#                               dbEntry[6 * solCount + l], dbEntry[7 * solCount + l], dbEntry[8 * solCount + l]]
#                 speed_profile = calculateSP(sp)
#                 segmentDict_ARR[key][0][k].append(speed_profile)
#                 segmentDict_ARR[key][0][k].append(seg_type)
#     else:
#         print(f'Key: {key} does not have a list as value')
# with open("segmentDict_ARR_withSP2.json", "w") as json_file:
#     json.dump(segmentDict_ARR, json_file)

for key, value in segmentDict_DEP.copy().items():
    if key == '238x631xNone':
        dd = 1
    if isinstance(value, list) and len(value) > 0:
        seg = value[0]
        turn_if = value[1]
        if turn_if != [] and seg[0][0][1] not in nodesGate and seg[0][0][2] not in nodesGate:
            seg_type = seg_type_dict['3']
            lenthSeg = float(seg[0][0][4])
            speed = 5.14
            # generate time and velocity information
            time_stamps = []
            velocities = []
            time_step = 0.05
            ttt = 0
            t = np.arange(ttt, ttt + round(lenthSeg/speed/time_step) * time_step,
                          time_step)
            time_stamps.extend(t)
            velocities.extend([speed] * len((t - ttt)))  # uniform velocity
            speed_profile = [time_stamps, velocities]
            segmentDict_DEP[key][0][0].append(speed_profile)
            segmentDict_DEP[key][0][0].append(seg_type)
        else:
            for k in range(len(seg)):
                seg_type = seg_type_dict['2']   # 0: breakaway segment (segment if initial speed equals zero and aircraft departures); 1: hold segment (segment if end speed equals zero); 2: straight segment; 3: turn segment
                lenthSeg = 0
                initial_node = seg[k][0][1]
                end_node = seg[k][-2][2]
                initial_speed = 5.14
                end_speed = 5.14
                tt_refer = seg[k][-1][1]
                # if end_node in nodesGate or initial_node in nodesRunway:
                #     # it's a segment for arrival aircraft
                #     continue
                if initial_node in nodesGate:
                    seg_type = seg_type_dict['0']  # breakaway
                    initial_speed = 0
                # if end_node in nodesRunway:
                #     seg_type = seg_type_dict['1']  # hold
                #     end_speed = 0
                for j in range(len(seg[k])):
                    if len(seg[k][j]) > 4:  # exclude the taxi time element
                        lenthSeg += float(seg[k][j][4])
                dbase = dbases[weight_category][seg_type]
                try:
                    dbEntry = dbase[round(lenthSeg)]
                except KeyError:
                    try:
                        dbEntry = dbase[round(lenthSeg + 1)]
                    except KeyError:
                        try:
                            dbEntry = dbase[round(lenthSeg - 1)]
                        except KeyError:
                            dbEntry = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
                            continue
                solCount = 10
                tt = dbEntry[0]
                sp = [initial_speed, end_speed, dbEntry[3 * solCount], dbEntry[4 * solCount], dbEntry[5 * solCount], dbEntry[6 * solCount], dbEntry[7 * solCount], dbEntry[8 * solCount]]
                for l in range(9):
                    if abs(tt_refer-dbEntry[l+1]) <= abs(tt_refer-tt):
                        tt = dbEntry[l+1]
                        sp = [initial_speed, end_speed, dbEntry[3 * solCount + l], dbEntry[4 * solCount + l], dbEntry[5 * solCount + l],
                              dbEntry[6 * solCount + l], dbEntry[7 * solCount + l], dbEntry[8 * solCount + l]]
                speed_profile = calculateSP(sp)
                segmentDict_DEP[key][0][k].append(speed_profile)
                segmentDict_DEP[key][0][k].append(seg_type)
    else:
        print(f'Key: {key} does not have a list as value')
with open("segmentDict_DEP_withSP2.json", "w") as json_file:
    json.dump(segmentDict_DEP, json_file)


def expandSegments(startingEdge, nodes, edges, turns, edgeSuccessors):
    def isTurn(turns, edge_id):
        if str(edge_id) in turns:
            return True
        else:
            return False

        return rturn

    def get_successor(edge, edges):
        return [e for e in edges if (edge[1] in e[1:3] or edge[2] in e[1:3]) and e[0] != edge[0]]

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

        return math.degrees(angle)

    #
    def get_edge(x):
        for edge in edges:
            if (edge[0] == x):
                return edge

    def get_angle(x, y):

        edge1 = get_edge(x)
        edge2 = get_edge(y)
        if xnodes[edge1[1]] != xnodes[edge2[1]] and xnodes[edge1[1]] != xnodes[edge2[2]]:
            node1 = xnodes[edge1[1]]
            node2 = xnodes[edge1[2]]
        else:
            node1 = xnodes[edge1[2]]
            node2 = xnodes[edge1[1]]

        node3 = xnodes[edge2[1]]
        if node3 == node1 or node3 == node2:
            node3 = xnodes[edge2[2]]
        ##    print node1, node2, node3
        return angle(node1[1], node1[2], node2[1], node2[2], node3[1], node3[2])

    def successor(edge, edgeSuccessors, examined=[]):
        '''returns adjaccent edges to argument edge which are not in examined list'''
        successors = []
        # print 'ex',edge,edgeSuccessors[edge[0]]
        # for edge2 in edgeSuccessors[edge[0]]:
        # for edge2 in edges:
        # if edge == edge2:
        # continue
        # if edge[2] in edge2[1:3]:
        # if edge2[0] not in examined:
        ##                print 'succ', edge, edge2
        # if edge[2]==edge2[1]:
        # successors.append([edge2[0], edge2[1], edge2[2], edge2[3], edge2[4], edge2[5]])
        # else:
        # successors.append([edge2[0], edge2[2], edge2[1], edge2[3], edge2[4], edge2[5]])
        successors2 = []
        for edge2 in edgeSuccessors[edge[0]]:

            if edge == edge2:
                continue
            if edge[2] in edge2[1:3]:
                if edge2[0] not in examined:
                    #                print 'succ', edge, edge2
                    if edge[2] == edge2[1]:
                        successors2.append([edge2[0], edge2[1], edge2[2], edge2[3], edge2[4], edge2[5]])
                    else:
                        successors2.append([edge2[0], edge2[2], edge2[1], edge2[3], edge2[4], edge2[5]])
        # if successors<>successors2:
        # print 'exception', edge, successors, successors2
        return successors2

    def expandSegment(edge, examined=[], result=[], buf=[]):
        examined.append(edge[0])
        # print 'result', result, 'examined', examined
        # print 'successors', edge, successor(edge, edgeSuccessors,examined)
        successors = successor(edge, edgeSuccessors, examined)
        if len(successors) == 0:
            # deadend, end segment
            result.append([edge])
        for succ in successors:

            # print 'angle',edge, succ, isTurn(turns,succ[0]),angle(xnodes[edge[1]][1], xnodes[edge[1]][2], xnodes[edge[2]][1], xnodes[edge[2]][2], xnodes[succ[2]][1], xnodes[succ[2]][2])
            if isTurn(turns, succ[0]) == False and succ not in examined and angle(xnodes[edge[1]][1],
                                                                                  xnodes[edge[1]][2],
                                                                                  xnodes[edge[2]][1],
                                                                                  xnodes[edge[2]][2],
                                                                                  xnodes[succ[2]][1],
                                                                                  xnodes[succ[2]][2]) <= 30:
                # print 'not_turn', edge, succ
                buf.append([edge, succ])
                # print 'buf', buf

                expandSegment(succ, examined, result, buf)
            elif (isTurn(turns, succ[0]) == True or angle(xnodes[edge[1]][1], xnodes[edge[1]][2], xnodes[edge[2]][1],
                                                          xnodes[edge[2]][2], xnodes[succ[2]][1],
                                                          xnodes[succ[2]][2]) > 30) and succ not in examined:
                # print 'turn', edge, succ, isTurn(turns,succ[0])
                # print 'tbuf', buf
                result.append([edge, succ])

        return result, buf

    def route(input, start, end, output=[]):
        # print 'start', start, 'end', end
        if start == end:
            # print 'start==end'
            # print 'output', output
            return output
        else:
            for pred in input:
                # print 'pred', pred, start, end
                if pred[1] == end:
                    predecessor = pred[0]
            output.append(predecessor)
            route(input, start, predecessor, output)
        # output.reverse()
        return output

    edges[:] = [e for e in edges if e[5] != 'runway']

    xnodes = {}
    for node in nodes:
        xnodes[node[0]] = node
    xedges = {}
    for edge in edges:
        xedges[edge[0]] = edge
    # check for turn
    if isTurn(turns, startingEdge[0]) == True:
        return [[startingEdge]]
    segments, buff = expandSegment(startingEdge, examined=[], result=[], buf=[startingEdge])
    # check if this is a deadend gate
    if len(segments) == 0 and startingEdge[5] == 'gate':
        return [[startingEdge]]
        # print 'straight', segments
    # print 'buff', buff
    # for segment in segments:
    # print segment, segment[0], segment[-1], sum([float(e[4]) for e in segment])
    reversed_segments = []
    for seg in segments:
        s = route(buff, startingEdge, seg[0], output=[seg[0]])
        s.reverse()
        if s not in reversed_segments:
            reversed_segments.append(s)
        # print 'x',edgex, seg[0], s
        # print 'starts', s[0], 'ends', s[-1], 'len', sum([float(e[4]) for e in s])
    return reversed_segments

def writeSegments(nodes, edges, turns, edgeSuccessors):
    xnodes = {}
    for node in nodes:
        xnodes[node[0]] = node

    def isTurn(turns, edge_id):
        if str(edge_id) in turns:
            return True
        else:
            return False

        return rturn

    def get_successor(edge, edges):
        return [e for e in edges if (edge[1] in e[1:3] or edge[2] in e[1:3]) and e[0] != edge[0]]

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

        return math.degrees(angle)

    def get_angle(x, y):

        edge1 = get_edge(x)
        edge2 = get_edge(y)
        # print 'edge', edge1, edge2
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

    def get_edge(x):
        for edge in edges:
            if (edge[0] == x):
                return edge

    def successor(edge, edgeSuccessors, examined=[]):
        '''returns adjaccent edges to argument edge which are not in examined list'''

        successors2 = []
        for edge2 in edgeSuccessors[edge[0]]:

            if edge == edge2:
                continue
            if edge[2] in edge2[1:3] or edge[1] in edge2[1:3]:
                if edge2[0] not in examined:
                    #                print 'succ', edge, edge2
                    if edge[2] == edge2[1]:
                        successors2.append([edge2[0], edge2[1], edge2[2], edge2[3], edge2[4], edge2[5]])
                    else:
                        successors2.append([edge2[0], edge2[2], edge2[1], edge2[3], edge2[4], edge2[5]])
        # if successors<>successors2:
        # print 'exception', edge, successors, successors2
        return successors2

    segmentsDict = {}
    for i, edge in enumerate(edges):
        segments = []
        # print i, 'of', len(edges), len(segments), edge
        if edge[5] == 'gate' or isTurn(turns, edge[0]) == True:
            segments1 = expandSegments(edge, nodes, edges, turns, edgeSuccessors)
            edgex = [edge[0], edge[2], edge[1], edge[3], edge[4], edge[5]]
            segments2 = expandSegments(edgex, nodes, edges, turns, edgeSuccessors)
            segments.extend(segments1)
            segments.extend(segments2)
            segmentsDict[edge[0]] = {}
            # by forward node, i.e. 2nd one
            segmentsDict[edge[0]][edge[2]] = segments1
            segmentsDict[edge[0]][edge[1]] = segments2
            continue
        for succ in successor(edge, edgeSuccessors, []):
            # print 'suc', succ,get_angle(edge[0],succ[0])
            if (isTurn(turns, succ[0]) == True or get_angle(edge[0], succ[0]) > 30):
                # print 'succ', edge,succ
                segments1 = expandSegments(edge, nodes, edges, turns, edgeSuccessors)
                edgex = [edge[0], edge[2], edge[1], edge[3], edge[4], edge[5]]
                segments2 = expandSegments(edgex, nodes, edges, turns, edgeSuccessors)
                segments.extend(segments1)
                segments.extend(segments2)
                segmentsDict[edge[0]] = {}
                # by forward node, i.e. 2nd one
                segmentsDict[edge[0]][edge[2]] = segments1
                segmentsDict[edge[0]][edge[1]] = segments2

    # print 'segments', len(segmentsDict)
    return segmentsDict

