package de.thomas.fritzwatch;
import static org.junit.Assert.*;
import org.junit.Test;
public class ProtocolTest {
    @Test public void challengeVector() throws Exception {
        assertEquals("5A1722$1798a1672bca7c6463d6b245f82b53703b0f50813401b03e4045a5861e689adb",
            Protocol.response("2$10000$5A1711$2000$5A1722","1example!"));
    }
    @Test public void onlyExplicitMenuAllowsLive(){
        assertTrue(Protocol.isMenuPath("/menu/12345678-1234-1234-1234-123456789abc"));
        assertFalse(Protocol.isMenuPath("/test/12345678-1234-1234-1234-123456789abc"));
        assertFalse(Protocol.isMenuPath("/menu/"));
        assertFalse(Protocol.isMenuPath(null));
    }
    @Test public void commandAllowlist(){
        assertEquals(Protocol.Command.ON,Protocol.parse("  fritz ein "));
        assertEquals(Protocol.Command.OFF,Protocol.parse("FRITZ AUS"));
        assertEquals(Protocol.Command.STATUS,Protocol.parse("FRITZ STATUS"));
        assertEquals(Protocol.Command.TEST,Protocol.parse("FRITZ TEST"));
        assertEquals(Protocol.Command.ON,Protocol.parse("ein"));
        assertEquals(Protocol.Command.OFF,Protocol.parse("AUS"));
        assertEquals(Protocol.Command.STATUS,Protocol.parse("STATUS"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse("LÖSCHEN"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse("dismiss"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse("FRITZ EIN AUS"));
        assertEquals(Protocol.Command.UNKNOWN,Protocol.parse(null));
    }
    @Test public void menuSafety(){
        for(Protocol.Command command:Protocol.Command.values()){
            assertFalse(Protocol.mayInvoke(command,false,true));
            assertFalse(Protocol.mayInvoke(command,true,false));
        }
        assertFalse(Protocol.mayInvoke(Protocol.Command.UNKNOWN,true,true));
        assertFalse(Protocol.mayInvoke(Protocol.Command.TEST,true,true));
        assertTrue(Protocol.mayInvoke(Protocol.Command.ON,true,true));
        assertTrue(Protocol.mayInvoke(Protocol.Command.OFF,true,true));
        assertTrue(Protocol.mayInvoke(Protocol.Command.STATUS,true,true));
    }
    @Test public void expiry(){
        assertFalse(Protocol.fresh(-1,0));
        assertFalse(Protocol.fresh(100,99));
        assertTrue(Protocol.fresh(100,120100));
        assertFalse(Protocol.fresh(100,120101));
    }
}
