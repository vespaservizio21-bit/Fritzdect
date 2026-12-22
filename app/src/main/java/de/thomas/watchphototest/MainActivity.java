package de.thomas.watchphototest;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final String CHANNEL="photo_test";
    private static final String ACTION="nodomain.freeyourgadget.gadgetbridge.command.DEBUG_SEND_NOTIFICATION";
    private static final String[] PACKAGES={"nodomain.freeyourgadget.gadgetbridge","nodomain.freeyourgadget.gadgetbridge.nightly","nodomain.freeyourgadget.gadgetbridge.debug","nodomain.freeyourgadget.gadgetbridge.nightly_nopebble"};
    private static final int PICK=42, PERMISSION=43, TEXT_ID=101, PHOTO_ID=102;
    private static final int[] DIMENSIONS={128,240,320};
    private Bitmap photo;
    private ImageView preview;
    private TextView status, log;
    private Button directPhoto, normalPhoto;
    private Spinner sizes, targets;
    private android.widget.CheckBox sms;
    private Uri selected;
    private int generation, pending;
    private boolean loading, sending;
    private final StringBuilder trace=new StringBuilder();
    private final ArrayList<String> installed=new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Uhren-Fototest 0.2",NotificationManager.IMPORTANCE_HIGH));
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p=Math.round(18*getResources().getDisplayMetrics().density);
        root.setPadding(p,p,p,p);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            root.setPadding(p+a.left,p+a.top,p+a.right,p+a.bottom); return insets;
        });
        scroll.addView(root); setContentView(scroll);
        TextView title=new TextView(this); title.setText("Watch Photo Test 0.2"); title.setTextSize(25); root.addView(title);
        label(root,"Gadgetbridge muss laufen, die Uhr verbunden sein und Einstellungen → Intent-API → Debug-Befehle erlauben. Nach dem Test Debug-Befehle wieder deaktivieren.");
        label(root,"Gadgetbridge-Version");
        targets=new Spinner(this); refreshPackages(); root.addView(targets);
        Button open=button(root,"Gadgetbridge öffnen"); open.setOnClickListener(v->{
            String pkg=target(); if(pkg==null){record("Kein bekanntes Gadgetbridge-Paket installiert.");return;}
            Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
            if(i!=null)startActivity(i);else record("Gadgetbridge konnte nicht geöffnet werden.");
        });
        sms=new android.widget.CheckBox(this); sms.setText("SMS-Format (empfohlen für Direkttest)"); sms.setChecked(true); root.addView(sms);
        Button directText=button(root,"1. DIREKTEN TEXT-TEST SENDEN"); directText.setOnClickListener(v->sendDirect(null));
        Button pick=button(root,"2. FOTO AUSWÄHLEN"); pick.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*"); startActivityForResult(i,PICK);
        });
        label(root,"Maximale Bildkante");
        sizes=new Spinner(this); sizes.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"128 Pixel","240 Pixel","320 Pixel"}));
        sizes.setSelection(1); root.addView(sizes);
        sizes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> a,View v,int pos,long id){if(selected!=null)load(selected);}
            public void onNothingSelected(AdapterView<?> a){}
        });
        preview=new ImageView(this); preview.setAdjustViewBounds(true); preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(preview,new LinearLayout.LayoutParams(-1,p*9));
        directPhoto=button(root,"3. DIREKTES FOTO (EXPERIMENT)"); directPhoto.setEnabled(false); directPhoto.setOnClickListener(v->confirmPhoto());
        label(root,"Alternativ: Android-Bildbenachrichtigung wie in Version 0.1. Die App in Gadgetbridge erlauben.");
        normalPhoto=button(root,"Foto als Android-Nachricht"); normalPhoto.setEnabled(false); normalPhoto.setOnClickListener(v->requestSend(PHOTO_ID));
        button(root,"Text als Android-Nachricht").setOnClickListener(v->requestSend(TEXT_ID));
        button(root,"Testnachrichten löschen").setOnClickListener(v->{nm.cancel(TEXT_ID);nm.cancel(PHOTO_ID);record("Android-Testnachrichten gelöscht.");});
        button(root,"Exportierte Testbilder löschen").setOnClickListener(v->cleanExports());
        status=new TextView(this); status.setText("Bereit."); root.addView(status);
        label(root,"Diagnose (keine Bestätigung der Uhr durch die Intent-API)");
        log=new TextView(this); log.setTextSize(12); log.setTextIsSelectable(true); root.addView(log);
        button(root,"Protokoll kopieren").setOnClickListener(v->{
            ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Watch Photo Test",trace.toString()));
            Toast.makeText(this,"Protokoll kopiert",Toast.LENGTH_SHORT).show();
        });
        button(root,"Protokoll leeren").setOnClickListener(v->{trace.setLength(0);log.setText("");record("Protokoll neu gestartet.");});
        record("Version 0.2 | Android "+Build.VERSION.RELEASE+" API "+Build.VERSION.SDK_INT+" | Gadgetbridge-Pakete: "+installed.size());
        record("Direktbefehle wirken nur bei laufender Gadgetbridge-Verbindung und erlaubten Debug-Befehlen.");
    }
    private void label(LinearLayout root,String text){TextView t=new TextView(this);t.setText(text);root.addView(t);}
    private Button button(LinearLayout root,String caption){Button b=new Button(this);b.setText(caption);root.addView(b);return b;}
    private String stamp(){return new java.text.SimpleDateFormat("HH:mm:ss.SSS",Locale.GERMANY).format(new Date());}
    private void record(String s){
        trace.append(stamp()).append(" ").append(s).append("\n");
        if(trace.length()>16000)trace.delete(0,trace.length()-12000);
        if(status!=null)status.setText(s);
        if(log!=null)log.setText(trace.toString());
    }
    private void refreshPackages(){
        installed.clear();
        for(String pkg:PACKAGES)try{getPackageManager().getPackageInfo(pkg,0); installed.add(pkg);}catch(PackageManager.NameNotFoundException ignored){}
        ArrayList<String> labels=new ArrayList<>(installed);
        if(labels.isEmpty())labels.add("Keine unterstützte Installation gefunden");
        targets.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));
    }
    private String target(){int i=targets.getSelectedItemPosition();return i>=0&&i<installed.size()?installed.get(i):null;}
    private void sendDirect(String path){
        String pkg=target(); if(pkg==null){record("Kein Gadgetbridge-Paket erkannt. Öffne Gadgetbridge und starte diese App erneut.");return;}
        dispatch(pkg,path,sms.isChecked());
    }
    private void dispatch(String pkg,String path,boolean useSms){
        if(isFinishing())return;
        String suffix=stamp();
        Intent i=new Intent(ACTION).setPackage(pkg);
        i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        i.putExtra("type",useSms?"GENERIC_SMS":"UNKNOWN");
        i.putExtra("sender","Watch Photo Test");
        i.putExtra("phoneNumber",""); i.putExtra("subject",path==null?"Text-Test":"Foto-Test");
        i.putExtra("body",(path==null?"Direkter Text-Test ":"Direkter Foto-Test ")+suffix);
        if(path!=null)i.putExtra("picturePath",path);
        try{
            sendBroadcast(i);
            record("Intent an "+pkg+" übergeben | "+(useSms?"GENERIC_SMS":"UNKNOWN")+" | "+(path==null?"Text":"Foto-Dateipfad")+" | keine Empfänger-/Uhrbestätigung.");
        }catch(RuntimeException e){record("Intent fehlgeschlagen: "+e.getClass().getSimpleName());}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){selected=data.getData();load(selected);}
    }
    private void setPhotoButtons(){if(directPhoto!=null)directPhoto.setEnabled(photo!=null&&!loading&&!sending);if(normalPhoto!=null)normalPhoto.setEnabled(photo!=null&&!loading);}
    private void load(Uri uri){
        int max= DIMENSIONS[Math.max(0,sizes.getSelectedItemPosition())],token=++generation;
        loading=true;photo=null;preview.setImageDrawable(null);setPhotoButtons();record("Foto wird vorbereitet.");
        new Thread(()->{
            try{
                Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();double f=Math.min(1.0,(double)max/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)Math.round(w*f)),Math.max(1,(int)Math.round(h*f)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                Bitmap safe=bitmap.copy(Bitmap.Config.ARGB_8888,false);if(safe==null)throw new IOException();
                runOnUiThread(()->{
                    if(token!=generation||isFinishing())return;
                    photo=safe;loading=false;preview.setImageBitmap(photo);setPhotoButtons();record("Bild bereit: "+photo.getWidth()+" × "+photo.getHeight()+" Pixel.");
                });
            }catch(Exception e){runOnUiThread(()->{if(token==generation&&!isFinishing()){loading=false;setPhotoButtons();record("Bildfehler: "+e.getClass().getSimpleName());}});}
        }).start();
    }
    private void confirmPhoto(){
        if(photo==null||loading||sending)return;
        if(Build.VERSION.SDK_INT<29){record("Direkter Bildexport benötigt Android 10 oder neuer.");return;}
        String pkg=target();if(pkg==null){record("Kein Gadgetbridge-Paket gefunden.");return;}
        new AlertDialog.Builder(this).setTitle("Testbild freigeben?")
            .setMessage("Eine verkleinerte Kopie wird im Album Pictures/WatchPhotoTest gespeichert. Andere Apps mit Medienzugriff könnten sie lesen. Nutze zunächst ein unkritisches Testbild. Du kannst die Testkopien später hier löschen. Android kann Gadgetbridge den Dateizugriff verweigern.")
            .setPositiveButton("Testkopie erstellen und senden",(d,w)->exportPhoto(pkg,sms.isChecked(),photo))
            .setNegativeButton("Abbrechen",null).show();
    }
    @android.annotation.TargetApi(29) private void exportPhoto(String pkg,boolean useSms,Bitmap bmp){
        if(bmp==null||sending)return;
        sending=true;setPhotoButtons();
        record("Gadgetbridge READ_MEDIA_IMAGES: "+(Build.VERSION.SDK_INT<33?"nicht anwendbar":(getPackageManager().checkPermission("android.permission.READ_MEDIA_IMAGES",pkg)==PackageManager.PERMISSION_GRANTED?"erteilt (Dateizugriff nicht garantiert)":"nicht erteilt")));
        new Thread(()->{
            Uri item=null;
            try{
                android.content.ContentValues cv=new android.content.ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME,"WatchPhotoTest_"+java.util.UUID.randomUUID()+".png");
                cv.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/WatchPhotoTest");
                cv.put(MediaStore.Images.Media.IS_PENDING,1);
                item=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
                if(item==null)throw new IOException("MediaStore insert");
                try(OutputStream out=getContentResolver().openOutputStream(item)){if(out==null||!bmp.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG write");}
                cv.clear();cv.put(MediaStore.Images.Media.IS_PENDING,0);if(getContentResolver().update(item,cv,null,null)!=1)throw new IOException("publish");
                String path=null;
                try(Cursor c=getContentResolver().query(item,new String[]{MediaStore.Images.Media.DATA},null,null,null)){if(c!=null&&c.moveToFirst())path=c.getString(0);}
                if(path==null||path.isEmpty())throw new IOException("Kein Dateipfad");
                final String finalPath=path;final String itemId=item.toString();
                runOnUiThread(()->{
                    Set<String> all=new HashSet<>(getPreferences(0).getStringSet("exports",Collections.emptySet()));all.add(itemId);
                    getPreferences(0).edit().putStringSet("exports",all).apply();
                    sending=false;setPhotoButtons();record("Testkopie gespeichert. Pfad verfügbar, Gadgetbridge-Leserecht unbekannt.");
                    dispatch(pkg,finalPath,useSms);
                });
            } catch(Exception e){
                if(item!=null)try{getContentResolver().delete(item,null,null);}catch(Exception ignored){}
                runOnUiThread(()->{sending=false;setPhotoButtons();record("Bildexport fehlgeschlagen: "+e.getClass().getSimpleName()+" "+e.getMessage());});
            }
        }).start();
    }
    private void cleanExports(){
        if(sending){record("Bitte laufenden Export abwarten.");return;}
        Set<String> all=new HashSet<>(getPreferences(0).getStringSet("exports",Collections.emptySet()));
        int removed=0;Set<String> failed=new HashSet<>();
        for(String v:all)try{getContentResolver().delete(Uri.parse(v),null,null);removed++;}catch(RuntimeException e){failed.add(v);}
        getPreferences(0).edit().putStringSet("exports",failed).apply();
        record("Testkopien entfernt oder bereits weg: "+removed+"; Fehler: "+failed.size());
    }
    private void requestSend(int id){
        if(id==PHOTO_ID&&(photo==null||loading))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){pending=id;requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION);return;}
        post(id);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==PERMISSION){int id=pending;pending=0;if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED&&id!=0)post(id);else record("Android-Benachrichtigungsberechtigung fehlt.");}
    }
    private void post(int id){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){record("Android-Benachrichtigungen sind gesperrt.");return;}
        if(id==PHOTO_ID&&photo==null)return;
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle((id==PHOTO_ID?"Foto-Test ":"Text-Test ")+stamp()).setContentText(id==PHOTO_ID?"Bitte Bild auf der Uhr öffnen.":"Android-Texttest")
            .setCategory(Notification.CATEGORY_MESSAGE).setVisibility(Notification.VISIBILITY_PRIVATE).setWhen(System.currentTimeMillis()).setShowWhen(true);
        if(id==PHOTO_ID)b.setStyle(new Notification.BigPictureStyle().bigPicture(photo));
        Notification n=b.build();
        if(id==PHOTO_ID&&!(n.extras.get(Notification.EXTRA_PICTURE) instanceof Bitmap)){record("Android hat kein Bitmap im erwarteten Bildfeld erzeugt.");return;}
        try{nm.cancel(id);nm.notify(id,n);record("Android-Benachrichtigung erstellt. Weiterleitung nicht bestätigt.");}
        catch(RuntimeException e){record("Android-Nachricht fehlgeschlagen: "+e.getClass().getSimpleName());}
    }
}
