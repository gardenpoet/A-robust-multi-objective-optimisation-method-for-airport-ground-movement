/*
 * Model1PID_turn.c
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

#include "Model1PID_turn.h"
#include "rtwtypes.h"
#include "Model1PID_turn_private.h"
#include "rt_nonfinite.h"
#include <math.h>
#include <string.h>

/* Block signals (default storage) */
B_Model1PID_turn_T Model1PID_turn_B;

/* Continuous states */
X_Model1PID_turn_T Model1PID_turn_X;

/* Disabled State Vector */
XDis_Model1PID_turn_T Model1PID_turn_XDis;

/* Block states (default storage) */
DW_Model1PID_turn_T Model1PID_turn_DW;

/* External outputs (root outports fed by signals with default storage) */
ExtY_Model1PID_turn_T Model1PID_turn_Y;

/* Real-time model */
static RT_MODEL_Model1PID_turn_T Model1PID_turn_M_;
RT_MODEL_Model1PID_turn_T *const Model1PID_turn_M = &Model1PID_turn_M_;

/*
 * Time delay interpolation routine
 *
 * The linear interpolation is performed using the formula:
 *
 * (t2 - tMinusDelay)         (tMinusDelay - t1)
 * u(t)  =  ----------------- * u1  +  ------------------- * u2
 * (t2 - t1)                  (t2 - t1)
 */
real_T rt_TDelayInterpolate(
  real_T tMinusDelay,                 /* tMinusDelay = currentSimTime - delay */
  real_T tStart,
  real_T *uBuf,
  int_T bufSz,
  int_T *lastIdx,
  int_T oldestIdx,
  int_T newIdx,
  real_T initOutput,
  boolean_T discrete,
  boolean_T minorStepAndTAtLastMajorOutput)
{
  int_T i;
  real_T yout, t1, t2, u1, u2;
  real_T* tBuf = uBuf + bufSz;

  /*
   * If there is only one data point in the buffer, this data point must be
   * the t= 0 and tMinusDelay > t0, it ask for something unknown. The best
   * guess if initial output as well
   */
  if ((newIdx == 0) && (oldestIdx ==0 ) && (tMinusDelay > tStart))
    return initOutput;

  /*
   * If tMinusDelay is less than zero, should output initial value
   */
  if (tMinusDelay <= tStart)
    return initOutput;

  /* For fixed buffer extrapolation:
   * if tMinusDelay is small than the time at oldestIdx, if discrete, output
   * tailptr value,  else use tailptr and tailptr+1 value to extrapolate
   * It is also for fixed buffer. Note: The same condition can happen for transport delay block where
   * use tStart and and t[tail] other than using t[tail] and t[tail+1].
   * See below
   */
  if ((tMinusDelay <= tBuf[oldestIdx] ) ) {
    if (discrete) {
      return(uBuf[oldestIdx]);
    } else {
      int_T tempIdx= oldestIdx + 1;
      if (oldestIdx == bufSz-1)
        tempIdx = 0;
      t1= tBuf[oldestIdx];
      t2= tBuf[tempIdx];
      u1= uBuf[oldestIdx];
      u2= uBuf[tempIdx];
      if (t2 == t1) {
        if (tMinusDelay >= t2) {
          yout = u2;
        } else {
          yout = u1;
        }
      } else {
        real_T f1 = (t2-tMinusDelay) / (t2-t1);
        real_T f2 = 1.0 - f1;

        /*
         * Use Lagrange's interpolation formula.  Exact outputs at t1, t2.
         */
        yout = f1*u1 + f2*u2;
      }

      return yout;
    }
  }

  /*
   * When block does not have direct feedthrough, we use the table of
   * values to extrapolate off the end of the table for delays that are less
   * than 0 (less then step size).  This is not completely accurate.  The
   * chain of events is as follows for a given time t.  Major output - look
   * in table.  Update - add entry to table.  Now, if we call the output at
   * time t again, there is a new entry in the table. For very small delays,
   * this means that we will have a different answer from the previous call
   * to the output fcn at the same time t.  The following code prevents this
   * from happening.
   */
  if (minorStepAndTAtLastMajorOutput) {
    /* pretend that the new entry has not been added to table */
    if (newIdx != 0) {
      if (*lastIdx == newIdx) {
        (*lastIdx)--;
      }

      newIdx--;
    } else {
      if (*lastIdx == newIdx) {
        *lastIdx = bufSz-1;
      }

      newIdx = bufSz - 1;
    }
  }

  i = *lastIdx;
  if (tBuf[i] < tMinusDelay) {
    /* Look forward starting at last index */
    while (tBuf[i] < tMinusDelay) {
      /* May occur if the delay is less than step-size - extrapolate */
      if (i == newIdx)
        break;
      i = ( i < (bufSz-1) ) ? (i+1) : 0;/* move through buffer */
    }
  } else {
    /*
     * Look backwards starting at last index which can happen when the
     * delay time increases.
     */
    while (tBuf[i] >= tMinusDelay) {
      /*
       * Due to the entry condition at top of function, we
       * should never hit the end.
       */
      i = (i > 0) ? i-1 : (bufSz-1);   /* move through buffer */
    }

    i = ( i < (bufSz-1) ) ? (i+1) : 0;
  }

  *lastIdx = i;
  if (discrete) {
    /*
     * tempEps = 128 * eps;
     * localEps = max(tempEps, tempEps*fabs(tBuf[i]))/2;
     */
    double tempEps = (DBL_EPSILON) * 128.0;
    double localEps = tempEps * fabs(tBuf[i]);
    if (tempEps > localEps) {
      localEps = tempEps;
    }

    localEps = localEps / 2.0;
    if (tMinusDelay >= (tBuf[i] - localEps)) {
      yout = uBuf[i];
    } else {
      if (i == 0) {
        yout = uBuf[bufSz-1];
      } else {
        yout = uBuf[i-1];
      }
    }
  } else {
    if (i == 0) {
      t1 = tBuf[bufSz-1];
      u1 = uBuf[bufSz-1];
    } else {
      t1 = tBuf[i-1];
      u1 = uBuf[i-1];
    }

    t2 = tBuf[i];
    u2 = uBuf[i];
    if (t2 == t1) {
      if (tMinusDelay >= t2) {
        yout = u2;
      } else {
        yout = u1;
      }
    } else {
      real_T f1 = (t2-tMinusDelay) / (t2-t1);
      real_T f2 = 1.0 - f1;

      /*
       * Use Lagrange's interpolation formula.  Exact outputs at t1, t2.
       */
      yout = f1*u1 + f2*u2;
    }
  }

  return(yout);
}

