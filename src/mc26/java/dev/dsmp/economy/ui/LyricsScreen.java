package dev.dsmp.economy.ui;

import dev.dsmp.economy.EconomyTrackerClient;
import dev.dsmp.economy.lyrics.*;
import dev.dsmp.economy.spotify.SpotifyOptions;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** An independent draft within Spotify's existing right-hand menu panel. */
public final class LyricsScreen extends WindowedScreen {
    private final EconomyTrackerClient mod;private final Screen parent;private LyricsOptions draft=SpotifyLyrics.service().options();private int page;
    private String notice="Done saves. Enabling sends song title, artist and duration to LRCLIB; no Spotify tokens.";
    public LyricsScreen(EconomyTrackerClient mod,Screen parent){super(Component.literal("Spotify lyrics"));this.mod=mod;this.parent=parent;}
    public LyricsOptions previewOptions(){return draft;}
    private void change(Runnable action){action.run();rebuildWidgets();}
    private void button(MenuLayout m,int row,int col,int cols,String label,boolean selected,Runnable action){addRenderableWidget(new SettingsButton(m.x(col,cols),m.row(row),m.cellWidth(col,cols),m.buttonHeight(),label,selected,mod.config.menuAccent,action));}
    private void style(int scale,int width,int opacity,int palette,boolean shadow){draft=draft.style(scale,width,opacity,palette,shadow);}
    @Override protected void initMenu(){
        var m=MenuLayout.of(width,height);addRenderableWidget(new SettingsButton(m.doneX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Done",true,mod.config.menuAccent,this::onClose));addRenderableWidget(new SettingsButton(m.cancelX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Cancel",false,mod.config.menuAccent,()->MenuNavigation.open(parent)));
        String[] tabs={"Display","Style","Position"};for(int i=0;i<tabs.length;i++){int target=i;button(m,0,i,3,tabs[i],page==i,()->change(()->page=target));}
        if(page==0){
            button(m,1,0,2,"Lyrics: "+(draft.enabled()?"on":"off"),draft.enabled(),()->change(()->draft=draft.display(!draft.enabled(),draft.hidePaused(),draft.lines(),draft.offset())));
            button(m,1,1,2,"Hide paused: "+(draft.hidePaused()?"yes":"no"),draft.hidePaused(),()->change(()->draft=draft.display(draft.enabled(),!draft.hidePaused(),draft.lines(),draft.offset())));
            button(m,2,0,2,"Lines: "+draft.lines(),true,()->change(()->draft=draft.display(draft.enabled(),draft.hidePaused(),draft.lines()==1?3:draft.lines()==3?5:1,draft.offset())));
            button(m,2,1,2,"Timing: "+draft.offset()+" ms / reset",false,()->change(()->draft=draft.display(draft.enabled(),draft.hidePaused(),draft.lines(),0)));
            button(m,3,0,2,"Advance 250 ms",false,()->change(()->draft=draft.display(draft.enabled(),draft.hidePaused(),draft.lines(),draft.offset()+250)));
            button(m,3,1,2,"Delay 250 ms",false,()->change(()->draft=draft.display(draft.enabled(),draft.hidePaused(),draft.lines(),draft.offset()-250)));
            button(m,4,0,2,"Retry current song",false,()->{SpotifyLyrics.service().retry();notice="Retry requested. Enable lyrics and save first; provider cooldowns are respected.";});
            button(m,4,1,2,"LRCLIB website",false,()->com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create("https://lrclib.net")));
        }else if(page==1){
            button(m,1,0,3,"Smaller",false,()->change(()->style(draft.scale()-5,draft.width(),draft.opacity(),draft.palette(),draft.shadow())));button(m,1,1,3,"Size: "+draft.scale()+"%",true,()->change(()->style(100,draft.width(),draft.opacity(),draft.palette(),draft.shadow())));button(m,1,2,3,"Larger",false,()->change(()->style(draft.scale()+5,draft.width(),draft.opacity(),draft.palette(),draft.shadow())));
            button(m,2,0,3,"Narrower",false,()->change(()->style(draft.scale(),draft.width()-20,draft.opacity(),draft.palette(),draft.shadow())));button(m,2,1,3,"Width: "+draft.width(),true,()->change(()->style(draft.scale(),360,draft.opacity(),draft.palette(),draft.shadow())));button(m,2,2,3,"Wider",false,()->change(()->style(draft.scale(),draft.width()+20,draft.opacity(),draft.palette(),draft.shadow())));
            button(m,3,0,3,"Opacity -",false,()->change(()->style(draft.scale(),draft.width(),draft.opacity()-10,draft.palette(),draft.shadow())));button(m,3,1,3,"Background: "+draft.opacity()+"%",true,()->change(()->style(draft.scale(),draft.width(),80,draft.palette(),draft.shadow())));button(m,3,2,3,"Opacity +",false,()->change(()->style(draft.scale(),draft.width(),draft.opacity()+10,draft.palette(),draft.shadow())));
            button(m,4,0,2,"Color: "+SpotifyOptions.PALETTES[draft.palette()],true,()->change(()->style(draft.scale(),draft.width(),draft.opacity(),(draft.palette()+1)%6,draft.shadow())));button(m,4,1,2,"Text shadow: "+(draft.shadow()?"on":"off"),draft.shadow(),()->change(()->style(draft.scale(),draft.width(),draft.opacity(),draft.palette(),!draft.shadow())));
        }else{
            String[] rows={"Top","Middle","Bottom"},cols={"left","center","right"};for(int i=0;i<9;i++){int pos=i;button(m,1+i/3,i%3,3,rows[i/3]+" "+cols[i%3],!draft.freePosition()&&draft.position()==i,()->change(()->draft=draft.anchor(pos)));}
            button(m,4,0,2,"Drag / precise placement",true,()->MenuNavigation.open(new LyricsPlacementScreen(this,draft,mod.config.menuAccent,value->{draft=value;notice="Placement added to draft. Done saves; Cancel discards it.";})));
            button(m,4,1,2,"Reset position",false,()->change(()->draft=draft.anchor(7)));
        }
    }
    @Override protected void drawMenu(GuiGraphicsExtractor g,int mx,int my,float delta){
        var m=MenuLayout.of(width,height);FestiveUi.background(g,width,height,mod.config);m.header(g,"Spotify / Lyrics / "+new String[]{"Display","Style","Position"}[page]);
        if(page==0){String[] lines={SpotifyLyrics.service().view().status(),"Optional timed lyrics from LRCLIB. Availability and timing vary by song.","Works with either existing Spotify source when it supplies playback timing.","Positive timing advances the lyric; negative timing delays it. Range: ±10 seconds.","LRCLIB receives only song metadata. No account login or developer key needed.","No lyrics are saved to disk. Existing Spotify playback controls are unchanged."};for(int i=0;i<lines.length;i++)FestiveUi.textFit(g,lines[i],m.margin(),m.row(5)+5+i*15,m.contentWidth(),i==0?0xFF73DDA2:0xFFACBBAF,.7f,i==0);}
        else{int y=m.row(5)+8;float s=Math.min(draft.scale()/100f,Math.min(m.contentWidth()/(float)draft.width(),Math.max(1,height-y-32)/(float)draft.height()));g.pose().pushMatrix();g.pose().translate(m.margin(),y);g.pose().scale(s);try{LyricsHud.card(g,draft,LyricsHud.sampleTrack(),LyricsHud.sample(),"",true);}finally{g.pose().popMatrix();}}
        m.footer(g,notice);super.drawMenu(g,mx,my,delta);
    }
    @Override public void onClose(){try{SpotifyLyrics.service().save(draft);MenuNavigation.open(parent);}catch(java.io.IOException ex){notice="Could not save lyrics settings. Retry Done or use Cancel.";}}
    @Override public boolean isPauseScreen(){return false;}
}
