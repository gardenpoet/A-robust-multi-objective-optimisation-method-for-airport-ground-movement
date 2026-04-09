#include "Model1PID_straight_acc.h"
#include "Model1PID_straight_acc_types.h"
#include "mwmathutil.h"
#include "rtwtypes.h"
#include "Model1PID_straight_acc_private.h"
#include "multiword_types.h"
#include <stdio.h>
#include "slexec_vm_simstruct_bridge.h"
#include "slexec_vm_zc_functions.h"
#include "slexec_vm_lookup_functions.h"
#include "slsv_diagnostic_codegen_c_api.h"
#include "simtarget/slSimTgtMdlrefSfcnBridge.h"
#include "simstruc.h"
#include "fixedpoint.h"
#define CodeFormat S-Function
#define AccDefine1 Accelerator_S-Function
#ifndef __RTW_UTFREE__  
extern void * utMalloc ( size_t ) ; extern void utFree ( void * ) ;
#endif
boolean_T Model1PID_straight_acc_rt_TDelayUpdateTailOrGrowBuf ( int_T *
bufSzPtr , int_T * tailPtr , int_T * headPtr , int_T * lastPtr , real_T
tMinusDelay , real_T * * uBufPtr , boolean_T isfixedbuf , boolean_T
istransportdelay , int_T * maxNewBufSzPtr ) { int_T testIdx ; int_T tail = *
tailPtr ; int_T bufSz = * bufSzPtr ; real_T * tBuf = * uBufPtr + bufSz ;
real_T * xBuf = ( NULL ) ; int_T numBuffer = 2 ; if ( istransportdelay ) {
numBuffer = 3 ; xBuf = * uBufPtr + 2 * bufSz ; } testIdx = ( tail < ( bufSz -
1 ) ) ? ( tail + 1 ) : 0 ; if ( ( tMinusDelay <= tBuf [ testIdx ] ) && !
isfixedbuf ) { int_T j ; real_T * tempT ; real_T * tempU ; real_T * tempX = (
NULL ) ; real_T * uBuf = * uBufPtr ; int_T newBufSz = bufSz + 1024 ; if (
newBufSz > * maxNewBufSzPtr ) { * maxNewBufSzPtr = newBufSz ; } tempU = (
real_T * ) utMalloc ( numBuffer * newBufSz * sizeof ( real_T ) ) ; if ( tempU
== ( NULL ) ) { return ( false ) ; } tempT = tempU + newBufSz ; if (
istransportdelay ) tempX = tempT + newBufSz ; for ( j = tail ; j < bufSz ; j
++ ) { tempT [ j - tail ] = tBuf [ j ] ; tempU [ j - tail ] = uBuf [ j ] ; if
( istransportdelay ) tempX [ j - tail ] = xBuf [ j ] ; } for ( j = 0 ; j <
tail ; j ++ ) { tempT [ j + bufSz - tail ] = tBuf [ j ] ; tempU [ j + bufSz -
tail ] = uBuf [ j ] ; if ( istransportdelay ) tempX [ j + bufSz - tail ] =
xBuf [ j ] ; } if ( * lastPtr > tail ) { * lastPtr -= tail ; } else { *
lastPtr += ( bufSz - tail ) ; } * tailPtr = 0 ; * headPtr = bufSz ; utFree (
uBuf ) ; * bufSzPtr = newBufSz ; * uBufPtr = tempU ; } else { * tailPtr =
testIdx ; } return ( true ) ; } real_T
Model1PID_straight_acc_rt_TDelayInterpolate ( real_T tMinusDelay , real_T
tStart , real_T * uBuf , int_T bufSz , int_T * lastIdx , int_T oldestIdx ,
int_T newIdx , real_T initOutput , boolean_T discrete , boolean_T
minorStepAndTAtLastMajorOutput ) { int_T i ; real_T yout , t1 , t2 , u1 , u2
; real_T * tBuf = uBuf + bufSz ; if ( ( newIdx == 0 ) && ( oldestIdx == 0 )
&& ( tMinusDelay > tStart ) ) return initOutput ; if ( tMinusDelay <= tStart
) return initOutput ; if ( ( tMinusDelay <= tBuf [ oldestIdx ] ) ) { if (
discrete ) { return ( uBuf [ oldestIdx ] ) ; } else { int_T tempIdx =
oldestIdx + 1 ; if ( oldestIdx == bufSz - 1 ) tempIdx = 0 ; t1 = tBuf [
oldestIdx ] ; t2 = tBuf [ tempIdx ] ; u1 = uBuf [ oldestIdx ] ; u2 = uBuf [
tempIdx ] ; if ( t2 == t1 ) { if ( tMinusDelay >= t2 ) { yout = u2 ; } else {
yout = u1 ; } } else { real_T f1 = ( t2 - tMinusDelay ) / ( t2 - t1 ) ;
real_T f2 = 1.0 - f1 ; yout = f1 * u1 + f2 * u2 ; } return yout ; } } if (
minorStepAndTAtLastMajorOutput ) { if ( newIdx != 0 ) { if ( * lastIdx ==
newIdx ) { ( * lastIdx ) -- ; } newIdx -- ; } else { if ( * lastIdx == newIdx
) { * lastIdx = bufSz - 1 ; } newIdx = bufSz - 1 ; } } i = * lastIdx ; if (
tBuf [ i ] < tMinusDelay ) { while ( tBuf [ i ] < tMinusDelay ) { if ( i ==
newIdx ) break ; i = ( i < ( bufSz - 1 ) ) ? ( i + 1 ) : 0 ; } } else { while
( tBuf [ i ] >= tMinusDelay ) { i = ( i > 0 ) ? i - 1 : ( bufSz - 1 ) ; } i =
( i < ( bufSz - 1 ) ) ? ( i + 1 ) : 0 ; } * lastIdx = i ; if ( discrete ) {
double tempEps = ( DBL_EPSILON ) * 128.0 ; double localEps = tempEps *
muDoubleScalarAbs ( tBuf [ i ] ) ; if ( tempEps > localEps ) { localEps =
tempEps ; } localEps = localEps / 2.0 ; if ( tMinusDelay >= ( tBuf [ i ] -
localEps ) ) { yout = uBuf [ i ] ; } else { if ( i == 0 ) { yout = uBuf [
bufSz - 1 ] ; } else { yout = uBuf [ i - 1 ] ; } } } else { if ( i == 0 ) {
t1 = tBuf [ bufSz - 1 ] ; u1 = uBuf [ bufSz - 1 ] ; } else { t1 = tBuf [ i -
1 ] ; u1 = uBuf [ i - 1 ] ; } t2 = tBuf [ i ] ; u2 = uBuf [ i ] ; if ( t2 ==
t1 ) { if ( tMinusDelay >= t2 ) { yout = u2 ; } else { yout = u1 ; } } else {
real_T f1 = ( t2 - tMinusDelay ) / ( t2 - t1 ) ; real_T f2 = 1.0 - f1 ; yout
= f1 * u1 + f2 * u2 ; } } return ( yout ) ; } void rt_ssGetBlockPath (
SimStruct * S , int_T sysIdx , int_T blkIdx , char_T * * path ) {
_ssGetBlockPath ( S , sysIdx , blkIdx , path ) ; } void rt_ssSet_slErrMsg (
void * S , void * diag ) { SimStruct * castedS = ( SimStruct * ) S ; if ( !
_ssIsErrorStatusAslErrMsg ( castedS ) ) { _ssSet_slErrMsg ( castedS , diag )
; } else { _ssDiscardDiagnostic ( castedS , diag ) ; } } void
rt_ssReportDiagnosticAsWarning ( void * S , void * diag ) {
_ssReportDiagnosticAsWarning ( ( SimStruct * ) S , diag ) ; } void
rt_ssReportDiagnosticAsInfo ( void * S , void * diag ) {
_ssReportDiagnosticAsInfo ( ( SimStruct * ) S , diag ) ; } static void
mdlOutputs ( SimStruct * S , int_T tid ) { B_Model1PID_straight_T * _rtB ;
DW_Model1PID_straight_T * _rtDW ; P_Model1PID_straight_T * _rtP ;
X_Model1PID_straight_T * _rtX ; real_T rtb_B_2_25_192 ; real_T rtb_B_2_26_200
; real_T rtb_B_2_32_248 ; real_T tmp ; real_T tmp_0 ; real_T * lastU ;
int32_T isHit ; _rtDW = ( ( DW_Model1PID_straight_T * ) ssGetRootDWork ( S )
) ; _rtX = ( ( X_Model1PID_straight_T * ) ssGetContStates ( S ) ) ; _rtP = (
( P_Model1PID_straight_T * ) ssGetModelRtp ( S ) ) ; _rtB = ( (
B_Model1PID_straight_T * ) _ssGetModelBlockIO ( S ) ) ; _rtB -> B_2_0_0 =
_rtX -> Integrator1_CSTATE ; ssCallAccelRunBlock ( S , 2 , 1 ,
SS_CALL_MDL_OUTPUTS ) ; _rtB -> B_2_1_8 = _rtX -> Integrator_CSTATE ;
ssCallAccelRunBlock ( S , 2 , 3 , SS_CALL_MDL_OUTPUTS ) ; if ( ( _rtDW ->
TimeStampA >= ssGetT ( S ) ) && ( _rtDW -> TimeStampB >= ssGetT ( S ) ) ) {
_rtB -> B_2_2_16 = 0.0 ; } else { rtb_B_2_26_200 = _rtDW -> TimeStampA ;
lastU = & _rtDW -> LastUAtTimeA ; if ( _rtDW -> TimeStampA < _rtDW ->
TimeStampB ) { if ( _rtDW -> TimeStampB < ssGetT ( S ) ) { rtb_B_2_26_200 =
_rtDW -> TimeStampB ; lastU = & _rtDW -> LastUAtTimeB ; } } else if ( _rtDW
-> TimeStampA >= ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW -> TimeStampB ;
lastU = & _rtDW -> LastUAtTimeB ; } _rtB -> B_2_2_16 = ( _rtB -> B_2_0_0 - *
lastU ) / ( ssGetT ( S ) - rtb_B_2_26_200 ) ; } ssCallAccelRunBlock ( S , 2 ,
5 , SS_CALL_MDL_OUTPUTS ) ; _rtB -> B_2_3_24 = _rtB -> B_2_1_8 - _rtB ->
B_2_0_0 ; _rtB -> B_2_4_32 = ( _rtP -> P_5 * _rtB -> B_2_3_24 - _rtX ->
Filter_CSTATE ) * _rtP -> P_7 ; rtb_B_2_25_192 = ( _rtP -> P_3 * _rtB ->
B_2_3_24 + _rtX -> Integrator_CSTATE_f ) + _rtB -> B_2_4_32 ; if (
rtb_B_2_25_192 > _rtP -> P_8 ) { _rtB -> B_2_5_40 = _rtP -> P_8 ; } else if (
rtb_B_2_25_192 < _rtP -> P_9 ) { _rtB -> B_2_5_40 = _rtP -> P_9 ; } else {
_rtB -> B_2_5_40 = rtb_B_2_25_192 ; } ssCallAccelRunBlock ( S , 2 , 15 ,
SS_CALL_MDL_OUTPUTS ) ; _rtB -> B_2_6_48 = _rtX -> Integrator1_CSTATE_h ;
ssCallAccelRunBlock ( S , 2 , 17 , SS_CALL_MDL_OUTPUTS ) ; _rtB -> B_2_7_56 =
_rtX -> Integrator2_CSTATE ; ssCallAccelRunBlock ( S , 2 , 19 ,
SS_CALL_MDL_OUTPUTS ) ; isHit = ssIsSampleHit ( S , 1 , 0 ) ; if ( isHit != 0
) { ssCallAccelRunBlock ( S , 2 , 20 , SS_CALL_MDL_OUTPUTS ) ;
ssCallAccelRunBlock ( S , 2 , 21 , SS_CALL_MDL_OUTPUTS ) ; }
ssCallAccelRunBlock ( S , 2 , 22 , SS_CALL_MDL_OUTPUTS ) ; isHit =
ssIsSampleHit ( S , 1 , 0 ) ; if ( isHit != 0 ) { ssCallAccelRunBlock ( S , 2
, 23 , SS_CALL_MDL_OUTPUTS ) ; } { real_T * * uBuffer = ( real_T * * ) &
_rtDW -> Delay_PWORK . TUbufferPtrs [ 0 ] ; real_T simTime = ssGetT ( S ) ;
real_T tMinusDelay = simTime - _rtP -> P_12 ; _rtB -> B_2_9_72 =
Model1PID_straight_acc_rt_TDelayInterpolate ( tMinusDelay , 0.0 , * uBuffer ,
_rtDW -> Delay_IWORK . CircularBufSize , & _rtDW -> Delay_IWORK . Last ,
_rtDW -> Delay_IWORK . Tail , _rtDW -> Delay_IWORK . Head , _rtP -> P_13 , 0
, ( boolean_T ) ( ssIsMinorTimeStep ( S ) && ( ( * uBuffer + _rtDW ->
Delay_IWORK . CircularBufSize ) [ _rtDW -> Delay_IWORK . Head ] == ssGetT ( S
) ) ) ) ; } isHit = ssIsSampleHit ( S , 1 , 0 ) ; if ( isHit != 0 ) {
ssCallAccelRunBlock ( S , 2 , 25 , SS_CALL_MDL_OUTPUTS ) ;
ssCallAccelRunBlock ( S , 2 , 26 , SS_CALL_MDL_OUTPUTS ) ;
ssCallAccelRunBlock ( S , 2 , 27 , SS_CALL_MDL_OUTPUTS ) ; } rtb_B_2_26_200 =
_rtP -> P_14 * _rtB -> B_2_9_72 ; if ( ssIsModeUpdateTimeStep ( S ) ) { if (
_rtX -> IntegratorLimited_CSTATE >= _rtP -> P_16 ) { if ( _rtX ->
IntegratorLimited_CSTATE != _rtP -> P_16 ) { _rtX -> IntegratorLimited_CSTATE
= _rtP -> P_16 ; ssSetBlockStateForSolverChangedAtMajorStep ( S ) ; } } else
if ( ( _rtX -> IntegratorLimited_CSTATE <= _rtP -> P_17 ) && ( _rtX ->
IntegratorLimited_CSTATE != _rtP -> P_17 ) ) { _rtX ->
IntegratorLimited_CSTATE = _rtP -> P_17 ;
ssSetBlockStateForSolverChangedAtMajorStep ( S ) ; } _rtB -> B_2_10_80 = _rtX
-> IntegratorLimited_CSTATE ; } else if ( _rtX -> IntegratorLimited_CSTATE >=
_rtP -> P_16 ) { _rtB -> B_2_10_80 = _rtP -> P_16 ; } else if ( _rtX ->
IntegratorLimited_CSTATE <= _rtP -> P_17 ) { _rtB -> B_2_10_80 = _rtP -> P_17
; } else { _rtB -> B_2_10_80 = _rtX -> IntegratorLimited_CSTATE ; } _rtB ->
B_2_11_88 = ( rtb_B_2_26_200 - _rtP -> P_18 * _rtB -> B_2_10_80 ) * _rtP ->
P_19 ; if ( ( _rtDW -> TimeStampA_i >= ssGetT ( S ) ) && ( _rtDW ->
TimeStampB_b >= ssGetT ( S ) ) ) { _rtB -> B_2_12_96 = 0.0 ; } else {
rtb_B_2_26_200 = _rtDW -> TimeStampA_i ; lastU = & _rtDW -> LastUAtTimeA_l ;
if ( _rtDW -> TimeStampA_i < _rtDW -> TimeStampB_b ) { if ( _rtDW ->
TimeStampB_b < ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW -> TimeStampB_b ;
lastU = & _rtDW -> LastUAtTimeB_k ; } } else if ( _rtDW -> TimeStampA_i >=
ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW -> TimeStampB_b ; lastU = & _rtDW ->
LastUAtTimeB_k ; } _rtB -> B_2_12_96 = ( _rtB -> B_2_8_64 - * lastU ) / (
ssGetT ( S ) - rtb_B_2_26_200 ) ; } if ( ( _rtDW -> TimeStampA_g >= ssGetT (
S ) ) && ( _rtDW -> TimeStampB_d >= ssGetT ( S ) ) ) { _rtB -> B_2_13_104 =
0.0 ; } else { rtb_B_2_26_200 = _rtDW -> TimeStampA_g ; lastU = & _rtDW ->
LastUAtTimeA_b ; if ( _rtDW -> TimeStampA_g < _rtDW -> TimeStampB_d ) { if (
_rtDW -> TimeStampB_d < ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW ->
TimeStampB_d ; lastU = & _rtDW -> LastUAtTimeB_c ; } } else if ( _rtDW ->
TimeStampA_g >= ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW -> TimeStampB_d ;
lastU = & _rtDW -> LastUAtTimeB_c ; } _rtB -> B_2_13_104 = ( _rtB -> B_2_2_16
- * lastU ) / ( ssGetT ( S ) - rtb_B_2_26_200 ) ; } if ( rtb_B_2_25_192 >
_rtP -> P_22 ) { rtb_B_2_26_200 = rtb_B_2_25_192 - _rtP -> P_22 ; } else if (
rtb_B_2_25_192 >= _rtP -> P_21 ) { rtb_B_2_26_200 = 0.0 ; } else {
rtb_B_2_26_200 = rtb_B_2_25_192 - _rtP -> P_21 ; } rtb_B_2_32_248 = _rtP ->
P_23 * _rtB -> B_2_3_24 ; tmp = muDoubleScalarSign ( rtb_B_2_26_200 ) ; if (
muDoubleScalarIsNaN ( tmp ) ) { tmp = 0.0 ; } else { tmp = muDoubleScalarRem
( tmp , 256.0 ) ; } tmp_0 = muDoubleScalarSign ( rtb_B_2_32_248 ) ; if (
muDoubleScalarIsNaN ( tmp_0 ) ) { tmp_0 = 0.0 ; } else { tmp_0 =
muDoubleScalarRem ( tmp_0 , 256.0 ) ; } _rtB -> B_2_18_144 = ( ( _rtP -> P_20
* rtb_B_2_25_192 != rtb_B_2_26_200 ) && ( ( tmp < 0.0 ? ( int32_T ) ( int8_T
) - ( int8_T ) ( uint8_T ) - tmp : ( int32_T ) ( int8_T ) ( uint8_T ) tmp )
== ( tmp_0 < 0.0 ? ( int32_T ) ( int8_T ) - ( int8_T ) ( uint8_T ) - tmp_0 :
( int32_T ) ( int8_T ) ( uint8_T ) tmp_0 ) ) ) ; isHit = ssIsSampleHit ( S ,
1 , 0 ) ; if ( isHit != 0 ) { _rtB -> B_2_19_145 = _rtDW ->
Memory_PreviousInput ; } if ( _rtB -> B_2_19_145 ) { _rtB -> B_2_14_112 =
Model1PID_straight_rtC ( S ) -> B_2_41_296 ; } else { _rtB -> B_2_14_112 =
rtb_B_2_32_248 ; } if ( ( _rtDW -> TimeStampA_h >= ssGetT ( S ) ) && ( _rtDW
-> TimeStampB_ba >= ssGetT ( S ) ) ) { rtb_B_2_25_192 = 0.0 ; } else {
rtb_B_2_26_200 = _rtDW -> TimeStampA_h ; lastU = & _rtDW -> LastUAtTimeA_bn ;
if ( _rtDW -> TimeStampA_h < _rtDW -> TimeStampB_ba ) { if ( _rtDW ->
TimeStampB_ba < ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW -> TimeStampB_ba ;
lastU = & _rtDW -> LastUAtTimeB_d ; } } else if ( _rtDW -> TimeStampA_h >=
ssGetT ( S ) ) { rtb_B_2_26_200 = _rtDW -> TimeStampB_ba ; lastU = & _rtDW ->
LastUAtTimeB_d ; } rtb_B_2_25_192 = ( _rtB -> B_2_5_40 - * lastU ) / ( ssGetT
( S ) - rtb_B_2_26_200 ) ; } _rtB -> B_2_15_120 = _rtP -> P_24 * _rtB ->
B_2_5_40 + _rtP -> P_25 * rtb_B_2_25_192 ; ssCallAccelRunBlock ( S , 0 , 0 ,
SS_CALL_MDL_OUTPUTS ) ; ssCallAccelRunBlock ( S , 1 , 0 , SS_CALL_MDL_OUTPUTS
) ; UNUSED_PARAMETER ( tid ) ; }
#define MDL_UPDATE
static void mdlUpdate ( SimStruct * S , int_T tid ) { B_Model1PID_straight_T
* _rtB ; DW_Model1PID_straight_T * _rtDW ; P_Model1PID_straight_T * _rtP ;
real_T * lastU ; int32_T isHit ; _rtDW = ( ( DW_Model1PID_straight_T * )
ssGetRootDWork ( S ) ) ; _rtP = ( ( P_Model1PID_straight_T * ) ssGetModelRtp
( S ) ) ; _rtB = ( ( B_Model1PID_straight_T * ) _ssGetModelBlockIO ( S ) ) ;
if ( _rtDW -> TimeStampA == ( rtInf ) ) { _rtDW -> TimeStampA = ssGetT ( S )
; lastU = & _rtDW -> LastUAtTimeA ; } else if ( _rtDW -> TimeStampB == (
rtInf ) ) { _rtDW -> TimeStampB = ssGetT ( S ) ; lastU = & _rtDW ->
LastUAtTimeB ; } else if ( _rtDW -> TimeStampA < _rtDW -> TimeStampB ) {
_rtDW -> TimeStampA = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeA ; } else
{ _rtDW -> TimeStampB = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeB ; } *
lastU = _rtB -> B_2_0_0 ; { real_T * * uBuffer = ( real_T * * ) & _rtDW ->
Delay_PWORK . TUbufferPtrs [ 0 ] ; real_T simTime = ssGetT ( S ) ; _rtDW ->
Delay_IWORK . Head = ( ( _rtDW -> Delay_IWORK . Head < ( _rtDW -> Delay_IWORK
. CircularBufSize - 1 ) ) ? ( _rtDW -> Delay_IWORK . Head + 1 ) : 0 ) ; if (
_rtDW -> Delay_IWORK . Head == _rtDW -> Delay_IWORK . Tail ) { if ( !
Model1PID_straight_acc_rt_TDelayUpdateTailOrGrowBuf ( & _rtDW -> Delay_IWORK
. CircularBufSize , & _rtDW -> Delay_IWORK . Tail , & _rtDW -> Delay_IWORK .
Head , & _rtDW -> Delay_IWORK . Last , simTime - _rtP -> P_12 , uBuffer , (
boolean_T ) 0 , false , & _rtDW -> Delay_IWORK . MaxNewBufSize ) ) {
ssSetErrorStatus ( S , "tdelay memory allocation error" ) ; return ; } } ( *
uBuffer + _rtDW -> Delay_IWORK . CircularBufSize ) [ _rtDW -> Delay_IWORK .
Head ] = simTime ; ( * uBuffer ) [ _rtDW -> Delay_IWORK . Head ] = _rtB ->
B_2_15_120 ; } if ( _rtDW -> TimeStampA_i == ( rtInf ) ) { _rtDW ->
TimeStampA_i = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeA_l ; } else if (
_rtDW -> TimeStampB_b == ( rtInf ) ) { _rtDW -> TimeStampB_b = ssGetT ( S ) ;
lastU = & _rtDW -> LastUAtTimeB_k ; } else if ( _rtDW -> TimeStampA_i < _rtDW
-> TimeStampB_b ) { _rtDW -> TimeStampA_i = ssGetT ( S ) ; lastU = & _rtDW ->
LastUAtTimeA_l ; } else { _rtDW -> TimeStampB_b = ssGetT ( S ) ; lastU = &
_rtDW -> LastUAtTimeB_k ; } * lastU = _rtB -> B_2_8_64 ; if ( _rtDW ->
TimeStampA_g == ( rtInf ) ) { _rtDW -> TimeStampA_g = ssGetT ( S ) ; lastU =
& _rtDW -> LastUAtTimeA_b ; } else if ( _rtDW -> TimeStampB_d == ( rtInf ) )
{ _rtDW -> TimeStampB_d = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeB_c ;
} else if ( _rtDW -> TimeStampA_g < _rtDW -> TimeStampB_d ) { _rtDW ->
TimeStampA_g = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeA_b ; } else {
_rtDW -> TimeStampB_d = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeB_c ; }
* lastU = _rtB -> B_2_2_16 ; isHit = ssIsSampleHit ( S , 1 , 0 ) ; if ( isHit
!= 0 ) { _rtDW -> Memory_PreviousInput = _rtB -> B_2_18_144 ; } if ( _rtDW ->
TimeStampA_h == ( rtInf ) ) { _rtDW -> TimeStampA_h = ssGetT ( S ) ; lastU =
& _rtDW -> LastUAtTimeA_bn ; } else if ( _rtDW -> TimeStampB_ba == ( rtInf )
) { _rtDW -> TimeStampB_ba = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeB_d
; } else if ( _rtDW -> TimeStampA_h < _rtDW -> TimeStampB_ba ) { _rtDW ->
TimeStampA_h = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeA_bn ; } else {
_rtDW -> TimeStampB_ba = ssGetT ( S ) ; lastU = & _rtDW -> LastUAtTimeB_d ; }
* lastU = _rtB -> B_2_5_40 ; UNUSED_PARAMETER ( tid ) ; }
#define MDL_DERIVATIVES
static void mdlDerivatives ( SimStruct * S ) { B_Model1PID_straight_T * _rtB
; P_Model1PID_straight_T * _rtP ; XDot_Model1PID_straight_T * _rtXdot ;
X_Model1PID_straight_T * _rtX ; _rtXdot = ( ( XDot_Model1PID_straight_T * )
ssGetdX ( S ) ) ; _rtX = ( ( X_Model1PID_straight_T * ) ssGetContStates ( S )
) ; _rtP = ( ( P_Model1PID_straight_T * ) ssGetModelRtp ( S ) ) ; _rtB = ( (
B_Model1PID_straight_T * ) _ssGetModelBlockIO ( S ) ) ; _rtXdot ->
Integrator1_CSTATE = _rtB -> B_2_10_80 ; _rtXdot -> Integrator_CSTATE = _rtB
-> B_2_8_64 ; _rtXdot -> Integrator_CSTATE_f = _rtB -> B_2_14_112 ; _rtXdot
-> Filter_CSTATE = _rtB -> B_2_4_32 ; _rtXdot -> Integrator1_CSTATE_h = _rtB
-> B_0_17_136 ; _rtXdot -> Integrator2_CSTATE = _rtB -> B_1_16_128 ; if ( ( (
_rtX -> IntegratorLimited_CSTATE > _rtP -> P_17 ) && ( _rtX ->
IntegratorLimited_CSTATE < _rtP -> P_16 ) ) || ( ( _rtX ->
IntegratorLimited_CSTATE <= _rtP -> P_17 ) && ( _rtB -> B_2_11_88 > 0.0 ) )
|| ( ( _rtX -> IntegratorLimited_CSTATE >= _rtP -> P_16 ) && ( _rtB ->
B_2_11_88 < 0.0 ) ) ) { _rtXdot -> IntegratorLimited_CSTATE = _rtB ->
B_2_11_88 ; } else { _rtXdot -> IntegratorLimited_CSTATE = 0.0 ; } } static
void mdlInitializeSizes ( SimStruct * S ) { ssSetChecksumVal ( S , 0 ,
2870306484U ) ; ssSetChecksumVal ( S , 1 , 644783266U ) ; ssSetChecksumVal (
S , 2 , 716988177U ) ; ssSetChecksumVal ( S , 3 , 1586127530U ) ; { mxArray *
slVerStructMat = ( NULL ) ; mxArray * slStrMat = mxCreateString ( "simulink"
) ; char slVerChar [ 10 ] ; int status = mexCallMATLAB ( 1 , & slVerStructMat
, 1 , & slStrMat , "ver" ) ; if ( status == 0 ) { mxArray * slVerMat =
mxGetField ( slVerStructMat , 0 , "Version" ) ; if ( slVerMat == ( NULL ) ) {
status = 1 ; } else { status = mxGetString ( slVerMat , slVerChar , 10 ) ; }
} mxDestroyArray ( slStrMat ) ; mxDestroyArray ( slVerStructMat ) ; if ( (
status == 1 ) || ( strcmp ( slVerChar , "23.2" ) != 0 ) ) { return ; } }
ssSetOptions ( S , SS_OPTION_EXCEPTION_FREE_CODE ) ; if ( ssGetSizeofDWork (
S ) != ( SLSize ) sizeof ( DW_Model1PID_straight_T ) ) { static char msg [
256 ] ; snprintf ( msg , 256 , "Unexpected error: Internal DWork sizes do "
"not match for accelerator mex file (%ld vs %lu)." , ( signed long )
ssGetSizeofDWork ( S ) , ( unsigned long ) sizeof ( DW_Model1PID_straight_T )
) ; ssSetErrorStatus ( S , msg ) ; } if ( ssGetSizeofGlobalBlockIO ( S ) != (
SLSize ) sizeof ( B_Model1PID_straight_T ) ) { static char msg [ 256 ] ;
snprintf ( msg , 256 , "Unexpected error: Internal BlockIO sizes do "
"not match for accelerator mex file (%ld vs %lu)." , ( signed long )
ssGetSizeofGlobalBlockIO ( S ) , ( unsigned long ) sizeof (
B_Model1PID_straight_T ) ) ; ssSetErrorStatus ( S , msg ) ; } { int
ssSizeofParams ; ssGetSizeofParams ( S , & ssSizeofParams ) ; if (
ssSizeofParams != sizeof ( P_Model1PID_straight_T ) ) { static char msg [ 256
] ; snprintf ( msg , 256 , "Unexpected error: Internal Parameters sizes do "
"not match for accelerator mex file (%d vs %lu)." , ssSizeofParams , (
unsigned long ) sizeof ( P_Model1PID_straight_T ) ) ; ssSetErrorStatus ( S ,
msg ) ; } } _ssSetModelRtp ( S , ( real_T * ) & Model1PID_straight_rtDefaultP
) ; _ssSetConstBlockIO ( S , & Model1PID_straight_rtInvariant ) ;
rt_InitInfAndNaN ( sizeof ( real_T ) ) ; } static void
mdlInitializeSampleTimes ( SimStruct * S ) { { SimStruct * childS ;
SysOutputFcn * callSysFcns ; childS = ssGetSFunction ( S , 0 ) ; callSysFcns
= ssGetCallSystemOutputFcnList ( childS ) ; callSysFcns [ 3 + 0 ] = (
SysOutputFcn ) ( NULL ) ; childS = ssGetSFunction ( S , 1 ) ; callSysFcns =
ssGetCallSystemOutputFcnList ( childS ) ; callSysFcns [ 3 + 0 ] = (
SysOutputFcn ) ( NULL ) ; } } static void mdlTerminate ( SimStruct * S ) { }
#include "simulink.c"