/*
 * This function updates continuous states using the ODE3 fixed-step
 * solver algorithm
 */
static void rt_ertODEUpdateContinuousStates(RTWSolverInfo *si )
{
  /* Solver Matrices */
  static const real_T rt_ODE3_A[3] = {
    1.0/2.0, 3.0/4.0, 1.0
  };

  static const real_T rt_ODE3_B[3][3] = {
    { 1.0/2.0, 0.0, 0.0 },

    { 0.0, 3.0/4.0, 0.0 },

    { 2.0/9.0, 1.0/3.0, 4.0/9.0 }
  };

  time_T t = rtsiGetT(si);
  time_T tnew = rtsiGetSolverStopTime(si);
  time_T h = rtsiGetStepSize(si);
  real_T *x = rtsiGetContStates(si);
  ODE3_IntgData *id = (ODE3_IntgData *)rtsiGetSolverData(si);
  real_T *y = id->y;
  real_T *f0 = id->f[0];
  real_T *f1 = id->f[1];
  real_T *f2 = id->f[2];
  real_T hB[3];
  int_T i;
  int_T nXc = 7;
  rtsiSetSimTimeStep(si,MINOR_TIME_STEP);

  /* Save the state values at time t in y, we'll use x as ynew. */
  (void) memcpy(y, x,
                (uint_T)nXc*sizeof(real_T));

  /* Assumes that rtsiSetT and ModelOutputs are up-to-date */
  /* f0 = f(t,y) */
  rtsiSetdX(si, f0);
  Model1PID_turn_derivatives();

  /* f(:,2) = feval(odefile, t + hA(1), y + f*hB(:,1), args(:)(*)); */
  hB[0] = h * rt_ODE3_B[0][0];
  for (i = 0; i < nXc; i++) {
    x[i] = y[i] + (f0[i]*hB[0]);
  }

  rtsiSetT(si, t + h*rt_ODE3_A[0]);
  rtsiSetdX(si, f1);
  Model1PID_turn_step();
  Model1PID_turn_derivatives();

  /* f(:,3) = feval(odefile, t + hA(2), y + f*hB(:,2), args(:)(*)); */
  for (i = 0; i <= 1; i++) {
    hB[i] = h * rt_ODE3_B[1][i];
  }

  for (i = 0; i < nXc; i++) {
    x[i] = y[i] + (f0[i]*hB[0] + f1[i]*hB[1]);
  }

  rtsiSetT(si, t + h*rt_ODE3_A[1]);
  rtsiSetdX(si, f2);
  Model1PID_turn_step();
  Model1PID_turn_derivatives();

  /* tnew = t + hA(3);
     ynew = y + f*hB(:,3); */
  for (i = 0; i <= 2; i++) {
    hB[i] = h * rt_ODE3_B[2][i];
  }

  for (i = 0; i < nXc; i++) {
    x[i] = y[i] + (f0[i]*hB[0] + f1[i]*hB[1] + f2[i]*hB[2]);
  }

  rtsiSetT(si, tnew);
  rtsiSetSimTimeStep(si,MAJOR_TIME_STEP);
}

/*
 * Output and update for atomic system:
 *    '<Root>/fuelFlowcalc'
 *    '<Root>/fuelFlowcalc1'
 */
void Model1PID_turn_fuelFlowcalc(real_T rtu_u, B_fuelFlowcalc_Model1PID_turn_T
  *localB)
{
  /* MATLAB Function 'fuelFlowcalc': '<S4>:1' */
  /* '<S4>:1:6' */
  /* '<S4>:1:11' */
  if (rtu_u > 0.0001) {
    /* '<S4>:1:14' */
    /* '<S4>:1:16' */
    /* '<S4>:1:23' */
    /* '<S4>:1:27' */
    /* '<S4>:1:29' */
    /* '<S4>:1:30' */
    localB->y = (((230000.0 * rtu_u + 33845.0) / 574000.0 - 0.07) *
                 2.1565217391304348 + 0.228) * 2.0;
  } else {
    /* '<S4>:1:18' */
    /* '<S4>:1:23' */
    /* '<S4>:1:27' */
    /* '<S4>:1:29' */
    /* '<S4>:1:30' */
    localB->y = 0.36973913043478263;
  }
}

