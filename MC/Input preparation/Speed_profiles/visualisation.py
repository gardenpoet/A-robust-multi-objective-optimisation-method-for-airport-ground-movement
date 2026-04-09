import csv

from database import readDbase
import math
import matplotlib.pyplot as plt
import numpy as np
from mpl_toolkits.mplot3d import Axes3D

dbases = {'medium':{'straight':readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_medium.txt'),'breakaway':readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_breakaway_medium.txt'),'hold': readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/manchester_data/multi_objective/Speed_profiles/dbase_man_sb2_hold2_medium.txt')}}
dbases['heavy'] = {'straight': readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/amoa_january2023/data/dbase_doh_heavy.txt'),'breakaway':readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/amoa_january2023/data/dbase_doh_breakaway_heavy.txt'), 'hold': readDbase('C:/Users/exy064/OneDrive - Queen Mary, University of London/Desktop/NATS/amoa_january2023/data/dbase_doh_hold_heavy.txt')}

weight_category_dict = {
    '1': 'heavy',
    '2': 'medium'
}
weight_category = weight_category_dict['2']
segment_type = 1
segmentLen = 385
if segment_type == 1:
    # breakaway if departure
    initial_v = 0
    segment_type = 1
    end_v = 5.14
    dbase = dbases[weight_category]['breakaway']
    try:
        dbEntry = dbase[round(segmentLen)]
    except KeyError:
        dbEntry = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
        segment_type = 2
        initial_v = 5.14
elif segment_type == 2:
    # turn
    initial_v = 5.14
    segment_type = 2
    end_v = 5.14
    dbEntry = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
elif segment_type == 3:
    # last segment , holding
    initial_v = 5.14
    segment_type = 3
    end_v = 0
    dbase = dbases[weight_category]['hold']
    try:
        dbEntry = dbase[round(segmentLen)]
    except KeyError:
        dbEntry = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
        segment_type = 2
else:
    initial_v = 5.14
    segment_type = 1
    end_v = 5.14
    dbase = dbases[weight_category]['straight']
    try:
        dbEntry = dbase[round(segmentLen)]
    except KeyError:
        segment_type = 2
        dbEntry = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
