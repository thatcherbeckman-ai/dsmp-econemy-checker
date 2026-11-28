package dev.dsmp.economy.probe;
import dev.dsmp.economy.*;
import dev.dsmp.economy.ui.*;
import dev.dsmp.economy.design.*;
import dev.dsmp.economy.pvp.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;

/** Offline disposable profile: actual pointer navigation, manual records, scrolling and persistence. */
public final class PvpProbe implements ClientModInitializer {
 private EconomyTrackerClient mod;private DashboardScreen host;private int ticks,step,checks;private long deadline;private Path folder;private String ledger;
 private Path game(){return Path.of(System.getProperty("user.dir"));}
 private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 private float slide(WindowedScreen page)throws Exception{var m=WindowedScreen.class.getDeclaredMethod("tabOffset");m.setAccessible(true);return (float)m.invoke(page);}
 private void click(String label)throws Exception{click(label,false);}
 private void nav(String label)throws Exception{click(label,true);}
 private void click(String label,boolean navigation)throws Exception{var page=navigation?host:MenuNavigation.active();var button=page.children().stream().filter(e->e instanceof Button b&&b.getMessage().getString().equals(label)).map(e->(Button)e).findFirst().orElseThrow(()->new AssertionError("Missing "+label));check(button.active,"Disabled "+label);clickWidget(page,button);}
 private void clickWidget(Screen page,AbstractWidget widget)throws Exception{
  double x=widget.getX()+widget.getWidth()/2d,y=widget.getY()+widget.getHeight()/2d;var d=MenuLayout.Dashboard.of(host.width,host.height);
  if(page!=host){var p=PanelViewport.of(d.left(),d.bodyTop(),d.contentWidth(),host.height-d.bodyTop()-28);x=p.x(x+slide((WindowedScreen)page))+slide(host);y=p.y(y);}else if(x>=d.left()&&y>=d.bodyTop())x+=slide(host);
  var w=host.menuWindow();var event=new MouseButtonEvent(w.screenX(x),w.screenY(y),new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(host.mouseClicked(event,false),"Pointer missed "+widget.getMessage().getString());host.mouseReleased(event);
 }
 private void type(String hint,String value)throws Exception{var page=MenuNavigation.active();var field=page.children().stream().filter(e->e instanceof EditBox b&&b.getMessage().getString().equals(hint)).map(e->(EditBox)e).findFirst().orElseThrow();clickWidget(page,field);for(char c:value.toCharArray())check(host.charTyped(new CharacterEvent(c)),"Text input not routed");}
 private void inspect()throws Exception{check(Minecraft.getInstance().gui.screen()==host,"Lost sidebar");var d=MenuLayout.Dashboard.of(host.width,host.height);for(int i=0;i<15;i++)check(d.navY(i)+d.navHeight()<host.height-34,"Sidebar overlaps account");var page=MenuNavigation.active();for(var child:page.children())if(child instanceof AbstractWidget w){check(w.getX()>=0&&w.getY()>=0&&w.getRight()<=page.width&&w.getBottom()<=page.height,"Offscreen control "+w.getMessage().getString());if(w instanceof SettingsButton b)check(b.fullLabelFits(),"Clipped "+w.getMessage().getString());}checks++;}
 public void onInitializeClient(){
  ClientLifecycleEvents.CLIENT_STARTED.register(client->{try{mod=new EconomyTrackerClient();DesignManager.initialize(mod);ledger=DesignLook.JSON.toJson(mod.ledger.snapshot());folder=Files.createTempDirectory(game(),"pvp-probe-");PvpSessions.open(folder,"offline|probe",System.currentTimeMillis());host=new DashboardScreen(mod);client.gui.setScreen(host);deadline=System.currentTimeMillis()+150000;}catch(Exception ex){throw new RuntimeException(ex);}});
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(mod==null||++ticks%15!=0||client.gui.overlay()!=null)return;try{if(System.currentTimeMillis()>deadline)throw new AssertionError("PvP timeout at "+step);run(client);}catch(Throwable ex){ex.printStackTrace();try{Files.writeString(game().resolve("probe-result.txt"),"FAIL "+ex);}catch(Exception ignored){}mod=null;client.stop();}});
 }
 private void run(Minecraft client)throws Exception{
  switch(step){
   case 0->{if(client.gui.screen()!=host){client.gui.setScreen(host);return;}var original=DesignAccess.current();for(int scale:new int[]{100,115,130}){var options=new AccessOptions();options.textScale=scale;options.reducedMotion=true;DesignAccess.install(options);for(int[] size:new int[][]{{320,240},{480,360},{960,700},{1280,720}}){host.init(size[0],size[1]);nav("PvP sessions");for(String tab:new String[]{"Sessions","Fights","Players"}){click(tab);inspect();}}}DesignAccess.install(original);host.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());nav("Overview");click("Start PvP");check(PvpSessions.journal().active().isPresent(),"Overview start failed");click("Session log");check(MenuNavigation.active() instanceof PvpSessionsScreen,"Log not in right panel");type("Fight winner","Alex");type("Defeated player","Steve");click("Save fight");check(PvpSessions.journal().totalFights()==1,"Manual result not saved");step++;}
   case 1->{Screenshot.grab(client,false);for(int i=0;i<25;i++)PvpSessions.record(i%2==0?"Steve":"Alex",i%2==0?"Alex":"Steve",System.currentTimeMillis());host.tick();click("Fights");click("Next");inspect();var w=host.menuWindow();var d=MenuLayout.Dashboard.of(host.width,host.height);check(host.mouseScrolled(w.screenX(d.left()+100),w.screenY(d.bodyTop()+100),0,-2),"Scroll not routed");click("Players");var s=PvpSessions.journal().active().orElseThrow();check(s.fights().size()==26&&s.players().size()==2,"Wrong fight/player totals");step++;}
   case 2->{Screenshot.grab(client,false);nav("Overview");click("Stop & save");check(PvpSessions.journal().active().isEmpty(),"Overview stop failed");PvpSessions.death("Alex","Steve",System.currentTimeMillis());check(PvpSessions.journal().totalFights()==26,"Stopped recording accepted result");click("Session log");type("Session name (optional)","Second round");click("Start session");check(PvpSessions.journal().active().orElseThrow().label().equals("Second round"),"Session name input lost");type("Fight winner","Third");type("Defeated player","Alex");click("Save fight");click("Stop & save");click("Older session");check(PvpSessions.journal().sessions().get(1).fights().size()==26,"Earlier archive changed");click("Fights");step++;}
   case 3->{Screenshot.grab(client,false);click("Sessions");inspect();PvpSessions.close(System.currentTimeMillis());PvpSessions.open(folder,"offline|probe",System.currentTimeMillis());check(PvpSessions.journal().sessions().size()==2&&PvpSessions.journal().totalFights()==27,"Saved reload failed");check(PvpSessions.journal().active().isEmpty(),"Reload restarted stopped stopwatch");check(ledger.equals(DesignLook.JSON.toJson(mod.ledger.snapshot())),"Fight log changed economy records");nav("PvP sessions");click("Cancel");check(client.gui.screen()==host&&host.activePanel()==null,"Cancel lost dashboard");Files.writeString(game().resolve("probe-result.txt"),"PASS "+checks+" PvP archive layouts at four sizes and three text scales; 15 sidebar items, overview Start/Stop, right-panel input, manual fight save, archive pagination and wheel routing, per-player counts, session isolation, saved reload, stopped gating, Cancel return and unchanged economy records. Offline sample fight data only; no custom DonutSMP messages tested.");mod=null;client.stop();}
  }
 }
}
