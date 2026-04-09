import os
import glob
import pandas as pd
import matplotlib.pyplot as plt
import seaborn as sns
from collections import defaultdict

# === CONFIGURATION ===
base_paths = r"C:\Users\exy064\OneDrive - Queen Mary, University of London\Desktop\PHD Project\MOCCP\CCPTaxiing\Program\MOCCP-results\Results6\density\Result_folders"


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
        # 只处理scheduling文件，不处理simulator文件
        scheduling_files = glob.glob(os.path.join(folder_path, sub_folder, '*SchedulingResults.txt'))

        for sched_file in scheduling_files:
            try:
                sched_data = {}
                with open(sched_file, 'r') as f:
                    for line in f:
                        line = line.strip()
                        if 'Total routed taxi time' in line:
                            parts = line.replace('\t', ' ').split()
                            try:
                                sched_data['routed_taxi_time'] = float(parts[-1])
                            except (ValueError, IndexError):
                                print(f"无法解析taxi time: {line}")
                        elif 'Total fuel consumption' in line:
                            parts = line.split('consumption')
                            try:
                                sched_data['routed_fuel_cost'] = float(parts[-1])
                            except (ValueError, IndexError):
                                print(f"无法解析fuel cost: {line}")
                        elif 'Mean QPPTW run time' in line:
                            try:
                                sched_data['qpptw_runtime_ms'] = float(line.split(':')[-1].strip())
                            except ValueError:
                                print(f"无法解析QPPTW time: {line}")

                # 只使用scheduling文件中的数据
                if 'routed_taxi_time' in sched_data and 'routed_fuel_cost' in sched_data:
                    # 创建一个空的DataFrame来存储scheduling数据
                    data_dict = {
                        'algorithm': variant,
                        'traffic_density': traffic,
                        'uncertainty': uncertainty,
                        'routed_taxi_time': sched_data['routed_taxi_time'],
                        'routed_fuel_cost': sched_data['routed_fuel_cost'],
                        'qpptw_runtime_ms': sched_data.get('qpptw_runtime_ms', None)
                    }

                    # 计算economic cost（只基于scheduling数据）
                    p1, p2 = 0.469, 0.71
                    data_dict['routed_economic_cost'] = (
                            sched_data['routed_taxi_time'] * p1 +
                            sched_data['routed_fuel_cost'] * p2
                    )

                    # 因为没有simulator数据，所以这些字段设为None
                    data_dict['simulator_economic_cost'] = None
                    data_dict['economic_cost_difference'] = None

                    df = pd.DataFrame([data_dict])
                    raw_data.append(df)

            except Exception as e:
                print(f"处理scheduling文件出错 {sched_file}: {str(e)[:100]}")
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
        print(f"\n处理交通密度: {traffic}")
        print(f"找到 {len(folders)} 个不确定性文件夹")

        combined_data = []
        for folder in folders:
            traffic, uncertainty = extract_traffic_and_uncertainty(os.path.basename(folder))
            if uncertainty == 0.5:
                continue
            for folder_ in os.listdir(folder):
                if not folder_.startswith('results_'):
                    continue
                folder_path = os.path.join(folder, folder_)
                print(f"处理文件夹: {os.path.basename(folder_path)}")
                df = process_results_folder(folder_path, traffic, uncertainty)
                if not df.empty:
                    combined_data.append(df)

        if combined_data:
            combined_df = pd.concat(combined_data, ignore_index=True)
            output_folder = os.path.join(experiment_path, "Combined_Results", f"Traffic_{traffic}")
            os.makedirs(output_folder, exist_ok=True)

            # 保存结果
            output_file = os.path.join(output_folder, f"Traffic_{traffic}_scheduling_results.csv")
            combined_df.to_csv(output_file, index=False)
            print(f"\n保存scheduling结果到: {output_file}")

            # === 保存平均QPPTW runtime per algorithm ===
            if 'qpptw_runtime_ms' in combined_df.columns:
                avg_runtimes = combined_df.groupby('algorithm')['qpptw_runtime_ms'].mean().sort_values()
                runtime_csv_path = os.path.join(output_folder, f"Traffic_{traffic}_average_qpptw_runtime.csv")
                avg_runtimes.round(2).to_csv(runtime_csv_path, header=["avg_qpptw_runtime_ms"])
                print(f"保存平均QPPTW运行时间到: {runtime_csv_path}")
                print(avg_runtimes.round(2))
        else:
            print("这个交通密度没有有效的scheduling数据")


if __name__ == "__main__":
    main()