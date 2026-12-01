package dev.dsmp.economy.probe;

import dev.dsmp.economy.*;
import dev.dsmp.economy.ui.*;
import dev.dsmp.economy.design.*;
import dev.dsmp.economy.lyrics.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;

/** Offline native lyrics settings/placement checks, using original sample text only. */
public final class LyricsProbe implements ClientModInitializer {
 private EconomyTrackerClient mod;private DashboardScreen host;private AccessOptions access;private LyricsOptions original,saved;private String ledger;private int ticks,step,checks;private long deadline;
 private Path game(){return Path.of(System.getProperty("user.dir"));}
 private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 private float slide(WindowedScreen page)throws Exception{var m=WindowedScreen.class.getDeclaredMethod("tabOffset");m.setAccessible(true);return (float)m.invoke(page);}
 private void click(String label)throws Exception{var page=MenuNavigation.active();var b=page.children().stream().filter(e->e instanceof Button v&&v.getMessage().getString().equals(label)).map(e->(Button)e).findFirst().orElseThrow(()->new AssertionError("Missing "+label));clickWidget(page,b);}
 private void nav(String label)throws Exception{var b=host.children().stream().filter(e->e instanceof Button v&&v.getMessage().getString().equals(label)).map(e->(Button)e).findFirst().orElseThrow();clickWidget(host,b);}
 private void clickWidget(Screen page,AbstractWidget b)throws Exception{
  double x=b.getX()+b.getWidth()/2d,y=b.getY()+b.getHeight()/2d;
  if(page instanceof WindowedScreen ws){var d=MenuLayout.Dashboard.of(host.width,host.height);if(page!=host){var p=PanelViewport.of(d.left(),d.bodyTop(),d.contentWidth(),host.height-d.bodyTop()-28);x=p.x(x+slide(ws))+slide(host);y=p.y(y);}else if(x>=d.left()&&y>=d.bodyTop())x+=slide(host);var w=host.menuWindow();x=w.screenX(x);y=w.screenY(y);page=host;}
  var e=new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(page.mouseClicked(e,false),"Missed "+b.getMessage().getString());page.mouseReleased(e);
 }
 private void inspect(){var page=MenuNavigation.active();var widgets=page.children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).toList();for(var a:widgets){check(a.getX()>=0&&a.getY()>=0&&a.getRight()<=page.width&&a.getBottom()<=page.height,"Offscreen control "+a.getMessage().getString());if(a instanceof SettingsButton b)check(b.fullLabelFits(),"Clipped label "+b.getMessage().getString());for(var b:widgets)if(a!=b)check(a.getX()>=b.getRight()||b.getX()>=a.getRight()||a.getY()>=b.getBottom()||b.getY()>=a.getBottom(),"Overlapping controls");}checks++;}
 public void onInitializeClient(){
  ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{if(screen instanceof DashboardScreen)ScreenEvents.afterExtract(screen).register((s,g,mx,my,delta)->g.text(client.font,"OFFLINE LYRICS TEST - ORIGINAL SAMPLE TEXT",8,client.getWindow().getGuiScaledHeight()-10,0xFFFFFFFF));});
  ClientLifecycleEvents.CLIENT_STARTED.register(client->{try{mod=new EconomyTrackerClient();DesignManager.initialize(mod);access=DesignAccess.current();original=SpotifyLyrics.service().options();SpotifyLyrics.service().save(original.display(false,original.hidePaused(),original.lines(),original.offset()));ledger=DesignLook.JSON.toJson(mod.ledger.snapshot());host=new DashboardScreen(mod);client.gui.setScreen(host);deadline=System.currentTimeMillis()+150000;}catch(Exception ex){throw new RuntimeException(ex);}});
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(mod==null||++ticks%15!=0||client.gui.overlay()!=null)return;try{if(System.currentTimeMillis()>deadline)throw new AssertionError("Lyrics timeout at "+step);run(client);}catch(Throwable ex){ex.printStackTrace();try{Files.writeString(game().resolve("probe-result.txt"),"FAIL "+ex);}catch(Exception ignored){}mod=null;client.stop();}});
 }
 private void run(Minecraft client)throws Exception{
  switch(step){
   case 0->{if(client.gui.screen()!=host){client.gui.setScreen(host);return;}for(int scale:new int[]{100,115,130}){var a=new AccessOptions();a.reducedMotion=true;a.textScale=scale;DesignAccess.install(a);for(int[] size:new int[][]{{320,240},{480,360},{960,700},{1280,720}}){host.init(size[0],size[1]);nav("Spotify");for(String section:new String[]{"Desktop app","Account (advanced)","Overlay"}){click(section);inspect();}click("Lyrics");for(String tab:new String[]{"Display","Style","Position"}){click(tab);inspect();}click("Cancel");}}var a=new AccessOptions();a.reducedMotion=true;DesignAccess.install(a);host.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());nav("Spotify");click("Lyrics");click("Lyrics: off");click("Lines: 3");click("Advance 250 ms");check(!SpotifyLyrics.service().options().enabled(),"Draft enabled network before Done");click("Style");click("Larger");click("Wider");click("Opacity -");click("Color: Spotify green");step++;}
   case 1->{Screenshot.grab(client,false);click("Position");click("Drag / precise placement");var page=(LyricsPlacementScreen)client.gui.screen();for(int scale:new int[]{100,115,130}){var a=new AccessOptions();a.textScale=scale;a.reducedMotion=true;DesignAccess.install(a);for(int[] size:new int[][]{{320,240},{480,360},{960,700},{1280,720}}){page.init(size[0],size[1]);inspect();}}DesignAccess.install(access);page.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());var b=page.previewBounds();var e=new MouseButtonEvent(b.x()+20,b.y()+20,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(page.mouseClicked(e,false),"Drag did not start");page.mouseDragged(new MouseButtonEvent(157,109,e.buttonInfo()),0,0);page.mouseReleased(e);check(page.previewBounds().x()==137&&page.previewBounds().y()==89,"Drag coordinates wrong");page.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT,0,0));page.keyPressed(new KeyEvent(InputConstants.KEY_DOWN,0,InputConstants.MOD_SHIFT));check(page.previewBounds().x()==138&&page.previewBounds().y()==99,"One-pixel or Shift nudge wrong");b=page.previewBounds();page.mouseScrolled(b.x()+1,b.y()+1,0,-1);check(page.previewOptions().scale()==100,"Wheel size wrong");step++;}
   case 2->{Screenshot.grab(client,false);click("Apply position");check(client.gui.screen()==host&&MenuNavigation.active() instanceof LyricsScreen,"Placement lost right-hand panel");check(!SpotifyLyrics.service().options().enabled(),"Placement applied unsaved preference");click("Done");saved=SpotifyLyrics.service().options();check(saved.enabled()&&saved.lines()==5&&saved.offset()==250&&saved.freePosition()&&saved.scale()==100&&saved.width()==380&&saved.opacity()==70&&saved.palette()==1,"Settings did not save");check(LyricsOptions.load(game().resolve("config/economy-tracker/spotify-lyrics.json")).equals(saved),"Lyrics persistence failed");check(MenuNavigation.active() instanceof SpotifyScreen,"Done lost Spotify parent");click("Lyrics");click("Style");click("Smaller");click("Cancel");check(saved.equals(SpotifyLyrics.service().options()),"Cancel saved draft");click("Lyrics");click("Position");click("Drag / precise placement");var p=(LyricsPlacementScreen)client.gui.screen();p.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT,0,0));p.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE,0,0));check(client.gui.screen()==host&&MenuNavigation.active() instanceof LyricsScreen,"Esc lost menu");check(saved.equals(SpotifyLyrics.service().options()),"Canvas Esc persisted draft");click("Style");step++;}
   case 3->{Screenshot.grab(client,false);check(ledger.equals(DesignLook.JSON.toJson(mod.ledger.snapshot())),"Lyrics changed economy records");SpotifyLyrics.service().save(original);DesignAccess.install(access);Files.writeString(game().resolve("probe-result.txt"),"PASS "+checks+" Spotify/lyrics/canvas layouts at four sizes and three text scales; nested right-panel navigation, full labels/no overlaps, display/style draft, sample preview, dragging, pixel/Shift nudges, wheel sizing, Apply versus Done, persisted options, Cancel/Esc and unchanged economy records. Synthetic lyrics only; live LRCLIB/Spotify access not tested.");mod=null;client.stop();}
  }
 }
}
