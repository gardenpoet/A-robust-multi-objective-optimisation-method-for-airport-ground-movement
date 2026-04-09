import os
import glob
import pandas as pd
import matplotlib.pyplot as plt
import seaborn as sns
from collections import defaultdict
from matplotlib.ticker import ScalarFormatter

# === CONFIGURATION ===
base_paths = r"C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\MOCCP\CCPTaxiing\Program\MOCCP-results\Results6\density1.0\Result_folders"


def extract_algorithm_variant(folder_name):
    folder_name = folder_name.lower()
    if 'results_amoa' in folder_name and 'results_amoa2'  not in folder_name:
        return 'amoa'
    elif 'results_amoa2' in folder_name:
        return 'amoa2'
    elif 'results_moccp' in folder_name:
        parts = folder_name.split('_')
        return f"moccp_{parts[2]}_{parts[3]}"
    return 'unknown'


def extract_traffic_and_uncertainty(folder_name):
    """Extract traffic density and uncertainty level from folder name (e.g., Results_1_0.1 -> (1, 0.1))"""
    parts = folder_name.split('_')
    if len(parts) >= 3:
        try:
            traffic = float(parts[1])
            uncertainty = float(parts[2])
            return traffic, uncertainty
        except ValueError:
            return None, None
    return None, None


def parse_scheduling_results(file_path):
    """Helper function to parse SchedulingResults.txt"""
    results = {}
    try:
        with open(file_path, 'r') as f:
            for line in f:
                if 'Total routed taxi time' in line:
                    parts = line.split('\t')
                    if len(parts) > 1:
                        value = parts[-1].strip()
                        # Handle scientific notation (e.g., 1.17964851E8)
                        if 'E' in value or 'e' in value:
                            results['routed_taxi_time'] = float(value)
                        else:
                            # Try to convert directly if not scientific notation
                            results['routed_taxi_time'] = float(value)
                elif 'Total fuel consumption' in line:
                    parts = line.split('\t')
                    if len(parts) > 1:
                        value = parts[-1].strip()
                        if 'E' in value or 'e' in value:
                            results['routed_fuel_cost'] = float(value)
                        else:
                            results['routed_fuel_cost'] = float(value)
    except Exception as e:
        print(f"Error parsing {file_path}: {str(e)}")
    return results


def process_results_folder(folder_path, traffic, uncertainty):
    raw_data = []
    folder_name = os.path.basename(folder_path)
    variant = extract_algorithm_variant(folder_name)

    sub_folders = [d for d in os.listdir(folder_path)
                   if os.path.isdir(os.path.join(folder_path, d))]

    for sub_folder in sub_folders:
        # if sub_folder != 'job_11':
        #     continue
        summary_files = glob.glob(os.path.join(folder_path, sub_folder, '*SimulatorSummary.txt'))
        scheduling_files = glob.glob(os.path.join(folder_path, sub_folder, '*SchedulingResults.txt'))

        for sim_file, sched_file in zip(summary_files, scheduling_files):
            try:
                # Process SimulatorSummary.txt with proper delimiter handling
                with open(sim_file, 'r') as f:
                    # Read header and first data line separately
                    header_line = f.readline().strip()
                    first_data_line = f.readline().strip()

                    # Check if tab-delimited
                    if '\t' in first_data_line:
                        sep = '\t'
                    elif ',' in first_data_line:
                        sep = ','
                    else:
                        sep = None  # Try automatic detection

                    # Rewind file
                    f.seek(0)

                    # Read with proper separator
                    df_sim = pd.read_csv(f, sep=sep, header=None,
                                         names=[col.strip() for col in header_line.split(',')],
                                         skiprows=1, engine='python')

                # Process SchedulingResults.txt
                sched_data = {}
                with open(sched_file, 'r') as f:
                    for line in f:
                        if 'Total routed taxi time' in line:
                            parts = line.replace('\t', ' ').split()
                            try:
                                sched_data['routed_taxi_time'] = float(parts[-1])
                            except (ValueError, IndexError):
                                print(f"Could not parse taxi time from: {line.strip()}")
                        elif 'Total fuel consumption' in line:
                            parts = line.split('consumption')
                            try:
                                sched_data['routed_fuel_cost'] = float(parts[-1])
                            except (ValueError, IndexError):
                                print(f"Could not parse fuel cost from: {line.strip()}")

                if not df_sim.empty and 'routed_taxi_time' in sched_data and 'routed_fuel_cost' in sched_data:
                    # Convert numeric columns
                    numeric_cols = [
                        'thisSimTotalDelayOverUnimpededTime',
                        'thisSimNumWaits',
                        'thisCountDelayedOverUnimpeded',
                        'thisCountDelayOverUnimpededMorethan30s',
                        'thisSimtotalTaxiTimeMeasured',
                        'thisSimtotalFuelCost'
                    ]
                    for col in numeric_cols:
                        df_sim[col] = pd.to_numeric(df_sim[col], errors='coerce')

                    df_sim['thisSimtotalTaxiTimeMeasured'] /= 1000  # ms → s
                    sched_data['routed_taxi_time'] /= 1000  # ms → s

                    df_sim['thisSimtotalFuelCost'] /= 1000  # g → kg
                    sched_data['routed_fuel_cost'] /= 1000  # g → kg

                    df_sim['thisSimTotalDelayOverUnimpededTime'] /= 1000  # ms → s

                    # Calculate economic costs
                    p1, p2 = 0.469, 0.71

                    df_sim['simulator_economic_cost'] = (
                            df_sim['thisSimtotalTaxiTimeMeasured'] * p1 +
                            df_sim['thisSimtotalFuelCost'] * p2
                    )

                    df_sim['routed_economic_cost'] = (
                            sched_data['routed_taxi_time'] * p1 +
                            sched_data['routed_fuel_cost'] * p2
                    )

                    df_sim['economic_cost_difference'] = (
                            df_sim['simulator_economic_cost'] -
                            df_sim['routed_economic_cost']
                    )

                    df_sim = df_sim[df_sim['thisSimNumWaits'] >= 0]

                    df_sim['algorithm'] = variant
                    df_sim['traffic_density'] = traffic
                    df_sim['uncertainty'] = uncertainty

                    raw_data.append(df_sim[['algorithm', 'traffic_density', 'uncertainty', 'thisSimtotalTaxiTimeMeasured', 'thisSimtotalFuelCost',
                                            'thisSimTotalDelayOverUnimpededTime',
                                            'thisSimNumWaits',
                                            'thisCountDelayedOverUnimpeded',
                                            'thisCountDelayOverUnimpededMorethan30s',
                                            'simulator_economic_cost',
                                            'routed_economic_cost',
                                            'economic_cost_difference']])
            except Exception as e:
                print(f"Error processing files {sim_file} and {sched_file}: {str(e)}")
                continue

    return pd.concat(raw_data, ignore_index=True) if raw_data else pd.DataFrame()


