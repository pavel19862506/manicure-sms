package com.example.manicuresms;
import android.content.*;import android.telephony.SmsManager;import android.widget.Toast;
public class ReminderReceiver extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){
  String phone=i.getStringExtra("phone"), when=i.getStringExtra("when");
  try{SmsManager.getDefault().sendTextMessage(phone,null,"Напоминаем о вашей записи через 2 часа: "+when+". Ждём вас!",null,null);}
  catch(Exception e){android.util.Log.e("ManicureSms","SMS reminder failed",e);}
 }
}
