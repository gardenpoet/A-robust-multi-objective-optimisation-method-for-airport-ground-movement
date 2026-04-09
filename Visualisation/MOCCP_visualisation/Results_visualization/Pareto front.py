import os
import glob
import matplotlib.pyplot as plt
import pandas as pd
import numpy as np
import math
from matplotlib.lines import Line2D
from matplotlib import rcParams

# === CONFIGURATION ===
base_paths = r"C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\MOCCP\CCPTaxiing\Program\MOCCP-results\Results6\density1.2\Result_folders"

# Set consistent style parameters
rcParams['font.size'] = 20
rcParams['axes.labelsize'] = 22
rcParams['axes.titlesize'] = 22
rcParams['legend.fontsize'] = 16

# Define consistent markers and colors for all variants
variant_markers = {
    'amoa': 'o',
    'amoa2': 'X',
    'moccp_0.5_0.5': 's',
    'moccp_0.5_1': '^',
    'moccp_1_1': 'D',
    'moccp_1_0.5': 'v',
    'moccp_0.8_0.8': '*',
    'moccp_1_0.8': 'P',
    'moccp_0.8_1': 'H',
}

variant_colors = {
    # Light yellow shades for AMOA variants
    'amoa': '#ffe699',  # light lemon yellow
    'amoa2': '#fff2b2',  # pale cream yellow

    # Darker distinctive shades for MOCCP variants
    'moccp_0.5_0.5': '#d62728',  # dark red
    'moccp_0.5_1': '#2ca02c',  # dark green
    'moccp_1_1': '#1f77b4',  # dark blue
    'moccp_1_0.5': '#9467bd',  # dark purple
    'moccp_0.8_0.8': '#8c564b',  # dark brown
    'moccp_1_0.8': '#e377c2',  # deep pink
    'moccp_0.8_1': '#7f7f7f',  # dark gray
}

# 五种固定颜色用于不同的模拟场景
simulation_colors = [
    '#FF6B6B',  # 红色
    '#000000',  # 黑色
    '#45B7D1',  # 蓝色
    '#FECA57',  # 黄色
    '#9980FA',  # 紫色
]


def get_color_for_variant(variant):
    return variant_colors.get(variant, '#7f7f7f')


def get_marker_for_variant(variant):
    return variant_markers.get(variant, 'o')


def get_color_for_simulation(scenario_id):
    """获取五种固定颜色之一用于模拟场景"""
    return simulation_colors[scenario_id % len(simulation_colors)]


def extract_algorithm_variant(folder_name):
    folder_name = folder_name.lower()
    if 'results_amoa' in folder_name and 'results_amoa2' not in folder_name:
        return 'amoa'
    elif 'results_amoa2' in folder_name:
        return 'amoa2'
    elif 'results_moccp' in folder_name:
        parts = folder_name.split('_')
        return f"moccp_{parts[2]}_{parts[3]}"
    return 'unknown'


def compute_pareto_front(df, x_col, y_col):
    points = df[[x_col, y_col]].values
    pareto = []
    for i, point in enumerate(points):
        dominated = False
        for j, other in enumerate(points):
            if all(other <= point) and any(other < point):
                dominated = True
                break
        if not dominated:
            pareto.append(tuple(point))
    pareto = sorted(pareto)
    return np.array(pareto)


def process_results_folder(folder_path):
    raw_data = []
    mean_data = []
    variant = extract_algorithm_variant(os.path.basename(folder_path))

    sub_folders = [d for d in os.listdir(folder_path)
                   if os.path.isdir(os.path.join(folder_path, d))]

    for sub_folder in sub_folders:
        summary_files = glob.glob(os.path.join(folder_path, sub_folder, '*SimulatorSummary.txt'))

        for file_path in summary_files:
            try:
                header = """rpt, seed, membershipUncertainty, thisSimtotalTaxiTimeMeasured, thisSimtotalFuelCost, thisSimTotalVariationOnRoutedTime, thisSimTotalVariationOnMinimumTime, thisSimTotalVariationOnRoutedTimeAdjustedForSpeed, thisSimTotalVariationOnUnimpededTime, thisSimTotalDelayOverRoutedTime, thisSimTotalDelayOverMinimumTime, thisSimTotalDelayOverRoutedTimeAdjustedForSpeed, thisSimTotalDelayOverUnimpededTime, thisSimTotalSpeedupOverRoutedTime, thisSimTotalSpeedupOverMinimumTime, thisSimTotalSpeedupOverRoutedTimeAdjustedForSpeed, thisSimTotalSpeedupOverUnimpededTime, thisCountDelayedOverRouted, thisCountDelayOverRoutedMorethan10s, thisCountDelayedOverRoutedAdjustedForSpeed, thisCountDelayOverRoutedMorethan10sAdjustedForSpeed, thisCountDelayedOverUnimpeded, thisCountDelayOverUnimpededMorethan10s, thisCountSpedupOverRouted, thisCountSpedupOverRoutedAdjustedForSpeed, thisCountSpedupOverUnimpeded, thisCountACNotStarting, thisCountACNotCompleting, thisSimNumWaits, thisCountDelayOverUnimpededMorethan30s, thisCountDelayOverMinMorethan30s, thisCountDelayOverRoutedMorethan30s, outputPrefix"""
                columns = [col.strip() for col in header.split(',')]

                df = pd.read_csv(file_path, sep='\t', header=None, names=columns)
                df = df.drop(index=0)

                if not df.empty:
                    df['file_path'] = file_path
                    df['sub_folder'] = sub_folder
                    df['algorithm_variant'] = variant

                    df['thisSimtotalTaxiTimeMeasured'] = df['thisSimtotalTaxiTimeMeasured'].astype(
                        float) / 1000000.0
                    df['thisSimtotalFuelCost'] = df['thisSimtotalFuelCost'].astype(float) / 1000.0

                    raw_data.append(df[['thisSimtotalTaxiTimeMeasured', 'thisSimtotalFuelCost',
                                        'file_path', 'sub_folder', 'algorithm_variant']])

                    mean_data.append(pd.DataFrame([{
                        'mean_taxi_time': df['thisSimtotalTaxiTimeMeasured'].astype(float).mean(),
                        'mean_fuel_cost': df['thisSimtotalFuelCost'].astype(float).mean(),
                        'file_path': file_path,
                        'sub_folder': sub_folder,
                        'algorithm_variant': variant
                    }]))
            except Exception as e:
                print(f"Error processing {file_path}: {str(e)}")

    return (
        pd.concat(raw_data, ignore_index=True) if raw_data else pd.DataFrame(),
        pd.concat(mean_data, ignore_index=True) if mean_data else pd.DataFrame()
    )


