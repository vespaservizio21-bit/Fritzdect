package de.thomas.spotifywatch;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private TextView status,priority,auth;
    private EditText clientId;
    private LinearLayout root;
    private SpotifyApi api;
    private Button connect,disconnect,demo,real;
    private boolean authBusy;
    private final Runnable refresh=new Runnable(){@Override public void run(){refresh();main.postDelayed(this,800);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);api=new SpotifyApi(this);
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        int p=dp(18);root.setPadding(p,p,p,p);scroll.addView(root);setContentView(scroll);
        if(Build.VERSION.SDK_INT>=30)scroll.setOnApplyWindowInsetsListener((view,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            root.setPadding(p+bars.left,p+bars.top,p+bars.right,p+bars.bottom);return insets;
        });
        TextView title=label("Watch Music Browser");title.setTextSize(27);title.setTextColor(Color.rgb(82,205,158));
        label("Huawei Watch GT 5 Pro · Gadgetbridge · experimentell");
        label("1 · Uhrverbindung testen").setTextSize(21);
        label("Keine Spotify-Anmeldung nötig. Normale Musik pausieren. Uhr-Musik öffnen und Telefon auswählen. Mit Vor/Zurück blättern und Play wählen.");
        demo=button("Demo-Auswahl starten",()->startBrowser(true));
        button("Auswahl beenden",()->send(WatchBrowserService.STOP));
        status=label("Bereit");status.setTextSize(18);
        priority=label("");
        button("Optionale Sitzungsdiagnose erlauben",()->{
            try{startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
            catch(Exception e){status.setText("Android-Einstellungen → Benachrichtigungszugriff öffnen.");}
        });
        label("Die Diagnose liest nur die Priorität aktiver Android-Mediensitzungen, keine Nachrichteninhalte.");
        LinearLayout row=new LinearLayout(this);root.addView(row);
        buttonIn(row,"←",()->send(WatchBrowserService.PREVIOUS));
        buttonIn(row,"▶ Wählen",()->send(WatchBrowserService.SELECT));
        buttonIn(row,"→",()->send(WatchBrowserService.NEXT));
        label("Diese drei Handytasten dienen zur Kontrolle; sie beweisen noch keine Verbindung zur Uhr.");
        label("2 · Spotify verbinden").setTextSize(21);
        auth=label("");
        label("Für private Nutzung: Im Spotify Developer Dashboard eine App anlegen, Web API auswählen und diese Redirect-URI hinterlegen:");
        TextView redirect=label(SpotifyApi.REDIRECT);redirect.setTextIsSelectable(true);
        button("Redirect-URI kopieren",()->{
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Redirect URI",SpotifyApi.REDIRECT));
            Toast.makeText(this,"URI kopiert",Toast.LENGTH_SHORT).show();
        });
        button("Spotify Developer Dashboard öffnen",()->open(Uri.parse("https://developer.spotify.com/dashboard")));
        clientId=new EditText(this);clientId.setHint("Client-ID (32 Zeichen, kein Secret)");
        clientId.setSingleLine(true);clientId.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        clientId.setText(api.clientId());root.addView(clientId);
        connect=button("Spotify anmelden",()->signIn());
        disconnect=button("Spotify-Verbindung lokal löschen",()->{
            send(WatchBrowserService.STOP);api.disconnect();auth.setText("Nicht verbunden. Zugriff zusätzlich im Spotify-Konto entziehbar.");
        });
        label("3 · Eigene Spotify-Bibliothek").setTextSize(21);
        button("Spotify öffnen",()->{
            Intent i=getPackageManager().getLaunchIntentForPackage("com.spotify.music");
            if(i!=null)startActivity(i);else open(Uri.parse("https://open.spotify.com/"));
        });
        label("Spotify auf einem Gerät öffnen und kurz abspielen, dann pausieren. Die App lädt je bis zu 50 Playlists und 50 gespeicherte Songs. Auswahl auf der Uhr startet Spotify auf dem aktiven Gerät; danach endet das Auswahlmenü.");
        real=button("Echte Bibliothek an Uhr senden",()->startBrowser(false));
        label("Wenn die Uhr weiterhin normale Titelnavigation zeigt, hat Android Spotify als bevorzugte Mediensitzung ausgewählt. Demo beenden. Kein Huawei Health, keine Änderung an FRITZ oder Gadgetbridge.");
        handleCallback(getIntent());
    }
    private int dp(int d){return (int)(d*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String t){TextView v=new TextView(this);v.setText(t);v.setTextSize(15);v.setPadding(0,dp(8),0,dp(6));root.addView(v);return v;}
    private Button button(String text,Runnable run){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->run.run());root.addView(b);return b;}
    private void buttonIn(LinearLayout parent,String text,Runnable run){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->run.run());parent.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
    private void open(Uri uri){try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception e){Toast.makeText(this,"Kein Browser verfügbar",Toast.LENGTH_LONG).show();}}
    private void signIn(){
        if(authBusy||WatchBrowserService.active(this))return;
        try{open(api.authorize(clientId.getText().toString().trim()));}
        catch(Exception e){new AlertDialog.Builder(this).setMessage(e instanceof IllegalArgumentException?e.getMessage():"Anmeldung konnte nicht vorbereitet werden.").setPositiveButton("OK",null).show();}
    }
    private void startBrowser(boolean test){
        if(WatchBrowserService.active(this)){status.setText("Bitte die laufende Auswahl zuerst beenden.");return;}
        if(!test&&!api.connected()){auth.setText("Zuerst Spotify verbinden.");return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);
            Toast.makeText(this,"Bitte erlauben und Auswahl erneut starten.",Toast.LENGTH_LONG).show();return;
        }
        try{startForegroundService(new Intent(this,WatchBrowserService.class).setAction(test?WatchBrowserService.DEMO:WatchBrowserService.REAL));}
        catch(Exception e){status.setText("Auswahldienst konnte nicht gestartet werden.");}
    }
    private void send(String action){
        if(!WatchBrowserService.active(this)){status.setText("Keine Auswahl aktiv.");return;}
        startService(new Intent(this,WatchBrowserService.class).setAction(action));
    }
    private void refresh(){
        if(isDestroyed())return;
        android.content.SharedPreferences p=WatchBrowserService.diagnostics(this);
        boolean active=WatchBrowserService.active(this);
        status.setText(p.getString("last","Bereit"));
        priority.setText(SessionInspector.describe(this));
        auth.setText(authBusy?"Spotify-Anmeldung wird verarbeitet…":api.connected()?"Spotify verbunden":"Spotify nicht verbunden");
        connect.setEnabled(!authBusy&&!active);disconnect.setEnabled(!authBusy&&!active&&api.connected());
        real.setEnabled(!authBusy&&!active&&api.connected());demo.setEnabled(!active);
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleCallback(intent);}
    private void handleCallback(Intent intent){
        if(intent==null||!Intent.ACTION_VIEW.equals(intent.getAction())||intent.getData()==null||authBusy)return;
        Uri uri=intent.getData();setIntent(new Intent(this,MainActivity.class));authBusy=true;
        auth.setText("Spotify-Anmeldung wird verarbeitet…");
        io.execute(()->{
            String result;
            try{api.finish(uri);result="Spotify verbunden.";}
            catch(Exception e){result="Spotify-Anmeldung nicht bestätigt. Client-ID, Redirect-URI und Kontofreigabe prüfen.";}
            String finalResult=result;
            main.post(()->{authBusy=false;if(!isDestroyed()){refresh();new AlertDialog.Builder(this).setMessage(finalResult).setPositiveButton("OK",null).show();}});
        });
    }
    @Override protected void onResume(){super.onResume();main.removeCallbacks(refresh);main.post(refresh);}
    @Override protected void onPause(){main.removeCallbacks(refresh);super.onPause();}
    @Override protected void onDestroy(){main.removeCallbacksAndMessages(null);io.shutdown();super.onDestroy();}
}
