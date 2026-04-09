#ifndef RTW_HEADER_Model1PID_straight_acc_h_
#define RTW_HEADER_Model1PID_straight_acc_h_
#ifndef Model1PID_straight_acc_COMMON_INCLUDES_
#define Model1PID_straight_acc_COMMON_INCLUDES_
#include <stdlib.h>
#define S_FUNCTION_NAME simulink_only_sfcn
#define S_FUNCTION_LEVEL 2
#ifndef RTW_GENERATED_S_FUNCTION
#define RTW_GENERATED_S_FUNCTION
#endif
#include "rtwtypes.h"
#include "simstruc.h"
#include "fixedpoint.h"
#endif
#include "Model1PID_straight_acc_types.h"
#include "mwmathutil.h"
#include <stddef.h>
#include "rt_nonfinite.h"
#include <float.h>
#include "rtGetInf.h"
#include "rt_defines.h"
typedef struct { real_T B_2_0_0 ; real_T B_2_1_8 ; real_T B_2_2_16 ; real_T
B_2_3_24 ; real_T B_2_4_32 ; real_T B_2_5_40 ; real_T B_2_6_48 ; real_T
B_2_7_56 ; real_T B_2_8_64 ; real_T B_2_9_72 ; real_T B_2_10_80 ; real_T
B_2_11_88 ; real_T B_2_12_96 ; real_T B_2_13_104 ; real_T B_2_14_112 ; real_T
B_2_15_120 ; real_T B_1_16_128 ; real_T B_0_17_136 ; boolean_T B_2_18_144 ;
boolean_T B_2_19_145 ; char_T pad_B_2_19_145 [ 6 ] ; } B_Model1PID_straight_T
; typedef struct { real_T TimeStampA ; real_T LastUAtTimeA ; real_T
TimeStampB ; real_T LastUAtTimeB ; real_T TimeStampA_i ; real_T
LastUAtTimeA_l ; real_T TimeStampB_b ; real_T LastUAtTimeB_k ; real_T
TimeStampA_g ; real_T LastUAtTimeA_b ; real_T TimeStampB_d ; real_T
LastUAtTimeB_c ; real_T TimeStampA_h ; real_T LastUAtTimeA_bn ; real_T
TimeStampB_ba ; real_T LastUAtTimeB_d ; struct { real_T modelTStart ; }
Delay_RWORK ; void * DeltaX_PWORK ; void * Scope_PWORK [ 2 ] ; void *
FromWorkspace_PWORK [ 3 ] ; void * Scope1_PWORK [ 2 ] ; struct { void *
TUbufferPtrs [ 2 ] ; } Delay_PWORK ; void * Scope3_PWORK ; void * Xd_PWORK ;
void * x_e_PWORK ; int32_T fuelFlowcalc1_sysIdxToRun ; int32_T
fuelFlowcalc_sysIdxToRun ; int_T FromWorkspace_IWORK ; struct { int_T Tail ;
int_T Head ; int_T Last ; int_T CircularBufSize ; int_T MaxNewBufSize ; }
Delay_IWORK ; boolean_T Memory_PreviousInput ; char_T
pad_Memory_PreviousInput [ 7 ] ; } DW_Model1PID_straight_T ; typedef struct {
real_T Integrator1_CSTATE ; real_T Integrator_CSTATE ; real_T
Integrator_CSTATE_f ; real_T Filter_CSTATE ; real_T Integrator1_CSTATE_h ;
real_T Integrator2_CSTATE ; real_T IntegratorLimited_CSTATE ; }
X_Model1PID_straight_T ; typedef struct { real_T Integrator1_CSTATE ; real_T
Integrator_CSTATE ; real_T Integrator_CSTATE_f ; real_T Filter_CSTATE ;
real_T Integrator1_CSTATE_h ; real_T Integrator2_CSTATE ; real_T
IntegratorLimited_CSTATE ; } XDot_Model1PID_straight_T ; typedef struct {
boolean_T Integrator1_CSTATE ; boolean_T Integrator_CSTATE ; boolean_T
Integrator_CSTATE_f ; boolean_T Filter_CSTATE ; boolean_T
Integrator1_CSTATE_h ; boolean_T Integrator2_CSTATE ; boolean_T
IntegratorLimited_CSTATE ; } XDis_Model1PID_straight_T ; typedef struct {
const real_T B_2_41_296 ; } ConstB_Model1PID_straight_T ;
#define Model1PID_straight_rtC(S) ((ConstB_Model1PID_straight_T *) _ssGetConstBlockIO(S))
typedef struct { real_T * B_2_0 ; real_T * B_2_1 ; real_T * B_2_2 ; real_T *
B_2_3 ; real_T * B_2_4 ; real_T * B_2_5 ; } ExtY_Model1PID_straight_T ;
struct P_Model1PID_straight_T_ { real_T P_0 ; real_T P_1 ; real_T P_2 ;
real_T P_3 ; real_T P_4 ; real_T P_5 ; real_T P_6 ; real_T P_7 ; real_T P_8 ;
real_T P_9 ; real_T P_10 ; real_T P_11 ; real_T P_12 ; real_T P_13 ; real_T
P_14 ; real_T P_15 ; real_T P_16 ; real_T P_17 ; real_T P_18 ; real_T P_19 ;
real_T P_20 ; real_T P_21 ; real_T P_22 ; real_T P_23 ; real_T P_24 ; real_T
P_25 ; boolean_T P_26 ; char_T pad_P_26 [ 7 ] ; } ; extern
P_Model1PID_straight_T Model1PID_straight_rtDefaultP ; extern const
ConstB_Model1PID_straight_T Model1PID_straight_rtInvariant ;
#endif
