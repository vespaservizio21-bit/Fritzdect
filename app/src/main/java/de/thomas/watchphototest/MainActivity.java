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
    private static final String HUAWEI_TEST="nodomain.freeyourgadget.gadgetbridge.huaweitest";
    private static final String[] PACKAGES={HUAWEI_TEST,"nodomain.freeyourgadget.gadgetbridge","nodomain.freeyourgadget.gadgetbridge.nightly","nodomain.freeyourgadget.gadgetbridge.debug","nodomain.freeyourgadget.gadgetbridge.nightly_nopebble"};
    private static final int PICK=42, PERMISSION=43, TEXT_ID=101, PHOTO_ID=102, REPLY_ID=103, MESSAGE_PHOTO_ID=104, FRITZ_ID=105;
    private static final int[] DIMENSIONS={128,240,320};
    private Bitmap photo;
    private ImageView preview;
    private TextView status, log;
    private Button directPhoto, normalPhoto;
    private Spinner sizes, targets, formats;
    private Button messagePhoto;
    private TextView replies;
    private final SharedPreferences.OnSharedPreferenceChangeListener replyListener=(prefs,key)->{if("replies".equals(key))refreshReplies();};
    private android.widget.CheckBox sms;
    private Uri selected;
    private int generation, pending;
    private boolean loading, sending, synthetic;
    private CheckBox delayed;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final StringBuilder trace=new StringBuilder();
    private final ArrayList<String> installed=new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Uhren-Fototest 0.5",NotificationManager.IMPORTANCE_HIGH));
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
        TextView title=new TextView(this); title.setText("Watch Photo Test 0.5"); title.setTextSize(25); root.addView(title);
        label(root,"Gadgetbridge muss laufen, die Uhr verbunden sein und Einstellungen → Intent-API → Debug-Befehle erlauben. Nach dem Test Debug-Befehle wieder deaktivieren.");
        label(root,"Gadgetbridge-Version");
        targets=new Spinner(this); refreshPackages(); root.addView(targets);
        Button open=button(root,"Gadgetbridge öffnen"); open.setOnClickListener(v->{
            String pkg=target(); if(pkg==null){record("Kein bekanntes Gadgetbridge-Paket installiert.");return;}
            Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
            if(i!=null)startActivity(i);else record("Gadgetbridge konnte nicht geöffnet werden.");
        });
        sms=new android.widget.CheckBox(this); sms.setText("SMS-Format (Huawei-Test: nur Diagnose, kein SMS-Versand)"); sms.setChecked(true); root.addView(sms);
        Button directText=button(root,"1. DIREKTEN TEXT-TEST SENDEN"); directText.setOnClickListener(v->sendDirect(null));
        Button pick=button(root,"2. FOTO AUSWÄHLEN"); pick.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*"); startActivityForResult(i,PICK);
        });
        button(root,"Synthetisches Testbild erstellen").setOnClickListener(v->makeTestImage());
        label(root,"Maximale Bildkante");
        sizes=new Spinner(this); sizes.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"128 Pixel","240 Pixel","320 Pixel"}));
        sizes.setSelection(1); root.addView(sizes);
        label(root,"Dateiformat für Direkt- und URI-Test");
        formats=new Spinner(this); formats.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"PNG","JPEG"})); formats.setSelection(1); root.addView(formats);
        sizes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> a,View v,int pos,long id){if(selected!=null)load(selected);else if(synthetic)makeTestImage();}
            public void onNothingSelected(AdapterView<?> a){}
        });
        preview=new ImageView(this); preview.setAdjustViewBounds(true); preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(preview,new LinearLayout.LayoutParams(-1,p*9));
        directPhoto=button(root,"3. DIREKTES FOTO (EXPERIMENT)"); directPhoto.setEnabled(false); directPhoto.setOnClickListener(v->confirmPhoto());
        label(root,"EMPFOHLEN: Android-Benachrichtigungen. Sie geben Gadgetbridge ein echtes Android-Notification-Key und ermöglichen dessen eigenen Bildcache.");
        button(root,"Android: Benachrichtigungszugriff für Gadgetbridge").setOnClickListener(v->startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button(root,"Android: Benachrichtigungen dieser App").setOnClickListener(v->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName())));
        button(root,"Android: Gadgetbridge App-Info / Berechtigungen").setOnClickListener(v->{String pkg=target();if(pkg!=null)startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));});
        label(root,"In Gadgetbridge zusätzlich diese neue App in der Benachrichtigungsliste erlauben. Erst den Android-Text testen; wenn er nicht ankommt, keinen weiteren Bildtest starten.");
        delayed=new CheckBox(this);delayed.setText("Android-Tests nach 5 Sekunden senden (Zeit zum Sperren)");delayed.setChecked(true);root.addView(delayed);
        normalPhoto=button(root,"Foto als Android-Nachricht"); normalPhoto.setEnabled(false); normalPhoto.setOnClickListener(v->requestSend(PHOTO_ID));
        button(root,"Text als Android-Nachricht").setOnClickListener(v->requestSend(TEXT_ID));
        messagePhoto=button(root,"4. Foto als Chat-Nachricht (privater URI)"); messagePhoto.setEnabled(false); messagePhoto.setOnClickListener(v->requestSend(MESSAGE_PHOTO_ID));
        button(root,"5. ANTWORT-TEST (kein SMS-Versand)").setOnClickListener(v->requestSend(REPLY_ID));
        button(root,"6. FRITZ SIMULATION (keine Schaltung)").setOnClickListener(v->requestSend(FRITZ_ID));
        label(root,"Bei Huawei-Testversion: direkte Antwort wird nur im Gadgetbridge-Log erfasst. Android-Antwort-Test nutzt RemoteInput; kein SMS-Versand. Bei Original-Gadgetbridge nicht auf Direkt-SMS antworten.");
        replies=new TextView(this); replies.setTextIsSelectable(true); root.addView(replies); refreshReplies();
        button(root,"Antwortprotokoll leeren").setOnClickListener(v->getSharedPreferences("backchannel",0).edit().remove("replies").apply());
        getSharedPreferences("backchannel",0).registerOnSharedPreferenceChangeListener(replyListener);
        button(root,"Berechtigungen / Bilder prüfen").setOnClickListener(v->diagnose());
        button(root,"Bildzugriff-Protokoll anzeigen").setOnClickListener(v->record(PrivateImageProvider.auditText(this)));
        button(root,"Testnachrichten löschen").setOnClickListener(v->{handler.removeCallbacksAndMessages(null);nm.cancelAll();getSharedPreferences("backchannel",0).edit().remove("challenge").remove("expires").apply();clearPrivateImages();record("Android-Testnachrichten gelöscht.");});
        button(root,"Exportierte Testbilder löschen").setOnClickListener(v->cleanExports());
        status=new TextView(this); status.setText("Bereit."); root.addView(status);
        label(root,"Diagnose (keine Bestätigung der Uhr durch die Intent-API)");
        log=new TextView(this); log.setTextSize(12); log.setTextIsSelectable(true); root.addView(log);
        button(root,"Protokoll kopieren").setOnClickListener(v->{
            ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Watch Photo Test",trace.toString()+"\n"+(replies==null?"":replies.getText())+"\n"+PrivateImageProvider.auditText(this)));
            Toast.makeText(this,"Protokoll kopiert",Toast.LENGTH_SHORT).show();
        });
        button(root,"Protokoll leeren").setOnClickListener(v->{trace.setLength(0);log.setText("");record("Protokoll neu gestartet.");});
        record("Version 0.5 | Android "+Build.VERSION.RELEASE+" API "+Build.VERSION.SDK_INT+" | Gadgetbridge-Pakete: "+installed.size());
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
        if(path!=null && path.startsWith("content:")){
            Uri uri=Uri.parse(path);
            i.setData(uri).setClipData(ClipData.newRawUri("Testbild",uri));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }else if(path!=null)i.putExtra("picturePath",path);
        try{
            sendBroadcast(i);
            record("Intent an "+pkg+" übergeben | "+(useSms?"GENERIC_SMS":"UNKNOWN")+" | "+(path==null?"Text":path.startsWith("content:")?"Foto-URI mit Lesegrant":"Foto-Dateipfad")+" | keine Empfänger-/Uhrbestätigung.");
        }catch(RuntimeException e){record("Intent fehlgeschlagen: "+e.getClass().getSimpleName());}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){synthetic=false;selected=data.getData();load(selected);}
    }
    private void setPhotoButtons(){if(directPhoto!=null)directPhoto.setEnabled(photo!=null&&!loading&&!sending);if(normalPhoto!=null)normalPhoto.setEnabled(photo!=null&&!loading);if(messagePhoto!=null)messagePhoto.setEnabled(photo!=null&&!loading&&!sending);}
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
        if(HUAWEI_TEST.equals(pkg)){
            try{
                Uri uri=PrivateImageProvider.save(this,photo,formats.getSelectedItemPosition()==1);
                grantUriPermission(pkg,uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                record("Privater Foto-URI für Huawei-Testversion freigegeben.");
                dispatch(pkg,uri.toString(),sms.isChecked());
            }catch(Exception e){record("URI-Test fehlgeschlagen: "+e.getClass().getSimpleName());}
            return;
        }
        if(Build.VERSION.SDK_INT>=33&&getPackageManager().checkPermission("android.permission.READ_MEDIA_IMAGES",pkg)!=PackageManager.PERMISSION_GRANTED){record("Direkter Dateipfad nicht empfohlen: Gadgetbridge hat keinen vollständigen Fotozugriff. Verwende zuerst den Android-Bildtest oder privaten Chat-URI.");}
        new AlertDialog.Builder(this).setTitle("Testbild freigeben?")
            .setMessage("Eine verkleinerte Kopie wird im Album Pictures/WatchPhotoTest gespeichert. Andere Apps mit Medienzugriff könnten sie lesen. Nutze zunächst ein unkritisches Testbild. Du kannst die Testkopien später hier löschen. Android kann Gadgetbridge den Dateizugriff verweigern.")
            .setPositiveButton("Testkopie erstellen und senden",(d,w)->exportPhoto(pkg,sms.isChecked(),photo))
            .setNegativeButton("Abbrechen",null).show();
    }
    @android.annotation.TargetApi(29) private void exportPhoto(String pkg,boolean useSms,Bitmap bmp){
        if(bmp==null||sending)return;
        sending=true;setPhotoButtons();
        final boolean jpeg=formats.getSelectedItemPosition()==1;
        record("Gadgetbridge READ_MEDIA_IMAGES: "+(Build.VERSION.SDK_INT<33?"nicht anwendbar":(getPackageManager().checkPermission("android.permission.READ_MEDIA_IMAGES",pkg)==PackageManager.PERMISSION_GRANTED?"erteilt (Dateizugriff nicht garantiert)":"nicht erteilt")));
        new Thread(()->{
            Uri item=null;
            try{
                android.content.ContentValues cv=new android.content.ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME,"WatchPhotoTest_"+java.util.UUID.randomUUID()+(jpeg?".jpg":".png"));
                cv.put(MediaStore.Images.Media.MIME_TYPE,jpeg?"image/jpeg":"image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/WatchPhotoTest");
                cv.put(MediaStore.Images.Media.IS_PENDING,1);
                item=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
                if(item==null)throw new IOException("MediaStore insert");
                try(OutputStream out=getContentResolver().openOutputStream(item)){if(out==null||!bmp.compress(jpeg?Bitmap.CompressFormat.JPEG:Bitmap.CompressFormat.PNG,jpeg?85:100,out))throw new IOException("Bild schreiben");}
                cv.clear();cv.put(MediaStore.Images.Media.IS_PENDING,0);if(getContentResolver().update(item,cv,null,null)!=1)throw new IOException("publish");
                String path=null;
                try(Cursor c=getContentResolver().query(item,new String[]{MediaStore.Images.Media.DATA},null,null,null)){if(c!=null&&c.moveToFirst())path=c.getString(0);}
                if(path==null||path.isEmpty())throw new IOException("Kein Dateipfad");
                final String finalPath=path;final String itemId=item.toString();
                runOnUiThread(()->{
                    Set<String> all=new HashSet<>(getPreferences(0).getStringSet("exports",Collections.emptySet()));all.add(itemId);
                    getPreferences(0).edit().putStringSet("exports",all).apply();
                    sending=false;setPhotoButtons();record("Testkopie gespeichert ("+(jpeg?"JPEG":"PNG")+"). Pfad verfügbar, Gadgetbridge-Leserecht unbekannt.");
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
        if((id==PHOTO_ID||id==MESSAGE_PHOTO_ID)&&(photo==null||loading))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){pending=id;requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION);return;}
        schedulePost(id);
    }
    private void schedulePost(int id){
        if(delayed.isChecked()){
            record("Test in 5 Sekunden. Jetzt das Handy sperren; App nicht beenden.");
            handler.postDelayed(()->{if(!isFinishing()&&!isDestroyed())post(id);},5000L);
        }else post(id);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==PERMISSION){int id=pending;pending=0;if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED&&id!=0)schedulePost(id);else record("Android-Benachrichtigungsberechtigung fehlt.");}
    }
    private void post(int id){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){record("Android-Benachrichtigungen sind gesperrt.");return;}
        if((id==PHOTO_ID||id==MESSAGE_PHOTO_ID)&&photo==null)return;
        String run=stamp();
        String tag="WPT-"+UUID.randomUUID();
        String challenge=id==FRITZ_ID?String.format(Locale.ROOT,"%06d",new java.security.SecureRandom().nextInt(1000000)):null;
        String instruction=id==FRITZ_ID?"FRITZ "+challenge+" EIN / AUS / STATUS (Simulation)":id==PHOTO_ID||id==MESSAGE_PHOTO_ID?"Bitte Bild auf der Uhr öffnen.":id==REPLY_ID?"Antwort mit TEST oder Emoji möglich.":"Android-Texttest: Wenn sichtbar, ist die Weiterleitung aktiv.";
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle((id==PHOTO_ID||id==MESSAGE_PHOTO_ID?"Foto-Test ":id==REPLY_ID?"Antwort-Test ":id==FRITZ_ID?"FRITZ Simulation ":"Text-Test ")+run).setContentText(instruction)
            .setPriority(Notification.PRIORITY_HIGH).setCategory(Notification.CATEGORY_MESSAGE).setVisibility(Notification.VISIBILITY_PRIVATE).setWhen(System.currentTimeMillis()).setShowWhen(true);
        if(id==PHOTO_ID)b.setStyle(new Notification.BigPictureStyle().bigPicture(photo));
        if(id==REPLY_ID||id==MESSAGE_PHOTO_ID||id==FRITZ_ID){
            Person self=new Person.Builder().setName("Ich").build();
            Person sender=new Person.Builder().setName("Watch Photo Test").build();
            Notification.MessagingStyle chat=new Notification.MessagingStyle(self);
            Notification.MessagingStyle.Message msg=new Notification.MessagingStyle.Message(instruction+" ["+run+"]",System.currentTimeMillis(),sender);
            if(id==MESSAGE_PHOTO_ID){
                String pkg=target(); if(pkg==null){record("Gadgetbridge nicht gefunden.");return;}
                try{
                    boolean jpeg=formats.getSelectedItemPosition()==1;
                    Uri uri=PrivateImageProvider.save(this,photo,jpeg);
                    try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap check=BitmapFactory.decodeStream(in);if(check==null)throw new IOException("URI decode");check.recycle();}
                    grantUriPermission(pkg,uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    msg.setData(jpeg?"image/jpeg":"image/png",uri);
                    record("Privater Bild-URI mit Lesegrant an "+pkg+" erstellt. Kein öffentlicher Dateipfad.");
                }catch(Exception e){record("Privater Bildtest fehlgeschlagen: "+e.getClass().getSimpleName());return;}
            }
            chat.addMessage(msg);
            b.setStyle(chat);
        }
        Intent reply=new Intent(this,ReplyReceiver.class).setAction(ReplyReceiver.ACTION).setData(Uri.parse("watchphototest://reply/"+UUID.randomUUID())).putExtra("run",run).putExtra("challenge",challenge);
        PendingIntent pi=PendingIntent.getBroadcast(this,0,reply,PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_ONE_SHOT);
        RemoteInput ri=new RemoteInput.Builder(ReplyReceiver.KEY).setLabel("Testantwort").setAllowFreeFormInput(true).build();
        Notification.Action action=new Notification.Action.Builder(android.R.drawable.ic_menu_send,"Antworten",pi).addRemoteInput(ri).setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).setAllowGeneratedReplies(false).build();
        if(id==REPLY_ID||id==FRITZ_ID||id==MESSAGE_PHOTO_ID){b.addAction(action);b.extend(new Notification.WearableExtender().addAction(action));}

        Notification n=b.build();
        if(id==PHOTO_ID){Object extra=n.extras.get(Notification.EXTRA_PICTURE);record("BigPicture EXTRA_PICTURE: "+(extra==null?"fehlt":extra.getClass().getSimpleName()));if(!(extra instanceof Bitmap)){record("Bitmap fehlt im erwarteten Feld. Verwende Chat-URI.");return;}}
        try{
            if(challenge!=null)getSharedPreferences("backchannel",0).edit().putString("challenge",challenge).putLong("issued",SystemClock.elapsedRealtime()).putLong("expires",SystemClock.elapsedRealtime()+300000L).apply();
            nm.notify(tag,id,n);
            record("Android-Benachrichtigung "+run+" erstellt | Typ "+id+" | Tag "+tag+" | Weiterleitung nicht bestätigt.");
            handler.postDelayed(()->{for(android.service.notification.StatusBarNotification sbn:nm.getActiveNotifications()){if(tag.equals(sbn.getTag())&&id==sbn.getId()){record("Android bestätigt aktive Nachricht; KEY="+sbn.getKey());return;}}record("Android meldet Testnachricht nicht mehr aktiv (gelöscht, blockiert oder abgelaufen).");},1000L);
        }
        catch(RuntimeException e){record("Android-Nachricht fehlgeschlagen: "+e.getClass().getSimpleName());}
    }
    private void refreshReplies(){
        if(replies!=null)replies.setText("Antworten (Handy oder Uhr):\n"+getSharedPreferences("backchannel",0).getString("replies","Noch keine Testantwort empfangen."));
    }
    @Override protected void onResume(){super.onResume();refreshReplies();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);getSharedPreferences("backchannel",0).unregisterOnSharedPreferenceChangeListener(replyListener);super.onDestroy();}
    private void makeTestImage(){
        selected=null;synthetic=true;++generation;loading=false;
        int n=DIMENSIONS[Math.max(0,sizes.getSelectedItemPosition())];
        photo=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(photo); c.drawColor(Color.WHITE);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.BLUE);c.drawRect(0,0,n,n/2f,p);
        p.setColor(Color.YELLOW);c.drawCircle(n/2f,n/2f,n/4f,p);
        p.setColor(Color.BLACK);p.setTextSize(n/6f);p.setTextAlign(Paint.Align.CENTER);c.drawText("TEST",n/2f,n*0.88f,p);
        preview.setImageBitmap(photo);setPhotoButtons();record("Synthetisches Testbild "+n+" × "+n+" erstellt.");
    }
    private void diagnose(){
        String pkg=target();if(pkg==null){record("Kein Gadgetbridge-Paket.");return;}
        try{
            PackageInfo info=getPackageManager().getPackageInfo(pkg,PackageManager.GET_PERMISSIONS);
            boolean declared=info.requestedPermissions!=null&&Arrays.asList(info.requestedPermissions).contains("android.permission.READ_MEDIA_IMAGES");
            record("Gadgetbridge "+info.versionName+" | READ_MEDIA_IMAGES deklariert: "+declared+" | erteilt: "+(getPackageManager().checkPermission("android.permission.READ_MEDIA_IMAGES",pkg)==PackageManager.PERMISSION_GRANTED));
            String enabled=android.provider.Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
            record("Gadgetbridge Benachrichtigungszugriff (Einstellung): "+(enabled!=null&&enabled.contains(pkg+"/")));
            record("Android-Benachrichtigungen dieser App: "+getSystemService(NotificationManager.class).areNotificationsEnabled());
            record("Android-Bildtest braucht keinen allgemeinen Medienzugriff. Bild-URI-Zugriff siehe Bildzugriff-Protokoll; Huawei picResult nur im Gadgetbridge-Log.");
        }catch(Exception e){record("Diagnose: "+e.getClass().getSimpleName());}
    }
    private void clearPrivateImages(){
        File dir=new File(getFilesDir(),"test-pictures");
        File[] entries=dir.listFiles();if(entries==null)return;
        for(File file:entries){
            revokeUriPermission(PrivateImageProvider.uri(this,file.getName()),Intent.FLAG_GRANT_READ_URI_PERMISSION);
            file.delete();
        }
    }
}
