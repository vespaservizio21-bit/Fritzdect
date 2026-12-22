package de.thomas.fritzwatch;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class Protocol {
    enum Command { TEST, ON, OFF, STATUS, UNKNOWN }
    static boolean isMenuPath(String path) {
        return path != null && path.matches("/menu/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }
    static Command parse(String raw) {
        if (raw == null) return Command.UNKNOWN;
        switch(raw.trim().toUpperCase(Locale.ROOT)) {
            case "TEST": case "FRITZ TEST": return Command.TEST;
            case "EIN": case "FRITZ EIN": return Command.ON;
            case "AUS": case "FRITZ AUS": return Command.OFF;
            case "STATUS": case "FRITZ STATUS": return Command.STATUS;
            default: return Command.UNKNOWN;
        }
    }
    // Only explicit authenticated reply/button intents reach this decision.
    static boolean mayInvoke(Command command, boolean menu, boolean live) {
        return menu && live && (command == Command.ON || command == Command.OFF || command == Command.STATUS);
    }
    static boolean fresh(long start, long now) {
        return start >= 0 && now >= start && now - start <= 120000;
    }
    static String response(String challenge, String password) throws Exception {
        if (challenge.startsWith("2$")) {
            String[] p = challenge.split("\\$", -1);
            if (p.length != 5) throw new IllegalArgumentException("Challenge ungültig");
            byte[] h1 = pbkdf(password.getBytes(StandardCharsets.UTF_8), unhex(p[2]), count(p[1]));
            return p[4] + "$" + hex(pbkdf(h1, unhex(p[4]), count(p[3])));
        }
        // FRITZ!OS legacy challenge. Unsupported legacy password characters are rejected.
        if (challenge.isEmpty() || password.chars().anyMatch(c -> c > 255))
            throw new IllegalArgumentException("Legacy-Login nicht unterstützt");
        byte[] content = (challenge + "-" + password).getBytes(StandardCharsets.UTF_16LE);
        return challenge + "-" + hex(MessageDigest.getInstance("MD5").digest(content));
    }
    private static int count(String s) {
        int n = Integer.parseInt(s);
        if(n < 1 || n > 1000000) throw new IllegalArgumentException("Challenge ungültig");
        return n;
    }
    static byte[] pbkdf(byte[] key, byte[] salt, int iterations) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        // An empty HMAC key is equivalent to a zero byte key after block padding.
        mac.init(new SecretKeySpec(key.length == 0 ? new byte[1] : key,"HmacSHA256"));
        byte[] block = java.util.Arrays.copyOf(salt, salt.length + 4);
        block[block.length-1] = 1;
        byte[] u = mac.doFinal(block), out = u.clone();
        for(int i=1;i<iterations;i++) {
            u = mac.doFinal(u);
            for (int j=0;j<out.length;j++) out[j] ^= u[j];
        }
        return out;
    }
    static byte[] unhex(String s) {
        if(s.length()%2 != 0 || !s.matches("[0-9a-fA-F]+")) throw new IllegalArgumentException("Salt ungültig");
        byte[] b=new byte[s.length()/2];
        for(int i=0;i<b.length;i++) b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);
        return b;
    }
    static String hex(byte[] b) {
        StringBuilder s=new StringBuilder();
        for(byte v:b) s.append(String.format(Locale.ROOT,"%02x", v & 255));
        return s.toString();
    }
}
