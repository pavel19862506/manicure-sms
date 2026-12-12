package com.example.manicuresms;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    DB db;
    LinearLayout list;
    static final int REQ_SMS=10;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); db=new DB(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(20,20,20,20);
        TextView title=new TextView(this); title.setText("Маникюр — записи"); title.setTextSize(24); title.setPadding(0,0,0,16); root.addView(title);
        Button add=new Button(this); add.setText("+ Новая запись"); add.setOnClickListener(v->edit(null)); root.addView(add);
        ScrollView scroll=new ScrollView(this); list=new LinearLayout(this); list.setOrientation(1); scroll.addView(list); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        if(checkSelfPermission(Manifest.permission.SEND_SMS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.SEND_SMS},REQ_SMS);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);
        refresh();
    }
    void refresh() {
        list.removeAllViews();
        Cursor c=db.getReadableDatabase().rawQuery("SELECT id,name,phone,when_text,when_ms,note FROM visits ORDER BY when_ms",null);
        while(c.moveToNext()){
            long id=c.getLong(0); String name=c.getString(1), phone=c.getString(2), when=c.getString(3), note=c.getString(5);
            LinearLayout card=new LinearLayout(this); card.setOrientation(1); card.setPadding(12,12,12,12);
            TextView t=new TextView(this); t.setText(name+"\n"+phone+"\n"+when+(note.isEmpty()?"":"\n"+note)); t.setTextSize(17); card.addView(t);
            LinearLayout actions=new LinearLayout(this);
            Button sms=new Button(this); sms.setText("SMS"); sms.setOnClickListener(v->sendSms(phone,"Напоминаем о вашей записи: "+when+". Ждём вас!"));
            Button edit=new Button(this); edit.setText("Изменить"); edit.setOnClickListener(v->edit(id));
            Button del=new Button(this); del.setText("Удалить"); del.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Удалить запись?").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(a,b)->{db.getWritableDatabase().delete("visits","id=?",new String[]{""+id}); cancelReminder(id); refresh();}).show());
            actions.addView(sms); actions.addView(edit); actions.addView(del); card.addView(actions);
            View line=new View(this); line.setBackgroundColor(0xffdddddd); line.setLayoutParams(new LinearLayout.LayoutParams(-1,2)); list.addView(card); list.addView(line);
        }
        c.close();
    }
    void edit(Long id) {
        SQLiteDatabase sql=db.getWritableDatabase();
        String name="",phone="",when="",note=""; long whenMs=System.currentTimeMillis()+86400000L;
        if(id!=null){ Cursor c=sql.rawQuery("SELECT name,phone,when_text,when_ms,note FROM visits WHERE id=?",new String[]{""+id}); if(c.moveToFirst()){name=c.getString(0);phone=c.getString(1);when=c.getString(2);whenMs=c.getLong(3);note=c.getString(4);} c.close(); }
        LinearLayout box=new LinearLayout(this); box.setOrientation(1); box.setPadding(24,8,24,8);
        EditText n=field("Имя клиента",name,InputType.TYPE_CLASS_TEXT); EditText p=field("Телефон, например +380...",phone,InputType.TYPE_CLASS_PHONE);
        EditText d=field("Дата и время (ДД.ММ.ГГГГ ЧЧ:ММ)",when,InputType.TYPE_CLASS_DATETIME);
        EditText nt=field("Комментарий",note,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        box.addView(n);box.addView(p);box.addView(d);box.addView(nt);
        new AlertDialog.Builder(this).setTitle(id==null?"Новая запись":"Редактирование").setView(box)
          .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(a,b)->{
            String nn=n.getText().toString().trim(), pp=p.getText().toString().trim(), dd=d.getText().toString().trim(), no=nt.getText().toString().trim();
            if(nn.isEmpty()||pp.isEmpty()||dd.isEmpty()){Toast.makeText(this,"Заполни имя, телефон и дату",Toast.LENGTH_LONG).show();return;}
            long ms=parseDate(dd);
            ContentValues cv=new ContentValues();cv.put("name",nn);cv.put("phone",pp);cv.put("when_text",dd);cv.put("when_ms",ms);cv.put("note",no);
            long saved;
            if(id==null) saved=sql.insert("visits",null,cv); else {sql.update("visits",cv,"id=?",new String[]{""+id});saved=id;}
            scheduleReminder(saved,pp,dd,ms);refresh();
          }).show();
    }
    EditText field(String hint,String value,int type){EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setText(value);return e;}
    long parseDate(String s){
        try{return new SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault()).parse(s).getTime();}
        catch(Exception e){return System.currentTimeMillis()+86400000L;}
    }
    void sendSms(String phone,String msg){
        if(checkSelfPermission(Manifest.permission.SEND_SMS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.SEND_SMS},REQ_SMS);return;}
        try{SmsManager.getDefault().sendTextMessage(phone,null,msg,null,null);Toast.makeText(this,"SMS отправлено",Toast.LENGTH_LONG).show();}
        catch(Exception e){Toast.makeText(this,"Не удалось отправить SMS: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    void scheduleReminder(long id,String phone,String when,long ms){
        cancelReminder(id); long at=ms-2*60*60*1000L; if(at<System.currentTimeMillis())return;
        Intent i=new Intent(this,ReminderReceiver.class);i.putExtra("phone",phone);i.putExtra("when",when);i.putExtra("id",id);
        PendingIntent pi=PendingIntent.getBroadcast(this,(int)id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);
        try{if(Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);else am.setExact(AlarmManager.RTC_WAKEUP,at,pi);}
        catch(SecurityException ex){am.set(AlarmManager.RTC_WAKEUP,at,pi);}
    }
    void cancelReminder(long id){Intent i=new Intent(this,ReminderReceiver.class);PendingIntent pi=PendingIntent.getBroadcast(this,(int)id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);((AlarmManager)getSystemService(ALARM_SERVICE)).cancel(pi);}
}
class DB extends SQLiteOpenHelper {
    DB(Context c){super(c,"manicure.db",null,1);}
    public void onCreate(SQLiteDatabase d){d.execSQL("CREATE TABLE visits(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,phone TEXT,when_text TEXT,when_ms INTEGER,note TEXT)");}
    public void onUpgrade(SQLiteDatabase d,int a,int b){}
}