/* Model step function */
void Model1PID_turn_step(void)
{
  /* local block i/o variables */
  real_T rtb_Derivative1;
  real_T rtb_Derivative2;
  real_T rtb_Sum_b;
  if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    /* set solver stop time */
    if (!(Model1PID_turn_M->Timing.clockTick0+1)) {
      rtsiSetSolverStopTime(&Model1PID_turn_M->solverInfo,
                            ((Model1PID_turn_M->Timing.clockTickH0 + 1) *
        Model1PID_turn_M->Timing.stepSize0 * 4294967296.0));
    } else {
      rtsiSetSolverStopTime(&Model1PID_turn_M->solverInfo,
                            ((Model1PID_turn_M->Timing.clockTick0 + 1) *
        Model1PID_turn_M->Timing.stepSize0 +
        Model1PID_turn_M->Timing.clockTickH0 *
        Model1PID_turn_M->Timing.stepSize0 * 4294967296.0));
    }
  }                                    /* end MajorTimeStep */

  /* Update absolute time of base rate at minor time step */
  if (rtmIsMinorTimeStep(Model1PID_turn_M)) {
    Model1PID_turn_M->Timing.t[0] = rtsiGetT(&Model1PID_turn_M->solverInfo);
  }

  {
    real_T rtb_Derivative;
    real_T rtb_SignPreIntegrator;
    real_T rtb_ZeroGain;
    real_T tmp;
    real_T tmp_1;
    real_T *lastU;
    int32_T tmp_0;
    int32_T tmp_2;

    /* Integrator: '<S1>/Integrator1' */
    Model1PID_turn_B.Integrator1 = Model1PID_turn_X.Integrator1_CSTATE;

    /* Outport: '<Root>/Out1' */
    Model1PID_turn_Y.xout = Model1PID_turn_B.Integrator1;

    /* Integrator: '<Root>/Integrator' */
    Model1PID_turn_B.Integrator = Model1PID_turn_X.Integrator_CSTATE;

    /* Outport: '<Root>/Out2' */
    Model1PID_turn_Y.xin = Model1PID_turn_B.Integrator;

    /* Derivative: '<Root>/Derivative' incorporates:
     *  Derivative: '<Root>/Derivative1'
     *  Derivative: '<Root>/Derivative2'
     *  Derivative: '<S3>/Derivative'
     */
    tmp = Model1PID_turn_M->Timing.t[0];
    if ((Model1PID_turn_DW.TimeStampA >= tmp) && (Model1PID_turn_DW.TimeStampB >=
         tmp)) {
      /* Derivative: '<Root>/Derivative' */
      Model1PID_turn_B.Derivative = 0.0;
    } else {
      rtb_ZeroGain = Model1PID_turn_DW.TimeStampA;
      lastU = &Model1PID_turn_DW.LastUAtTimeA;
      if (Model1PID_turn_DW.TimeStampA < Model1PID_turn_DW.TimeStampB) {
        if (Model1PID_turn_DW.TimeStampB < tmp) {
          rtb_ZeroGain = Model1PID_turn_DW.TimeStampB;
          lastU = &Model1PID_turn_DW.LastUAtTimeB;
        }
      } else if (Model1PID_turn_DW.TimeStampA >= tmp) {
        rtb_ZeroGain = Model1PID_turn_DW.TimeStampB;
        lastU = &Model1PID_turn_DW.LastUAtTimeB;
      }

      /* Derivative: '<Root>/Derivative' */
      Model1PID_turn_B.Derivative = (Model1PID_turn_B.Integrator1 - *lastU) /
        (tmp - rtb_ZeroGain);
    }

    /* End of Derivative: '<Root>/Derivative' */

    /* Outport: '<Root>/Out3' */
    Model1PID_turn_Y.sout = Model1PID_turn_B.Derivative;

    /* Sum: '<Root>/Sum1' */
    Model1PID_turn_B.Sum1 = Model1PID_turn_B.Integrator -
      Model1PID_turn_B.Integrator1;

    /* Gain: '<S42>/Filter Coefficient' incorporates:
     *  Gain: '<S33>/Derivative Gain'
     *  Integrator: '<S34>/Filter'
     *  Sum: '<S34>/SumD'
     */
    Model1PID_turn_B.FilterCoefficient = (Model1PID_turn_P.PIDController_D *
      Model1PID_turn_B.Sum1 - Model1PID_turn_X.Filter_CSTATE) *
      Model1PID_turn_P.PIDController_N;

    /* Sum: '<S48>/Sum' incorporates:
     *  Gain: '<S44>/Proportional Gain'
     *  Integrator: '<S39>/Integrator'
     */
    rtb_SignPreIntegrator = (Model1PID_turn_P.PIDController_P *
      Model1PID_turn_B.Sum1 + Model1PID_turn_X.Integrator_CSTATE_f) +
      Model1PID_turn_B.FilterCoefficient;

    /* Saturate: '<S46>/Saturation' */
    if (rtb_SignPreIntegrator > Model1PID_turn_P.PIDController_UpperSaturationLi)
    {
      /* Saturate: '<S46>/Saturation' */
      Model1PID_turn_B.Saturation =
        Model1PID_turn_P.PIDController_UpperSaturationLi;
    } else if (rtb_SignPreIntegrator <
               Model1PID_turn_P.PIDController_LowerSaturationLi) {
      /* Saturate: '<S46>/Saturation' */
      Model1PID_turn_B.Saturation =
        Model1PID_turn_P.PIDController_LowerSaturationLi;
    } else {
      /* Saturate: '<S46>/Saturation' */
      Model1PID_turn_B.Saturation = rtb_SignPreIntegrator;
    }

    /* End of Saturate: '<S46>/Saturation' */

    /* Outport: '<Root>/Out4' */
    Model1PID_turn_Y.deltax = Model1PID_turn_B.Saturation;

    /* Outport: '<Root>/Out5' incorporates:
     *  Integrator: '<Root>/Integrator1'
     */
    Model1PID_turn_Y.fuelref = Model1PID_turn_X.Integrator1_CSTATE_h;

    /* Outport: '<Root>/Out6' incorporates:
     *  Integrator: '<Root>/Integrator2'
     */
    Model1PID_turn_Y.fuelreal = Model1PID_turn_X.Integrator2_CSTATE;
    if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    }

    /* FromWorkspace: '<Root>/From Workspace' */
    {
      real_T *pDataValues = (real_T *)
        Model1PID_turn_DW.FromWorkspace_PWORK.DataPtr;
      real_T *pTimeValues = (real_T *)
        Model1PID_turn_DW.FromWorkspace_PWORK.TimePtr;
      int_T currTimeIndex = Model1PID_turn_DW.FromWorkspace_IWORK.PrevIndex;
      real_T t = Model1PID_turn_M->Timing.t[0];
      if (t >= pTimeValues[21]) {
        Model1PID_turn_B.FromWorkspace = pDataValues[21];
      } else {
        /* Get index */
        if (t <= pTimeValues[0]) {
          currTimeIndex = 0;
        } else if (t >= pTimeValues[21]) {
          currTimeIndex = 20;
        } else {
          if (t < pTimeValues[currTimeIndex]) {
            while (t < pTimeValues[currTimeIndex]) {
              currTimeIndex--;
            }
          } else {
            while (t >= pTimeValues[currTimeIndex + 1]) {
              currTimeIndex++;
            }
          }
        }

        Model1PID_turn_DW.FromWorkspace_IWORK.PrevIndex = currTimeIndex;

        /* Post output */
        {
          real_T t1 = pTimeValues[currTimeIndex];
          real_T t2 = pTimeValues[currTimeIndex + 1];
          if (t1 == t2) {
            if (t < t1) {
              Model1PID_turn_B.FromWorkspace = pDataValues[currTimeIndex];
            } else {
              Model1PID_turn_B.FromWorkspace = pDataValues[currTimeIndex + 1];
            }
          } else {
            real_T f1 = (t2 - t) / (t2 - t1);
            real_T f2 = 1.0 - f1;
            real_T d1;
            real_T d2;
            int_T TimeIndex = currTimeIndex;
            d1 = pDataValues[TimeIndex];
            d2 = pDataValues[TimeIndex + 1];
            Model1PID_turn_B.FromWorkspace = (real_T) rtInterpolate(d1, d2, f1,
              f2);
            pDataValues += 22;
          }
        }
      }
    }

    if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    }

    /* TransportDelay: '<S3>/Delay' */
    {
      real_T **uBuffer = (real_T**)&Model1PID_turn_DW.Delay_PWORK.TUbufferPtrs[0];
      real_T simTime = Model1PID_turn_M->Timing.t[0];
      real_T tMinusDelay = simTime - Model1PID_turn_P.Delay_Delay;
      Model1PID_turn_B.Delay = rt_TDelayInterpolate(
        tMinusDelay,
        0.0,
        *uBuffer,
        Model1PID_turn_DW.Delay_IWORK.CircularBufSize,
        &Model1PID_turn_DW.Delay_IWORK.Last,
        Model1PID_turn_DW.Delay_IWORK.Tail,
        Model1PID_turn_DW.Delay_IWORK.Head,
        (Model1PID_turn_P.Delay_InitOutput),
        0,
        0);
    }

    if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    }

    /* Integrator: '<S1>/Integrator Limited' */
    /* Limited  Integrator  */
    if (Model1PID_turn_X.IntegratorLimited_CSTATE >=
        Model1PID_turn_P.IntegratorLimited_UpperSat) {
      Model1PID_turn_X.IntegratorLimited_CSTATE =
        Model1PID_turn_P.IntegratorLimited_UpperSat;
    } else if (Model1PID_turn_X.IntegratorLimited_CSTATE <=
               Model1PID_turn_P.IntegratorLimited_LowerSat) {
      Model1PID_turn_X.IntegratorLimited_CSTATE =
        Model1PID_turn_P.IntegratorLimited_LowerSat;
    }

    /* Integrator: '<S1>/Integrator Limited' */
    Model1PID_turn_B.IntegratorLimited =
      Model1PID_turn_X.IntegratorLimited_CSTATE;

    /* Gain: '<S1>/Gain1' incorporates:
     *  Gain: '<S1>/Gain'
     *  Gain: '<S1>/Gain2'
     *  Sum: '<S1>/Sum'
     */
    Model1PID_turn_B.Gain1 = (Model1PID_turn_P.Gain_Gain *
      Model1PID_turn_B.Delay - Model1PID_turn_P.Gain2_Gain *
      Model1PID_turn_B.IntegratorLimited) * Model1PID_turn_P.Gain1_Gain;

    /* Derivative: '<Root>/Derivative1' */
    if ((Model1PID_turn_DW.TimeStampA_i >= tmp) &&
        (Model1PID_turn_DW.TimeStampB_b >= tmp)) {
      /* Derivative: '<Root>/Derivative1' */
      rtb_Derivative1 = 0.0;
    } else {
      rtb_ZeroGain = Model1PID_turn_DW.TimeStampA_i;
      lastU = &Model1PID_turn_DW.LastUAtTimeA_l;
      if (Model1PID_turn_DW.TimeStampA_i < Model1PID_turn_DW.TimeStampB_b) {
        if (Model1PID_turn_DW.TimeStampB_b < tmp) {
          rtb_ZeroGain = Model1PID_turn_DW.TimeStampB_b;
          lastU = &Model1PID_turn_DW.LastUAtTimeB_k;
        }
      } else if (Model1PID_turn_DW.TimeStampA_i >= tmp) {
        rtb_ZeroGain = Model1PID_turn_DW.TimeStampB_b;
        lastU = &Model1PID_turn_DW.LastUAtTimeB_k;
      }

      /* Derivative: '<Root>/Derivative1' */
      rtb_Derivative1 = (Model1PID_turn_B.FromWorkspace - *lastU) / (tmp -
        rtb_ZeroGain);
    }

    /* Derivative: '<Root>/Derivative2' */
    if ((Model1PID_turn_DW.TimeStampA_g >= tmp) &&
        (Model1PID_turn_DW.TimeStampB_d >= tmp)) {
      /* Derivative: '<Root>/Derivative2' */
      rtb_Derivative2 = 0.0;
    } else {
      rtb_ZeroGain = Model1PID_turn_DW.TimeStampA_g;
      lastU = &Model1PID_turn_DW.LastUAtTimeA_b;
      if (Model1PID_turn_DW.TimeStampA_g < Model1PID_turn_DW.TimeStampB_d) {
        if (Model1PID_turn_DW.TimeStampB_d < tmp) {
          rtb_ZeroGain = Model1PID_turn_DW.TimeStampB_d;
          lastU = &Model1PID_turn_DW.LastUAtTimeB_c;
        }
      } else if (Model1PID_turn_DW.TimeStampA_g >= tmp) {
        rtb_ZeroGain = Model1PID_turn_DW.TimeStampB_d;
        lastU = &Model1PID_turn_DW.LastUAtTimeB_c;
      }

      /* Derivative: '<Root>/Derivative2' */
      rtb_Derivative2 = (Model1PID_turn_B.Derivative - *lastU) / (tmp -
        rtb_ZeroGain);
    }

    /* Gain: '<S30>/ZeroGain' */
    rtb_ZeroGain = Model1PID_turn_P.ZeroGain_Gain * rtb_SignPreIntegrator;

    /* DeadZone: '<S32>/DeadZone' */
    if (rtb_SignPreIntegrator > Model1PID_turn_P.PIDController_UpperSaturationLi)
    {
      rtb_SignPreIntegrator -= Model1PID_turn_P.PIDController_UpperSaturationLi;
    } else if (rtb_SignPreIntegrator >=
               Model1PID_turn_P.PIDController_LowerSaturationLi) {
      rtb_SignPreIntegrator = 0.0;
    } else {
      rtb_SignPreIntegrator -= Model1PID_turn_P.PIDController_LowerSaturationLi;
    }

    /* End of DeadZone: '<S32>/DeadZone' */

    /* Gain: '<S36>/Integral Gain' */
    rtb_Derivative = Model1PID_turn_P.PIDController_I * Model1PID_turn_B.Sum1;

    /* Signum: '<S30>/SignPreSat' */
    if (rtIsNaN(rtb_SignPreIntegrator)) {
      /* DataTypeConversion: '<S30>/DataTypeConv1' */
      tmp_1 = (rtNaN);
    } else if (rtb_SignPreIntegrator < 0.0) {
      /* DataTypeConversion: '<S30>/DataTypeConv1' */
      tmp_1 = -1.0;
    } else {
      /* DataTypeConversion: '<S30>/DataTypeConv1' */
      tmp_1 = (rtb_SignPreIntegrator > 0.0);
    }

    /* End of Signum: '<S30>/SignPreSat' */

    /* DataTypeConversion: '<S30>/DataTypeConv1' */
    if (rtIsNaN(tmp_1)) {
      tmp_0 = 0;
    } else {
      tmp_0 = (int32_T)fmod(tmp_1, 256.0);
    }

    /* Signum: '<S30>/SignPreIntegrator' */
    if (rtIsNaN(rtb_Derivative)) {
      /* DataTypeConversion: '<S30>/DataTypeConv2' */
      tmp_1 = (rtNaN);
    } else if (rtb_Derivative < 0.0) {
      /* DataTypeConversion: '<S30>/DataTypeConv2' */
      tmp_1 = -1.0;
    } else {
      /* DataTypeConversion: '<S30>/DataTypeConv2' */
      tmp_1 = (rtb_Derivative > 0.0);
    }

    /* End of Signum: '<S30>/SignPreIntegrator' */

    /* DataTypeConversion: '<S30>/DataTypeConv2' */
    if (rtIsNaN(tmp_1)) {
      tmp_2 = 0;
    } else {
      tmp_2 = (int32_T)fmod(tmp_1, 256.0);
    }

    /* Logic: '<S30>/AND3' incorporates:
     *  DataTypeConversion: '<S30>/DataTypeConv1'
     *  DataTypeConversion: '<S30>/DataTypeConv2'
     *  RelationalOperator: '<S30>/Equal1'
     *  RelationalOperator: '<S30>/NotEqual'
     */
    Model1PID_turn_B.AND3 = ((rtb_ZeroGain != rtb_SignPreIntegrator) && ((tmp_0 <
      0 ? (int32_T)(int8_T)-(int8_T)(uint8_T)-(real_T)tmp_0 : tmp_0) == (tmp_2 <
      0 ? (int32_T)(int8_T)-(int8_T)(uint8_T)-(real_T)tmp_2 : tmp_2)));
    if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
      /* Memory: '<S30>/Memory' */
      Model1PID_turn_B.Memory = Model1PID_turn_DW.Memory_PreviousInput;
    }

    /* Switch: '<S30>/Switch' */
    if (Model1PID_turn_B.Memory) {
      /* Switch: '<S30>/Switch' incorporates:
       *  Constant: '<S30>/Constant1'
       */
      Model1PID_turn_B.Switch = Model1PID_turn_P.Constant1_Value;
    } else {
      /* Switch: '<S30>/Switch' */
      Model1PID_turn_B.Switch = rtb_Derivative;
    }

    /* End of Switch: '<S30>/Switch' */

    /* Derivative: '<S3>/Derivative' */
    if ((Model1PID_turn_DW.TimeStampA_h >= tmp) &&
        (Model1PID_turn_DW.TimeStampB_ba >= tmp)) {
      rtb_Derivative = 0.0;
    } else {
      rtb_ZeroGain = Model1PID_turn_DW.TimeStampA_h;
      lastU = &Model1PID_turn_DW.LastUAtTimeA_bn;
      if (Model1PID_turn_DW.TimeStampA_h < Model1PID_turn_DW.TimeStampB_ba) {
        if (Model1PID_turn_DW.TimeStampB_ba < tmp) {
          rtb_ZeroGain = Model1PID_turn_DW.TimeStampB_ba;
          lastU = &Model1PID_turn_DW.LastUAtTimeB_d;
        }
      } else if (Model1PID_turn_DW.TimeStampA_h >= tmp) {
        rtb_ZeroGain = Model1PID_turn_DW.TimeStampB_ba;
        lastU = &Model1PID_turn_DW.LastUAtTimeB_d;
      }

      rtb_Derivative = (Model1PID_turn_B.Saturation - *lastU) / (tmp -
        rtb_ZeroGain);
    }

    /* Sum: '<S3>/Sum' incorporates:
     *  Gain: '<S3>/Gain1'
     *  Gain: '<S3>/Gain2'
     */
    rtb_Sum_b = Model1PID_turn_P.Gain1_Gain_j * Model1PID_turn_B.Saturation +
      Model1PID_turn_P.Gain2_Gain_g * rtb_Derivative;

    /* MATLAB Function: '<Root>/fuelFlowcalc' */
    Model1PID_turn_fuelFlowcalc(rtb_Derivative1,
      &Model1PID_turn_B.sf_fuelFlowcalc);

    /* MATLAB Function: '<Root>/fuelFlowcalc1' */
    Model1PID_turn_fuelFlowcalc(rtb_Derivative2,
      &Model1PID_turn_B.sf_fuelFlowcalc1);
  }

  if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    /* Matfile logging */
    rt_UpdateTXYLogVars(Model1PID_turn_M->rtwLogInfo,
                        (Model1PID_turn_M->Timing.t));
  }                                    /* end MajorTimeStep */

  if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    real_T *lastU;

    /* Update for Derivative: '<Root>/Derivative' */
    if (Model1PID_turn_DW.TimeStampA == (rtInf)) {
      Model1PID_turn_DW.TimeStampA = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA;
    } else if (Model1PID_turn_DW.TimeStampB == (rtInf)) {
      Model1PID_turn_DW.TimeStampB = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB;
    } else if (Model1PID_turn_DW.TimeStampA < Model1PID_turn_DW.TimeStampB) {
      Model1PID_turn_DW.TimeStampA = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA;
    } else {
      Model1PID_turn_DW.TimeStampB = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB;
    }

    *lastU = Model1PID_turn_B.Integrator1;

    /* End of Update for Derivative: '<Root>/Derivative' */

    /* Update for TransportDelay: '<S3>/Delay' */
    {
      real_T **uBuffer = (real_T**)&Model1PID_turn_DW.Delay_PWORK.TUbufferPtrs[0];
      real_T simTime = Model1PID_turn_M->Timing.t[0];
      Model1PID_turn_DW.Delay_IWORK.Head = ((Model1PID_turn_DW.Delay_IWORK.Head <
        (Model1PID_turn_DW.Delay_IWORK.CircularBufSize-1)) ?
        (Model1PID_turn_DW.Delay_IWORK.Head+1) : 0);
      if (Model1PID_turn_DW.Delay_IWORK.Head ==
          Model1PID_turn_DW.Delay_IWORK.Tail) {
        Model1PID_turn_DW.Delay_IWORK.Tail =
          ((Model1PID_turn_DW.Delay_IWORK.Tail <
            (Model1PID_turn_DW.Delay_IWORK.CircularBufSize-1)) ?
           (Model1PID_turn_DW.Delay_IWORK.Tail+1) : 0);
      }

      (*uBuffer + Model1PID_turn_DW.Delay_IWORK.CircularBufSize)
        [Model1PID_turn_DW.Delay_IWORK.Head] = simTime;
      (*uBuffer)[Model1PID_turn_DW.Delay_IWORK.Head] = rtb_Sum_b;
    }

    /* Update for Derivative: '<Root>/Derivative1' */
    if (Model1PID_turn_DW.TimeStampA_i == (rtInf)) {
      Model1PID_turn_DW.TimeStampA_i = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA_l;
    } else if (Model1PID_turn_DW.TimeStampB_b == (rtInf)) {
      Model1PID_turn_DW.TimeStampB_b = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB_k;
    } else if (Model1PID_turn_DW.TimeStampA_i < Model1PID_turn_DW.TimeStampB_b)
    {
      Model1PID_turn_DW.TimeStampA_i = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA_l;
    } else {
      Model1PID_turn_DW.TimeStampB_b = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB_k;
    }

    *lastU = Model1PID_turn_B.FromWorkspace;

    /* End of Update for Derivative: '<Root>/Derivative1' */

    /* Update for Derivative: '<Root>/Derivative2' */
    if (Model1PID_turn_DW.TimeStampA_g == (rtInf)) {
      Model1PID_turn_DW.TimeStampA_g = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA_b;
    } else if (Model1PID_turn_DW.TimeStampB_d == (rtInf)) {
      Model1PID_turn_DW.TimeStampB_d = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB_c;
    } else if (Model1PID_turn_DW.TimeStampA_g < Model1PID_turn_DW.TimeStampB_d)
    {
      Model1PID_turn_DW.TimeStampA_g = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA_b;
    } else {
      Model1PID_turn_DW.TimeStampB_d = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB_c;
    }

    *lastU = Model1PID_turn_B.Derivative;

    /* End of Update for Derivative: '<Root>/Derivative2' */
    if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
      /* Update for Memory: '<S30>/Memory' */
      Model1PID_turn_DW.Memory_PreviousInput = Model1PID_turn_B.AND3;
    }

    /* Update for Derivative: '<S3>/Derivative' */
    if (Model1PID_turn_DW.TimeStampA_h == (rtInf)) {
      Model1PID_turn_DW.TimeStampA_h = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA_bn;
    } else if (Model1PID_turn_DW.TimeStampB_ba == (rtInf)) {
      Model1PID_turn_DW.TimeStampB_ba = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB_d;
    } else if (Model1PID_turn_DW.TimeStampA_h < Model1PID_turn_DW.TimeStampB_ba)
    {
      Model1PID_turn_DW.TimeStampA_h = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeA_bn;
    } else {
      Model1PID_turn_DW.TimeStampB_ba = Model1PID_turn_M->Timing.t[0];
      lastU = &Model1PID_turn_DW.LastUAtTimeB_d;
    }

    *lastU = Model1PID_turn_B.Saturation;

    /* End of Update for Derivative: '<S3>/Derivative' */
  }                                    /* end MajorTimeStep */

  if (rtmIsMajorTimeStep(Model1PID_turn_M)) {
    /* signal main to stop simulation */
    {                                  /* Sample time: [0.0s, 0.0s] */
      if ((rtmGetTFinal(Model1PID_turn_M)!=-1) &&
          !((rtmGetTFinal(Model1PID_turn_M)-
             (((Model1PID_turn_M->Timing.clockTick1+
                Model1PID_turn_M->Timing.clockTickH1* 4294967296.0)) * 0.05)) >
            (((Model1PID_turn_M->Timing.clockTick1+
               Model1PID_turn_M->Timing.clockTickH1* 4294967296.0)) * 0.05) *
            (DBL_EPSILON))) {
        rtmSetErrorStatus(Model1PID_turn_M, "Simulation finished");
      }
    }

    rt_ertODEUpdateContinuousStates(&Model1PID_turn_M->solverInfo);

    /* Update absolute time for base rate */
    /* The "clockTick0" counts the number of times the code of this task has
     * been executed. The absolute time is the multiplication of "clockTick0"
     * and "Timing.stepSize0". Size of "clockTick0" ensures timer will not
     * overflow during the application lifespan selected.
     * Timer of this task consists of two 32 bit unsigned integers.
     * The two integers represent the low bits Timing.clockTick0 and the high bits
     * Timing.clockTickH0. When the low bit overflows to 0, the high bits increment.
     */
    if (!(++Model1PID_turn_M->Timing.clockTick0)) {
      ++Model1PID_turn_M->Timing.clockTickH0;
    }

    Model1PID_turn_M->Timing.t[0] = rtsiGetSolverStopTime
      (&Model1PID_turn_M->solverInfo);

    {
      /* Update absolute timer for sample time: [0.05s, 0.0s] */
      /* The "clockTick1" counts the number of times the code of this task has
       * been executed. The resolution of this integer timer is 0.05, which is the step size
       * of the task. Size of "clockTick1" ensures timer will not overflow during the
       * application lifespan selected.
       * Timer of this task consists of two 32 bit unsigned integers.
       * The two integers represent the low bits Timing.clockTick1 and the high bits
       * Timing.clockTickH1. When the low bit overflows to 0, the high bits increment.
       */
      Model1PID_turn_M->Timing.clockTick1++;
      if (!Model1PID_turn_M->Timing.clockTick1) {
        Model1PID_turn_M->Timing.clockTickH1++;
      }
    }
  }                                    /* end MajorTimeStep */
}

