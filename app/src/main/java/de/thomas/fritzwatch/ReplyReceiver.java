package de.thomas.fritzwatch;

import android.app.RemoteInput;
import android.content.*;
import android.os.Bundle;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ReplyReceiver extends BroadcastReceiver {
    static final AtomicBoolean BUSY=new AtomicBoolean();
    @Override public void onReceive(Context c,Intent intent) {
        if(!WatchNotification.ACTION.equals(intent.getAction())) return;
        Bundle results=RemoteInput.getResultsFromIntent(intent);
        CharSequence raw=results==null?null:results.getCharSequence(WatchNotification.KEY);
        Protocol.Command cmd=Protocol.parse(raw==null?null:raw.toString());
        if(cmd==Protocol.Command.UNKNOWN){ WatchNotification.publish(c,"Befehl nicht erkannt. Verwende FRITZ TEST/EIN/AUS/STATUS."); return; }
        if(cmd==Protocol.Command.TEST){ WatchNotification.publish(c,"TEST angekommen – nichts geschaltet."); return; }
        if(!Settings.prefs(c).getBoolean("live",false)){ WatchNotification.publish(c,"Testmodus: "+cmd+" angekommen – nichts geschaltet."); return; }
        if(!BUSY.compareAndSet(false,true)){ WatchNotification.publish(c,"Bitte vorherigen Befehl abwarten."); return; }
        PendingResult pending=goAsync();
        Context app=c.getApplicationContext();
        new Thread(()->{
            try {
                String result=invoke(app,cmd);
                WatchNotification.publish(app,result);
            } catch(Exception e) {
                // A failed HTTP response is ambiguous; never auto-retry a switch.
                WatchNotification.publish(app,"Fehler/keine Bestätigung. Zustand auf Handy prüfen.");
            } finally { BUSY.set(false); pending.finish(); }
        },"fritz-command").start();
    }
    static String invoke(Context c,Protocol.Command cmd) throws Exception {
        android.content.SharedPreferences p=Settings.prefs(c);
        return new FritzClient(p.getString("user",""),Settings.password(c),p.getString("ain","")).execute(cmd);
    }
}