def summarize_pareto_contributions(raw_df):
    stats = []
    num_scenarios = int(raw_df['scenario_id'].max()) + 1

    for sid in range(num_scenarios):
        scenario_df = raw_df[raw_df['scenario_id'] == sid]
        if scenario_df.empty:
            continue

        pareto_points = compute_pareto_front(scenario_df, 'thisSimtotalTaxiTimeMeasured', 'thisSimtotalFuelCost')

        seen = set()
        for x, y in pareto_points:
            match = scenario_df[
                (np.isclose(scenario_df['thisSimtotalTaxiTimeMeasured'], x)) &
                (np.isclose(scenario_df['thisSimtotalFuelCost'], y))
                ]
            for _, row in match.iterrows():
                key = (sid, row['algorithm_variant'], x, y)
                if key not in seen:
                    seen.add(key)
                    stats.append({
                        'scenario_id': sid,
                        'algorithm_variant': row['algorithm_variant']
                    })

    df_stats = pd.DataFrame(stats)
    per_scenario_summary = df_stats.value_counts(['scenario_id', 'algorithm_variant']).reset_index(name='pareto_count')
    total_summary = df_stats['algorithm_variant'].value_counts().reset_index()
    total_summary.columns = ['algorithm_variant', 'total_pareto_points']
    return per_scenario_summary, total_summary


