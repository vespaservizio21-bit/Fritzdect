package de.thomas.watchphototest;
import java.util.Locale;
final class FritzSimulation {
    private FritzSimulation() {}
    static String validate(String input,String token,String active,long now,long issued,long expires){
        if(input==null||token==null||!token.matches("[0-9]{6}")||!token.equals(active)||issued<0||now<issued||now>expires)return null;
        String[] parts=input.trim().toUpperCase(Locale.ROOT).split(" +");
        if(parts.length!=3||!parts[0].equals("FRITZ")||!parts[1].equals(token))return null;
        switch(parts[2]){case "EIN":case "AUS":case "STATUS":return parts[2];default:return null;}
    }
}
