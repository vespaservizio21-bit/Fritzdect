package de.thomas.fritzwatch;

import android.Manifest;
import android.app.*;
import android.content.pm.PackageManager;
import android.content.Intent;

import android.os.*;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import android.graphics.Color;

public final class MainActivity extends Activity {
    EditText user,pass,ain;
    Switch live;
    TextView status, replyStatus, accessStatus;
    private final Handler delayHandler=new Handler(Looper.getMainLooper());
    private Runnable pendingDelayed;
    LinearLayout root;
    private static final int REQUEST_NOTIFICATIONS=1;
    private boolean pendingPlain, pendingDiagnostic;
    private String pendingText;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(20*getResources().getDisplayMetrics().density);
        root.setPadding(p,p,p,p); scroll.addView(root); setContentView(scroll);
        TextView title=new TextView(this); title.setText("FRITZ!DECT 200"); title.setTextSize(26); root.addView(title);
        label("Version 0.5 – Antwort, Tasten und Löschdiagnose. Spotify unverändert.");
        android.content.SharedPreferences cfg=Settings.prefs(this);
        user=field("FRITZ!Box-Benutzer",cfg.getString("user",""),InputType.TYPE_CLASS_TEXT);
        pass=field("Kennwort (leer = bisheriges behalten)","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ain=field("AIN (12 Ziffern)",cfg.getString("ain",""),InputType.TYPE_CLASS_PHONE);
        live=new Switch(this); live.setText("Echte Schaltung erlauben"); live.setChecked(cfg.getBoolean("live",false)); root.addView(live);
        label("Nur für ungefährliche Verbraucher. Bei Testmodus wird kein Netzwerk-Aufruf durch Uhrbefehle ausgelöst.");
        button("Einstellungen speichern",v->save());
        status=new TextView(this); status.setTextSize(16); root.addView(status);
        status.setText("Bereit. FRITZ!Box: fritz.box (lokales WLAN).");
        button("Einfacher Benachrichtigungstest (Handy / Uhr)",v->
            sendTest(true,"FRITZ Watch Bridge: einfacher Benachrichtigungstest. Keine Schaltung."));
        button("Android-Test nach 8 Sekunden (Display sperren)",v->delayedTest());
        button("Gadgetbridge-Direkttest (ohne Android-Nachricht)",v->directTest());
        label("Für den Direkttest in Gadgetbridge: Benachrichtigungen → Pebble-Nachrichten → Immer. Die Nachricht enthält keine Antwortfunktion.");
        accessStatus=new TextView(this); root.addView(accessStatus);
        button("Diagnose aktualisieren",v->updateDiagnostics());
        button("Testkanal einstellen",v->openNotificationSettings(WatchNotification.TEST_CHANNEL));
        button("Steuerungskanal einstellen",v->openNotificationSettings(WatchNotification.CHANNEL));
        button("Antworttest an Uhr senden (schaltet niemals)",v->
            sendTest(false,true,"Antworte EIN, AUS, STATUS oder TEST. Diese Nachricht schaltet nie."));
        label("Letzte empfangene Antwort (Handy oder Uhr):");
        replyStatus=new TextView(this); root.addView(replyStatus);
        updateReplyStatus();
        button("Antwortstatus aktualisieren",v->updateReplyStatus());
        button("Schaltmenü an Uhr senden (2 Minuten)",v->
            sendTest(false,"Antwort: EIN | AUS | STATUS. Einmalig, 2 Minuten."));
        button("Tastentest EIN / AUS / STATUS (schaltet nie)",v->alternate(true,false));
        button("Schaltmenü mit Tasten (2 Minuten)",v->alternate(false,false));
        button("Löschtest (schaltet nie)",v->alternate(true,true));
        button("Uhr-Schaltmenü deaktivieren",v->{
            WatchNotification.disarm(this);
            status.setText("Uhr-Schaltmenü deaktiviert.");
        });
        label("Nur eigene Meldung löschen; ein Löschereignis wird ausschließlich protokolliert. Keine andere Nachricht steuert FRITZ.");
        button("Android-Benachrichtigungen einstellen",v->openNotificationSettings(null));
        button("Benachrichtigungszugriff (Gadgetbridge)",v->{
            try { startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            catch(Exception e){ status.setText("Bitte in Android nach Benachrichtigungszugriff suchen."); }
        });
        button("Status auf Handy prüfen",v->phone(Protocol.Command.STATUS));
        button("Auf Handy einschalten",v->confirm(Protocol.Command.ON));
        button("Auf Handy ausschalten",v->confirm(Protocol.Command.OFF));
        WatchNotification.ensureChannels(this);
        updateDiagnostics();
    }
    @Override protected void onResume(){
        super.onResume();
        updateReplyStatus();
        updateDiagnostics();
    }
    private void updateDiagnostics(){
        if(accessStatus==null) return;
        accessStatus.setText(GadgetbridgeLink.diagnostics(this));
    }
    private void delayedTest(){
        if(pendingDelayed!=null) delayHandler.removeCallbacks(pendingDelayed);
        String problem=WatchNotification.problem(this,WatchNotification.TEST_CHANNEL);
        if(problem!=null){status.setText(problem+" Bitte freigeben, danach erneut starten.");openNotificationSettings(null);return;}
        status.setText("Test in 8 Sekunden. Jetzt Home drücken oder Display sperren. Bei Tiefschlaf kann Android den Versand verzögern.");
        pendingDelayed=()->{
            pendingDelayed=null;
            postTest(true,false,"FRITZ 0.5: verzögerter Android-Test. Keine Schaltung.");
        };
        delayHandler.postDelayed(pendingDelayed,8000);
    }
    private void directTest(){
        try{
            GadgetbridgeLink.sendTest(this);
            status.setText("Direkt-Intent an Gadgetbridge gesendet. Bitte Uhr prüfen. Kein Android-Hinweis und keine Antwortfunktion erwartet; Zustellung nicht bestätigt.");
        }catch(Exception e){status.setText("Direkt-Intent nicht gesendet. Gadgetbridge-Installation und Einstellungen prüfen.");}
    }
    @Override protected void onDestroy(){
        if(pendingDelayed!=null) delayHandler.removeCallbacks(pendingDelayed);
        super.onDestroy();
    }
    private void alternate(boolean testOnly,boolean deletion){
        String problem=WatchNotification.problem(this,deletion?WatchNotification.TEST_CHANNEL:WatchNotification.CHANNEL);
        if(problem!=null){status.setText(problem+" Bitte Berechtigung erteilen, erneut testen.");openNotificationSettings(null);return;}
        int id=deletion?WatchNotification.publishDeleteTest(this):
            WatchNotification.publishButtons(this,testOnly?"Tastentest: EIN / AUS / STATUS. Schaltet nie.":"FRITZ EIN / AUS / STATUS – einmalig.",testOnly);
        status.setText(id<0?"Meldung nicht erstellt.":"Android-Meldung erstellt, ID "+id+". Uhr prüfen; Zustellung nicht bestätigt.");
    }
    private void updateReplyStatus(){
        if(replyStatus==null) return;
        android.content.SharedPreferences p=getSharedPreferences("reply_diagnostics",MODE_PRIVATE);
        long date=p.getLong("last_time",0);
        replyStatus.setText(date==0?"Noch keine Antwort empfangen.":
            android.text.format.DateFormat.getDateFormat(this).format(new java.util.Date(date))+" "+
            android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(date))+" – "+p.getString("last_result",""));
    }
    void label(String s){ TextView t=new TextView(this);t.setText(s); root.addView(t); }
    EditText field(String hint,String value,int type){ EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setText(value);e.setSingleLine(true);root.addView(e);return e; }
    void button(String text,View.OnClickListener listener){ Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(listener);root.addView(b); }
    void sendTest(boolean plain,String message){ sendTest(plain,false,message); }
    void sendTest(boolean plain,boolean diagnostic,String message){
        WatchNotification.ensureChannels(this);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            pendingPlain=plain; pendingDiagnostic=diagnostic; pendingText=message;
            status.setText("Android-Berechtigung für Benachrichtigungen erforderlich.");
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQUEST_NOTIFICATIONS);
            return;
        }
        postTest(plain,diagnostic,message);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode!=REQUEST_NOTIFICATIONS) return;
        String message=pendingText; pendingText=null;
        if(results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED){
            if(message!=null) postTest(pendingPlain,pendingDiagnostic,message);
            else status.setText("Benachrichtigungen erlaubt. Bitte Test erneut starten.");
        }else{
            status.setText("Benachrichtigungen nicht erlaubt. Bitte in den Android-Einstellungen freigeben.");
            openNotificationSettings(null);
        }
    }
    private void postTest(boolean plain,boolean diagnostic,String message){
        String channel=plain?WatchNotification.TEST_CHANNEL:WatchNotification.CHANNEL;
        String problem=WatchNotification.problem(this,channel);
        if(problem!=null){status.setText(problem);openNotificationSettings(
            getSystemService(NotificationManager.class).areNotificationsEnabled()?channel:null);return;}
        int id=plain?WatchNotification.publishPlain(this,message):(diagnostic?WatchNotification.publishTest(this,message):WatchNotification.publish(this,message));
        if(id<0){status.setText("Android hat die Testnachricht nicht angenommen. Einstellungen prüfen.");return;}
        status.setText("Android-Benachrichtigung wird geprüft…");
        new Handler(Looper.getMainLooper()).postDelayed(()->{
            if(isFinishing() || isDestroyed()) return;
            if(WatchNotification.isActive(this,id)){
                status.setText("Android: Nachricht aktiv (ID "+id+"). Falls nicht auf der Uhr: Gadgetbridge-Zugriff prüfen und Direkttest getrennt starten.");
            }else{
                status.setText("Android: Nachricht nicht mehr aktiv oder unterdrückt. Benachrichtigungseinstellungen prüfen und Test wiederholen.");
            }
        },700);
    }
    private void openNotificationSettings(String channel){
        Intent i=new Intent(channel==null?android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS:
            android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
        if(channel!=null) i.putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,channel);
        try {startActivity(i);}
        catch(Exception e){status.setText("Bitte Android-Einstellungen → Apps → FRITZ Watch Bridge → Benachrichtigungen öffnen.");}
    }
    void save(){
        try{
            String a=ain.getText().toString().replaceAll("\\s","");
            String u=user.getText().toString().trim(), pw=pass.getText().toString();
            if(live.isChecked()){
                String actual=pw.isEmpty()?Settings.password(this):pw;
                new FritzClient(u,actual,a);
            }
            WatchNotification.disarm(this);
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