def plot_pareto_fronts(combined_raw, output_folder):
    plt.figure(figsize=(14, 8))
    max_scenarios = 5
    min_pareto_points = 5
    all_variants = combined_raw['algorithm_variant'].unique()
    plotted_variants = {variant: False for variant in all_variants}
    scenario_data = []

    for scenario_id, group in combined_raw.groupby('scenario_id'):
        pareto_points = compute_pareto_front(group, 'thisSimtotalTaxiTimeMeasured', 'thisSimtotalFuelCost')
        if len(pareto_points) >= min_pareto_points:
            scenario_data.append((scenario_id, group, pareto_points, len(pareto_points)))

    scenario_data.sort(key=lambda x: x[3], reverse=True)
    drawn_x = []
    drawn_y = []

    # 创建算法图例句柄
    algorithm_handles = []

    i = 0

    for scenario_id, group, pareto_points, _ in scenario_data[:max_scenarios]:
        # 获取模拟场景的颜色（5个simulation用5种不同颜色）
        scenario_color = simulation_colors[i]
        i += 1

        # 绘制个体点
        for x, y in pareto_points:
            matches = group[
                (np.isclose(group['thisSimtotalTaxiTimeMeasured'], x)) &
                (np.isclose(group['thisSimtotalFuelCost'], y))
                ]
            for _, row in matches.iterrows():
                variant = row['algorithm_variant']
                plt.scatter(
                    x, y,
                    label=variant if not plotted_variants[variant] else "",
                    marker=get_marker_for_variant(variant),
                    color=get_color_for_variant(variant),
                    s=100,
                    clip_on=False,
                    alpha=0.6,
                    edgecolors='k'
                )
                plotted_variants[variant] = True
                drawn_x.append(x)
                drawn_y.append(y)

            # 绘制帕累托前沿线（不显示在图例中）
        if len(pareto_points) > 1:
            plt.plot(pareto_points[:, 0], pareto_points[:, 1],
                     color=scenario_color,
                     alpha=0.7,
                     linewidth=2,
                     linestyle='--')

    if drawn_x and drawn_y:
        min_x = min(drawn_x)
        max_x = max(drawn_x)
        min_y = min(drawn_y)
        max_y = max(drawn_y)

    def nice_step(raw_step):
        exponent = math.floor(math.log10(raw_step))
        base = 10 ** exponent
        for multiplier in [1, 2, 5, 10]:
            step = base * multiplier
            if step >= raw_step:
                return step
        return base * 10

    def get_integer_ticks(min_val, max_val):
        if min_val == max_val:
            min_val -= 1
            max_val += 1

        raw_span = max_val - min_val
        raw_step = raw_span / 5
        step = nice_step(raw_step)

        start = math.floor(min_val / 10) * 10
        end = math.ceil(max_val / step) * step

        ticks = np.arange(start, end + step, step)
        return ticks.astype(int)

    x_ticks = get_integer_ticks(min_x, max_x)
    y_ticks = get_integer_ticks(min_y, max_y)

    plt.xlim(x_ticks[0], x_ticks[-1])
    plt.ylim(y_ticks[0], y_ticks[-1])
    plt.xticks(x_ticks)
    plt.yticks(y_ticks)
    plt.tick_params(direction='in')

    plt.xlabel('Taxiing Time (x1000s)')
    plt.ylabel('Fuel Consumption (kg)')
    plt.tick_params(axis='both', which='major', labelsize=20)

    # 创建算法图例句柄
    for variant in all_variants:
        algorithm_handles.append(plt.Line2D([0], [0],
                                            marker=get_marker_for_variant(variant),
                                            color='w',
                                            label=variant,
                                            markerfacecolor=get_color_for_variant(variant),
                                            markersize=14,
                                            markeredgecolor='k'))

    # 只显示算法图例，放在画框外右上方
    legend = plt.legend(handles=algorithm_handles,
                        loc='upper left',
                        bbox_to_anchor=(1.05, 1.0),
                        title='Algorithms',
                        frameon=True,
                        fancybox=True,
                        shadow=True)

    # 调整布局以确保图例不被裁剪
    plt.tight_layout(rect=[0, 0, 0.85, 1])  # 右侧留出15%空间给图例

    plt.savefig(os.path.join(output_folder, 'pareto_fronts_colored.png'),
                dpi=300,
                bbox_inches='tight',
                bbox_extra_artists=[legend])


def plot_pie_chart(pareto_totals, output_folder):
    plt.figure(figsize=(10, 6))
    pareto_totals = pareto_totals.sort_values('total_pareto_points', ascending=False)

    colors = [get_color_for_variant(v) for v in pareto_totals['algorithm_variant']]

    wedges, texts = plt.pie(
        pareto_totals['total_pareto_points'],
        colors=colors,
        startangle=90,
        wedgeprops={'linewidth': 1, 'edgecolor': 'white'},
        textprops={'color': 'white', 'fontweight': 'bold'}
    )

    for i, wedge in enumerate(wedges):
        angle = (wedge.theta2 - wedge.theta1) / 2. + wedge.theta1
        x = wedge.r * 0.7 * np.cos(np.deg2rad(angle))
        y = wedge.r * 0.7 * np.sin(np.deg2rad(angle))
        count = pareto_totals.iloc[i]['total_pareto_points']

        if wedge.theta2 - wedge.theta1 > 10:
            plt.text(x, y, str(count),
                     ha='center', va='center',
                     color='black', fontweight='bold')

    # plt.tight_layout()
    plt.savefig(os.path.join(output_folder, 'pareto_contribution_piechart.png'), dpi=300)


def main(base_path):
    output_folder = os.path.join(base_path, "Visualizations")
    os.makedirs(output_folder, exist_ok=True)
    algorithm_folders = [f for f in os.listdir(base_path)
                         if os.path.isdir(os.path.join(base_path, f)) and f.lower().startswith('results')]

    if not algorithm_folders:
        print("No algorithm folders found!")
        return

    all_raw, all_mean = [], []
    for folder in algorithm_folders:
        folder_path = os.path.join(base_path, folder)
        print(f"Processing {folder}...")
        raw_df, mean_df = process_results_folder(folder_path)
        if not raw_df.empty:
            all_raw.append(raw_df)
        if not mean_df.empty:
            all_mean.append(mean_df)

    if not all_mean:
        print("No valid data found.")
        return

    combined_raw = pd.concat(all_raw, ignore_index=True)
    combined_mean = pd.concat(all_mean, ignore_index=True)
    combined_raw['scenario_id'] = combined_raw.groupby(['file_path']).cumcount()

    # Process and plot data
    plot_pareto_fronts(combined_raw, output_folder)

    pareto_summary, pareto_totals = summarize_pareto_contributions(combined_raw)
    pareto_summary.to_csv(os.path.join(output_folder, 'pareto_contributions_per_scenario.csv'), index=False)
    pareto_totals.to_csv(os.path.join(output_folder, 'pareto_contributions_total.csv'), index=False)

    plot_pie_chart(pareto_totals, output_folder)

    print(f"Results and plots saved to {output_folder}")


if __name__ == "__main__":
    for name in os.listdir(base_paths):
        full_path = os.path.join(base_paths, name)
        if os.path.isdir(full_path):
            main(full_path)