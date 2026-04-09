/*
 * Model1PID_turn.h
 *
 * Academic License - for use in teaching, academic research, and meeting
 * course requirements at degree granting institutions only.  Not for
 * government, commercial, or other organizational use.
 *
 * Code generation for model "Model1PID_turn".
 *
 * Model version              : 15.8
 * Simulink Coder version : 23.2 (R2023b) 01-Aug-2023
 * C source code generated on : Sun Sep 22 15:23:47 2024
 *
 * Target selection: grt.tlc
 * Note: GRT includes extra infrastructure and instrumentation for prototyping
 * Embedded hardware selection: Intel->x86-64 (Windows64)
 * Code generation objectives: Unspecified
 * Validation result: Not run
 */

#ifndef RTW_HEADER_Model1PID_turn_h_
#define RTW_HEADER_Model1PID_turn_h_
#ifndef Model1PID_turn_COMMON_INCLUDES_
#define Model1PID_turn_COMMON_INCLUDES_
#include "rtwtypes.h"
#include "rtw_continuous.h"
#include "rtw_solver.h"
#include "rt_logging.h"
#endif                                 /* Model1PID_turn_COMMON_INCLUDES_ */

#include "Model1PID_turn_types.h"
#include <math.h>
#include "rt_nonfinite.h"
#include <float.h>
#include "rtGetInf.h"
#include "rtGetNaN.h"
#include <string.h>
#include <stddef.h>

/* Macros for accessing real-time model data structure */
#ifndef rtmGetContStateDisabled
#define rtmGetContStateDisabled(rtm)   ((rtm)->contStateDisabled)
#endif

#ifndef rtmSetContStateDisabled
#define rtmSetContStateDisabled(rtm, val) ((rtm)->contStateDisabled = (val))
#endif

#ifndef rtmGetContStates
#define rtmGetContStates(rtm)          ((rtm)->contStates)
#endif

#ifndef rtmSetContStates
#define rtmSetContStates(rtm, val)     ((rtm)->contStates = (val))
#endif

#ifndef rtmGetContTimeOutputInconsistentWithStateAtMajorStepFlag
#define rtmGetContTimeOutputInconsistentWithStateAtMajorStepFlag(rtm) ((rtm)->CTOutputIncnstWithState)
#endif

#ifndef rtmSetContTimeOutputInconsistentWithStateAtMajorStepFlag
#define rtmSetContTimeOutputInconsistentWithStateAtMajorStepFlag(rtm, val) ((rtm)->CTOutputIncnstWithState = (val))
#endif

#ifndef rtmGetDerivCacheNeedsReset
#define rtmGetDerivCacheNeedsReset(rtm) ((rtm)->derivCacheNeedsReset)
#endif

#ifndef rtmSetDerivCacheNeedsReset
#define rtmSetDerivCacheNeedsReset(rtm, val) ((rtm)->derivCacheNeedsReset = (val))
#endif

#ifndef rtmGetFinalTime
#define rtmGetFinalTime(rtm)           ((rtm)->Timing.tFinal)
#endif

#ifndef rtmGetIntgData
#define rtmGetIntgData(rtm)            ((rtm)->intgData)
#endif

#ifndef rtmSetIntgData
#define rtmSetIntgData(rtm, val)       ((rtm)->intgData = (val))
#endif

#ifndef rtmGetOdeF
#define rtmGetOdeF(rtm)                ((rtm)->odeF)
#endif

#ifndef rtmSetOdeF
#define rtmSetOdeF(rtm, val)           ((rtm)->odeF = (val))
#endif

#ifndef rtmGetOdeY
#define rtmGetOdeY(rtm)                ((rtm)->odeY)
#endif

#ifndef rtmSetOdeY
#define rtmSetOdeY(rtm, val)           ((rtm)->odeY = (val))
#endif

#ifndef rtmGetPeriodicContStateIndices
#define rtmGetPeriodicContStateIndices(rtm) ((rtm)->periodicContStateIndices)
#endif

#ifndef rtmSetPeriodicContStateIndices
#define rtmSetPeriodicContStateIndices(rtm, val) ((rtm)->periodicContStateIndices = (val))
#endif

