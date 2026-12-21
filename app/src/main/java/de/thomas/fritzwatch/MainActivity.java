package de.thomas.fritzwatch;

import android.Manifest;
import android.app.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import android.graphics.Color;

public final class MainActivity extends Activity {
    EditText user,pass,ain;
    Switch live;
    TextView status;
    LinearLayout root;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(20*getResources().getDisplayMetrics().density);
        root.setPadding(p,p,p,p); scroll.addView(root); setContentView(scroll);
        TextView title=new TextView(this); title.setText("FRITZ!DECT 200"); title.setTextSize(26); root.addView(title);
        label("Steckdosensteuerung über Gadgetbridge. Starte im Testmodus.");
        android.content.SharedPreferences cfg=Settings.prefs(this);
        user=field("FRITZ!Box-Benutzer",cfg.getString("user",""),InputType.TYPE_CLASS_TEXT);
        pass=field("Kennwort (leer = bisheriges behalten)","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ain=field("AIN (12 Ziffern)",cfg.getString("ain",""),InputType.TYPE_CLASS_PHONE);
        live=new Switch(this); live.setText("Echte Schaltung erlauben"); live.setChecked(cfg.getBoolean("live",false)); root.addView(live);
        label("Nur für ungefährliche Verbraucher. Bei Testmodus wird kein Netzwerk-Aufruf durch Uhrbefehle ausgelöst.");
        button("Einstellungen speichern",v->save());
        button("Testnachricht an Uhr senden",v->{
            if(permit()){ WatchNotification.publish(this,"Uhrtest: antworte FRITZ TEST. Kein Schaltvorgang."); status.setText("Testnachricht gesendet."); }
        });
        button("Schaltmenü an Uhr senden",v->{
            if(permit()){ WatchNotification.publish(this,"Antwort: FRITZ EIN | FRITZ AUS | FRITZ STATUS"); status.setText("Schaltmenü gesendet – gespeicherter Modus gilt."); }
        });
        button("Status auf Handy prüfen",v->phone(Protocol.Command.STATUS));
        button("Auf Handy einschalten",v->confirm(Protocol.Command.ON));
        button("Auf Handy ausschalten",v->confirm(Protocol.Command.OFF));
        status=new TextView(this); status.setTextSize(16); root.addView(status);
        status.setText("Bereit. FRITZ!Box: fritz.box (lokales WLAN).");
        permit();
    }
    void label(String s){ TextView t=new TextView(this);t.setText(s); root.addView(t); }
    EditText field(String hint,String value,int type){ EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setText(value);e.setSingleLine(true);root.addView(e);return e; }
    void button(String text,View.OnClickListener listener){ Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(listener);root.addView(b); }
    boolean permit(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);return false;
        }
        return getSystemService(NotificationManager.class).areNotificationsEnabled();
    }
    void save(){
        try{
            String a=ain.getText().toString().replaceAll("\\s","");
            String u=user.getText().toString().trim(), pw=pass.getText().toString();
            if(live.isChecked()){
                String actual=pw.isEmpty()?Settings.password(this):pw;
                new FritzClient(u,actual,a);
            }
            Settings.save(this,u,pw,a,live.isChecked());
            pass.setText("");status.setText("Gespeichert: "+(live.isChecked()?"LIVE":"TEST"));
        }catch(Exception e){status.setText("Einstellungen ungültig oder konnten nicht gespeichert werden.");}
    }
    void confirm(Protocol.Command cmd){
        if(!Settings.prefs(this).getBoolean("live",false)){status.setText("Testmodus aktiv – nichts geschaltet.");return;}
        new AlertDialog.Builder(this).setTitle("Steckdose schalten?")
                .setMessage(cmd==Protocol.Command.ON?"Jetzt einschalten?":"Jetzt ausschalten?")
                .setNegativeButton("Abbrechen",null).setPositiveButton("Schalten",(d,w)->phone(cmd)).show();
    }
    void phone(Protocol.Command cmd){
        if(cmd!=Protocol.Command.STATUS && !Settings.prefs(this).getBoolean("live",false)){status.setText("Testmodus aktiv.");return;}
        if(!ReplyReceiver.BUSY.compareAndSet(false,true)){status.setText("Bitte warten.");return;}
        status.setText("FRITZ!Box wird abgefragt…");
        new Thread(()->{
            String result;
            try{result=ReplyReceiver.invoke(getApplicationContext(),cmd);}
            catch(Exception e){result="Fehler/keine Bestätigung. Benutzer, AIN, WLAN prüfen. Zustand ggf. in FRITZ!App verifizieren.";}
            ReplyReceiver.BUSY.set(false);
            String display=result;
            runOnUiThread(()->status.setText(display));
        }).start();
    }
}
