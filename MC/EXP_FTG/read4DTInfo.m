% get 4DT information from the planning result
function [IS,SP,POS_control,POS_critical,starttime] = read4DTInfo(aircraft,data_dir,e)
IS = load([data_dir sprintf('initialspeed_%d.txt',aircraft)]);
SP = load([data_dir sprintf('speedprofile_%d.txt',aircraft)]);
POS_control_ref = load([data_dir sprintf('controlpoint_%d.txt',aircraft)]);
POS_critical_ref = load([data_dir sprintf('criticalpoint_%d.txt',aircraft)]);
starttime = load([data_dir sprintf('starttime_%d.txt',aircraft)]);
nodeAT = load(['C:/Users/exy064/Downloads/FtG 1/FtG/Dataset/data_pvg/OnlineSpeedProfileGeneration/IntegratedAlgorithm/results' sprintf('e%d/',e) sprintf('arrivalTime_%d.txt',aircraft)]);

% 计算control point的实际位置
POS_control = [];

L = 0;
v0 = IS;
e = [];
% refL = POS_control_ref - [0 POS_control_ref(1:end-1)];
T = nodeAT(2:end)-nodeAT(1:end-1);

for i=1:length(SP)/3
    a1 = SP(1,(i-1)*3+1);
    a2 = SP(1,(i-1)*3+2);
    a3 = SP(1,(i-1)*3+3);
    t1 = SP(2,(i-1)*3+1);
    t2 = SP(2,(i-1)*3+2);
    t3 = SP(2,(i-1)*3+3);
    
    e = [e,t1+t2+t3-T(i)];
    
    deltaL1 = v0*t1+0.5*a1*t1^2;
    v1 = t1*a1 + v0;
    deltaL2 = v1*t2+0.5*a2*t2^2;
    v2 = t2*a2+v1;
    deltaL3 = v2*t3+0.5*a3*t3^2;
    v3 = t3*a3+v2;
%     dif = L-refL(i);
%     e = [e;dif];
    v0 = v3;
    L = L+deltaL1+deltaL2+deltaL3;
    POS_control = [POS_control,L];
end
% E = sum(e);
% totalError = E;
me = max(abs(e));
if me > 0.1
    fprintf(2,'Warning: arrival time does not match planned value!\n');
end

% 确定critical point对应第几个control point
POS_critical = [];
for i=1:length(POS_critical_ref)
    pos = POS_critical_ref(i);
    idx = find(abs(POS_control_ref-pos)<0.1,1);
    POS_critical = [POS_critical,POS_control(idx(1))];
end



