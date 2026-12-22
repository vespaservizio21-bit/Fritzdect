package de.thomas.watchphototest;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;

public final class MainActivity extends Activity {
    private static final String CHANNEL = "photo_test";
    private static final int PICK = 42, PERMISSION = 43;
    private static final int TEXT_ID = 101, PHOTO_ID = 102;
    private Bitmap photo;
    private ImageView preview;
    private TextView status;
    private Button sendPhoto;
    private Spinner sizes;
    private Uri selected;
    private boolean loading;
    private int pending;
    private final int[] dimensions = {128, 240, 320};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Uhren-Fototest", NotificationManager.IMPORTANCE_HIGH));
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Math.round(20 * getResources().getDisplayMetrics().density);
        root.setPadding(p,p,p,p);
        scroll.addView(root);
        setContentView(scroll);
        TextView title = new TextView(this); title.setText("Watch Photo Test"); title.setTextSize(26); root.addView(title);
        TextView info = new TextView(this);
        info.setText("Verbinde deine GT 5 Pro mit Gadgetbridge. Erlaube Benachrichtigungen von Watch Photo Test in Gadgetbridge. Dieser Test ändert weder Gadgetbridge noch die Bluetooth-Kopplung.");
        root.addView(info);
        Button text = button(root, "1. Text-Test senden"); text.setOnClickListener(v -> requestSend(TEXT_ID));
        Button pick = button(root, "2. Foto auswählen"); pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*");
            startActivityForResult(i,PICK);
        });
        TextView label = new TextView(this); label.setText("Maximale Bildkante"); root.addView(label);
        sizes = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"128 Pixel","240 Pixel","320 Pixel"});
        sizes.setAdapter(adapter); sizes.setSelection(1); root.addView(sizes);
        sizes.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { if(selected != null) load(selected); }
            public void onNothingSelected(AdapterView<?> a) {}
        });
        preview = new ImageView(this); preview.setAdjustViewBounds(true); preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(preview,new LinearLayout.LayoutParams(-1, p*10));
        sendPhoto = button(root, "3. Foto an Gadgetbridge senden"); sendPhoto.setEnabled(false);
        sendPhoto.setOnClickListener(v -> requestSend(PHOTO_ID));
        Button clear = button(root,"Testnachrichten löschen"); clear.setOnClickListener(v -> {
            nm.cancel(TEXT_ID); nm.cancel(PHOTO_ID); status.setText("Testnachrichten auf dem Handy gelöscht.");
        });
        status = new TextView(this); status.setText("Bereit. Öffne bei Bedarf die Foto-Nachricht auf der Uhr."); root.addView(status);
        TextView note = new TextView(this); note.setText("Experiment: Eine Android-Bildbenachrichtigung wird erstellt. Gadgetbridge entscheidet über Bluetooth-Übertragung und die Uhr über die Anzeige. Eine Bestätigung von der Uhr liegt dieser App nicht vor. Fotos verlassen das Handy nur über deine bestehende Benachrichtigungsweiterleitung.");
        root.addView(note);
    }
    private Button button(LinearLayout root,String caption) {
        Button b = new Button(this); b.setText(caption); root.addView(b); return b;
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==PICK && result==RESULT_OK && data!=null && data.getData()!=null) {
            selected=data.getData(); load(selected);
        }
    }
    private int generation;
    private void load(Uri uri) {
        int max=dimensions[sizes.getSelectedItemPosition()];
        int token=++generation;
        loading=true; sendPhoto.setEnabled(false); photo=null; preview.setImageDrawable(null);
        status.setText("Foto wird vorbereitet …");
        new Thread(() -> {
            try {
                Bitmap bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)-> {
                    int w=info.getSize().getWidth(), h=info.getSize().getHeight();
                    double factor=Math.min(1.0,(double)max/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)Math.round(w*factor)),Math.max(1,(int)Math.round(h*factor)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                Bitmap safe=bitmap.copy(Bitmap.Config.ARGB_8888,false);
                if (safe==null) throw new IOException("Bitmap konnte nicht kopiert werden");
                runOnUiThread(() -> {
                    if(isFinishing() || token!=generation) return;
                    photo=safe; loading=false; preview.setImageBitmap(photo); sendPhoto.setEnabled(true);
                    status.setText("Foto bereit: "+photo.getWidth()+" × "+photo.getHeight()+" Pixel.");
                });
            } catch(Exception e) {
                runOnUiThread(() -> { if(token==generation && !isFinishing()) {
                    loading=false; status.setText("Foto konnte nicht geöffnet werden. Bitte eine andere Datei wählen.");
                }});
            }
        }).start();
    }
    private void requestSend(int id) {
        if(id==PHOTO_ID && (photo==null || loading)) return;
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
            pending=id; requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION); return;
        }
        post(id);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==PERMISSION) {
            int id=pending; pending=0;
            if(results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED && id!=0) post(id);
            else status.setText("Benachrichtigungsberechtigung fehlt.");
        }
    }
    private void post(int id) {
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled() || nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE) {
            status.setText("Benachrichtigungen sind gesperrt. Bitte in Android-Einstellungen freigeben."); return;
        }
        if(id==PHOTO_ID && photo==null) return;
        String suffix=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.GERMANY).format(new java.util.Date());
        Notification.Builder b=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(id==PHOTO_ID ? "Foto-Test "+suffix : "Text-Test "+suffix)
            .setContentText(id==PHOTO_ID ? "Bitte Bild auf der Uhr öffnen." : "Wenn du das liest, funktioniert die Textweiterleitung.")
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setWhen(System.currentTimeMillis()).setShowWhen(true);
        if(id==PHOTO_ID) {
            b.setStyle(new Notification.BigPictureStyle().bigPicture(photo));
        }
        Notification n=b.build();
        if(id==PHOTO_ID && !(n.extras.get(Notification.EXTRA_PICTURE) instanceof Bitmap)) {
            status.setText("Android hat kein Bitmap im Bildfeld erzeugt. Test gestoppt."); return;
        }
        try {
            nm.cancel(id); nm.notify(id,n);
            status.setText(id==PHOTO_ID ? "Bildbenachrichtigung erstellt. Prüfe Gadgetbridge und öffne die Nachricht auf der Uhr." : "Textbenachrichtigung erstellt. Prüfe die Uhr.");
        } catch(RuntimeException e) { status.setText("Android konnte die Testnachricht nicht erstellen."); }
    }
}
