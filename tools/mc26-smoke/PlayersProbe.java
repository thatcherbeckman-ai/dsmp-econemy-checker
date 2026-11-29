package dev.dsmp.economy.probe;
import dev.dsmp.economy.*;
import dev.dsmp.economy.ui.*;
import dev.dsmp.economy.core.*;
import dev.dsmp.economy.design.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;

/** Disposable offline profile: real pointer/text/wheel routing and read-only saved player histories. */
public final class PlayersProbe implements ClientModInitializer {
 private EconomyTrackerClient mod;private DashboardScreen host;private int ticks,step,checks;private long deadline;private String ledger;private dev.dsmp.economy.privacy.TrackingOptions privacy;
 private Path game(){return Path.of(System.getProperty("user.dir"));}
 private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 private PlayerHistoryScreen page(){return (PlayerHistoryScreen)MenuNavigation.active();}
 private float slide(WindowedScreen screen)throws Exception{var m=WindowedScreen.class.getDeclaredMethod("tabOffset");m.setAccessible(true);return (float)m.invoke(screen);}
 private void click(String label)throws Exception{click(label,false);}
 private void nav(String label)throws Exception{click(label,true);}
 private void click(String label,boolean navigation)throws Exception{var screen=navigation?host:MenuNavigation.active();var b=screen.children().stream().filter(e->e instanceof Button w&&w.getMessage().getString().equals(label)).map(e->(Button)e).findFirst().orElseThrow(()->new AssertionError("Missing "+label));check(b.active,"Disabled "+label);clickWidget(screen,b);}
 private void clickWidget(Screen screen,AbstractWidget widget)throws Exception{
  double x=widget.getX()+widget.getWidth()/2d,y=widget.getY()+widget.getHeight()/2d;var d=MenuLayout.Dashboard.of(host.width,host.height);
  if(screen!=host){var p=PanelViewport.of(d.left(),d.bodyTop(),d.contentWidth(),host.height-d.bodyTop()-28);x=p.x(x+slide((WindowedScreen)screen))+slide(host);y=p.y(y);}else if(x>=d.left()&&y>=d.bodyTop())x+=slide(host);
  var w=host.menuWindow();var event=new MouseButtonEvent(w.screenX(x),w.screenY(y),new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(host.mouseClicked(event,false),"Pointer missed "+widget.getMessage().getString());host.mouseReleased(event);
 }
 private void openFirst()throws Exception{var b=page().children().stream().filter(e->e instanceof Button w&&w.visible&&w.active&&w.getMessage().getString().startsWith("Open #")).map(e->(Button)e).findFirst().orElseThrow();clickWidget(page(),b);}
 private void wheel(int amount)throws Exception{var d=MenuLayout.Dashboard.of(host.width,host.height);var p=PanelViewport.of(d.left(),d.bodyTop(),d.contentWidth(),host.height-d.bodyTop()-28);var w=host.menuWindow();check(host.mouseScrolled(w.screenX(p.x(100)+slide(host)),w.screenY(p.y(150)),0,amount),"Wheel not routed to table");}
 private EditBox search(){return page().children().stream().filter(e->e instanceof EditBox).map(e->(EditBox)e).findFirst().orElseThrow();}
 private void inspect()throws Exception{check(Minecraft.getInstance().gui.screen()==host,"Lost dashboard host");var d=MenuLayout.Dashboard.of(host.width,host.height);for(int i=0;i<15;i++)check(d.navY(i)+d.navHeight()<host.height-34,"Sidebar overlaps account");for(var child:page().children())if(child instanceof AbstractWidget w&&w.visible){check(w.getX()>=0&&w.getY()>=0&&w.getRight()<=page().width&&w.getBottom()<=page().height,"Offscreen widget "+w.getMessage().getString());if(w instanceof SettingsButton b)check(b.fullLabelFits(),"Clipped button "+w.getMessage().getString());}checks++;}
 public void onInitializeClient(){
  ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{if(screen instanceof DashboardScreen)ScreenEvents.afterExtract(screen).register((s,g,mx,my,delta)->g.text(client.font,"NATIVE 26.3 - OFFLINE SAMPLE PLAYER DATA",8,client.getWindow().getGuiScaledHeight()-10,0xFFFFFFFF));});
  ClientLifecycleEvents.CLIENT_STARTED.register(client->{try{mod=new EconomyTrackerClient();DesignManager.initialize(mod);privacy=dev.dsmp.economy.privacy.TrackingControls.current();var visible=privacy.copy();visible.playerResultsHidden=false;dev.dsmp.economy.privacy.TrackingControls.save(visible);long now=System.currentTimeMillis();for(int i=0;i<36;i++){String name=String.format(java.util.Locale.ROOT,"Sample_%02d",i+1);long end=(18-i)*10_000_000_000L;mod.ledger.recordBet(new Ledger.Bet("sample-a-"+i,name,5_000_000_000L,now-36_000+i*500));mod.ledger.recordBet(new Ledger.Bet("sample-b-"+i,name,end-5_000_000_000L,now-18_000+i*500));}for(int i=0;i<30;i++)mod.ledger.recordBet(new Ledger.Bet("graph-"+i,"Sample_01",i%3==0?-2_000_000_000L:1_500_000_000L,now+i));ledger=DesignLook.JSON.toJson(mod.ledger.snapshot());host=new DashboardScreen(mod);client.gui.setScreen(host);deadline=System.currentTimeMillis()+150000;}catch(Exception ex){throw new RuntimeException(ex);}});
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(mod==null||++ticks%15!=0||client.gui.overlay()!=null)return;try{if(System.currentTimeMillis()>deadline)throw new AssertionError("Player history timeout at "+step);run(client);}catch(Throwable ex){ex.printStackTrace();try{Files.writeString(game().resolve("probe-result.txt"),"FAIL "+ex);}catch(Exception ignored){}mod=null;client.stop();}});
 }
 private void run(Minecraft client)throws Exception{
  switch(step){
   case 0->{if(client.gui.screen()!=host){client.gui.setScreen(host);return;}var original=DesignAccess.current();for(int scale:new int[]{100,115,130}){var options=new AccessOptions();options.textScale=scale;options.reducedMotion=true;DesignAccess.install(options);for(int[] size:new int[][]{{320,240},{480,360},{960,700},{1280,720}}){host.init(size[0],size[1]);nav("Players");inspect();openFirst();inspect();click("Saved results");inspect();click("All players");}}DesignAccess.install(original);host.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());nav("Players");check(page().matchingPlayers()==36,"Missing players");check(page().firstVisibleRank()==1,"Ranks do not start at 1");step++;}
   case 1->{Screenshot.grab(client,false);wheel(-1);check(page().firstVisibleRank()==4,"Wheel did not scroll by three rows");for(int i=0;i<100;i++)wheel(-1);check(page().firstVisibleRank()>20,"Cannot reach most-lost players");for(int i=0;i<100;i++)wheel(1);check(page().firstVisibleRank()==1,"Wheel did not clamp at top");clickWidget(page(),search());for(char c:"pLe_36".toCharArray())check(host.charTyped(new CharacterEvent(c)),"Search typing lost focus");check(page().matchingPlayers()==1&&page().firstVisibleRank()==36,"Search wrong or rank renumbered");step++;}
   case 2->{Screenshot.grab(client,false);openFirst();check(page().selectedPlayer().equals("Sample_36"),"Row did not open searched player");inspect();click("Saved results");inspect();click("All players");check(search().getValue().equals("pLe_36")&&page().matchingPlayers()==1,"Back lost query");click("Clear");check(page().matchingPlayers()==36&&page().firstVisibleRank()==1,"Clear did not reset list");search().setValue("not-a-player");check(page().matchingPlayers()==0,"No-match state wrong");click("Clear");openFirst();check(page().selectedPlayer().equals("Sample_01"),"Wrong highest player");step++;}
   case 3->{Screenshot.grab(client,false);click("Saved results");click("Next");wheel(-1);click("Chart");inspect();step++;}
   case 4->{Screenshot.grab(client,false);check(ledger.equals(DesignLook.JSON.toJson(mod.ledger.snapshot())),"Browsing changed ledger");var off=privacy.copy();off.playerResultsHidden=true;dev.dsmp.economy.privacy.TrackingControls.save(off);for(int i=0;i<20;i++)host.tick();check(page().matchingPlayers()==0&&page().selectedPlayer()==null,"Player privacy did not hide history");inspect();dev.dsmp.economy.privacy.TrackingControls.save(privacy);click("Cancel");check(client.gui.screen()==host&&host.activePanel()==null,"Cancel lost dashboard");Files.writeString(game().resolve("probe-result.txt"),"PASS "+checks+" player history layouts/actions at four sizes and three text scales; real pointer/text/wheel routing, 1-based global rank, both scroll clamps, case-insensitive search, unchanged filtered ranks, selected player chart/results, query-preserving return, Clear/no-match, detail pagination, privacy and ledger read-only checks. Offline synthetic in-game results only.");mod=null;client.stop();}
  }
 }
}
