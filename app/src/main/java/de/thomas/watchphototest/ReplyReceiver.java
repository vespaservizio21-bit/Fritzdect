package de.thomas.watchphototest;

import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class ReplyReceiver extends BroadcastReceiver {
    static final String ACTION="de.thomas.watchphototest.REPLY_TEST";
    static final String KEY="test_reply";
    @Override public void onReceive(Context context, Intent intent){
        if(!ACTION.equals(intent.getAction()))return;
        Bundle results=RemoteInput.getResultsFromIntent(intent);
        if(results==null)return;
        CharSequence value=results.getCharSequence(KEY);
        if(value==null||value.toString().trim().isEmpty())return;
        String answer=value.toString().replaceAll("[\\r\\n]+"," ");
        if(answer.length()>1000)answer=answer.substring(0,1000);
        SharedPreferences prefs=context.getSharedPreferences("backchannel",Context.MODE_PRIVATE);
        String challenge=intent.getStringExtra("challenge");
        String verdict="";
        if(challenge!=null){
            long now=android.os.SystemClock.elapsedRealtime();
            String command=FritzSimulation.validate(answer,challenge,prefs.getString("challenge",""),now,prefs.getLong("issued",-1),prefs.getLong("expires",-1));
            if(command!=null){
                prefs.edit().remove("challenge").remove("issued").remove("expires").commit();
                verdict=" | SIMULATION "+command+" akzeptiert; nichts geschaltet";
            }else verdict=" | SIMULATION abgewiesen; nichts geschaltet";
        }
        String line=new SimpleDateFormat("HH:mm:ss.SSS",Locale.GERMANY).format(new Date())+
            " | Test "+intent.getStringExtra("run")+" | "+answer+verdict+"\n";
        String history=prefs.getString("replies","")+line;
        if(history.length()>16000)history=history.substring(history.length()-12000);
        prefs.edit().putString("replies",history).apply();
        // Intentionally no SMS, internet, FRITZ or automation action.
    }
}
