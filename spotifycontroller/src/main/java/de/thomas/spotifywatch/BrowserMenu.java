package de.thomas.spotifywatch;

import java.util.ArrayList;
import java.util.List;

/** Pure menu logic; only explicit PLAY on a playable item produces a playback choice. */
final class BrowserMenu {
    enum Kind { PLAYLISTS, FAVORITES, BACK, EXIT, PLAYLIST, TRACK }
    record Entry(Kind kind, String title, String detail, String uri) {}
    private final List<Entry> playlists, favorites;
    private List<Entry> page;
    private int index;
    BrowserMenu(List<Entry> playlists, List<Entry> favorites) {
        this.playlists=List.copyOf(playlists);
        this.favorites=List.copyOf(favorites);
        home();
    }
    private void home() {
        page=List.of(new Entry(Kind.PLAYLISTS,"Playlists","Auswahl öffnen",""),
            new Entry(Kind.FAVORITES,"Lieblingssongs","Auswahl öffnen",""),
            new Entry(Kind.EXIT,"Auswahl schließen","Zur normalen Musiksteuerung",""));
        index=0;
    }
    private void list(List<Entry> entries) {
        ArrayList<Entry> next=new ArrayList<>(entries);
        next.add(new Entry(Kind.BACK,"Zurück","Hauptmenü",""));
        page=List.copyOf(next); index=0;
    }
    Entry current(){return page.get(index);}
    int index(){return index;}
    int size(){return page.size();}
    void move(int delta){index=Math.floorMod(index+delta,page.size());}
    Entry select(){
        Entry current=current();
        switch(current.kind()){
            case PLAYLISTS -> list(playlists);
            case FAVORITES -> list(favorites);
            case BACK -> home();
            default -> {return current;}
        }
        return null;
    }
}
