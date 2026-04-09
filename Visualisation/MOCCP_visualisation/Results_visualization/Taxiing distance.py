import os
import glob
import pandas as pd
import matplotlib.pyplot as plt
import seaborn as sns

base_paths = r"C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\MOCCP\CCPTaxiing\Program\MOCCP-results\Results6\density1.2\Result_folders"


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


def parse_scheduling_results(file_path):
    metrics = {
        'Total min distance': None,
        'Total distance': None,
        'Average extra distance': None,
    }

    try:
        with open(file_path, 'r') as f:
            for line in f:
                for key in metrics.keys():
                    if key in line:
                        value_str = line.split(':')[-1].strip().replace('E', 'e')
                        try:
                            metrics[key] = float(value_str)
                        except ValueError:
                            pass
    except Exception as e:
        print(f"Failed to read {file_path}: {e}")

    return metrics


def collect_average_distances(base_path):
    records = []

    algorithm_folders = [f for f in os.listdir(base_path)
                         if os.path.isdir(os.path.join(base_path, f)) and f.lower().startswith('results')]

    for folder in algorithm_folders:
        folder_path = os.path.join(base_path, folder)
        variant = extract_algorithm_variant(folder)

        # Look one level deep
        sub_folders = [os.path.join(folder_path, d) for d in os.listdir(folder_path)
                       if os.path.isdir(os.path.join(folder_path, d))]

        for sub in sub_folders:
            # if sub.split('\\')[-1] != 'job_11':
            #     continue
            sched_files = glob.glob(os.path.join(sub, '*SchedulingResults*'))
            for sched_file in sched_files:
                metrics = parse_scheduling_results(sched_file)
                if metrics['Total distance'] is not None:
                    records.append({
                        'algorithm_variant': variant,
                        'total_distance': metrics['Total distance'],
                        'average_extra_distance': metrics['Average extra distance'],
                        'min_total_distance': metrics['Total min distance'],
                        'file_path': sched_file
                    })

    return pd.DataFrame(records)


def plot_total_distance(df, output_folder):
    os.makedirs(output_folder, exist_ok=True)

    plt.figure(figsize=(10, 6))
    sns.boxplot(x='algorithm_variant', y='total_distance', data=df)
    plt.title("Total Distance by Algorithm Variant")
    plt.xticks(rotation=45)
    plt.ylabel("Total Distance (m)")
    plt.tight_layout()
    plt.savefig(os.path.join(output_folder, 'boxplot_total_distance.png'), dpi=300)
    plt.show()


def main(base_path):
    df = collect_average_distances(base_path)

    if df.empty:
        print(f"No valid SchedulingResults data found in {base_path}.")
        return

    summary_df = df.groupby('algorithm_variant').agg({
        'min_total_distance': 'mean',
        'total_distance': 'mean'
    }).round(3).reset_index()

    output_folder = os.path.join(base_path, "Distance_Comparison")
    os.makedirs(output_folder, exist_ok=True)
    output_csv = os.path.join(output_folder, 'mean_distance_comparison.csv')
    summary_df.to_csv(output_csv, index=False)

    print(f"\n=== Summary for {os.path.basename(base_path)} ===")
    print(summary_df)



if __name__ == "__main__":
    for name in os.listdir(base_paths):
        full_path = os.path.join(base_paths, name)
        if os.path.isdir(full_path):
            main(full_path)
