package com.example.manicuresms;
import android.content.*;import android.database.Cursor;import android.database.sqlite.*;
public class BootReceiver extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){
  if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))return;
  DB db=new DB(c);Cursor cur=db.getReadableDatabase().rawQuery("SELECT id,phone,when_text,when_ms FROM visits",null);
  while(cur.moveToNext()){
   long id=cur.getLong(0),ms=cur.getLong(3)-2*60*60*1000L;if(ms<=System.currentTimeMillis())continue;
   Intent r=new Intent(c,ReminderReceiver.class);r.putExtra("phone",cur.getString(1));r.putExtra("when",cur.getString(2));r.putExtra("id",id);
   android.app.PendingIntent pi=android.app.PendingIntent.getBroadcast(c,(int)id,r,android.app.PendingIntent.FLAG_UPDATE_CURRENT|android.app.PendingIntent.FLAG_IMMUTABLE);
   android.app.AlarmManager am=(android.app.AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
   try{if(android.os.Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP,ms,pi);else am.setExact(android.app.AlarmManager.RTC_WAKEUP,ms,pi);}catch(Exception ex){am.set(android.app.AlarmManager.RTC_WAKEUP,ms,pi);}
  }cur.close();db.close();
 }
}
