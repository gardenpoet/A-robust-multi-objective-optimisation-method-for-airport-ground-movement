/*
 * Model1PID_turn_data.c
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

/* Block parameters (default storage) */
P_Model1PID_turn_T Model1PID_turn_P = {
  /* Mask Parameter: PIDController_D
   * Referenced by: '<S33>/Derivative Gain'
   */
  1.9,

  /* Mask Parameter: PIDController_I
   * Referenced by: '<S36>/Integral Gain'
   */
  0.1,

  /* Mask Parameter: PIDController_InitialConditionF
   * Referenced by: '<S34>/Filter'
   */
  0.0,

  /* Mask Parameter: PIDController_InitialConditio_p
   * Referenced by: '<S39>/Integrator'
   */
  0.0,

  /* Mask Parameter: PIDController_LowerSaturationLi
   * Referenced by:
   *   '<S46>/Saturation'
   *   '<S32>/DeadZone'
   */
  0.0,

  /* Mask Parameter: PIDController_N
   * Referenced by: '<S42>/Filter Coefficient'
   */
  11.0,

  /* Mask Parameter: PIDController_P
   * Referenced by: '<S44>/Proportional Gain'
   */
  0.3,

  /* Mask Parameter: PIDController_UpperSaturationLi
   * Referenced by:
   *   '<S46>/Saturation'
   *   '<S32>/DeadZone'
   */
  200.0,

  /* Expression: 0
   * Referenced by: '<S30>/Constant1'
   */
  0.0,

  /* Expression: 0
   * Referenced by: '<S1>/Integrator1'
   */
  0.0,

  /* Expression: 0
   * Referenced by: '<Root>/Integrator'
   */
  0.0,

  /* Expression: 0
   * Referenced by: '<Root>/Integrator1'
   */
  0.0,

  /* Expression: 0
   * Referenced by: '<Root>/Integrator2'
   */
  0.0,

  /* Expression: 7.6
   * Referenced by: '<S3>/Delay'
   */
  7.6,

  /* Expression: 0
   * Referenced by: '<S3>/Delay'
   */
  0.0,

  /* Expression: 400000
   * Referenced by: '<S1>/Gain'
   */
  400000.0,

  /* Expression: 0
   * Referenced by: '<S1>/Integrator Limited'
   */
  0.0,

  /* Expression: 5.14
   * Referenced by: '<S1>/Integrator Limited'
   */
  5.14,

  /* Expression: 0
   * Referenced by: '<S1>/Integrator Limited'
   */
  0.0,

  /* Expression: 466
   * Referenced by: '<S1>/Gain2'
   */
  466.0,

  /* Expression: 1/110000
   * Referenced by: '<S1>/Gain1'
   */
  9.090909090909091E-6,

  /* Expression: 0
   * Referenced by: '<S30>/ZeroGain'
   */
  0.0,

  /* Expression: 0.000239
   * Referenced by: '<S3>/Gain1'
   */
  0.000239,

  /* Expression: 0.027959
   * Referenced by: '<S3>/Gain2'
   */
  0.027959,

  /* Computed Parameter: Memory_InitialCondition
   * Referenced by: '<S30>/Memory'
   */
  false
};
