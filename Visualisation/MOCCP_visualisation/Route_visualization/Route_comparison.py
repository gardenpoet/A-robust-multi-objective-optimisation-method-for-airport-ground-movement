import os
from reportlab.graphics.shapes import Drawing, Line, Circle, String
from reportlab.graphics import renderPDF
from reportlab.lib import colors
import utm
import math


# --------- GM PARSER ---------
def gm_parser1(gmfile):
    with open(gmfile, "r") as file:
        lines = file.readlines()
    nodes, edges = [], []
    nodes_started, edges_started = False, False
    for line in lines:
        if '%SECTION%1%;Nodes;' in line:
            nodes_started = True
            continue
        if '%SECTION%1%;Edges;' in line:
            nodes_started, edges_started = False, True
            continue
        if '%' in line or not line.strip():
            continue
        tokens = line.strip().split(';')
        if nodes_started:
            nodes.append(tokens[1:-1])
        elif edges_started:
            edges.append(tokens[1:-1])
    return nodes, edges


# --------- ROUTE PARSER ---------
def parse_best_routes(file_path):
    with open(file_path, 'r') as f:
        return [[int(e) for e in line.strip().split(',') if e.strip()] for line in f]


# --------- ROUTE LENGTH CALCULATOR ---------
def compute_route_length(route, edge_dict, node_dict):
    """Compute total length of a route using UTM coordinates."""
    total = 0.0
    for eid in route:
        edge = edge_dict.get(str(eid))
        if not edge or edge[1] not in node_dict or edge[2] not in node_dict:
            continue
        n1, n2 = node_dict[edge[1]], node_dict[edge[2]]
        x1, y1, *_ = utm.from_latlon(float(n1[3]), float(n1[4]))
        x2, y2, *_ = utm.from_latlon(float(n2[3]), float(n2[4]))
        dist = ((x2 - x1) ** 2 + (y2 - y1) ** 2) ** 0.5
        total += dist
    return total


# --------- DRAW FUNCTION ---------
def draw_routes(nodes, edges, routes_with_labels, filename="out.pdf", show_legend=True):
    xnodes = {n[0]: n for n in nodes}
    runways = [('183', '112'), ('147', '145')]
    edge_dict = {e[0]: e for e in edges}
    x_const, y_const = 547000, 5910000
    drawing = Drawing(2500, 3800)

    # Draw runways
    for index, runway in enumerate(runways):
        node1 = xnodes[runway[0]]
        node2 = xnodes[runway[1]]

        x1, y1, z1, u = utm.from_latlon(float(node1[3]), float(node1[4]))
        x2, y2, z2, u = utm.from_latlon(float(node2[3]), float(node2[4]))
        colour = colors.darkgrey
        edge_line = Line(x1 - x_const, y1 - y_const, x2 - x_const, y2 - y_const, strokeColor=colour, strokeWidth=40)
        drawing.add(edge_line)

    # Draw base edges (airport infrastructure)
    for edge in edges:
        if 'runway' in edge[5]:
            continue
        node1 = xnodes[edge[1]]
        node2 = xnodes[edge[2]]
        x1, y1, z1, u = utm.from_latlon(float(node1[3]), float(node1[4]))
        x2, y2, z2, u = utm.from_latlon(float(node2[3]), float(node2[4]))
        stroke = 3
        c = colors.black
        x1 = x1 - x_const
        y1 = y1 - y_const
        x2 = x2 - x_const
        y2 = y2 - y_const
        edge_line = Line(x1, y1, x2, y2, strokeColor=c, strokeWidth=stroke)
        drawing.add(edge_line)

    # Draw nodes
    for node in xnodes.values():
        if node[0] in {"119", "147", "191", "210", "92", "211", "145"}:
            continue
        x, y, z1, u = utm.from_latlon(float(node[3]), float(node[4]))
        x = x - x_const
        y = y - y_const

        colour = colors.grey
        size = 5
        if node[6] == "gate":
            colour = colors.orange
            size = 8
        elif "runway" in node[6]:
            colour = colors.red
            size = 10
        c = Circle(x, y, size, fillColor=colour, strokeColor=colour)
        drawing.add(c)

    # Define different line styles for different algorithms
    # 黄色和紫色使用实线
    style_definitions = [
        # AMOA - 红色实线
        (colors.red, 5, None, "red solid"),
        # AMOA2 - 蓝色虚线
        (colors.blue, 4, [10, 5], "blue dashed"),
        # MOCCP_0.8_0.8 - 绿色点线
        (colors.green, 4, [2, 5], "green dotted"),
        # MOCCP_1_0.8 - 橙色实线（改为实线）
        (colors.orange, 4, None, "orange solid"),
        # MOCCP_1_0.5 - 紫色实线（改为实线）
        (colors.purple, 4, None, "purple solid"),
    ]

    # 定义偏移量映射
    offset_multipliers = {
        "AMOA": 0,
        "AMOA2": 2,
        "MOCCP_0.8_0.8": 4,
        "MOCCP_1_0.8": 6,
        "MOCCP_1_0.5": 8
    }

    # Draw routes with different styles
    for idx, (label, route) in enumerate(routes_with_labels):
        # 提取算法名称（去掉长度信息）
        algo_name = label.split(" (")[0]

        # 获取样式索引
        if idx < len(style_definitions):
            color, stroke_width, dash_pattern, _ = style_definitions[idx]
        else:
            # 默认样式
            default_colors = [colors.brown, colors.magenta, colors.darkgreen, colors.navy, colors.cyan]
            color = default_colors[idx % len(default_colors)]
            stroke_width = 3
            dash_pattern = None  # 默认实线

        # 获取偏移量
        if algo_name in offset_multipliers:
            offset_multiplier = offset_multipliers[algo_name]
        else:
            offset_multiplier = idx * 2

        # 绘制每条边
        for eid in route:
            edge = edge_dict.get(str(eid))
            if not edge or edge[1] not in xnodes or edge[2] not in xnodes:
                continue
            n1, n2 = xnodes[edge[1]], xnodes[edge[2]]
            x1, y1, *_ = utm.from_latlon(float(n1[3]), float(n1[4]))
            x2, y2, *_ = utm.from_latlon(float(n2[3]), float(n2[4]))

            # 计算方向向量和法线
            dx, dy = x2 - x1, y2 - y1
            length = math.hypot(dx, dy)
            if length == 0:
                continue

            # 单位法向量
            nx, ny = -dy / length, dx / length

            # 偏移量
            offset = offset_multiplier * 3.0
            ox, oy = nx * offset, ny * offset

            # 创建具有特定样式的线条
            line = Line(x1 - x_const + ox, y1 - y_const + oy,
                        x2 - x_const + ox, y2 - y_const + oy,
                        strokeColor=color,
                        strokeWidth=stroke_width,
                        strokeOpacity=0.9)

            # 如果指定了虚线模式，则应用
            if dash_pattern:
                line.strokeDashArray = dash_pattern

            drawing.add(line)

    # 添加图例（包含线条样式示例）
    if show_legend:
        legend_x = 1600
        legend_y = 1400  # 原始位置
        line_sample_length = 60  # 线条示例长度

        # 绘制图例标题
        # drawing.add(String(legend_x, legend_y, "Algorithm Routes:",
        #                    fontSize=24, fillColor=colors.black, fontName="Helvetica-Bold"))
        legend_y -= 40

        for idx, (label, _) in enumerate(routes_with_labels):
            # 获取样式
            if idx < len(style_definitions):
                color, stroke_width, dash_pattern, _ = style_definitions[idx]
            else:
                default_colors = [colors.brown, colors.magenta, colors.darkgreen, colors.navy, colors.cyan]
                color = default_colors[idx % len(default_colors)]
                stroke_width = 3
                dash_pattern = None

            # 绘制线条样式示例
            sample_line = Line(legend_x, legend_y - 10,
                               legend_x + line_sample_length, legend_y - 10,
                               strokeColor=color,
                               strokeWidth=stroke_width,
                               strokeOpacity=0.9)
            if dash_pattern:
                sample_line.strokeDashArray = dash_pattern
            drawing.add(sample_line)

            # 绘制图例标签文本
            drawing.add(String(legend_x + line_sample_length + 15, legend_y - 15,
                               label, fontSize=24, fillColor=color))

            # 移动到下一个图例项位置
            legend_y -= 40

    renderPDF.drawToFile(drawing, filename)
    print(f"✅ Saved: {filename}")


