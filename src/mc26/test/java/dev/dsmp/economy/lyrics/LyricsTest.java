package dev.dsmp.economy.lyrics;

import dev.dsmp.economy.spotify.SpotifyApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

class LyricsTest {
    @TempDir Path folder;
    static final String LRC="[00:01.00]Sample first line\n[00:02.50]Sample next line";
    static SpotifyApi.Track track(String title,boolean playing,long progress){return new SpotifyApi.Track(title,"Sample artist","",playing,progress,180000,System.currentTimeMillis());}
    static LyricsApi.Reply reply(String title){return new LyricsApi.Reply(200,"{\"trackName\":\""+title+"\",\"artistName\":\"Sample artist\",\"duration\":180,\"instrumental\":false,\"syncedLyrics\":\"[00:01.00]Sample first line\\n[00:02.50]Sample next line\"}","5");}
    static void await(BooleanSupplier done)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);while(!done.getAsBoolean()&&System.nanoTime()<end)Thread.sleep(5);assertTrue(done.getAsBoolean(),"Asynchronous operation did not finish");}
    @Test void lrcUsesExactBoundariesMultiTagsOffsetsAndSortedImmutableLines(){
        var d=LyricsDocument.parse("[offset:+200]\n[00:02.50]Last\n[00:01.1][00:01.50]Repeat\n[00:02.50]Replacement",false);
        assertEquals(List.of(new LyricsDocument.Line(1300,"Repeat"),new LyricsDocument.Line(1700,"Repeat"),new LyricsDocument.Line(2700,"Replacement")),d.lines());assertEquals(-1,d.indexAt(1299));assertEquals(0,d.indexAt(1300));assertEquals(1,d.indexAt(2699));assertEquals(2,d.indexAt(2700));assertThrows(UnsupportedOperationException.class,()->d.lines().clear());
    }
    @Test void untimedMissingInstrumentalAndBlankPassagesNeverInventTiming(){
        assertTrue(LyricsDocument.parse("Unsynchronized sample text",false).lines().isEmpty());assertTrue(LyricsDocument.parse(null,true).instrumental());var d=LyricsDocument.parse("[00:00.00]Intro\n[00:03.00]\n[00:05.00]Next",false);assertEquals("",d.lines().get(d.indexAt(4000)).text());assertEquals(0,LyricsDocument.parse("[offset:-500]\n[00:00.10]Start",false).lines().getFirst().millis());
    }
    @Test void providerTextIsSanitizedAndBounded(){
        var d=LyricsDocument.parse("[00:01.00]A§c\\u0000".replace("\\u0000","\u0000")+"X".repeat(500),false);assertFalse(d.lines().getFirst().text().contains("§"));assertFalse(d.lines().getFirst().text().contains("\u0000"));assertEquals(240,d.lines().getFirst().text().length());assertThrows(IllegalArgumentException.class,()->LyricsDocument.parse("x".repeat(400001),false));
    }
    @Test void apiIsPublicEncodedReadOnlyAndRejectsWrongSongOrDuration()throws Exception{
        var song=LyricsApi.Song.of(track("Sample song",true,0));var api=new LyricsApi(uri->{assertEquals("https",uri.getScheme());assertEquals("lrclib.net",uri.getHost());assertEquals("/api/get",uri.getPath());assertTrue(uri.getQuery().contains("track_name=Sample+song"));assertFalse(uri.toString().contains("token"));return reply("Sample song");});assertEquals(2,api.lookup(song).lines().size());
        assertTrue(new LyricsApi(u->reply("Other song")).lookup(song).lines().isEmpty());assertTrue(new LyricsApi(u->new LyricsApi.Reply(200,reply("Sample song").body().replace("180","190"),"5")).lookup(song).lines().isEmpty());assertTrue(LyricsApi.uri(new LyricsApi.Song("A & B","C / D",0)).toString().contains("A+%26+B"));
    }
    @Test void missingMalformedAndRateLimitedResponsesHandled()throws Exception{
        var song=LyricsApi.Song.of(track("Sample",true,0));assertTrue(new LyricsApi(u->new LyricsApi.Reply(404,"","")).lookup(song).lines().isEmpty());assertThrows(IOException.class,()->new LyricsApi(u->new LyricsApi.Reply(200,"broken","")).lookup(song));var failure=assertThrows(LyricsApi.Failure.class,()->new LyricsApi(u->new LyricsApi.Reply(429,"not exposed","120")).lookup(song));assertEquals(120000,failure.retryMillis);assertFalse(failure.getMessage().contains("not exposed"));
    }
    @Test void responseSubscriberCancelsOversizedInput(){
        var body=new LyricsApi.BoundedBody();var cancelled=new AtomicBoolean();body.onSubscribe(new Flow.Subscription(){public void request(long n){}public void cancel(){cancelled.set(true);}});body.onNext(List.of(ByteBuffer.wrap(new byte[524289])));assertTrue(cancelled.get());assertThrows(CompletionException.class,()->body.getBody().toCompletableFuture().join());
    }
    @Test void preferencesAreOffByDefaultClampAndRoundTripWithoutTouchingSpotify()throws Exception{
        var file=folder.resolve("lyrics.json");assertFalse(LyricsOptions.load(file).enabled());var o=LyricsOptions.defaults().display(true,false,5,99999).style(999,999,-4,99,false).at(Double.NaN,2);assertEquals(10000,o.offset());assertEquals(150,o.scale());assertEquals(600,o.width());assertEquals(0,o.opacity());assertEquals(0,o.x());assertEquals(1,o.y());o.save(file);assertEquals(o,LyricsOptions.load(file));assertFalse(Files.exists(folder.resolve("spotify.json")));Files.writeString(file,"invalid");assertThrows(IOException.class,()->LyricsOptions.load(file));assertEquals("invalid",Files.readString(file));
    }
    @Test void preferenceSymlinksCannotBeReadOrOverwritten()throws Exception{
        var target=folder.resolve("target");Files.writeString(target,"retained");var file=folder.resolve("lyrics.json");Files.createSymbolicLink(file,target);assertThrows(IOException.class,()->LyricsOptions.load(file));assertThrows(IOException.class,()->LyricsOptions.defaults().save(file));assertEquals("retained",Files.readString(target));
    }
    @Test void placementAnchorsAndExactPixelsRemainWithinEveryViewport(){
        for(int[] size:new int[][]{{80,50},{320,240},{960,700},{1280,720}})for(int anchor=0;anchor<9;anchor++)for(int scale:new int[]{50,100,150}){
            var o=LyricsOptions.defaults().style(scale,600,80,0,true).anchor(anchor);var b=LyricsPlacement.bounds(o,size[0],size[1]);assertTrue(b.x()>=0&&b.y()>=0&&b.x()+b.width()<=size[0]&&b.y()+b.height()<=size[1]);o=LyricsPlacement.atPixels(o,-100,99999,size[0],size[1]);b=LyricsPlacement.bounds(o,size[0],size[1]);assertEquals(0,b.x());assertEquals(size[1],b.y()+b.height());
        }
        var o=LyricsPlacement.atPixels(LyricsOptions.defaults(),137,89,960,700);var b=LyricsPlacement.bounds(o,960,700);assertEquals(137,b.x());assertEquals(89,b.y());
    }
    @Test void disabledDoesNotLookupAndSongResultsAreCachedOffThread()throws Exception{
        var calls=new AtomicInteger();var pointer=new AtomicReference<>(track("Sample",true,0));Thread caller=Thread.currentThread();var api=new LyricsApi(u->{assertNotSame(caller,Thread.currentThread());calls.incrementAndGet();return reply("Sample");});
        try(var service=new LyricsService(folder.resolve("lyrics.json"),pointer::get,api,false)){
            service.update(System.currentTimeMillis());assertEquals(0,calls.get());service.save(LyricsOptions.defaults().display(true,true,3,0));service.update(System.currentTimeMillis());await(()->service.view().document().lines().size()==2);assertEquals(1,calls.get());for(int i=0;i<10;i++)service.update(System.currentTimeMillis());assertEquals(1,calls.get());assertEquals(2,service.forTrack(pointer.get()).document().lines().size());assertTrue(service.forTrack(track("Other",true,0)).document().lines().isEmpty());service.save(LyricsOptions.defaults());assertTrue(service.view().document().lines().isEmpty());
        }
    }
    @Test void staleResultsCannotReplaceNewSongAndDisableDiscardsInflightResponse()throws Exception{
        var current=new AtomicReference<>(track("First",true,0));var started=new CountDownLatch(1);var release=new CountDownLatch(1);var api=new LyricsApi(u->{started.countDown();release.await(2,TimeUnit.SECONDS);return reply("First");});
        try(var s=new LyricsService(folder.resolve("lyrics.json"),current::get,api,false)){
            s.save(LyricsOptions.defaults().display(true,true,3,0));s.update(System.currentTimeMillis());assertTrue(started.await(1,TimeUnit.SECONDS));current.set(track("Second",true,0));s.update(System.currentTimeMillis());release.countDown();await(()->!s.pending());assertTrue(s.view().document().lines().isEmpty());assertEquals("Second",s.view().song().title());s.save(LyricsOptions.defaults());assertNull(s.view().song());
        }
    }
    @Test void missingTimingSkipsNetworkAndPausedPlaybackDoesNotAdvance()throws Exception{
        var calls=new AtomicInteger();var current=new AtomicReference<>(new SpotifyApi.Track("Sample","Sample artist","",true,0,0,0));try(var s=new LyricsService(folder.resolve("lyrics.json"),current::get,new LyricsApi(u->{calls.incrementAndGet();return reply("Sample");}),false)){s.save(LyricsOptions.defaults().display(true,true,3,0));s.update(System.currentTimeMillis());assertEquals(0,calls.get());assertTrue(s.view().status().contains("timing"));}var paused=track("Sample",false,2500);assertEquals(2500,paused.progressAt(System.currentTimeMillis()+9000));assertEquals(1,LyricsDocument.parse(LRC,false).indexAt(paused.progressAt(System.currentTimeMillis()+9000)));
    }
    @Test void negativeResultsAreCachedAndRetryHonorsProviderCooldownAcrossSongs()throws Exception{
        var count=new AtomicInteger();var current=new AtomicReference<>(track("Sample",true,0));var limited=new AtomicBoolean(false);
        var api=new LyricsApi(u->{count.incrementAndGet();return new LyricsApi.Reply(limited.get()?429:404,"","120");});
        try(var s=new LyricsService(folder.resolve("lyrics.json"),current::get,api,false)){
            s.save(LyricsOptions.defaults().display(true,true,3,0));s.update(System.currentTimeMillis());await(()->!s.pending());assertEquals(1,count.get());s.update(System.currentTimeMillis());assertEquals(1,count.get());assertTrue(s.view().status().contains("No timed"));
            limited.set(true);s.retry();s.update(System.currentTimeMillis());await(()->!s.pending());assertEquals(2,count.get());current.set(track("Other",true,0));s.retry();s.update(System.currentTimeMillis()+119000);assertEquals(2,count.get());
        }
        assertEquals(Long.MAX_VALUE,LyricsApi.cooldown(Long.toString(Long.MAX_VALUE),0));assertEquals(120000,LyricsApi.cooldown("Thu, 01 Jan 1970 00:02:00 GMT",0));
    }
    @Test void disablingWhileLookupRunsDiscardsResponseAndPreventsMoreRequests()throws Exception{
        var started=new CountDownLatch(1);var release=new CountDownLatch(1);var calls=new AtomicInteger();
        var api=new LyricsApi(u->{calls.incrementAndGet();started.countDown();release.await(2,TimeUnit.SECONDS);return reply("Sample");});
        try(var s=new LyricsService(folder.resolve("lyrics.json"),()->track("Sample",true,0),api,false)){
            s.save(LyricsOptions.defaults().display(true,true,3,0));s.update(System.currentTimeMillis());assertTrue(started.await(1,TimeUnit.SECONDS));s.save(LyricsOptions.defaults());release.countDown();await(()->!s.pending());s.update(System.currentTimeMillis());assertEquals(1,calls.get());assertNull(s.view().song());assertTrue(s.view().document().lines().isEmpty());
        }
    }

}
