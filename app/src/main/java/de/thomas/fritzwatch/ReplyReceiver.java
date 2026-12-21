package de.thomas.fritzwatch;

import android.app.RemoteInput;
import android.content.*;
import android.os.Bundle;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ReplyReceiver extends BroadcastReceiver {
    static final AtomicBoolean BUSY=new AtomicBoolean();
    @Override public void onReceive(Context c,Intent intent) {
        if(!WatchNotification.ACTION.equals(intent.getAction()) || !WatchNotification.consumeCurrentReply(c,intent)) return;
        Bundle results=RemoteInput.getResultsFromIntent(intent);
        CharSequence raw=results==null?null:results.getCharSequence(WatchNotification.KEY);
        Protocol.Command cmd=Protocol.parse(raw==null?null:raw.toString());
        boolean testOnly=intent.getData()==null || !Protocol.isMenuPath(intent.getData().getPath());
        if(cmd==Protocol.Command.UNKNOWN){ report(c,"Befehl nicht erkannt. Verwende FRITZ TEST/EIN/AUS/STATUS.",testOnly); return; }
        if(cmd==Protocol.Command.TEST){ report(c,"TEST angekommen – nichts geschaltet.",testOnly); return; }
        if(testOnly){ report(c,"Diagnose: "+cmd+" angekommen – nichts geschaltet.",true); return; }
        if(!Settings.prefs(c).getBoolean("live",false)){ report(c,"Testmodus: "+cmd+" angekommen – nichts geschaltet.",false); return; }
        if(!BUSY.compareAndSet(false,true)){ report(c,"Bitte vorherigen Befehl abwarten.",false); return; }
        PendingResult pending=goAsync();
        Context app=c.getApplicationContext();
        new Thread(()->{
            try {
                String result=invoke(app,cmd);
                report(app,result,false);
            } catch(Exception e) {
                // A failed HTTP response is ambiguous; never auto-retry a switch.
                report(app,"Fehler/keine Bestätigung. Zustand auf Handy prüfen.",false);
            } finally { BUSY.set(false); pending.finish(); }
        },"fritz-command").start();
    }
    private static void report(Context c,String result,boolean testOnly) {
        c.getSharedPreferences("reply_diagnostics",Context.MODE_PRIVATE).edit()
                .putString("last_result",result).putLong("last_time",System.currentTimeMillis()).apply();
        if(testOnly) WatchNotification.publishTest(c,result);
        else WatchNotification.publish(c,result);
    }
    static String invoke(Context c,Protocol.Command cmd) throws Exception {
        android.content.SharedPreferences p=Settings.prefs(c);
        return new FritzClient(p.getString("user",""),Settings.password(c),p.getString("ain","")).execute(cmd);
    }
}