#ifndef rtmGetPeriodicContStateRanges
#define rtmGetPeriodicContStateRanges(rtm) ((rtm)->periodicContStateRanges)
#endif

#ifndef rtmSetPeriodicContStateRanges
#define rtmSetPeriodicContStateRanges(rtm, val) ((rtm)->periodicContStateRanges = (val))
#endif

#ifndef rtmGetRTWLogInfo
#define rtmGetRTWLogInfo(rtm)          ((rtm)->rtwLogInfo)
#endif

#ifndef rtmGetZCCacheNeedsReset
#define rtmGetZCCacheNeedsReset(rtm)   ((rtm)->zCCacheNeedsReset)
#endif

#ifndef rtmSetZCCacheNeedsReset
#define rtmSetZCCacheNeedsReset(rtm, val) ((rtm)->zCCacheNeedsReset = (val))
#endif

#ifndef rtmGetdX
#define rtmGetdX(rtm)                  ((rtm)->derivs)
#endif

#ifndef rtmSetdX
#define rtmSetdX(rtm, val)             ((rtm)->derivs = (val))
#endif

#ifndef rtmGetErrorStatus
#define rtmGetErrorStatus(rtm)         ((rtm)->errorStatus)
#endif

#ifndef rtmSetErrorStatus
#define rtmSetErrorStatus(rtm, val)    ((rtm)->errorStatus = (val))
#endif

#ifndef rtmGetStopRequested
#define rtmGetStopRequested(rtm)       ((rtm)->Timing.stopRequestedFlag)
#endif

#ifndef rtmSetStopRequested
#define rtmSetStopRequested(rtm, val)  ((rtm)->Timing.stopRequestedFlag = (val))
#endif

#ifndef rtmGetStopRequestedPtr
#define rtmGetStopRequestedPtr(rtm)    (&((rtm)->Timing.stopRequestedFlag))
#endif

#ifndef rtmGetT
#define rtmGetT(rtm)                   (rtmGetTPtr((rtm))[0])
#endif

#ifndef rtmGetTFinal
#define rtmGetTFinal(rtm)              ((rtm)->Timing.tFinal)
#endif

#ifndef rtmGetTPtr
#define rtmGetTPtr(rtm)                ((rtm)->Timing.t)
#endif

#ifndef rtmGetTStart
#define rtmGetTStart(rtm)              ((rtm)->Timing.tStart)
#endif

/* Block signals for system '<Root>/fuelFlowcalc' */
typedef struct {
  real_T y;                            /* '<Root>/fuelFlowcalc' */
} B_fuelFlowcalc_Model1PID_turn_T;

/* Block signals (default storage) */
typedef struct {
  real_T Integrator1;                  /* '<S1>/Integrator1' */
  real_T Integrator;                   /* '<Root>/Integrator' */
  real_T Derivative;                   /* '<Root>/Derivative' */
  real_T Sum1;                         /* '<Root>/Sum1' */
  real_T FilterCoefficient;            /* '<S42>/Filter Coefficient' */
  real_T Saturation;                   /* '<S46>/Saturation' */
  real_T FromWorkspace;                /* '<Root>/From Workspace' */
  real_T Delay;                        /* '<S3>/Delay' */
  real_T IntegratorLimited;            /* '<S1>/Integrator Limited' */
  real_T Gain1;                        /* '<S1>/Gain1' */
  real_T Switch;                       /* '<S30>/Switch' */
  boolean_T AND3;                      /* '<S30>/AND3' */
  boolean_T Memory;                    /* '<S30>/Memory' */
  B_fuelFlowcalc_Model1PID_turn_T sf_fuelFlowcalc1;/* '<Root>/fuelFlowcalc1' */
  B_fuelFlowcalc_Model1PID_turn_T sf_fuelFlowcalc;/* '<Root>/fuelFlowcalc' */
} B_Model1PID_turn_T;

