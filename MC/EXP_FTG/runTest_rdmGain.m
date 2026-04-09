%% demonstration of the following error
clc
clear vars
% close all

% data_dir = './DATA10.1/';
% data_dir = 'D:\work-paper\Multiobjective 4DTP\NewSPO_EntryTimeWindow_IdealControlPointSpeed\NewCode_KnownControlPointSpeed\forFtG\Pudong_0.25\';
% out_dir = '../Results/PVG-L/';

e = 5;%time separation

data_dir = ['C:/Users/exy064/Downloads/FtG 1/FtG/Inputs/PVG-Day1' sprintf('e%d/',e)];
out_dir = ['C:/Users/exy064/Downloads/FtG 1/FtG/Results/PVG-Day1' sprintf('e%d/',e)];
model = {'Model3','Model2_base','Model1PID'};%feed forward; pii; pid
files = dir([data_dir sprintf('controlpoint_*.txt')]);
num_aircraft = length(files);
pilotParams = genPilotParam_LogNormal_rdmGain(num_aircraft, 0);

for aircraft = 1:num_aircraft
    fprintf('Processing aircraft %d ... ',aircraft);
    [IS,SP,POS_control,POS_critical,starttime] = read4DTInfo(aircraft,data_dir,e);

    [T,Yreal_orig_1,Yref,SPreal_1,DeltaX_1,fuelRef_1,fuelReal_1] = runSim(model{1},IS,SP,pilotParams(aircraft,:));
    % T = T+starttime;
    dif_1 = Yreal_orig_1 - Yref;

    [T,Yreal_orig_2,Yref,SPreal_2,DeltaX_2,fuelRef_2,fuelReal_2] = runSim(model{2},IS,SP,pilotParams(aircraft,:));
    % T = T+starttime;
    dif_2 = Yreal_orig_2 - Yref;
    [T,Yreal_orig_3,Yref,SPreal_3,DeltaX_3,fuelRef_3,fuelReal_3] = runSim(model{3},IS,SP,pilotParams(aircraft,:));
    % T = T+starttime;
    dif_3 = Yreal_orig_3 - Yref;
    % 绘制fuelreal和fuelref在同一张图中
    figure; % 打开一个新的图窗
    plot(T, fuelReal_1, 'b', 'LineWidth', 2); % 绘制Yreal，颜色为蓝色，线宽为2
    hold on; % 保持当前图形，使得下一条线能够叠加在上面
    plot(T, fuelRef_1, 'r--', 'LineWidth', 2); % 绘制Yref，颜色为红色，虚线，线宽为2
    hold off; % 释放图形，使得新绘制的图不会叠加在当前图形上
    
    % 添加图例和标签
    legend('fuelreal', 'fuelref'); legend('Location', 'northwest');
    xlabel('Time (s)'); % x轴标签
    ylabel('Output'); % y轴标签
    title('Comparison of Real and Reference fuels'); % 图标题
    
    % 设置网格
    grid on; % 打开网格线

    endPos = find(T>=spro_zsim(end,1),1);

    save([out_dir sprintf('simResult_rdmGain_%d',aircraft)],'POS_control','POS_critical','starttime','T','Yref','Yreal_orig_1','Yreal_orig_2','Yreal_orig_3',...
        'SPreal_1','SPreal_2','SPreal_3','spro_sim','endPos','dif_1','dif_2','dif_3','DeltaX_1','DeltaX_2','DeltaX_3','fuelRef_1','fuelRef_2','fuelRef_3','fuelReal_1','fuelReal_2','fuelReal_3');
    fprintf('done. \n');
end


    