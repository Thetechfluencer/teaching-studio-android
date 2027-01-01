package com.praise.teachingstudio;
// Pure logic for Teaching Focus (Do Not Disturb). Values mirror
// android.app.NotificationManager interruption filters so this class is
// unit-testable on the JVM without Android.
public class FocusModeLogic{
 // android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS:
 // opens Android's Do Not Disturb access list where Teaching Studio is
 // turned ON once. Kept as a constant so the exact action is unit-tested.
 public static final String DND_ACCESS_SETTINGS_ACTION="android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS";
 public static final int FILTER_UNKNOWN=0;
 public static final int FILTER_ALL=1;      // DND off
 public static final int FILTER_PRIORITY=2; // priority only (emergency bypass)
 public static final int FILTER_NONE=3;     // total silence
 public static final int FILTER_ALARMS=4;   // alarms only
 // Target filter while teaching: total silence by default so no call,
 // notification or heads-up popup obstructs the board. With emergency
 // bypass on, priority-only lets the phone's own starred/repeat-caller
 // exceptions through.
 public static int targetFilter(boolean emergencyBypass){
  return emergencyBypass?FILTER_PRIORITY:FILTER_NONE;
 }
 // Only restore the previous mode if the current filter is still the one
 // we applied. If Praise changed DND manually during the lesson, his
 // manual choice wins and we must not override it.
 public static boolean shouldRestore(int currentFilter,int appliedFilter){
  return appliedFilter!=FILTER_UNKNOWN&&currentFilter==appliedFilter;
 }
 public static String filterLabel(int f){
  switch(f){
   case FILTER_ALL:return "off";
   case FILTER_PRIORITY:return "priority only";
   case FILTER_NONE:return "total silence";
   case FILTER_ALARMS:return "alarms only";
   default:return "unknown";
  }
 }
 public static String statusLabel(boolean enabled,boolean active,boolean permissionGranted,boolean emergencyBypass){
  if(!enabled)return "Teaching Focus: OFF";
  if(!permissionGranted)return "Teaching Focus: ON — permission needed";
  if(active)return emergencyBypass?"Teaching Focus: ACTIVE (emergency bypass on)":"Teaching Focus: ACTIVE (total silence)";
  return emergencyBypass?"Teaching Focus: ON (emergency bypass on)":"Teaching Focus: ON";
 }
 // Call screening (optional extra layer): reject silently only while a
 // teaching session is active and emergency bypass is off.
 public static boolean shouldRejectCall(boolean focusActive,boolean emergencyBypass){
  return focusActive&&!emergencyBypass;
 }
}
