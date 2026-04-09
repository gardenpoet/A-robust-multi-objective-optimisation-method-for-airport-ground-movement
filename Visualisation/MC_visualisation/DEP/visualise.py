from scipy.io import loadmat
import numpy as np
import matplotlib.pyplot as plt
import re
import matplotlib.cm as cm
from matplotlib.colors import Normalize

# Load the .mat file
data = loadmat('dep_data_straight.mat')

# Extract variables
TT_dep = data['TT_dep_selected']  # shape: (20, 60)
FC_dep = data['FC_dep_selected']  # shape: (20, 60)
edge_labels = [str(cell[0]) for cell in data['edge_labels'][0]]

# Extract edge info: (original index, edge number, edge length)
edge_info = []
for i, label in enumerate(edge_labels):
    match = re.search(r'Edge (\d+)\s+\(([\d.]+)m\)', label)
    if match:
        edge_num = int(match.group(1))
        edge_len = float(match.group(2))
        edge_info.append((i, edge_num, edge_len))

# Sort edges by length
edge_info_sorted = sorted(edge_info, key=lambda x: x[2])
sorted_indices = [e[0] for e in edge_info_sorted]
sorted_lengths = [e[2] for e in edge_info_sorted]

# Generate updated labels
updated_labels = [
    f"e {edge_info[i][1]} ({round(edge_info[i][2])}m)" for i in sorted_indices
]

# Normalize lengths for color mapping
norm = Normalize(vmin=min(sorted_lengths), vmax=max(sorted_lengths))
cmap = cm.get_cmap('Blues')

# Define 5 distinct markers (reused every 5 edges)
marker_pool = ['o', 's', '^', 'D', 'P']

# Plotting
plt.figure(figsize=(10, 6))

for idx_pos, (idx, label, length) in enumerate(zip(sorted_indices, updated_labels, sorted_lengths)):
    group_id = idx_pos // 5  # 0 to 3
    marker_id = idx_pos % 5  # 0 to 4
    marker = marker_pool[marker_id]  # Reuse markers every 5
    color = cmap(norm(length))  # Continuous color gradient

    plt.scatter(TT_dep[idx], FC_dep[idx],
                label=label,
                marker=marker,
                color=color,
                s=80, edgecolors='k', alpha=0.8)

# Plot formatting
plt.xlabel('Taxiing Time (s)', fontsize=18, weight='bold')
plt.ylabel('Fuel Consumption (kg)', fontsize=18, weight='bold')
plt.tick_params(axis='both', which='major', labelsize=16)
plt.tick_params(direction='in')
plt.title(f'Departure - Taxiing Time VS. Fuel Consumption (straight)', fontsize=18, weight='bold')
plt.legend(loc='center left', bbox_to_anchor=(1, 0.5), fontsize=14)
plt.grid(True)
plt.tight_layout()
plt.show()