/* Block states (default storage) for system '<Root>' */
typedef struct {
  real_T TimeStampA;                   /* '<Root>/Derivative' */
  real_T LastUAtTimeA;                 /* '<Root>/Derivative' */
  real_T TimeStampB;                   /* '<Root>/Derivative' */
  real_T LastUAtTimeB;                 /* '<Root>/Derivative' */
  real_T TimeStampA_i;                 /* '<Root>/Derivative1' */
  real_T LastUAtTimeA_l;               /* '<Root>/Derivative1' */
  real_T TimeStampB_b;                 /* '<Root>/Derivative1' */
  real_T LastUAtTimeB_k;               /* '<Root>/Derivative1' */
  real_T TimeStampA_g;                 /* '<Root>/Derivative2' */
  real_T LastUAtTimeA_b;               /* '<Root>/Derivative2' */
  real_T TimeStampB_d;                 /* '<Root>/Derivative2' */
  real_T LastUAtTimeB_c;               /* '<Root>/Derivative2' */
  real_T TimeStampA_h;                 /* '<S3>/Derivative' */
  real_T LastUAtTimeA_bn;              /* '<S3>/Derivative' */
  real_T TimeStampB_ba;                /* '<S3>/Derivative' */
  real_T LastUAtTimeB_d;               /* '<S3>/Derivative' */
  struct {
    real_T modelTStart;
    real_T TUbufferArea[2048];
  } Delay_RWORK;                       /* '<S3>/Delay' */

  struct {
    void *TimePtr;
    void *DataPtr;
    void *RSimInfoPtr;
  } FromWorkspace_PWORK;               /* '<Root>/From Workspace' */

  struct {
    void *TUbufferPtrs[2];
  } Delay_PWORK;                       /* '<S3>/Delay' */

  struct {
    int_T PrevIndex;
  } FromWorkspace_IWORK;               /* '<Root>/From Workspace' */

  struct {
    int_T Tail;
    int_T Head;
    int_T Last;
    int_T CircularBufSize;
  } Delay_IWORK;                       /* '<S3>/Delay' */

  boolean_T Memory_PreviousInput;      /* '<S30>/Memory' */
} DW_Model1PID_turn_T;

/* Continuous states (default storage) */
typedef struct {
  real_T Integrator1_CSTATE;           /* '<S1>/Integrator1' */
  real_T Integrator_CSTATE;            /* '<Root>/Integrator' */
  real_T Integrator_CSTATE_f;          /* '<S39>/Integrator' */
  real_T Filter_CSTATE;                /* '<S34>/Filter' */
  real_T Integrator1_CSTATE_h;         /* '<Root>/Integrator1' */
  real_T Integrator2_CSTATE;           /* '<Root>/Integrator2' */
  real_T IntegratorLimited_CSTATE;     /* '<S1>/Integrator Limited' */
} X_Model1PID_turn_T;

/* State derivatives (default storage) */
typedef struct {
  real_T Integrator1_CSTATE;           /* '<S1>/Integrator1' */
  real_T Integrator_CSTATE;            /* '<Root>/Integrator' */
  real_T Integrator_CSTATE_f;          /* '<S39>/Integrator' */
  real_T Filter_CSTATE;                /* '<S34>/Filter' */
  real_T Integrator1_CSTATE_h;         /* '<Root>/Integrator1' */
  real_T Integrator2_CSTATE;           /* '<Root>/Integrator2' */
  real_T IntegratorLimited_CSTATE;     /* '<S1>/Integrator Limited' */
} XDot_Model1PID_turn_T;

/* State disabled  */
typedef struct {
  boolean_T Integrator1_CSTATE;        /* '<S1>/Integrator1' */
  boolean_T Integrator_CSTATE;         /* '<Root>/Integrator' */
  boolean_T Integrator_CSTATE_f;       /* '<S39>/Integrator' */
  boolean_T Filter_CSTATE;             /* '<S34>/Filter' */
  boolean_T Integrator1_CSTATE_h;      /* '<Root>/Integrator1' */
  boolean_T Integrator2_CSTATE;        /* '<Root>/Integrator2' */
  boolean_T IntegratorLimited_CSTATE;  /* '<S1>/Integrator Limited' */
} XDis_Model1PID_turn_T;

#ifndef ODE3_INTG
#define ODE3_INTG

/* ODE3 Integration Data */
typedef struct {
  real_T *y;                           /* output */
  real_T *f[3];                        /* derivatives */
} ODE3_IntgData;

#endif

