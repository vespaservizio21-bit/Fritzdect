package de.thomas.spotifywatch;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

public final class WatchBrowserService extends Service {
    static final String DEMO="de.thomas.spotifywatch.DEMO",REAL="de.thomas.spotifywatch.REAL",STOP="de.thomas.spotifywatch.STOP";
    static final String NEXT="de.thomas.spotifywatch.NEXT",PREVIOUS="de.thomas.spotifywatch.PREVIOUS",SELECT="de.thomas.spotifywatch.SELECT";
    private static final String CHANNEL="watch_browse";
    private static final int NOTICE=107,WAIT=120_000;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Runnable timeout=()->end("Auswahl automatisch beendet (2 Minuten).");
    private static volatile boolean running;
    private MediaSession session;
    private BrowserMenu menu;
    private boolean demo,busy,stopped;
    private int generation;
    static android.content.SharedPreferences diagnostics(Context c){return c.getSharedPreferences("browser_status",MODE_PRIVATE);}
    private void status(String msg){diagnostics(this).edit().putString("last",msg).apply();}
    static boolean active(Context c){return running;}
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onCreate(){
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Aktive Uhr-Auswahl",NotificationManager.IMPORTANCE_LOW));
    }
    private Notification notice(String text){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,WatchBrowserService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_music).setContentTitle("Watch Music Browser")
            .setContentText(text).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,"Beenden",stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String action=intent==null?null:intent.getAction();
        if(STOP.equals(action)){end("Auswahl beendet. Normale Musiksteuerung wieder verfügbar.");return START_NOT_STICKY;}
        if(NEXT.equals(action)||PREVIOUS.equals(action)||SELECT.equals(action)){
            if(menu!=null&&!stopped&&!busy)command(action,"Handy");
            else if(!active(this))stopSelf();
            return START_NOT_STICKY;
        }
        if(!DEMO.equals(action)&&!REAL.equals(action)){stopSelf();return START_NOT_STICKY;}
        if(session!=null||busy){status("Eine Auswahl läuft bereits. Bitte zuerst beenden.");return START_NOT_STICKY;}
        demo=DEMO.equals(action);stopped=false;busy=true;generation++;
        int currentGeneration=generation;
        Notification n=notice("Auswahl wird vorbereitet…");
        if(Build.VERSION.SDK_INT>=34)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NOTICE,n);
        running=true;
        status(demo?"Testmodus – keine Spotify-Anfrage.":"Spotify-Bibliothek wird geladen…");
        renew();
        worker.execute(()->{
            try{
                List<BrowserMenu.Entry> playlists, favorites;
                if(demo){
                    playlists=List.of(new BrowserMenu.Entry(BrowserMenu.Kind.PLAYLIST,"Demo: Rock","Keine Wiedergabe",""),
                        new BrowserMenu.Entry(BrowserMenu.Kind.PLAYLIST,"Demo: Entspannung","Keine Wiedergabe",""));
                    favorites=List.of(new BrowserMenu.Entry(BrowserMenu.Kind.TRACK,"Demo: Lieblingssong 1","Keine Wiedergabe",""),
                        new BrowserMenu.Entry(BrowserMenu.Kind.TRACK,"Demo: Lieblingssong 2","Keine Wiedergabe",""));
                }else{
                    SpotifyApi api=new SpotifyApi(this);playlists=api.playlists();favorites=api.favorites();
                }
                main.post(()->{if(stopped||generation!=currentGeneration)return;menu=new BrowserMenu(playlists,favorites);busy=false;publishSession();});
            }catch(Exception e){main.post(()->{if(!stopped&&generation==currentGeneration)end("Bibliothek: "+friendly(e));});}
        });
        return START_NOT_STICKY;
    }
    private void publishSession(){
        session=new MediaSession(this,"WatchMusicBrowser");
        session.setCallback(new MediaSession.Callback(){
            @Override public void onSkipToNext(){command(NEXT,"Mediensitzung");}
            @Override public void onSkipToPrevious(){command(PREVIOUS,"Mediensitzung");}
            @Override public void onPlay(){command(SELECT,"Mediensitzung");}
            @Override public void onPause(){command(STOP,"Mediensitzung");}
            @Override public void onStop(){command(STOP,"Mediensitzung");}
        },main);
        // A paused browsing session, not a fictional playing audio stream.
        session.setPlaybackToLocal(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).build());
        session.setSessionActivity(PendingIntent.getActivity(this,2,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE));
        update("Bereit – Uhr-Musikauswahl");
        session.setActive(true);renew();
    }
    private void renew(){main.removeCallbacks(timeout);main.postDelayed(timeout,WAIT);}
    private void update(String source){
        BrowserMenu.Entry e=menu.current();
        String position=(menu.index()+1)+"/"+menu.size();
        String title=e.title();
        session.setMetadata(new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE,title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,(demo?"TEST · ":"Auswahl · ")+position+" · "+e.detail())
            .putString(MediaMetadata.METADATA_KEY_ALBUM,"Vor/Zurück · Play = wählen")
            .putLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER,menu.index()+1)
            .putLong(MediaMetadata.METADATA_KEY_NUM_TRACKS,menu.size()).build());
        session.setPlaybackState(new PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_PAUSE|
                PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_STOP)
            .setState(PlaybackState.STATE_PAUSED,0,0f).build());
        String display=source+": "+title+" ("+position+")";
        status(display);
        getSystemService(NotificationManager.class).notify(NOTICE,notice(display));
    }
    private void command(String action,String source){
        if(stopped||busy||menu==null)return;
        renew();
        if(STOP.equals(action)){end(source+": Auswahl beendet.");return;}
        if(NEXT.equals(action)){menu.move(1);update(source+" · Weiter");return;}
        if(PREVIOUS.equals(action)){menu.move(-1);update(source+" · Zurück");return;}
        if(!SELECT.equals(action))return;
        BrowserMenu.Entry selected=menu.select();
        if(selected==null){update(source+" · Menü geöffnet");return;}
        if(selected.kind()==BrowserMenu.Kind.EXIT){end(source+": Auswahl geschlossen.");return;}
        if(demo){end(source+": TEST bestätigt – "+selected.title()+". Kein Musikstart.");return;}
        busy=true;
        status(source+": Spotify startet "+selected.title()+" …");
        // Release immediately so ordinary Spotify control can resume; service stays alive for the one request.
        releaseSession();
        getSystemService(NotificationManager.class).notify(NOTICE,notice("Spotify-Anfrage läuft…"));
        int currentGeneration=generation;
        worker.execute(()->{
            try {
                new SpotifyApi(this).play(selected);
                main.post(()->{if(!stopped&&generation==currentGeneration)end("Spotify hat Start bestätigt: "+selected.title());});
            } catch(Exception e){main.post(()->{if(!stopped&&generation==currentGeneration)end("Wiedergabe nicht bestätigt: "+friendly(e));});}
        });
    }
    private static String friendly(Exception e){
        if(e instanceof java.io.IOException||e instanceof IllegalArgumentException||e instanceof IllegalStateException)
            return e.getMessage()!=null&&e.getMessage().startsWith("HTTP ")?e.getMessage():
                (e instanceof IllegalStateException?"Anmeldung oder Sitzung prüfen.":"Netzwerk oder API-Anfrage prüfen.");
        return "Spotify-Anmeldung/Bibliotheksformat prüfen.";
    }
    private void releaseSession(){
        if(session!=null){session.setActive(false);session.release();session=null;}
    }
    private void end(String message){
        if(stopped)return;
        stopped=true;generation++;status(message);
        main.removeCallbacks(timeout);releaseSession();menu=null;busy=false;
        running=false;
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onTaskRemoved(Intent rootIntent){end("Auswahl beendet (App geschlossen).");super.onTaskRemoved(rootIntent);}
    @Override public void onDestroy(){
        main.removeCallbacksAndMessages(null);releaseSession();worker.shutdownNow();
        running=false;super.onDestroy();
    }
}
