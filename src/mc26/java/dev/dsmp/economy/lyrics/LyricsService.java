package dev.dsmp.economy.lyrics;

import dev.dsmp.economy.spotify.SpotifyApi;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** Off-thread optional lookup, bounded memory cache, stale-result rejection and provider cooldown. */
public final class LyricsService implements AutoCloseable {
    public record View(LyricsApi.Song song,LyricsDocument document,String status){}
    private record Cached(LyricsDocument document,long expires){}
    private final Path file;private final LyricsApi api;private final Supplier<SpotifyApi.Track> track;
    private final ScheduledExecutorService workers=Executors.newScheduledThreadPool(2,r->{var t=new Thread(r,"Spotify lyrics");t.setDaemon(true);return t;});
    private final Map<LyricsApi.Song,Cached> cache=new LinkedHashMap<>(64,.75f,true);
    private LyricsOptions options=LyricsOptions.defaults();private View view=new View(null,LyricsDocument.empty(),"Lyrics are off");private long generation,nextAllowed;private boolean pending,closed;
    public LyricsService(Path file,Supplier<SpotifyApi.Track> track){this(file,track,new LyricsApi(),true);}
    LyricsService(Path file,Supplier<SpotifyApi.Track> track,LyricsApi api,boolean schedule){this.file=file;this.track=track;this.api=api;try{options=LyricsOptions.load(file);}catch(IOException ex){view=new View(null,LyricsDocument.empty(),ex.getMessage());}if(schedule)workers.scheduleWithFixedDelay(()->{try{update(System.currentTimeMillis());}catch(RuntimeException ignored){}},0,500,TimeUnit.MILLISECONDS);}
    public synchronized LyricsOptions options(){return options;}
    synchronized boolean pending(){return pending;}
    public synchronized View view(){return view;}
    public synchronized void save(LyricsOptions value)throws IOException{value.save(file);if(value.enabled()!=options.enabled()){generation++;view=new View(null,LyricsDocument.empty(),value.enabled()?"Waiting for a Spotify song":"Lyrics are off");}options=value;}
    public synchronized void retry(){if(view.song()!=null)cache.remove(view.song());generation++;view=new View(null,LyricsDocument.empty(),"Retry requested; provider cooldowns still apply");}
    public synchronized View forTrack(SpotifyApi.Track current){return current!=null&&options.enabled()&&LyricsApi.Song.of(current).equals(view.song())?view:new View(null,LyricsDocument.empty(),"Waiting for current song lyrics");}
    void update(long now){
        SpotifyApi.Track current=track.get();LyricsApi.Song song=current==null?null:LyricsApi.Song.of(current);long ticket;
        synchronized(this){
            if(closed||!options.enabled())return;
            if(!Objects.equals(song,view.song())){generation++;view=new View(song,LyricsDocument.empty(),song==null?"Play a song in Spotify":"Loading timed lyrics…");}
            if(song==null||song.title().isBlank()||song.artist().isBlank())return;
            if(current.duration()<=0){view=new View(song,LyricsDocument.empty(),"Spotify is not supplying playback timing");return;}
            var cached=cache.get(song);if(cached!=null&&cached.expires()>now){view=ready(song,cached.document());return;}
            if(pending||now<nextAllowed)return;pending=true;ticket=generation;
        }
        workers.execute(()->{
            try{
                var document=api.lookup(song);
                synchronized(this){if(closed||generation!=ticket||!options.enabled())return;cache.put(song,new Cached(document,now+(document.lines().isEmpty()?300_000:3_600_000)));while(cache.size()>64)cache.remove(cache.keySet().iterator().next());view=ready(song,document);}
            }catch(Exception ex){synchronized(this){if(!closed){long delay=ex instanceof LyricsApi.Failure f?f.retryMillis:30_000;long clock=System.currentTimeMillis();nextAllowed=Math.max(nextAllowed,delay>Long.MAX_VALUE-clock?Long.MAX_VALUE:clock+delay);if(generation==ticket)view=new View(song,LyricsDocument.empty(),"Lyrics unavailable; retrying after cooldown");}}}
            finally{synchronized(this){pending=false;}}
        });
    }
    private static View ready(LyricsApi.Song song,LyricsDocument document){return new View(song,document,document.instrumental()?"Instrumental — no lyrics":document.lines().isEmpty()?"No timed lyrics available for this song":"Timed lyrics · LRCLIB");}
    @Override public synchronized void close(){closed=true;generation++;cache.clear();view=new View(null,LyricsDocument.empty(),"Lyrics stopped");workers.shutdownNow();}
}