/* External outputs (root outports fed by signals with default storage) */
typedef struct {
  real_T xout;                         /* '<Root>/Out1' */
  real_T xin;                          /* '<Root>/Out2' */
  real_T sout;                         /* '<Root>/Out3' */
  real_T deltax;                       /* '<Root>/Out4' */
  real_T fuelref;                      /* '<Root>/Out5' */
  real_T fuelreal;                     /* '<Root>/Out6' */
} ExtY_Model1PID_turn_T;

/* Parameters (default storage) */
struct P_Model1PID_turn_T_ {
  real_T PIDController_D;              /* Mask Parameter: PIDController_D
                                        * Referenced by: '<S33>/Derivative Gain'
                                        */
  real_T PIDController_I;              /* Mask Parameter: PIDController_I
                                        * Referenced by: '<S36>/Integral Gain'
                                        */
  real_T PIDController_InitialConditionF;
                              /* Mask Parameter: PIDController_InitialConditionF
                               * Referenced by: '<S34>/Filter'
                               */
  real_T PIDController_InitialConditio_p;
                              /* Mask Parameter: PIDController_InitialConditio_p
                               * Referenced by: '<S39>/Integrator'
                               */
  real_T PIDController_LowerSaturationLi;
                              /* Mask Parameter: PIDController_LowerSaturationLi
                               * Referenced by:
                               *   '<S46>/Saturation'
                               *   '<S32>/DeadZone'
                               */
  real_T PIDController_N;              /* Mask Parameter: PIDController_N
                                        * Referenced by: '<S42>/Filter Coefficient'
                                        */
  real_T PIDController_P;              /* Mask Parameter: PIDController_P
                                        * Referenced by: '<S44>/Proportional Gain'
                                        */
  real_T PIDController_UpperSaturationLi;
                              /* Mask Parameter: PIDController_UpperSaturationLi
                               * Referenced by:
                               *   '<S46>/Saturation'
                               *   '<S32>/DeadZone'
                               */
  real_T Constant1_Value;              /* Expression: 0
                                        * Referenced by: '<S30>/Constant1'
                                        */
  real_T Integrator1_IC;               /* Expression: 0
                                        * Referenced by: '<S1>/Integrator1'
                                        */
  real_T Integrator_IC;                /* Expression: 0
                                        * Referenced by: '<Root>/Integrator'
                                        */
  real_T Integrator1_IC_o;             /* Expression: 0
                                        * Referenced by: '<Root>/Integrator1'
                                        */
  real_T Integrator2_IC;               /* Expression: 0
                                        * Referenced by: '<Root>/Integrator2'
                                        */
  real_T Delay_Delay;                  /* Expression: 7.6
                                        * Referenced by: '<S3>/Delay'
                                        */
  real_T Delay_InitOutput;             /* Expression: 0
                                        * Referenced by: '<S3>/Delay'
                                        */
  real_T Gain_Gain;                    /* Expression: 400000
                                        * Referenced by: '<S1>/Gain'
                                        */
  real_T IntegratorLimited_IC;         /* Expression: 0
                                        * Referenced by: '<S1>/Integrator Limited'
                                        */
  real_T IntegratorLimited_UpperSat;   /* Expression: 5.14
                                        * Referenced by: '<S1>/Integrator Limited'
                                        */
  real_T IntegratorLimited_LowerSat;   /* Expression: 0
                                        * Referenced by: '<S1>/Integrator Limited'
                                        */
  real_T Gain2_Gain;                   /* Expression: 466
                                        * Referenced by: '<S1>/Gain2'
                                        */
  real_T Gain1_Gain;                   /* Expression: 1/110000
                                        * Referenced by: '<S1>/Gain1'
                                        */
  real_T ZeroGain_Gain;                /* Expression: 0
                                        * Referenced by: '<S30>/ZeroGain'
                                        */
  real_T Gain1_Gain_j;                 /* Expression: 0.000239
                                        * Referenced by: '<S3>/Gain1'
                                        */
  real_T Gain2_Gain_g;                 /* Expression: 0.027959
                                        * Referenced by: '<S3>/Gain2'
                                        */
  boolean_T Memory_InitialCondition;
                                  /* Computed Parameter: Memory_InitialCondition
                                   * Referenced by: '<S30>/Memory'
                                   */
};

