package de.thomas.fritzwatch;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;

/** Documented Gadgetbridge PebbleKit text notification API. No reply or switch command. */
final class GadgetbridgeLink {
    private static final String PACKAGE = "nodomain.freeyourgadget.gadgetbridge";
    private static final String ACTION = "com.getpebble.action.SEND_NOTIFICATION";

    static void sendTest(Context c) throws Exception {
        sendText(c,"FRITZ 0.5 – Direkttest","Gadgetbridge-Intent ohne Android-Nachricht. Keine Schaltung.");
    }

    static void sendText(Context c,String title,String body) throws Exception {
        c.getPackageManager().getPackageInfo(PACKAGE, 0);
        JSONObject message = new JSONObject();
        message.put("title", title);
        message.put("body", body);
        Intent i = new Intent(ACTION).setPackage(PACKAGE)
                .putExtra("sender", c.getPackageName())
                .putExtra("messageType", "PEBBLE_ALERT")
                .putExtra("notificationData", new JSONArray().put(message).toString());
        c.sendBroadcast(i);
    }

    static String diagnostics(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        String access = "nicht erkennbar";
        try {
            String enabled = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            access = "nicht freigegeben";
            if (enabled != null) {
                for (String value : enabled.split(":")) {
                    ComponentName component = ComponentName.unflattenFromString(value);
                    if (component != null && PACKAGE.equals(component.getPackageName())) {
                        access = "freigegeben (aktive Verbindung nicht nachweisbar)";
                        break;
                    }
                }
            }
        } catch (RuntimeException ignored) {}
        String installed = "nein";
        try { c.getPackageManager().getPackageInfo(PACKAGE, 0); installed = "ja"; }
        catch (Exception ignored) {}
        return "Android-Benachrichtigungen: " + (nm.areNotificationsEnabled() ? "erlaubt" : "gesperrt")
                + "\nTestkanal: " + importance(nm, WatchNotification.TEST_CHANNEL)
                + "\nSteuerungskanal: " + importance(nm, WatchNotification.CHANNEL)
                + "\nGadgetbridge installiert: " + installed
                + "\nGadgetbridge-Benachrichtigungszugriff: " + access;
    }

    private static String importance(NotificationManager nm, String id) {
        android.app.NotificationChannel channel = nm.getNotificationChannel(id);
        if (channel == null) return "fehlt";
        int importance = channel.getImportance();
        if (importance == NotificationManager.IMPORTANCE_NONE) return "gesperrt";
        if (importance >= NotificationManager.IMPORTANCE_HIGH) return "hoch";
        if (importance >= NotificationManager.IMPORTANCE_DEFAULT) return "normal";
        return "niedrig / stumm";
    }
}
