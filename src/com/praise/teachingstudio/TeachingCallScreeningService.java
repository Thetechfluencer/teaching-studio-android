package com.praise.teachingstudio;
import android.content.SharedPreferences;
import android.telecom.Call;
import android.telecom.CallScreeningService;
// Optional extra call-blocking layer. Only runs if Praise grants Teaching
// Studio the Caller ID & spam (call screening) role in Android settings.
// While a teaching session is active and emergency bypass is off, screened
// incoming calls are rejected silently with no popup. Android itself never
// screens emergency calls, and may not screen saved contacts — Do Not
// Disturb total silence remains the main protection.
public class TeachingCallScreeningService extends CallScreeningService{
 @Override public void onScreenCall(Call.Details details){
  SharedPreferences p=getSharedPreferences("studio",MODE_PRIVATE);
  boolean active=p.getBoolean("teachFocusActive",false);
  boolean bypass=p.getBoolean("teachFocusEmergency",false);
  CallResponse.Builder b=new CallResponse.Builder();
  if(FocusModeLogic.shouldRejectCall(active,bypass)){
   b.setDisallowCall(true).setRejectCall(true).setSilenceCall(true)
    .setSkipCallLog(false).setSkipNotification(true);
  }
  respondToCall(details,b.build());
 }
}