def plot_combined_results(df, output_folder, traffic_density):
    os.makedirs(output_folder, exist_ok=True)

    # Set style with grey background
    # Set style with available options
    available_styles = plt.style.available
    if 'seaborn' in available_styles:
        plt.style.use('seaborn')
    elif 'ggplot' in available_styles:
        plt.style.use('ggplot')
    else:
        plt.style.use('default')

    # Custom colors
    bg_color = 'white'  # white background
    plot_color = 'white'  # white for plot area
    text_color = '#333333'  # Dark grey for text
    border_color = '#999999'  # Grey for borders

    # bg_color = '#333333'  # Dark grey background
    # plot_color = '#333333'  # Dark grey for plot area
    # text_color = 'white'  # white for text
    # border_color = 'white'  # white for borders

    # Create a custom order for uncertainty levels
    uncertainty_order = sorted(df['uncertainty'].unique())

    # Create a custom palette for algorithms
    algorithms = sorted(df['algorithm'].unique())
    palette = sns.color_palette("husl", len(algorithms))

    if df.empty:
        print("DataFrame is empty. Skipping plot.")
        return
    if 'uncertainty' not in df.columns:
        print("Required columns are missing from DataFrame.")
        return

    # Common plot parameters
    plt_params = {
        'figure.facecolor': bg_color,
        'axes.facecolor': plot_color,
        'axes.edgecolor': border_color,
        'axes.labelcolor': text_color,
        'xtick.color': text_color,
        'ytick.color': text_color,
        'text.color': text_color,
        'font.size': 12,
        'axes.titlesize': 14,
        'axes.labelsize': 12,
        'grid.color': 'white'
    }

    plt.rcParams.update(plt_params)

    # Function to create enhanced boxplots
    def create_boxplot(data, x, y, hue, title, ylabel, filename):
        plt.figure(figsize=(14, 11), facecolor=bg_color)

        ax = sns.boxplot(
            x=x, y=y, hue=hue, data=data,
            order=uncertainty_order, palette=palette,
            linewidth=1.5, fliersize=4,
            boxprops=dict(alpha=0.9, edgecolor=text_color),
            whiskerprops=dict(color=text_color, linewidth=1.5),
            capprops=dict(color=text_color, linewidth=1.5),
            medianprops=dict(color='black', linewidth=2.5),
            flierprops=dict(marker='o', markersize=4,
                            markerfacecolor='#636363', markeredgecolor='none')
        )

        # Set background color of the plotting area (axes)
        ax.set_facecolor('#d9d9d9')  # light grey background

        # Enable gridlines in both directions
        ax.grid(True, which='major', axis='both', color='white', linewidth=2.0)

        # Set labels with bold text
        ax.set_xlabel(x.capitalize().replace('_', ' '),
                      fontsize=26, fontweight='bold',
                      color=text_color, labelpad=15)
        ax.set_ylabel(ylabel, fontsize=26, fontweight='bold',
                      color=text_color, labelpad=15)
        formatter = ScalarFormatter()
        formatter.set_scientific(True)
        formatter.set_powerlimits((0, 0))
        ax.yaxis.set_major_formatter(formatter)

        # Bold tick labels and increase size
        ax.tick_params(axis='both', which='major',
                       labelsize=24, width=1.5, length=6)
        for tick_label in ax.get_xticklabels() + ax.get_yticklabels():
            tick_label.set_fontweight('bold')

        plt.tick_params(direction='in')

        # Bold offset text on y-axis if present
        ax.yaxis.get_offset_text().set_fontsize(24)
        ax.yaxis.get_offset_text().set_fontweight('bold')

        # Customize legend
        if ax.get_legend():
            legend = ax.get_legend()
            legend.set_bbox_to_anchor((0.26, 0.98))  # Position top-left
            legend.get_frame().set_facecolor('white')
            # legend.get_frame().set_facecolor('black')
            legend.get_frame().set_alpha(0.6)
            legend.get_frame().set_edgecolor(border_color)
            legend.set_title(None)
            for text in legend.get_texts():
                text.set_color(text_color)
                text.set_fontsize(22)
                text.set_fontweight('bold')

        # ax.get_legend().remove()  # If you prefer to remove it completely

        # Set visible spines
        for spine in ax.spines.values():
            spine.set_edgecolor(border_color)
            spine.set_linewidth(1.5)

        plt.tight_layout()
        plt.show()
        # plt.savefig(
        #     os.path.join(output_folder, filename),
        #     dpi=300,
        #     bbox_inches='tight',
        #     facecolor=bg_color
        # )
        plt.close()

    # create_boxplot(
    #     df, 'uncertainty', 'thisSimTotalDelayOverUnimpededTime', 'algorithm',
    #     f"Total Delay Over Unimpeded Time\nTraffic Density: {traffic_density}",
    #     'Total Delay times (s)',
    #     f'traffic_{traffic_density}_total_delay.png'
    # )
    #
    # create_boxplot(
    #     df, 'uncertainty', 'thisSimNumWaits', 'algorithm',
    #     f"Number of Waits\nTraffic Density: {traffic_density}",
    #     'Number of aircraft stops',
    #     f'traffic_{traffic_density}_num_waits_1_0.png'
    # )
    #
    # create_boxplot(
    #     df, 'uncertainty', 'thisCountDelayOverUnimpededMorethan30s', 'algorithm',
    #     f"Count of Aircraft Delayed >30s\nTraffic Density: {traffic_density}",
    #     'Number of delayed aircraft',
    #     f'traffic_{traffic_density}_delayed_30s_count_1_0.png'
    # )
    #
    # create_boxplot(
    #     df, 'uncertainty', 'simulator_economic_cost', 'algorithm',
    #     f"Economic Cost (Time×0.469 + Fuel×0.71)\nTraffic Density: {traffic_density}",
    #     'Economic Cost',
    #     f'traffic_{traffic_density}_economic_cost.png'
    # )

    create_boxplot(
        df, 'uncertainty', 'thisSimtotalTaxiTimeMeasured', 'algorithm',
        f"Total Taxiing Time\nTraffic Density: {traffic_density}",
        'Taxiing Time (s)',
        f'traffic_{traffic_density}_taxiing_time.png'
    )

    create_boxplot(
        df, 'uncertainty', 'thisSimtotalFuelCost', 'algorithm',
        f"Total Fuel Consumption\nTraffic Density: {traffic_density}",
        'Fuel Consumption (kg)',
        f'traffic_{traffic_density}_fuel_consumption.png'
    )