objSeg = []
pop = []
extrapop = []
solCount = 10
plt.figure()
for solCounter in list(range(10)):
    tempObjSeg = []
    tempPop =[]
    tempExtraPop =[]
    if initial_v > 0 and segment_type != 2:
        # straigth segment and in database and initial speed > 0 (=5.14)
        tempObjSeg.append(dbEntry[solCounter])  # obj1
        tempObjSeg.append(dbEntry[solCount + solCounter])  # obj2
        tempObjSeg.append(dbEntry[2 * solCount + solCounter])  # obj3
        tempPop.append(dbEntry[3 * solCount + solCounter])  # a1
        tempPop.append(dbEntry[4 * solCount + solCounter])  # d1
        tempPop.append(dbEntry[5 * solCount + solCounter])  # d2
        tempPop.append(dbEntry[6 * solCount + solCounter])  # d4

        tempExtraPop.append(dbEntry[7 * solCount + solCounter])  # a1
        tempExtraPop.append(dbEntry[8 * solCount + solCounter])  # d1
        tempExtraPop.append(dbEntry[9 * solCount + solCounter])  # d2
        # tempExtraPop.append(dbEntry[10*solCount+solCounter]) #d4
    elif segment_type == 2:
        # turning segment has all pop, extrapop = 0
        turnFuel = 0.0
        hc = 0.0
        if weight_category == 'medium':
            turnFuel = 0.1010
            hc = 9.36999999988024
        elif weight_category == 'heavy':
            turnFuel = 0.2280
            hc = 1.400000147234979
        else:
            turnFuel = 0.0240
            hc = 20.040162574676550
        tempObjSeg.append(segmentLen / 5.14);  # obj1
        tempObjSeg.append((segmentLen / 5.14) * 2 * turnFuel);  # obj2
        tempObjSeg.append((segmentLen / 5.14) * 2 * turnFuel * hc);  # obj3
        tempPop.append(0.0);  # a1
        tempPop.append(0.0);  # d1
        tempPop.append(segmentLen);  # d2
        tempPop.append(0.0);  # d4

        tempExtraPop.append(0.0);  # a1
        tempExtraPop.append(0.0);  # d1
        tempExtraPop.append(0.0);  # d2
        # tempExtraPop.append(0.0); #d4
    elif initial_v == 0 and segment_type != 2:
        # straigth segment with initial speed = 0, breakaway
        tempObjSeg.append(dbEntry[solCounter])  # obj1
        tempObjSeg.append(dbEntry[solCount + solCounter])  # obj2
        tempObjSeg.append(dbEntry[2 * solCount + solCounter])  # obj3
        tempPop.append(dbEntry[3 * solCount + solCounter])  # a1
        tempPop.append(dbEntry[4 * solCount + solCounter])  # d1
        tempPop.append(dbEntry[5 * solCount + solCounter])  # d2
        tempPop.append(dbEntry[6 * solCount + solCounter])  # d4

        tempExtraPop.append(dbEntry[7 * solCount + solCounter])  # a1
        tempExtraPop.append(dbEntry[8 * solCount + solCounter])  # d1
        tempExtraPop.append(dbEntry[9 * solCount + solCounter])  # d2
        # tempExtraPop.append(dbEntry[10*solCount+solCounter]) #d4
    elif segment_type == 3:
        tempObjSeg.append(dbEntry[solCounter])  # obj1
        tempObjSeg.append(dbEntry[solCount + solCounter])  # obj2
        tempObjSeg.append(dbEntry[2 * solCount + solCounter])  # obj3
        tempPop.append(dbEntry[3 * solCount + solCounter])  # a1
        tempPop.append(dbEntry[4 * solCount + solCounter])  # d1
        tempPop.append(dbEntry[5 * solCount + solCounter])  # d2
        tempPop.append(dbEntry[6 * solCount + solCounter])  # d4

        tempExtraPop.append(dbEntry[7 * solCount + solCounter])  # a1
        tempExtraPop.append(dbEntry[8 * solCount + solCounter])  # d1
        tempExtraPop.append(dbEntry[9 * solCount + solCounter])  # d2
        # tempExtraPop.append(dbEntry[10*solCount+solCounter]) #d4
    else:
        tempObjSeg.append(segmentLen / 5.14);  # obj1
        tempObjSeg.append(0.0)  # obj2
        tempObjSeg.append(0.0)  # obj3
        tempPop.append(0.0)  # a1
        tempPop.append(0.0)  # d1
        tempPop.append(0.0)  # d2
        tempPop.append(0.0)  # d4

        tempExtraPop.append(0.0)  # a1
        tempExtraPop.append(0.0)  # d1
        tempExtraPop.append(0.0)  # d2
        # tempExtraPop.append(0.0) #d4

    # tempObjSeg[:]=[round(o,1) for o in tempObjSeg]
    objSeg.append(tempObjSeg)
    pop.append(tempPop)
    extrapop.append(tempExtraPop)
    # reconstruct speed profile
    d4 = segmentLen - (tempPop[1] + tempPop[2] + tempExtraPop[0])
    d3 = tempExtraPop[0]
    d2 = tempPop[2]
    d1 = tempPop[1]
    initial_speed = initial_v
    a1 = tempPop[0]
    a2 = tempExtraPop[1]

    a3 = 0.98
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

    if segment_type == 2:
        t4 = 0
    elif (a3 == 0.0 and d4 == 0.0):

        t4 = 0.0

    elif (a3 == 0.0 and d4 != 0.0):

        # //% speed from last phase
        ls = initial_speed + a1 * t1 - a2 * t3
        t4 = d4 / ls

    elif end_v == 0.0:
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

    # if solCounter == 0:
    #
    #     # 初始化CSV文件
    #     csv_filename = "velocity_data.csv"
    #
    #     with open(csv_filename, 'w', newline='') as csvfile:
    #         csvwriter = csv.writer(csvfile)
    #         csvwriter.writerow(["Timestamp", "Velocity"])
    #         # 生成时间和速度数据
    #         time_stamps = []
    #         velocities = []
    #         time_step = 0.05
    #
    #         # 第一阶段
    #         t = np.arange(0, round(t1 / 0.05) * 0.05, time_step)
    #         time_stamps.extend(t)
    #         velocities.extend(initial_v + a1 * t)
    #
    #         # 第二阶段
    #         t = np.arange(round(t1 / 0.05) * 0.05, round(t1 / 0.05) * 0.05 + round(t2 / 0.05) * 0.05, time_step)
    #         time_stamps.extend(t)
    #         velocities.extend([initial_v + a1 * t1] * len(t))  # 匀速阶段
    #
    #         # 第三阶段
    #         v2 = initial_v + a1 * t1
    #         t = np.arange(round(t1 / 0.05) * 0.05 + round(t2 / 0.05) * 0.05, round(t1 / 0.05) * 0.05 + round(t2 / 0.05) * 0.05 + round(t3 / 0.05) * 0.05, time_step)
    #         time_stamps.extend(t)
    #         velocities.extend(initial_v + a1 * t1 - a2 * (t - (t1 + t2)))
    #
    #         # 第四阶段
    #         v3 = v2 - a2 * t3
    #         t = np.arange(round(t1 / 0.05) * 0.05 + round(t2 / 0.05) * 0.05 + round(t3 / 0.05) * 0.05, round(t1 / 0.05) * 0.05 + round(t2 / 0.05) * 0.05 + round(t3 / 0.05) * 0.05 + round(t4 / 0.05) * 0.05, time_step)
    #         time_stamps.extend(t)
    #         velocities.extend(v3 - a3 * (t - (t1 + t2 + t3)))
    #
    #         # 将最后一个时间戳和速度添加进去
    #         time_stamps.append(round(t1 / 0.05) * 0.05 + round(t2 / 0.05) * 0.05 + round(t3 / 0.05) * 0.05 + round(t4 / 0.05) * 0.05)
    #         velocities.append(v3 - a3 * t4)
    #
    #         for ts, v in zip(time_stamps, velocities):
    #             csvwriter.writerow([ts, v])

    # plot the speed profile
    # 生成时间轴和速度数据
    time = [0]
    velocity = [initial_v]

    # 匀加速阶段
    time.append(t1)
    velocity.append(sp_f)

    # 匀速阶段
    time.append(t1 + t2)
    velocity.append(sp_f)

    # 第一减速阶段
    time.append(t1 + t2 + t3)
    velocity.append(sp_f4)

    # 第二减速阶段
    time.append(t1 + t2 + t3 + t4)
    velocity.append(end_v)

    # 将时间和速度转换为 numpy 数组
    time = np.array(time)
    velocity = np.array(velocity)

    # 绘制速度曲线
    plt.plot(time, velocity, label=solCounter)



# 设置图例、标题和轴标签
plt.legend()
plt.title('Speed profiles for Different Parameters')
plt.xlabel('Time (s)')
plt.ylabel('Velocity (m/s)')
plt.grid(True)
plt.show()
# 提取每个维度的数据
x_data = [item[0] for item in objSeg]
y_data = [item[1] for item in objSeg]
z_data = [item[2] for item in objSeg]

# 创建一个新的图形
plt.figure()

# 绘制三维散点图
# 绘制散点图，并使用数据的索引作为标签
for i in range(len(x_data)):
    plt.scatter(x_data[i], y_data[i], c='b', marker='o')
    plt.text(x_data[i], y_data[i], f'{i}', fontsize=9, ha='right')

# 设置轴标签
plt.xlabel('taxi time')
plt.ylabel('fuel consumption')
# ax.set_zlabel('Z Label')

# 显示图形
plt.show()


