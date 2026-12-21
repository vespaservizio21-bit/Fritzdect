package de.thomas.fritzwatch;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

final class Settings {
    private static final String ALIAS="fritz-watch-password";
    static SharedPreferences prefs(Context c){ return c.getSharedPreferences("settings",Context.MODE_PRIVATE); }
    private static SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            return g.generateKey();
        }
        return (SecretKey)ks.getKey(ALIAS,null);
    }
    static void save(Context c,String user,String pass,String ain,boolean live) throws Exception {
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor edit=p.edit().putString("user",user).putString("ain",ain).putBoolean("live",live);
        if(!pass.isEmpty()){
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key());
            byte[] ciphertext=cipher.doFinal(pass.getBytes(StandardCharsets.UTF_8));
            edit.putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP))
                .putString("secret",Base64.encodeToString(ciphertext,Base64.NO_WRAP));
        }
        if(!edit.commit()) throw new IllegalStateException("Speichern fehlgeschlagen.");
    }
    static String password(Context c) throws Exception {
        SharedPreferences p=prefs(c);
        if(!p.contains("secret")) return "";
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(p.getString("secret",""),Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
}
