package de.thomas.fritzwatch;
import static org.junit.Assert.*;
import org.junit.Test;
public class ProtocolTest {
    @Test public void challengeVector() throws Exception {
        assertEquals("5A1722$1798a1672bca7c6463d6b245f82b53703b0f50813401b03e4045a5861e689adb",
            Protocol.response("2$10000$5A1711$2000$5A1722","1example!"));
    }
    @Test public void commandAllowlist(){
        assertEquals(Protocol.Command.ON,Protocol.parse("  fritz ein "));
        assertEquals(Protocol.Command.OFF,Protocol.parse("FRITZ AUS"));
        assertEquals(Protocol.Command.STATUS,Protocol.parse("FRITZ STATUS"));
        assertEquals(Protocol.Command.TEST,Protocol.parse("FRITZ TEST"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse("ein"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse("FRITZ EIN AUS"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse(null));
    }
}
