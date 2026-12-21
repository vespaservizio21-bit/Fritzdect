package de.thomas.fritzwatch;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.util.HashMap;
import java.util.Map;

final class FritzClient {
    // Only the local FRITZ hostname; no configurable remote endpoint or redirects.
    private static final String BASE="http://fritz.box";
    private static final String ZERO="0000000000000000";
    private final String username,password,ain;
    FritzClient(String user,String password,String ain) {
        this.username=user; this.password=password; this.ain=ain.replaceAll("\\s","");
        if(user.trim().isEmpty() || password.isEmpty() || !this.ain.matches("[0-9]{12}"))
            throw new IllegalArgumentException("Benutzer, Kennwort und 12-stellige AIN prüfen.");
    }
    private static String enc(String s) throws Exception { return URLEncoder.encode(s,"UTF-8"); }
    private String request(String path,String form) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection(Proxy.NO_PROXY);
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(1500); c.setReadTimeout(1500);
        try {
            if(form!=null) {
                c.setRequestMethod("POST"); c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
                byte[] bytes=form.getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream o=c.getOutputStream()){o.write(bytes);}
            }
            if(c.getResponseCode()!=200) throw new IOException("FRITZ!Box antwortet nicht mit HTTP 200.");
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[2048]; int n;
                while((n=in.read(b))!=-1) {
                    if(out.size()+n>100000) throw new IOException("Antwort zu groß.");
                    out.write(b,0,n);
                }
                return new String(out.toByteArray(),StandardCharsets.UTF_8).trim();
            }
        } finally { c.disconnect(); }
    }
    private static Map<String,String> xml(String value) throws Exception {
        if(value.toUpperCase(java.util.Locale.ROOT).contains("<!DOCTYPE")) throw new IOException("XML-Format ungültig.");
        XmlPullParser parser=Xml.newPullParser();
        parser.setInput(new StringReader(value));
        Map<String,String> fields=new HashMap<>();
        for(int event=parser.getEventType();event!=XmlPullParser.END_DOCUMENT;event=parser.next()){
            if(event==XmlPullParser.START_TAG) {
                String name=parser.getName();
                if(name.equals("SID")||name.equals("Challenge")||name.equals("BlockTime"))
                    fields.put(name,parser.nextText().trim());
            }
        }
        return fields;
    }
    private static String field(Map<String,String> d,String tag) {
        String value=d.get(tag);
        if(value==null) throw new IllegalArgumentException("Login-Antwort ungültig.");
        return value;
    }
    private String login() throws Exception {
        Map<String,String> d=xml(request("/login_sid.lua?version=2",null));
        if(!"0".equals(field(d,"BlockTime"))) throw new IOException("FRITZ!Box Login vorübergehend gesperrt. Später versuchen.");
        String r=Protocol.response(field(d,"Challenge"),password);
        Map<String,String> login=xml(request("/login_sid.lua?version=2","username="+enc(username)+"&response="+enc(r)));
        String sid=field(login,"SID");
        if(!sid.matches("[0-9a-fA-F]{16}") || ZERO.equals(sid)) throw new IOException("Anmeldung fehlgeschlagen.");
        return sid;
    }
    private String aha(String sid,String cmd) throws Exception {
        return request("/webservices/homeautoswitch.lua?ain="+enc(ain)+"&switchcmd="+enc(cmd)+"&sid="+enc(sid),null);
    }
    String execute(Protocol.Command cmd) throws Exception {
        String sid=login();
        if(cmd==Protocol.Command.ON || cmd==Protocol.Command.OFF) {
            String expected=cmd==Protocol.Command.ON?"1":"0";
            String response=aha(sid,cmd==Protocol.Command.ON?"setswitchon":"setswitchoff");
            if(!expected.equals(response)) throw new IOException("Schaltbefehl nicht bestätigt. Status separat prüfen.");
            return expected.equals("1")?"Steckdose EIN – bestätigt":"Steckdose AUS – bestätigt";
        }
        if(cmd != Protocol.Command.STATUS) throw new IllegalArgumentException("Kein Netzwerkbefehl");
        String state=aha(sid,"getswitchstate");
        if(!state.equals("1") && !state.equals("0")) throw new IOException("Steckdosenstatus unbekannt.");
        String power;
        try {
            String raw=aha(sid,"getswitchpower");
            long mw=Long.parseLong(raw);
            power=mw>=0?" · "+String.format(java.util.Locale.GERMANY,"%.1f W",mw/1000.0):"";
        } catch(Exception e) { power=" · Leistung nicht verfügbar"; }
        return (state.equals("1")?"Steckdose EIN":"Steckdose AUS")+power;
    }
}