/* Derivatives for root system: '<Root>' */
void Model1PID_turn_derivatives(void)
{
  XDot_Model1PID_turn_T *_rtXdot;
  boolean_T lsat;
  boolean_T usat;
  _rtXdot = ((XDot_Model1PID_turn_T *) Model1PID_turn_M->derivs);

  /* Derivatives for Integrator: '<S1>/Integrator1' */
  _rtXdot->Integrator1_CSTATE = Model1PID_turn_B.IntegratorLimited;

  /* Derivatives for Integrator: '<Root>/Integrator' */
  _rtXdot->Integrator_CSTATE = Model1PID_turn_B.FromWorkspace;

  /* Derivatives for Integrator: '<S39>/Integrator' */
  _rtXdot->Integrator_CSTATE_f = Model1PID_turn_B.Switch;

  /* Derivatives for Integrator: '<S34>/Filter' */
  _rtXdot->Filter_CSTATE = Model1PID_turn_B.FilterCoefficient;

  /* Derivatives for Integrator: '<Root>/Integrator1' */
  _rtXdot->Integrator1_CSTATE_h = Model1PID_turn_B.sf_fuelFlowcalc.y;

  /* Derivatives for Integrator: '<Root>/Integrator2' */
  _rtXdot->Integrator2_CSTATE = Model1PID_turn_B.sf_fuelFlowcalc1.y;

  /* Derivatives for Integrator: '<S1>/Integrator Limited' */
  lsat = (Model1PID_turn_X.IntegratorLimited_CSTATE <=
          Model1PID_turn_P.IntegratorLimited_LowerSat);
  usat = (Model1PID_turn_X.IntegratorLimited_CSTATE >=
          Model1PID_turn_P.IntegratorLimited_UpperSat);
  if (((!lsat) && (!usat)) || (lsat && (Model1PID_turn_B.Gain1 > 0.0)) || (usat &&
       (Model1PID_turn_B.Gain1 < 0.0))) {
    _rtXdot->IntegratorLimited_CSTATE = Model1PID_turn_B.Gain1;
  } else {
    /* in saturation */
    _rtXdot->IntegratorLimited_CSTATE = 0.0;
  }

  /* End of Derivatives for Integrator: '<S1>/Integrator Limited' */
}

