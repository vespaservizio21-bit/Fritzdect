package de.thomas.watchphototest;
import org.junit.Test;
import static org.junit.Assert.*;
public class FritzSimulationTest {
    @Test public void acceptsOnlyBoundFreshCommand(){
        assertEquals("EIN",FritzSimulation.validate("FRITZ 123456 ein","123456","123456",100,1,200));
        assertEquals("AUS",FritzSimulation.validate("FRITZ 123456 AUS","123456","123456",100,1,200));
        assertEquals("STATUS",FritzSimulation.validate("FRITZ 123456 STATUS","123456","123456",100,1,200));
        for(String bad:new String[]{"ein","FRITZ EIN","FRITZ 654321 EIN","FRITZ 123456 TOGGLE","FRITZ 123456 EIN AUS","FRITZ 123456 EIN!"})
            assertNull(FritzSimulation.validate(bad,"123456","123456",100,1,200));
        assertNull(FritzSimulation.validate("FRITZ 123456 EIN","123456","",100,1,200));
        assertNull(FritzSimulation.validate("FRITZ 123456 EIN","123456","123456",201,1,200));
        assertNull(FritzSimulation.validate("FRITZ 123456 EIN","123456","123456",0,1,200));
    }
}