/* Real-time Model Data Structure */
struct tag_RTM_Model1PID_turn_T {
  const char_T *errorStatus;
  RTWLogInfo *rtwLogInfo;
  RTWSolverInfo solverInfo;
  X_Model1PID_turn_T *contStates;
  int_T *periodicContStateIndices;
  real_T *periodicContStateRanges;
  real_T *derivs;
  XDis_Model1PID_turn_T *contStateDisabled;
  boolean_T zCCacheNeedsReset;
  boolean_T derivCacheNeedsReset;
  boolean_T CTOutputIncnstWithState;
  real_T odeY[7];
  real_T odeF[3][7];
  ODE3_IntgData intgData;

  /*
   * Sizes:
   * The following substructure contains sizes information
   * for many of the model attributes such as inputs, outputs,
   * dwork, sample times, etc.
   */
  struct {
    int_T numContStates;
    int_T numPeriodicContStates;
    int_T numSampTimes;
  } Sizes;

  /*
   * Timing:
   * The following substructure contains information regarding
   * the timing information for the model.
   */
  struct {
    uint32_T clockTick0;
    uint32_T clockTickH0;
    time_T stepSize0;
    uint32_T clockTick1;
    uint32_T clockTickH1;
    time_T tStart;
    time_T tFinal;
    SimTimeStep simTimeStep;
    boolean_T stopRequestedFlag;
    time_T *t;
    time_T tArray[2];
  } Timing;
};

/* Block parameters (default storage) */
extern P_Model1PID_turn_T Model1PID_turn_P;

/* Block signals (default storage) */
extern B_Model1PID_turn_T Model1PID_turn_B;

/* Continuous states (default storage) */
extern X_Model1PID_turn_T Model1PID_turn_X;

/* Disabled states (default storage) */
extern XDis_Model1PID_turn_T Model1PID_turn_XDis;

/* Block states (default storage) */
extern DW_Model1PID_turn_T Model1PID_turn_DW;

/* External outputs (root outports fed by signals with default storage) */
extern ExtY_Model1PID_turn_T Model1PID_turn_Y;

/* Model entry point functions */
extern void Model1PID_turn_initialize(void);
extern void Model1PID_turn_step(void);
extern void Model1PID_turn_terminate(void);

/* Real-time Model object */
extern RT_MODEL_Model1PID_turn_T *const Model1PID_turn_M;

