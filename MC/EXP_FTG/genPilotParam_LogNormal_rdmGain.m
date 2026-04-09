function pilotParams = genPilotParam_LogNormal_rdmGain(num, un)
rng('shuffle');  % Use a different seed based on the current time
pilotParams = [];
% Base parameters
mu_base = 5.29;    % Base mean reaction time (seconds)
sigma_base = 0.2; % Base standard deviation of reaction time

gain1_nominal = 0.0001863;
gain2_nominal = 0.0337;
gain1_range = 0.000025;
gain2_range = 0.0025;

gain1_max = gain1_nominal + gain1_range * (1 + un);

gain1_min = gain1_nominal - gain1_range * (1 + un);

gain2_max = gain2_nominal + gain2_range * (1 + un);

gain2_min = gain2_nominal - gain2_range * (1 + un);

mu_reaction = mu_base;
sigma_reaction = sigma_base * (1 + un);

gains = load('PilotParams.dat');% [id gain2 gain1;...]
num_sample = length(gains);
idxs = round(rand(1,num)*num_sample+0.5);
for i=1:num
    gain1 = gain1_max - (gain1_max - gain1_min) * rand();
    gain2 = gain2_max - (gain2_max - gain2_min) * rand();
    %gain1 = 0.0001863;
    %gain2 = 0.0337;
    %idx = idxs(i);
    %gain1 = gains(idx,3);
    %gain2 = gains(idx,2);
    pilotParams = [pilotParams;gain1 gain2];
end

% plot(1:0.01:20,lognpdf(1:0.01:20,log(5.4),0.2));
delays = lognrnd(log(mu_reaction),sigma_reaction,num,1);
% idx = find(delays>10);
% for i=1:length(idx)
%     id = idx(i);
%     delays(id) = min(10,delays(id)*0.1+2);
% end
pilotParams = [delays pilotParams];