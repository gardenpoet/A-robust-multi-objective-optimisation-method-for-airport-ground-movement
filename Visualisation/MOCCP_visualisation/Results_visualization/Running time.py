import os
import glob
import pandas as pd
import matplotlib.pyplot as plt
import seaborn as sns
from collections import defaultdict

# === CONFIGURATION ===
base_paths = r"C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\MOCCP\CCPTaxiing\Program\MOCCP-results\Results6\density1.0\Result_folders"


def extract_algorithm_variant(folder_name):
    folder_name = folder_name.lower()
    if 'results_amoa' in folder_name and 'results_amoa2' not in folder_name:
        return 'AMOA'
    elif 'results_amoa2' in folder_name:
        return 'AMOA2'
    elif 'results_moccp' in folder_name:
        parts = folder_name.split('_')
        return f"MOCCP_{parts[2]}_{parts[3]}".upper()
    return 'unknown'


def extract_traffic_and_uncertainty(folder_name):
    parts = folder_name.split('_')
    if len(parts) >= 3:
        try:
            traffic = float(parts[1])
            uncertainty = float(parts[2])
            return traffic, uncertainty
        except ValueError:
            return None, None
    return None, None


def process_results_folder(folder_path, traffic, uncertainty):
    raw_data = []
    folder_name = os.path.basename(folder_path)
    variant = extract_algorithm_variant(folder_name)

    sub_folders = [d for d in os.listdir(folder_path)
                   if os.path.isdir(os.path.join(folder_path, d))]

    for sub_folder in sub_folders:
        summary_files = glob.glob(os.path.join(folder_path, sub_folder, '*SimulatorSummary.txt'))
        scheduling_files = glob.glob(os.path.join(folder_path, sub_folder, '*SchedulingResults.txt'))

        for sim_file, sched_file in zip(summary_files, scheduling_files):
            try:
                with open(sim_file, 'r') as f:
                    header_line = f.readline().strip()
                    first_data_line = f.readline().strip()

                    if '\t' in first_data_line:
                        sep = '\t'
                    elif ',' in first_data_line:
                        sep = ','
                    else:
                        sep = None

                    f.seek(0)

                    df_sim = pd.read_csv(f, sep=sep, header=None,
                                         names=[col.strip() for col in header_line.split(',')],
                                         skiprows=1, engine='python')

                sched_data = {}
                with open(sched_file, 'r') as f:
                    for line in f:
                        line = line.strip()
                        if 'Total routed taxi time' in line:
                            parts = line.replace('\t', ' ').split()
                            try:
                                sched_data['routed_taxi_time'] = float(parts[-1])
                            except (ValueError, IndexError):
                                print(f"Could not parse taxi time from: {line}")
                        elif 'Total fuel consumption' in line:
                            parts = line.split('consumption')
                            try:
                                sched_data['routed_fuel_cost'] = float(parts[-1])
                            except (ValueError, IndexError):
                                print(f"Could not parse fuel cost from: {line}")
                        elif 'Mean QPPTW run time' in line:
                            try:
                                sched_data['qpptw_runtime_ms'] = float(line.split(':')[-1].strip())
                            except ValueError:
                                print(f"Could not parse QPPTW time from: {line}")

                if not df_sim.empty and 'routed_taxi_time' in sched_data and 'routed_fuel_cost' in sched_data:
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
                        df_sim['simulator_economic_cost'] - df_sim['routed_economic_cost']
                    )
                    df_sim['thisSimTotalDelayOverUnimpededTime'] = df_sim['thisSimTotalDelayOverUnimpededTime'] / 1000
                    df_sim = df_sim[df_sim['thisSimNumWaits'] >= 0]

                    df_sim['algorithm'] = variant
                    df_sim['traffic_density'] = traffic
                    df_sim['uncertainty'] = uncertainty
                    df_sim['qpptw_runtime_ms'] = sched_data.get('qpptw_runtime_ms', None)

                    raw_data.append(df_sim[['algorithm', 'traffic_density', 'uncertainty',
                                            'thisSimtotalTaxiTimeMeasured', 'thisSimtotalFuelCost',
                                            'thisSimTotalDelayOverUnimpededTime',
                                            'thisSimNumWaits',
                                            'thisCountDelayedOverUnimpeded',
                                            'thisCountDelayOverUnimpededMorethan30s',
                                            'simulator_economic_cost',
                                            'routed_economic_cost',
                                            'economic_cost_difference',
                                            'qpptw_runtime_ms']])
            except Exception as e:
                print(f"Error processing files {sim_file} and {sched_file}: {str(e)}")
                continue

    return pd.concat(raw_data, ignore_index=True) if raw_data else pd.DataFrame()


def main():
    experiment_path = base_paths
    traffic_groups = defaultdict(list)

    for result_folder in os.listdir(experiment_path):
        if not result_folder.startswith('Result_'):
            continue

        traffic, uncertainty = extract_traffic_and_uncertainty(result_folder)
        if traffic is not None:
            traffic_groups[traffic].append(os.path.join(experiment_path, result_folder))

    for traffic, folders in traffic_groups.items():
        print(f"\nProcessing traffic density: {traffic}")
        print(f"Found {len(folders)} uncertainty folders")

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
            os.makedirs(output_folder, exist_ok=True)

            # === NEW: Save average QPPTW runtime per algorithm ===
            if 'qpptw_runtime_ms' in combined_df.columns:
                avg_runtimes = combined_df.groupby('algorithm')['qpptw_runtime_ms'].mean().sort_values()
                runtime_csv_path = os.path.join(output_folder, f"Traffic_{traffic}_average_qpptw_runtime.csv")
                avg_runtimes.round(2).to_csv(runtime_csv_path, header=["avg_qpptw_runtime_ms"])
                print(f"\nSaved average QPPTW runtime to: {runtime_csv_path}")
                print(avg_runtimes.round(2))
        else:
            print("No valid data found for this traffic density")


if __name__ == "__main__":
    main()