/*-
 * The generated code includes comments that allow you to trace directly
 * back to the appropriate location in the model.  The basic format
 * is <system>/block_name, where system is the system number (uniquely
 * assigned by Simulink) and block_name is the name of the block.
 *
 * Use the MATLAB hilite_system command to trace the generated code back
 * to the model.  For example,
 *
 * hilite_system('<S3>')    - opens system 3
 * hilite_system('<S3>/Kp') - opens and selects block Kp which resides in S3
 *
 * Here is the system hierarchy for this model
 *
 * '<Root>' : 'Model1PID_turn'
 * '<S1>'   : 'Model1PID_turn/Aircraft'
 * '<S2>'   : 'Model1PID_turn/PIDController'
 * '<S3>'   : 'Model1PID_turn/Pilot'
 * '<S4>'   : 'Model1PID_turn/fuelFlowcalc'
 * '<S5>'   : 'Model1PID_turn/fuelFlowcalc1'
 * '<S6>'   : 'Model1PID_turn/PIDController/Anti-windup'
 * '<S7>'   : 'Model1PID_turn/PIDController/D Gain'
 * '<S8>'   : 'Model1PID_turn/PIDController/Filter'
 * '<S9>'   : 'Model1PID_turn/PIDController/Filter ICs'
 * '<S10>'  : 'Model1PID_turn/PIDController/I Gain'
 * '<S11>'  : 'Model1PID_turn/PIDController/Ideal P Gain'
 * '<S12>'  : 'Model1PID_turn/PIDController/Ideal P Gain Fdbk'
 * '<S13>'  : 'Model1PID_turn/PIDController/Integrator'
 * '<S14>'  : 'Model1PID_turn/PIDController/Integrator ICs'
 * '<S15>'  : 'Model1PID_turn/PIDController/N Copy'
 * '<S16>'  : 'Model1PID_turn/PIDController/N Gain'
 * '<S17>'  : 'Model1PID_turn/PIDController/P Copy'
 * '<S18>'  : 'Model1PID_turn/PIDController/Parallel P Gain'
 * '<S19>'  : 'Model1PID_turn/PIDController/Reset Signal'
 * '<S20>'  : 'Model1PID_turn/PIDController/Saturation'
 * '<S21>'  : 'Model1PID_turn/PIDController/Saturation Fdbk'
 * '<S22>'  : 'Model1PID_turn/PIDController/Sum'
 * '<S23>'  : 'Model1PID_turn/PIDController/Sum Fdbk'
 * '<S24>'  : 'Model1PID_turn/PIDController/Tracking Mode'
 * '<S25>'  : 'Model1PID_turn/PIDController/Tracking Mode Sum'
 * '<S26>'  : 'Model1PID_turn/PIDController/Tsamp - Integral'
 * '<S27>'  : 'Model1PID_turn/PIDController/Tsamp - Ngain'
 * '<S28>'  : 'Model1PID_turn/PIDController/postSat Signal'
 * '<S29>'  : 'Model1PID_turn/PIDController/preSat Signal'
 * '<S30>'  : 'Model1PID_turn/PIDController/Anti-windup/Cont. Clamping Parallel'
 * '<S31>'  : 'Model1PID_turn/PIDController/Anti-windup/Cont. Clamping Parallel/Dead Zone'
 * '<S32>'  : 'Model1PID_turn/PIDController/Anti-windup/Cont. Clamping Parallel/Dead Zone/Enabled'
 * '<S33>'  : 'Model1PID_turn/PIDController/D Gain/Internal Parameters'
 * '<S34>'  : 'Model1PID_turn/PIDController/Filter/Cont. Filter'
 * '<S35>'  : 'Model1PID_turn/PIDController/Filter ICs/Internal IC - Filter'
 * '<S36>'  : 'Model1PID_turn/PIDController/I Gain/Internal Parameters'
 * '<S37>'  : 'Model1PID_turn/PIDController/Ideal P Gain/Passthrough'
 * '<S38>'  : 'Model1PID_turn/PIDController/Ideal P Gain Fdbk/Disabled'
 * '<S39>'  : 'Model1PID_turn/PIDController/Integrator/Continuous'
 * '<S40>'  : 'Model1PID_turn/PIDController/Integrator ICs/Internal IC'
 * '<S41>'  : 'Model1PID_turn/PIDController/N Copy/Disabled'
 * '<S42>'  : 'Model1PID_turn/PIDController/N Gain/Internal Parameters'
 * '<S43>'  : 'Model1PID_turn/PIDController/P Copy/Disabled'
 * '<S44>'  : 'Model1PID_turn/PIDController/Parallel P Gain/Internal Parameters'
 * '<S45>'  : 'Model1PID_turn/PIDController/Reset Signal/Disabled'
 * '<S46>'  : 'Model1PID_turn/PIDController/Saturation/Enabled'
 * '<S47>'  : 'Model1PID_turn/PIDController/Saturation Fdbk/Disabled'
 * '<S48>'  : 'Model1PID_turn/PIDController/Sum/Sum_PID'
 * '<S49>'  : 'Model1PID_turn/PIDController/Sum Fdbk/Disabled'
 * '<S50>'  : 'Model1PID_turn/PIDController/Tracking Mode/Disabled'
 * '<S51>'  : 'Model1PID_turn/PIDController/Tracking Mode Sum/Passthrough'
 * '<S52>'  : 'Model1PID_turn/PIDController/Tsamp - Integral/TsSignalSpecification'
 * '<S53>'  : 'Model1PID_turn/PIDController/Tsamp - Ngain/Passthrough'
 * '<S54>'  : 'Model1PID_turn/PIDController/postSat Signal/Forward_Path'
 * '<S55>'  : 'Model1PID_turn/PIDController/preSat Signal/Forward_Path'
 */
#endif                                 /* RTW_HEADER_Model1PID_turn_h_ */
