import matplotlib.pyplot as plt

# 已知信息
v0 = 0  # 初始速度 m/s
a1 = 2  # 匀加速阶段加速度 m/s^2
t1 = 5  # 匀加速阶段时间 s

a2 = 0  # 匀速阶段加速度 m/s^2
t2 = 5  # 匀速阶段时间 s

a3 = -1  # 第一减速阶段加速度 m/s^2
t3 = 5  # 第一减速阶段时间 s

a4 = -2  # 第二减速阶段加速度 m/s^2
t4 = 5  # 第二减速阶段时间 s

# 计算各阶段末速度
v1 = v0 + a1 * t1  # 匀加速阶段末速度
v2 = v1 + a2 * t2  # 匀速阶段末速度（与 v1 相同，因为 a2 = 0）
v3 = v2 + a3 * t3  # 第一减速阶段末速度
vf = v3 + a4 * t4  # 第二减速阶段末速度

# 生成时间轴和速度数据
time = [0]
velocity = [v0]

# 匀加速阶段
for t in range(1, t1 + 1):
    time.append(time[-1] + 1)
    velocity.append(v0 + a1 * t)

# 匀速阶段
for t in range(1, t2 + 1):
    time.append(time[-1] + 1)
    velocity.append(v1)

# 第一减速阶段
for t in range(1, t3 + 1):
    time.append(time[-1] + 1)
    velocity.append(v1 + a3 * t)

# 第二减速阶段
for t in range(1, t4 + 1):
    time.append(time[-1] + 1)
    velocity.append(v3 + a4 * t)

# 绘制速度曲线
plt.figure()
plt.plot(time, velocity, marker='o')
plt.title('Velocity Curve')
plt.xlabel('Time (s)')
plt.ylabel('Velocity (m/s)')
plt.grid(True)
plt.show()
