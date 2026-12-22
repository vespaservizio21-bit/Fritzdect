package de.thomas.watchphototest;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.UUID;

public final class PrivateImageProvider extends ContentProvider {
    static Uri uri(Context context,String name){
        return new Uri.Builder().scheme("content").authority(context.getPackageName()+".pictures").appendPath(name).build();
    }
    static Uri save(Context context,Bitmap bitmap,boolean jpeg)throws IOException{
        File dir=new File(context.getFilesDir(),"test-pictures");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("cache directory");
        File file=new File(dir,UUID.randomUUID()+(jpeg?".jpg":".png"));
        try(FileOutputStream out=new FileOutputStream(file)){
            if(!bitmap.compress(jpeg?Bitmap.CompressFormat.JPEG:Bitmap.CompressFormat.PNG,jpeg?85:100,out))throw new IOException("encode");
        }catch(IOException e){file.delete();throw e;}
        return uri(context,file.getName());
    }
    @Override public boolean onCreate(){return true;}
    static String auditText(Context c){return c.getSharedPreferences("picture-audit",0).getString("history","Noch kein Bildzugriff registriert.");}
    private synchronized void audit(String event){
        Context c=getContext(); if(c==null)return;
        String caller=getCallingPackage();
        if(caller==null)caller="UID "+android.os.Binder.getCallingUid();
        String line=new java.text.SimpleDateFormat("HH:mm:ss.SSS",java.util.Locale.ROOT).format(new java.util.Date())+" "+event+" | "+caller+"\n";
        String history=auditText(c)+"\n"+line;
        if(history.length()>12000)history=history.substring(history.length()-10000);
        c.getSharedPreferences("picture-audit",0).edit().putString("history",history).apply();
    }
    private File resolve(Uri uri){
        if(uri.getPathSegments().size()!=1)throw new IllegalArgumentException("Invalid URI");
        String name=uri.getLastPathSegment();
        if(name==null||!name.matches("[0-9a-f-]{36}\\.(png|jpg)"))throw new IllegalArgumentException("Invalid filename");
        return new File(new File(getContext().getFilesDir(),"test-pictures"),name);
    }
    @Override public String getType(Uri uri){return resolve(uri).getName().endsWith(".jpg")?"image/jpeg":"image/png";}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException("read only");
        ParcelFileDescriptor fd=ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
        audit("openFile OK");return fd;
    }
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] selectionArgs,String sortOrder){
        File f=resolve(uri);
        audit("query");
        String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE,"_data"}:projection;
        MatrixCursor cursor=new MatrixCursor(columns);
        if(f.isFile()){
            Object[] row=new Object[columns.length];
            for(int i=0;i<columns.length;i++){
                if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=f.getName();
                if(OpenableColumns.SIZE.equals(columns[i]))row[i]=f.length();
                // No _data path: Gadgetbridge must use openInputStream and cache the bitmap.
            }
            cursor.addRow(row);
        }
        return cursor;
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
