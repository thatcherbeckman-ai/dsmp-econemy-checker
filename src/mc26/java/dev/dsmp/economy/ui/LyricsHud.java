package dev.dsmp.economy.ui;

import dev.dsmp.economy.lyrics.*;
import dev.dsmp.economy.spotify.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Synced lyric lines only; missing timing is never replaced with invented synchronization. */
public final class LyricsHud {
    private LyricsHud(){}
    public static void draw(GuiGraphicsExtractor g,int width,int height){
        var service=SpotifyLyrics.service();var o=service.options();if(!o.enabled())return;var track=Spotify.service().track();if(track==null||o.hidePaused()&&!track.playing())return;
        var b=LyricsPlacement.bounds(o,width,height);g.pose().pushMatrix();g.pose().translate(b.x(),b.y());g.pose().scale(b.scale());
        try{var view=service.forTrack(track);card(g,o,track,view.document(),view.status(),false);}finally{g.pose().popMatrix();}
    }
    public static void card(GuiGraphicsExtractor g,LyricsOptions o,SpotifyApi.Track track,LyricsDocument document,String status,boolean preview){
        int w=o.width(),h=o.height(),color=SpotifyOptions.COLORS[o.palette()];
        if(o.opacity()>0){if(o.shadow())UiSurfaces.shadow(g,0,0,w,h);UiSurfaces.card(g,0,0,w,h,(o.opacity()*255/100)<<24|0x101625);UiSurfaces.cardOutline(g,0,0,w,h,(o.opacity()*150/100)<<24|color&0xFFFFFF);}
        text(g,preview?"LYRICS · SAMPLE PREVIEW":"LYRICS · LRCLIB",12,7,w-24,0xFFB9C8DC,.58f,false,o.shadow());
        long progress=track==null?0:track.progressAt(System.currentTimeMillis());progress=Math.max(0,progress+o.offset());int index=document.indexAt(progress),middle=o.lines()/2;
        if(document.lines().isEmpty()){text(g,status,12,27,w-24,0xFFE4EAF6,.8f,true,o.shadow());}
        else for(int row=0;row<o.lines();row++){int i=index+row-middle;String value=i<0||i>=document.lines().size()?"":document.lines().get(i).text();if(row==middle&&value.isBlank())value="♪";text(g,value,12,26+row*20,w-24,row==middle?color:0xFF9FACBF,row==middle?.95f:.72f,row==middle,o.shadow());}
        text(g,track==null?"Play a Spotify song":track.title()+" · "+track.artist()+(track.playing()?"":" · PAUSED"),12,h-12,w-24,0xFF93A4BA,.55f,false,o.shadow());
    }
    private static void text(GuiGraphicsExtractor g,String value,int x,int y,int room,int color,float preferred,boolean bold,boolean shadow){
        float access=dev.dsmp.economy.design.DesignAccess.scale(),scale=Math.min(preferred,room/(float)Math.max(1,MenuText.width(value,bold))/access);
        var pose=g.pose();pose.pushMatrix();pose.translate(x,y);pose.scale(scale*access);try{g.text(net.minecraft.client.Minecraft.getInstance().font,MenuText.text(value,bold),0,0,color,shadow);}finally{pose.popMatrix();}
    }
    public static LyricsDocument sample(){return LyricsDocument.parse("[00:00.00]A sample line from your song\n[00:04.00]The current line lights up here\n[00:08.00]The next line appears underneath\n[00:12.00]Lyrics follow your playback",false);}
    public static SpotifyApi.Track sampleTrack(){return new SpotifyApi.Track("Your song","Artist","",true,5000,180000,System.currentTimeMillis());}
}
