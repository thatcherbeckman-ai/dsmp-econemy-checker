package dev.dsmp.economy.lyrics;

import com.google.gson.*;
import dev.dsmp.economy.spotify.SpotifyApi;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/** Optional public LRCLIB lookup. No Spotify cookies, tokens or user identifiers are accepted. */
public final class LyricsApi {
    public record Song(String title,String artist,long seconds){
        public static Song of(SpotifyApi.Track track){return new Song(track.title(),track.artist(),Math.max(0,Math.round(track.duration()/1000d)));}
    }
    public record Reply(int status,String body,String retryAfter){}
    @FunctionalInterface public interface Transport{Reply get(URI uri)throws IOException,InterruptedException;}
    public static final class Failure extends IOException{
        public final long retryMillis;
        public Failure(long retryMillis){super("Lyrics provider unavailable");this.retryMillis=retryMillis;}
    }
    private final Transport transport;
    public LyricsApi(){
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();
        transport=uri->{var request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).header("Accept","application/json").header("User-Agent","ThatchacatsEconomyChecker/0.23.9 (https://github.com/thatcherbeckman-ai/dsmp-econemy-checker)").GET().build();
            // A hard byte cap prevents an oversized response from growing heap usage.
            var future=client.sendAsync(request,info->new BoundedBody());
            try{var r=future.get(11,java.util.concurrent.TimeUnit.SECONDS);return new Reply(r.statusCode(),new String(r.body(),StandardCharsets.UTF_8),r.headers().firstValue("Retry-After").orElse("30"));}
            catch(InterruptedException ex){future.cancel(true);throw ex;}catch(Exception ex){future.cancel(true);throw new IOException("Lyrics request failed",ex);}
        };
    }
    public LyricsApi(Transport transport){this.transport=transport;}
    public static URI uri(Song song){String query="track_name="+encode(song.title())+"&artist_name="+encode(song.artist());if(song.seconds()>0)query+="&duration="+song.seconds();return URI.create("https://lrclib.net/api/get?"+query);}
    private static String encode(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8);}
    public LyricsDocument lookup(Song song)throws IOException,InterruptedException{
        var reply=transport.get(uri(song));if(reply.status()==404)return LyricsDocument.empty();
        if(reply.status()!=200)throw new Failure(cooldown(reply.retryAfter(),System.currentTimeMillis()));
        if(reply.body().length()>524288)throw new IOException("Lyrics response too large");
        try{var json=JsonParser.parseString(reply.body()).getAsJsonObject();
            if(!normalize(song.title()).equals(normalize(json.get("trackName").getAsString()))||!normalize(song.artist()).equals(normalize(json.get("artistName").getAsString())))return LyricsDocument.empty();
            if(song.seconds()>0&&json.has("duration")&&Math.abs(json.get("duration").getAsDouble()-song.seconds())>3)return LyricsDocument.empty();
            boolean instrumental=json.has("instrumental")&&json.get("instrumental").getAsBoolean();String lrc=json.has("syncedLyrics")&&!json.get("syncedLyrics").isJsonNull()?json.get("syncedLyrics").getAsString():null;
            return LyricsDocument.parse(lrc,instrumental);
        }catch(RuntimeException ex){throw new IOException("Could not read timed lyrics",ex);}
    }
    static long cooldown(String header,long now){
        try{long seconds=Math.max(5,Long.parseLong(header));return seconds>Long.MAX_VALUE/1000?Long.MAX_VALUE:seconds*1000;}
        catch(Exception ex){try{return Math.max(5000,java.time.ZonedDateTime.parse(header,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-now);}catch(Exception ignored){return 30000;}}
    }
    private static String normalize(String value){return value.strip().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
    static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]>{
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();private final java.util.concurrent.CompletableFuture<byte[]> result=new java.util.concurrent.CompletableFuture<>();private java.util.concurrent.Flow.Subscription sub;
        public java.util.concurrent.CompletionStage<byte[]> getBody(){return result;}
        public void onSubscribe(java.util.concurrent.Flow.Subscription value){sub=value;sub.request(1);}
        public void onNext(java.util.List<java.nio.ByteBuffer> buffers){for(var buffer:buffers){if(buffer.remaining()>524288-bytes.size()){sub.cancel();result.completeExceptionally(new IOException("Lyrics response too large"));return;}byte[] part=new byte[buffer.remaining()];buffer.get(part);bytes.writeBytes(part);}sub.request(1);}
        public void onError(Throwable ex){result.completeExceptionally(ex);}
        public void onComplete(){result.complete(bytes.toByteArray());}
    }
}
