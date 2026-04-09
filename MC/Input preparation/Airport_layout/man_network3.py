# 21.02.2022
from gm_parse import gm_parser1
from reportlab.graphics.shapes import *
from reportlab.graphics.shapes import Circle
from reportlab.lib import colors
from reportlab.graphics import renderPDF
import utm
import networkx as nx
import geopy.distance
from gm_parse import py2gm


def draw_man(nodes, edges):
    xnodes = {n[0]: n for n in nodes}
    runways= [('183','112'),('147','145')]
    runway_edges = 0
    R = 6378
    x_const = 547000
    y_const = 5910000
    kreslenie = Drawing(2600, 3800)

    for index, runway in enumerate(runways):
        node1 = xnodes[runway[0]]
        node2 = xnodes[runway[1]]

        x1, y1, z1, u = utm.from_latlon(float(node1[3]), float(node1[4]))
        x2, y2, z2, u = utm.from_latlon(float(node2[3]), float(node2[4]))
        colour = colors.darkgrey
        edge_line = Line(x1 - x_const, y1 - y_const, x2 - x_const, y2 - y_const, strokeColor=colour, strokeWidth=40)
        # plt.plot([x1,x2], [y1,y2], 'k-')
        # print(x1-x_const,y1-y_const)
        kreslenie.add(edge_line)
    # for track_index,track in enumerate(tracks):
    ##print 'xxx', track
    # if 'lon' not in track:
    # continue
    # x, y, z1, u = utm.from_latlon(float(track['lat']), float(track['lon']))
    # x = x -x_const
    # y = y -y_const
    ##print x,y

    # size = 15

    # colour = colors.lime

    # c = Circle(x,y,size, fillColor = colour, strokeColor=colour)
    # gate_name=String(x+10,y-2,str(track['rs']),fontSize=25)
    # kreslenie.add(gate_name)
    # kreslenie.add(c)
    for i, edge in enumerate(edges):
        if 'runway' in edge[5]:
            runway_edges += 1
            continue
        node1 = xnodes[edge[1]]
        node2 = xnodes[edge[2]]
        x1, y1, z1, u = utm.from_latlon(float(node1[3]), float(node1[4]))
        x2, y2, z2, u = utm.from_latlon(float(node2[3]), float(node2[4]))
        # print edge, node1, node2
        # if edge[0] in norm:
        # edge_color = cm.gist_rainbow(norm[edge[0]])
        # else:
        edge_color = 'lightgrey'
        # print edge[0], edge_color
        # plt.plot([x1,x2], [y1,y2],'-',c=edge_color, linewidth=3)
        # plt.text((x1+x2)/2,(y1+y2)/2,str(edge[7])+'/'+str(edge[0]), fontsize=10)
        # print x1, y1, x2, y2 #[r[:-1] for r in route]
        #    if (i+1) in routes[3]:
        #        stroke = 30
        #        c = colors.gray
        #        edge_line2 = Line(x1,y1,x2,y2, strokeColor=c, strokeWidth=stroke)
        #        kreslenie.add(edge_line2)
        if 'runway' in edge[5]:
            stroke = 1
        else:
            stroke = 3
        # if edge in cleaned_sequence:

        # c = colors.green
        # stroke = 5
        # else:
        # c = colors.black
        # stroke = 1

        c = colors.black
        x1 = x1 - x_const
        y1 = y1 - y_const
        x2 = x2 - x_const
        y2 = y2 - y_const
        edge_line = Line(x1, y1, x2, y2, strokeColor=c, strokeWidth=stroke)

        kreslenie.add(edge_line)
        if edge[5] == 'gate':
            edge_id = String((x1 + x2) / 2, (y1 + y2) / 2, str(edge[0]), fontSize=15)
        else:
            edge_id = String((x1 + x2) / 2, (y1 + y2) / 2, str(edge[0]), fontSize=15)

        # kreslenie.add(edge_id)
    num_breakaway = 0
    num_hold = 0
    for node in nodes:
        if node[0] in {"119","147","191","210","92","211","145"}:
            continue
        # xnodes[node[0]] = node
        # if node not in new_nodes:
        # continue
        x, y, z1, u = utm.from_latlon(float(node[3]), float(node[4]))
        x = x - x_const
        y = y - y_const
        # print node[1:3],x,y

        colour = colors.grey
        size = 5
        if node[6] == "gate":
            colour = colors.orange
            gate_name = String(x + 10, y - 2, str(node[5]), fontSize=25)
            num_hold += 1
            size = 8
            # kreslenie.add(gate_name)
        elif "runway" in node[6]:
            colour = colors.red
            num_breakaway += 1
            size = 10
        elif 'holding_point' in node[6]:
            colour = colors.yellow
            size = 10
        elif node[6] == 'crossing':
            colour = colors.green
            size = 10
        elif node[6] == 'pushback':
            colour = colors.lightblue
            size = 10
        c = Circle(x, y, size, fillColor=colour, strokeColor=colour)
        popis_zast = String(x - 10, y - 6, str(node[0]), fontSize=25)
        kreslenie.add(c)
        # kreslenie.add(popis_zast)
        # if node[-1] == 'runway':
        #     kreslenie.add(popis_zast)

    # for track_index,track in enumerate(xs):
    ##print 'xxx', track

    # x, y, z1, u = utm.from_latlon(float(track[0]), float(track[1]))
    # x = x -x_const
    # y = y -y_const
    ##print x,y

    # size = 15

    # colour = colors.red

    # c = Circle(x,y,size, fillColor = colour, strokeColor=colour)
    # gate_name=String(x+10,y-2,str(track_index),fontSize=25)
    # kreslenie.add(gate_name)
    # kreslenie.add(c)
    renderPDF.drawToFile(kreslenie, 'man_network3.pdf', '')


if __name__ == '__main__':
    # nodes, edges = gm_parser1('hkg_network_post.txt')
    nodes, edges = gm_parser1('MANC_1day_0.8_GM.txt')

    draw_man(nodes, edges)

    print('end')