/* Model initialize function */
void Model1PID_turn_initialize(void)
{
  /* Registration code */

  /* initialize non-finites */
  rt_InitInfAndNaN(sizeof(real_T));

  /* initialize real-time model */
  (void) memset((void *)Model1PID_turn_M, 0,
                sizeof(RT_MODEL_Model1PID_turn_T));

  {
    /* Setup solver object */
    rtsiSetSimTimeStepPtr(&Model1PID_turn_M->solverInfo,
                          &Model1PID_turn_M->Timing.simTimeStep);
    rtsiSetTPtr(&Model1PID_turn_M->solverInfo, &rtmGetTPtr(Model1PID_turn_M));
    rtsiSetStepSizePtr(&Model1PID_turn_M->solverInfo,
                       &Model1PID_turn_M->Timing.stepSize0);
    rtsiSetdXPtr(&Model1PID_turn_M->solverInfo, &Model1PID_turn_M->derivs);
    rtsiSetContStatesPtr(&Model1PID_turn_M->solverInfo, (real_T **)
                         &Model1PID_turn_M->contStates);
    rtsiSetNumContStatesPtr(&Model1PID_turn_M->solverInfo,
      &Model1PID_turn_M->Sizes.numContStates);
    rtsiSetNumPeriodicContStatesPtr(&Model1PID_turn_M->solverInfo,
      &Model1PID_turn_M->Sizes.numPeriodicContStates);
    rtsiSetPeriodicContStateIndicesPtr(&Model1PID_turn_M->solverInfo,
      &Model1PID_turn_M->periodicContStateIndices);
    rtsiSetPeriodicContStateRangesPtr(&Model1PID_turn_M->solverInfo,
      &Model1PID_turn_M->periodicContStateRanges);
    rtsiSetContStateDisabledPtr(&Model1PID_turn_M->solverInfo, (boolean_T**)
      &Model1PID_turn_M->contStateDisabled);
    rtsiSetErrorStatusPtr(&Model1PID_turn_M->solverInfo, (&rtmGetErrorStatus
      (Model1PID_turn_M)));
    rtsiSetRTModelPtr(&Model1PID_turn_M->solverInfo, Model1PID_turn_M);
  }

  rtsiSetSimTimeStep(&Model1PID_turn_M->solverInfo, MAJOR_TIME_STEP);
  Model1PID_turn_M->intgData.y = Model1PID_turn_M->odeY;
  Model1PID_turn_M->intgData.f[0] = Model1PID_turn_M->odeF[0];
  Model1PID_turn_M->intgData.f[1] = Model1PID_turn_M->odeF[1];
  Model1PID_turn_M->intgData.f[2] = Model1PID_turn_M->odeF[2];
  Model1PID_turn_M->contStates = ((X_Model1PID_turn_T *) &Model1PID_turn_X);
  Model1PID_turn_M->contStateDisabled = ((XDis_Model1PID_turn_T *)
    &Model1PID_turn_XDis);
  Model1PID_turn_M->Timing.tStart = (0.0);
  rtsiSetSolverData(&Model1PID_turn_M->solverInfo, (void *)
                    &Model1PID_turn_M->intgData);
  rtsiSetIsMinorTimeStepWithModeChange(&Model1PID_turn_M->solverInfo, false);
  rtsiSetSolverName(&Model1PID_turn_M->solverInfo,"ode3");
  rtmSetTPtr(Model1PID_turn_M, &Model1PID_turn_M->Timing.tArray[0]);
  rtmSetTFinal(Model1PID_turn_M, 400.0);
  Model1PID_turn_M->Timing.stepSize0 = 0.05;

  /* Setup for data logging */
  {
    static RTWLogInfo rt_DataLoggingInfo;
    rt_DataLoggingInfo.loggingInterval = (NULL);
    Model1PID_turn_M->rtwLogInfo = &rt_DataLoggingInfo;
  }

  /* Setup for data logging */
  {
    rtliSetLogXSignalInfo(Model1PID_turn_M->rtwLogInfo, (NULL));
    rtliSetLogXSignalPtrs(Model1PID_turn_M->rtwLogInfo, (NULL));
    rtliSetLogT(Model1PID_turn_M->rtwLogInfo, "tout");
    rtliSetLogX(Model1PID_turn_M->rtwLogInfo, "");
    rtliSetLogXFinal(Model1PID_turn_M->rtwLogInfo, "");
    rtliSetLogVarNameModifier(Model1PID_turn_M->rtwLogInfo, "rt_");
    rtliSetLogFormat(Model1PID_turn_M->rtwLogInfo, 4);
    rtliSetLogMaxRows(Model1PID_turn_M->rtwLogInfo, 0);
    rtliSetLogDecimation(Model1PID_turn_M->rtwLogInfo, 1);
    rtliSetLogY(Model1PID_turn_M->rtwLogInfo, "");
    rtliSetLogYSignalInfo(Model1PID_turn_M->rtwLogInfo, (NULL));
    rtliSetLogYSignalPtrs(Model1PID_turn_M->rtwLogInfo, (NULL));
  }

  /* block I/O */
  (void) memset(((void *) &Model1PID_turn_B), 0,
                sizeof(B_Model1PID_turn_T));

  /* states (continuous) */
  {
    (void) memset((void *)&Model1PID_turn_X, 0,
                  sizeof(X_Model1PID_turn_T));
  }

  /* disabled states */
  {
    (void) memset((void *)&Model1PID_turn_XDis, 0,
                  sizeof(XDis_Model1PID_turn_T));
  }

  /* states (dwork) */
  (void) memset((void *)&Model1PID_turn_DW, 0,
                sizeof(DW_Model1PID_turn_T));

  /* external outputs */
  (void)memset(&Model1PID_turn_Y, 0, sizeof(ExtY_Model1PID_turn_T));

  /* Matfile logging */
  rt_StartDataLoggingWithStartTime(Model1PID_turn_M->rtwLogInfo, 0.0,
    rtmGetTFinal(Model1PID_turn_M), Model1PID_turn_M->Timing.stepSize0,
    (&rtmGetErrorStatus(Model1PID_turn_M)));

  /* Start for FromWorkspace: '<Root>/From Workspace' */
  {
    static real_T pTimeValues0[] = { 0.0, 0.05, 0.1, 0.15000000000000002, 0.2,
      0.25, 0.30000000000000004, 0.35000000000000003, 0.4, 0.45, 0.5, 0.55,
      0.60000000000000009, 0.65, 0.70000000000000007, 0.75, 0.8,
      0.85000000000000009, 0.9, 0.95000000000000007, 1.0, 1.05 } ;

    static real_T pDataValues0[] = { 5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14,
      5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14, 5.14,
      5.14, 5.14, 5.14 } ;

    Model1PID_turn_DW.FromWorkspace_PWORK.TimePtr = (void *) pTimeValues0;
    Model1PID_turn_DW.FromWorkspace_PWORK.DataPtr = (void *) pDataValues0;
    Model1PID_turn_DW.FromWorkspace_IWORK.PrevIndex = 0;
  }

  /* Start for TransportDelay: '<S3>/Delay' */
  {
    real_T *pBuffer = &Model1PID_turn_DW.Delay_RWORK.TUbufferArea[0];
    Model1PID_turn_DW.Delay_IWORK.Tail = 0;
    Model1PID_turn_DW.Delay_IWORK.Head = 0;
    Model1PID_turn_DW.Delay_IWORK.Last = 0;
    Model1PID_turn_DW.Delay_IWORK.CircularBufSize = 1024;
    pBuffer[0] = (Model1PID_turn_P.Delay_InitOutput);
    pBuffer[1024] = Model1PID_turn_M->Timing.t[0];
    Model1PID_turn_DW.Delay_PWORK.TUbufferPtrs[0] = (void *) &pBuffer[0];
  }

  /* InitializeConditions for Integrator: '<S1>/Integrator1' */
  Model1PID_turn_X.Integrator1_CSTATE = Model1PID_turn_P.Integrator1_IC;

  /* InitializeConditions for Integrator: '<Root>/Integrator' */
  Model1PID_turn_X.Integrator_CSTATE = Model1PID_turn_P.Integrator_IC;

  /* InitializeConditions for Derivative: '<Root>/Derivative' */
  Model1PID_turn_DW.TimeStampA = (rtInf);
  Model1PID_turn_DW.TimeStampB = (rtInf);

  /* InitializeConditions for Integrator: '<S39>/Integrator' */
  Model1PID_turn_X.Integrator_CSTATE_f =
    Model1PID_turn_P.PIDController_InitialConditio_p;

  /* InitializeConditions for Integrator: '<S34>/Filter' */
  Model1PID_turn_X.Filter_CSTATE =
    Model1PID_turn_P.PIDController_InitialConditionF;

  /* InitializeConditions for Integrator: '<Root>/Integrator1' */
  Model1PID_turn_X.Integrator1_CSTATE_h = Model1PID_turn_P.Integrator1_IC_o;

  /* InitializeConditions for Integrator: '<Root>/Integrator2' */
  Model1PID_turn_X.Integrator2_CSTATE = Model1PID_turn_P.Integrator2_IC;

  /* InitializeConditions for Integrator: '<S1>/Integrator Limited' */
  Model1PID_turn_X.IntegratorLimited_CSTATE =
    Model1PID_turn_P.IntegratorLimited_IC;

  /* InitializeConditions for Derivative: '<Root>/Derivative1' */
  Model1PID_turn_DW.TimeStampA_i = (rtInf);
  Model1PID_turn_DW.TimeStampB_b = (rtInf);

  /* InitializeConditions for Derivative: '<Root>/Derivative2' */
  Model1PID_turn_DW.TimeStampA_g = (rtInf);
  Model1PID_turn_DW.TimeStampB_d = (rtInf);

  /* InitializeConditions for Memory: '<S30>/Memory' */
  Model1PID_turn_DW.Memory_PreviousInput =
    Model1PID_turn_P.Memory_InitialCondition;

  /* InitializeConditions for Derivative: '<S3>/Derivative' */
  Model1PID_turn_DW.TimeStampA_h = (rtInf);
  Model1PID_turn_DW.TimeStampB_ba = (rtInf);
}

/* Model terminate function */
void Model1PID_turn_terminate(void)
{
  /* (no terminate code required) */
}
