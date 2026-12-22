package de.thomas.spotifywatch;

import android.content.Context;
import android.net.Uri;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class SpotifyApi {
    static final String REDIRECT="de.thomas.spotifywatch://oauth/callback";
    private static final String ACCOUNTS="https://accounts.spotify.com";
    private static final String API="https://api.spotify.com/v1";
    private static final String SCOPE="playlist-read-private playlist-read-collaborative user-library-read user-read-playback-state user-modify-playback-state";
    private static final int LIMIT=50;
    private final Context c;
    SpotifyApi(Context c){this.c=c.getApplicationContext();}
    static boolean validId(String id){return id!=null&&id.matches("[0-9a-fA-F]{32}");}
    static boolean validUri(String uri,String type){return uri!=null&&uri.matches("spotify:"+type+":[A-Za-z0-9]{22}");}
    static String random(){
        byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes,Base64.URL_SAFE|Base64.NO_PADDING|Base64.NO_WRAP);
    }
    static String enc(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(UnsupportedEncodingException impossible){throw new AssertionError(impossible);}}
    boolean connected(){return SecureStore.prefs(c).contains("tokens");}
    String clientId(){return SecureStore.prefs(c).getString("client_id","");}
    synchronized Uri authorize(String id) throws Exception {
        if(!validId(id))throw new IllegalArgumentException("Client-ID muss aus 32 Hex-Zeichen bestehen.");
        if(!id.equals(clientId()))SecureStore.prefs(c).edit().remove("tokens").commit();
        SecureStore.prefs(c).edit().putString("client_id",id).commit();
        String verifier=random(),state=random();
        String challenge=Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)),
            Base64.URL_SAFE|Base64.NO_PADDING|Base64.NO_WRAP);
        JSONObject request=new JSONObject().put("verifier",verifier).put("state",state).put("time",System.currentTimeMillis()).put("id",id);
        SecureStore.put(c,"pending",request.toString());
        return Uri.parse(ACCOUNTS+"/authorize").buildUpon()
            .appendQueryParameter("response_type","code").appendQueryParameter("client_id",id)
            .appendQueryParameter("redirect_uri",REDIRECT).appendQueryParameter("scope",SCOPE)
            .appendQueryParameter("state",state).appendQueryParameter("code_challenge_method","S256")
            .appendQueryParameter("code_challenge",challenge).build();
    }
    synchronized void finish(Uri callback) throws Exception {
        if(callback==null||!"de.thomas.spotifywatch".equals(callback.getScheme())||!"oauth".equals(callback.getHost())||!"/callback".equals(callback.getPath()))
            throw new IllegalArgumentException("Ungültige Rückleitung.");
        String pending=SecureStore.get(c,"pending");
        if(pending.isEmpty())throw new IllegalStateException("Keine Anmeldung ausstehend.");
        JSONObject p=new JSONObject(pending);
        String state=callback.getQueryParameter("state");
        if(state==null||!MessageDigest.isEqual(state.getBytes(StandardCharsets.UTF_8),p.getString("state").getBytes(StandardCharsets.UTF_8))
            ||System.currentTimeMillis()-p.getLong("time")>600_000L||!clientId().equals(p.getString("id")))
            throw new IllegalArgumentException("Anmeldung ungültig oder abgelaufen. Erneut verbinden.");
        SecureStore.prefs(c).edit().remove("pending").commit();
        String code=callback.getQueryParameter("code");
        if(code==null||code.isEmpty())throw new IllegalStateException("Spotify-Anmeldung abgebrochen.");
        JSONObject result=tokenRequest("grant_type=authorization_code&code="+enc(code)+"&client_id="+enc(clientId())+
            "&redirect_uri="+enc(REDIRECT)+"&code_verifier="+enc(p.getString("verifier")));
        saveTokens(result,"");
    }
    void disconnect(){SecureStore.prefs(c).edit().remove("tokens").remove("pending").commit();}
    private JSONObject tokenRequest(String form)throws Exception{
        return request("POST",ACCOUNTS+"/api/token",null,form,"application/x-www-form-urlencoded");
    }
    private void saveTokens(JSONObject token,String oldRefresh)throws Exception{
        String access=token.getString("access_token"),refresh=token.optString("refresh_token",oldRefresh);
        if(access.isEmpty()||refresh.isEmpty())throw new IllegalStateException("Spotify hat keine gültigen Zugangstoken geliefert.");
        long expires=System.currentTimeMillis()+1000L*Math.max(1,token.optLong("expires_in",3600));
        SecureStore.put(c,"tokens",new JSONObject().put("access",access).put("refresh",refresh).put("expires",expires).toString());
    }
    private synchronized String access() throws Exception{
        String saved=SecureStore.get(c,"tokens");
        if(saved.isEmpty())throw new IllegalStateException("Bitte zuerst Spotify verbinden.");
        JSONObject token=new JSONObject(saved);
        if(token.getLong("expires")>System.currentTimeMillis()+60_000)return token.getString("access");
        String refresh=token.getString("refresh");
        JSONObject next=tokenRequest("grant_type=refresh_token&refresh_token="+enc(refresh)+"&client_id="+enc(clientId()));
        saveTokens(next,refresh);return next.getString("access_token");
    }
    private JSONObject get(String path)throws Exception{return request("GET",API+path,access(),null,null);}
    List<BrowserMenu.Entry> playlists() throws Exception{
        JSONArray items=get("/me/playlists?limit="+LIMIT).getJSONArray("items");
        ArrayList<BrowserMenu.Entry> out=new ArrayList<>();
        for(int i=0;i<items.length();i++){
            JSONObject row=items.optJSONObject(i);if(row==null)continue;String uri=row.optString("uri");
            if(validUri(uri,"playlist"))out.add(new BrowserMenu.Entry(BrowserMenu.Kind.PLAYLIST,row.optString("name","Playlist"),"Playlist starten",uri));
        }
        return out;
    }
    List<BrowserMenu.Entry> favorites() throws Exception{
        JSONArray items=get("/me/tracks?limit="+LIMIT).getJSONArray("items");
        ArrayList<BrowserMenu.Entry> out=new ArrayList<>();
        for(int i=0;i<items.length();i++){
            JSONObject row=items.optJSONObject(i);if(row==null)continue;
            JSONObject track=row.optJSONObject("track");if(track==null)continue;String uri=track.optString("uri");
            JSONArray artists=track.optJSONArray("artists");JSONObject artist=artists==null?null:artists.optJSONObject(0);
            if(validUri(uri,"track"))out.add(new BrowserMenu.Entry(BrowserMenu.Kind.TRACK,track.optString("name","Titel"),artist==null?"Lieblingssong":artist.optString("name","Lieblingssong"),uri));
        }
        return out;
    }
    void play(BrowserMenu.Entry entry) throws Exception{
        JSONObject body=new JSONObject();
        if(entry.kind()==BrowserMenu.Kind.PLAYLIST&&validUri(entry.uri(),"playlist"))body.put("context_uri",entry.uri());
        else if(entry.kind()==BrowserMenu.Kind.TRACK&&validUri(entry.uri(),"track"))body.put("uris",new JSONArray().put(entry.uri()));
        else throw new IllegalArgumentException("Ungültige Auswahl.");
        request("PUT",API+"/me/player/play",access(),body.toString(),"application/json");
    }
    private static JSONObject request(String method,String url,String token,String body,String contentType)throws Exception{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(url).openConnection(Proxy.NO_PROXY);
        try{
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(10_000);conn.setReadTimeout(10_000);
            conn.setRequestMethod(method);conn.setRequestProperty("Accept","application/json");
            if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){
                byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);conn.setRequestProperty("Content-Type",contentType);conn.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream stream=conn.getOutputStream()){stream.write(bytes);}
            }
            int status=conn.getResponseCode();
            if(status<200||status>=300){
                String reason=switch(status){
                    case 400 -> "Anfrage oder Anmeldung ungültig.";
                    case 401 -> "Anmeldung abgelaufen. Spotify erneut verbinden.";
                    case 403 -> "Spotify verweigert Zugriff. Premium, API-Freigabe und Konto prüfen.";
                    case 404 -> "Kein aktives Spotify-Gerät oder Inhalt nicht verfügbar. Spotify öffnen.";
                    case 429 -> "Spotify-Anfragelimit erreicht. Später erneut versuchen.";
                    default -> "Spotify-Anfrage fehlgeschlagen.";
                };
                throw new IOException("HTTP "+status+": "+reason);
            }
            if(status==204)return new JSONObject();
            try(InputStream input=conn.getInputStream(); ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int count;
                while((count=input.read(buffer))!=-1){if(data.size()+count>4_000_000)throw new IOException("Spotify-Antwort zu groß.");data.write(buffer,0,count);}
                return data.size()==0?new JSONObject():new JSONObject(data.toString(StandardCharsets.UTF_8.name()));
            }
        }finally{conn.disconnect();}
    }
}
