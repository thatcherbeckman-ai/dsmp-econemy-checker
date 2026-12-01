package dev.dsmp.economy.lyrics;

import dev.dsmp.economy.spotify.Spotify;
import net.fabricmc.loader.api.FabricLoader;

public final class SpotifyLyrics {
    private static LyricsService service;
    private SpotifyLyrics(){}
    public static LyricsService service(){if(service==null)service=new LyricsService(FabricLoader.getInstance().getConfigDir().resolve("economy-tracker/spotify-lyrics.json"),()->Spotify.service().track());return service;}
    public static void close(){if(service!=null)service.close();}
}
