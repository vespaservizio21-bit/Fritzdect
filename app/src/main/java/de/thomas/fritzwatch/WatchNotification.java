package de.thomas.fritzwatch;

import android.app.*;
import android.content.*;
import android.os.Build;

final class WatchNotification {
    static final String KEY="fritz_command";
    static final String ACTION="de.thomas.fritzwatch.REPLY";
    static final int ID=200;
    static final String CHANNEL="watch_commands";
    static void publish(Context c,String text) {
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Steckdosensteuerung",NotificationManager.IMPORTANCE_DEFAULT));
        Intent reply=new Intent(c,ReplyReceiver.class).setAction(ACTION);
        PendingIntent pi=PendingIntent.getBroadcast(c,200,reply,PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        RemoteInput ri=new RemoteInput.Builder(KEY).setLabel("FRITZ TEST / EIN / AUS / STATUS")
                .setChoices(new CharSequence[]{"FRITZ TEST","FRITZ EIN","FRITZ AUS","FRITZ STATUS"}).setAllowFreeFormInput(true).build();
        Notification.Action a=new Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(c,R.drawable.ic_power),"Antworten",pi)
            .addRemoteInput(ri).setAllowGeneratedReplies(false)
            .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build();
        Person self=new Person.Builder().setName("Ich").build();
        Person sender=new Person.Builder().setName("FRITZ!DECT 200").build();
        Notification.MessagingStyle style=new Notification.MessagingStyle(self)
                .addMessage(text,System.currentTimeMillis(),sender);
        PendingIntent open=PendingIntent.getActivity(c,201,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_power)
                .setContentTitle("FRITZ!DECT 200").setContentText(text)
                .setStyle(style).setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open)
                .setOnlyAlertOnce(true).addAction(a).build();
        nm.notify(ID,n);
    }
}
