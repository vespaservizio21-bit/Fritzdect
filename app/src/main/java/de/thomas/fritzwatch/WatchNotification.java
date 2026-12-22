package de.thomas.fritzwatch;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import java.util.concurrent.atomic.AtomicInteger;

final class WatchNotification {
    static final String KEY="fritz_command";
    static final String ACTION="de.thomas.fritzwatch.REPLY_V5";
    static final String BUTTON="de.thomas.fritzwatch.BUTTON_V5";
    static final String DELETE_TEST="de.thomas.fritzwatch.DELETE_TEST_V5";
    static final int ID=200; // Legacy 0.1 notification
    static final String CHANNEL="watch_commands_v5";
    static final String LEGACY_CHANNEL="watch_commands";
    static final String TEST_CHANNEL="watch_diagnostics_v5";
    static final String OLD_TEST_CHANNEL="watch_diagnostics_v2";
    private static final AtomicInteger NEXT=new AtomicInteger(1000+(int)(System.currentTimeMillis()%1000000000L));

    static void ensureChannels(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel commands=new NotificationChannel(CHANNEL,"Steckdosensteuerung",NotificationManager.IMPORTANCE_HIGH);
        commands.setDescription("Steuerungsnachrichten mit Antwortfunktion");
        nm.createNotificationChannel(commands);
        NotificationChannel test=new NotificationChannel(TEST_CHANNEL,"Benachrichtigungstest 0.5",NotificationManager.IMPORTANCE_HIGH);
        test.setDescription("Einfacher Android-Test ohne Schaltfunktion");
        test.enableVibration(true);
        nm.createNotificationChannel(test);
    }
    static String problem(Context c,String channel){
        ensureChannels(c);
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()) return "Android blockiert Benachrichtigungen dieser App.";
        NotificationChannel ch=nm.getNotificationChannel(channel);
        if(ch==null || ch.getImportance()==NotificationManager.IMPORTANCE_NONE)
            return "Android blockiert diesen Benachrichtigungskanal.";
        return null;
    }
    static boolean isActive(Context c,int id){
        for(StatusBarNotification n:c.getSystemService(NotificationManager.class).getActiveNotifications()){
            if(n.getId()==id) return true;
        }
        return false;
    }
    private static PendingIntent open(Context c){
        return PendingIntent.getActivity(c,201,new Intent(c,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private static synchronized int post(Context c,String channel,Notification notification){
        try {
            if(problem(c,channel)!=null) return -1;
            NotificationManager nm=c.getSystemService(NotificationManager.class);
            // Each send is a new notification event, not an update to a silent old ID.
            // Retain at most one diagnostic and one command notification.
            android.content.SharedPreferences state=c.getSharedPreferences("notification_state",Context.MODE_PRIVATE);
            int previous=state.getInt(channel,-1);
            if(previous>=0) nm.cancel(previous);
            if(CHANNEL.equals(channel)) nm.cancel(state.getInt("watch_commands_v3",-1));
            if(TEST_CHANNEL.equals(channel)) nm.cancel(state.getInt("watch_diagnostics_v4",-1));
            if(TEST_CHANNEL.equals(channel)) {
                int legacyTest=state.getInt(OLD_TEST_CHANNEL,-1);
                if(legacyTest>=0) nm.cancel(legacyTest);
            }
            if(CHANNEL.equals(channel)) {
                nm.cancel(ID);
                int legacy=state.getInt(LEGACY_CHANNEL,-1);
                if(legacy>=0) nm.cancel(legacy);
            }
            int next=NEXT.incrementAndGet();
            nm.notify(next,notification);
            Log.i("FritzWatchBridge","Android notify called; channel="+channel+" id="+next);
            state.edit().putInt(channel,next).apply();
            return next;
        }catch(RuntimeException e){
            Log.w("FritzWatchBridge","Notification could not be posted",e);
            return -1;
        }
    }
    static int publishPlain(Context c,String text){
        ensureChannels(c);
        Notification n=new Notification.Builder(c,TEST_CHANNEL)
                .setSmallIcon(R.drawable.ic_power)
                .setContentTitle("FRITZ Watch Bridge – Test")
                .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(open(c)).setAutoCancel(true)
                .setLocalOnly(false).setPriority(Notification.PRIORITY_HIGH)
                .setWhen(System.currentTimeMillis()).setShowWhen(true).build();
        return post(c,TEST_CHANNEL,n);
    }
    static int publish(Context c,String text){ return publishReply(c,text,false,false); }
    static int publishTest(Context c,String text){ return publishReply(c,text,true,false); }
    static int publishButtons(Context c,String text,boolean testOnly){ return publishReply(c,text,testOnly,true); }
    static int publishDeleteTest(Context c){
        ensureChannels(c);
        Intent deletion=new Intent(c,ReplyReceiver.class).setAction(DELETE_TEST)
            .setData(android.net.Uri.parse("fritzwatch://delete/"+java.util.UUID.randomUUID()));
        PendingIntent pi=PendingIntent.getBroadcast(c,202,deletion,PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,TEST_CHANNEL)
            .setSmallIcon(R.drawable.ic_power).setContentTitle("FRITZ Löschtest")
            .setContentText("Nur diese Meldung löschen. Keine Schaltung möglich.")
            .setDeleteIntent(pi).setLocalOnly(false).setCategory(Notification.CATEGORY_MESSAGE)
            .setVisibility(Notification.VISIBILITY_PRIVATE).build();
        return post(c,TEST_CHANNEL,n);
    }
    private static Notification.Action button(Context c,android.net.Uri uri,String command){
        Intent i=new Intent(c,ReplyReceiver.class).setAction(BUTTON).setData(uri)
            .putExtra("command",command);
        // Distinct immutable PendingIntents for each command; shared one-time menu token.
        PendingIntent pi=PendingIntent.getBroadcast(c,command.hashCode(),i,
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
        return new Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(c,R.drawable.ic_power),command,pi).build();
    }
    private static synchronized int publishReply(Context c,String text,boolean testOnly,boolean buttons){
        ensureChannels(c);
        // A menu created in test mode cannot be armed later by changing settings.
        testOnly=testOnly || !Settings.prefs(c).getBoolean("live",false);
        android.net.Uri uri=android.net.Uri.parse("fritzwatch://reply/"+(testOnly?"test":"menu")+"/"+java.util.UUID.randomUUID());
        Intent reply=new Intent(c,ReplyReceiver.class).setAction(ACTION).setData(uri);
        PendingIntent pi=PendingIntent.getBroadcast(c,200,reply,PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_MUTABLE);
        RemoteInput ri=new RemoteInput.Builder(KEY).setLabel("EIN / AUS / STATUS / TEST")
                .setChoices(new CharSequence[]{"EIN","AUS","STATUS","TEST"}).setAllowFreeFormInput(true).build();
        Notification.Action a=new Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(c,R.drawable.ic_power),"Antworten",pi)
            .addRemoteInput(ri).setAllowGeneratedReplies(false)
            .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build();
        Person self=new Person.Builder().setName("Ich").setKey("self").build();
        Person sender=new Person.Builder().setName("FRITZ!DECT 200").setKey("fritz-dect").build();
        Notification.MessagingStyle style=new Notification.MessagingStyle(self)
                .setGroupConversation(false).addMessage(text,System.currentTimeMillis(),sender);
        Notification.Builder builder=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_power)
                .setContentTitle("FRITZ!DECT 200").setContentText(text)
                .setStyle(style).setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(c))
                .setWhen(System.currentTimeMillis()).setShowWhen(true)
                .setLocalOnly(false).setPriority(Notification.PRIORITY_HIGH).setTimeoutAfter(120000);
        Notification.WearableExtender wearable=new Notification.WearableExtender();
        if(buttons){
            for(String command:new String[]{"EIN","AUS","STATUS"}){
                Notification.Action b=button(c,uri,command);
                builder.addAction(b); wearable.addAction(b);
            }
        }else{
            builder.addAction(a); wearable.addAction(a);
        }
        android.content.SharedPreferences state=c.getSharedPreferences("notification_state",Context.MODE_PRIVATE);
        if(!state.edit().putString("current_reply",uri.toString())
                .putLong("started",android.os.SystemClock.elapsedRealtime())
                .putLong("wall_started",System.currentTimeMillis()).commit()) return -1;
        int id=post(c,CHANNEL,builder.extend(wearable).build());
        if(id<0) disarm(c);
        return id;
    }
    static synchronized void disarm(Context c) {
        android.content.SharedPreferences state=c.getSharedPreferences("notification_state",Context.MODE_PRIVATE);
        state.edit().remove("current_reply").remove("started").remove("wall_started").commit();
        c.getSystemService(NotificationManager.class).cancel(state.getInt(CHANNEL,-1));
    }
    static synchronized boolean consumeCurrentReply(Context c,Intent intent) {
        android.content.SharedPreferences state=c.getSharedPreferences("notification_state",Context.MODE_PRIVATE);
        String current=state.getString("current_reply",null);
        if(current==null || !current.equals(intent.getDataString())
            || !Protocol.fresh(state.getLong("started",-1),android.os.SystemClock.elapsedRealtime())
            || !Protocol.fresh(state.getLong("wall_started",-1),System.currentTimeMillis())) return false;
        return state.edit().remove("current_reply").commit();
    }
}
