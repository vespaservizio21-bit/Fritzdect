package de.thomas.spotifywatch;

import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.service.notification.NotificationListenerService;
import java.util.List;

/** Optional diagnostic only. Never reads or persists any notification contents. */
public final class SessionInspector extends NotificationListenerService {
    static String describe(Context c){
        try {
            List<MediaController> sessions=c.getSystemService(MediaSessionManager.class)
                .getActiveSessions(new ComponentName(c,SessionInspector.class));
            if(sessions.isEmpty())return "Keine aktive Mediensitzung.";
            String first=sessions.get(0).getPackageName();
            if(first.equals(c.getPackageName()))return "Watch Music Browser ist an erster Stelle. Uhren-Musiktasten testen.";
            return "Android bevorzugt: "+first+". Andere Musik pausieren; ggf. Musikkarte schließen.";
        }catch(SecurityException e){return "Optionale Sitzungskontrolle: Benachrichtigungszugriff für diese App nicht erteilt.";}
        catch(Exception e){return "Sitzungspriorität konnte nicht gelesen werden.";}
    }
}
