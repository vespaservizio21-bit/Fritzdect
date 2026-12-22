package de.thomas.spotifywatch;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;
public class BrowserMenuTest{
    BrowserMenu menu(){return new BrowserMenu(List.of(new BrowserMenu.Entry(BrowserMenu.Kind.PLAYLIST,"P1","","p")),List.of(new BrowserMenu.Entry(BrowserMenu.Kind.TRACK,"S1","","s")));}
    @Test public void categoryDoesNotPlay(){
        BrowserMenu m=menu();assertEquals("Playlists",m.current().title());assertNull(m.select());assertEquals("P1",m.current().title());
        assertEquals(BrowserMenu.Kind.PLAYLIST,m.select().kind());
    }
    @Test public void navigationAndBack(){
        BrowserMenu m=menu();m.move(-1);assertEquals(BrowserMenu.Kind.EXIT,m.current().kind());
        m.move(1);m.select();m.move(-1);assertEquals(BrowserMenu.Kind.BACK,m.current().kind());assertNull(m.select());
        m.move(1);assertNull(m.select());assertEquals("S1",m.current().title());assertEquals(BrowserMenu.Kind.TRACK,m.select().kind());
    }
    @Test public void emptyLibrarySafe(){
        BrowserMenu m=new BrowserMenu(List.of(),List.of());assertNull(m.select());assertEquals(BrowserMenu.Kind.BACK,m.current().kind());assertNull(m.select());
    }
}