def main():
    experiment_path = base_paths
    # Group folders by traffic density (Result_1_0.1, Result_1_0.2 -> group by "1")
    traffic_groups = defaultdict(list)
    for result_folder in os.listdir(experiment_path):
        if not result_folder.startswith('Result_'):
            continue

        traffic, uncertainty = extract_traffic_and_uncertainty(result_folder)
        if traffic is not None:
            traffic_groups[traffic].append(os.path.join(experiment_path, result_folder))

    # Process each traffic density group
    for traffic, folders in traffic_groups.items():
        print(f"\nProcessing traffic density: {traffic}")
        print(f"Found {len(folders)} uncertainty folders")

        # Combine data from all uncertainty folders for this traffic density
        combined_data = []
        for folder in folders:
            traffic, uncertainty = extract_traffic_and_uncertainty(os.path.basename(folder))
            if uncertainty == 0.5:
                continue
            for folder_ in os.listdir(folder):
                if not folder_.startswith('results_'):
                    continue
                folder_path = os.path.join(folder, folder_)
                print(f"Processing folder: {os.path.basename(folder_path)}")
                df = process_results_folder(folder_path, traffic, uncertainty)
                if not df.empty:
                    combined_data.append(df)

        if combined_data:
            combined_df = pd.concat(combined_data, ignore_index=True)
            output_folder = os.path.join(experiment_path, "Combined_Results", f"Traffic_{traffic}")
            plot_combined_results(combined_df, output_folder, traffic)
        else:
            print("No valid data found for this traffic density")


if __name__ == "__main__":
    main()