# --------- COMPARISON FUNCTION ---------
def compare_algorithms_for_aircraft(base_path, gm_file, folder_list, labels, aircraft_id, job_index, output_pdf):
    nodes, edges = gm_parser1(gm_file)
    xnodes = {n[0]: n for n in nodes}
    edge_dict = {e[0]: e for e in edges}
    routes_with_labels = []

    for idx, folder in enumerate(folder_list):
        base_label = labels[idx] if labels else folder
        job_path = os.path.join(base_path, folder, f"job_{job_index}")
        route_file = os.path.join(job_path, "best_route_record.txt")

        if not os.path.exists(route_file):
            print(f"⚠️ Route file not found: {route_file}")
            continue

        all_routes = parse_best_routes(route_file)
        if aircraft_id >= len(all_routes):
            print(f"⚠️ Aircraft ID {aircraft_id} out of range in {route_file}")
            continue

        route = all_routes[aircraft_id]
        length = compute_route_length(route, edge_dict, xnodes)
        label = f"{base_label} ({length:.1f}m)"
        routes_with_labels.append((label, route))

    draw_routes(nodes, edges, routes_with_labels, filename=output_pdf, show_legend=True)


# --------- EXAMPLE USAGE ---------
if __name__ == "__main__":
    base_path = r"C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\MOCCP\CCPTaxiing\Program\MOCCP-results\Results6\density1.0\Result_folders\Result_1_0.3"
    gm_file = r"MANC_1day_0.8_GM.txt"

    folder_list = ["results_amoa", "results_amoa2", "results_moccp_1_0.8", "results_moccp_1_0.5",
                   "results_moccp_0.8_0.8"]
    labels = ["AMOA", "AMOA2", "MOCCP_1_0.8", "MOCCP_1_0.5", "MOCCP_0.8_0.8"]
    aircraft_id = 478
    job_index = 6

    output_pdf = os.path.join(base_path, f"aircraft_{aircraft_id}_job_{job_index}_comparison4.pdf")

    compare_algorithms_for_aircraft(base_path, gm_file, folder_list, labels, aircraft_id, job_index, output_pdf)