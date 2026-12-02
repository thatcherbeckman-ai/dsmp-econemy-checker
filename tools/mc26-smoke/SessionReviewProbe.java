package dev.dsmp.economy.probe;

import dev.dsmp.economy.*;
import dev.dsmp.economy.ui.*;
import dev.dsmp.economy.design.*;
import dev.dsmp.economy.moderation.*;
import dev.dsmp.economy.wallethistory.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;

/** Offline personal-wallet review of existing saved moderator notes. No game transactions. */
public final class SessionReviewProbe implements ClientModInitializer {
 private EconomyTrackerClient mod;private DashboardScreen host;private AccessOptions access;private int ticks,step,checks,frames,lastFrame=-1;private long deadline,start,end;private Path folder,archive;private String ledger,stored,id;
 private Path game(){return Path.of(System.getProperty("user.dir"));}
 private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 private float slide(WindowedScreen page)throws Exception{var m=WindowedScreen.class.getDeclaredMethod("tabOffset");m.setAccessible(true);return(float)m.invoke(page);}
 private SessionReviewScreen page(){return (SessionReviewScreen)MenuNavigation.active();}
 private PanelViewport panel(){var d=MenuLayout.Dashboard.of(host.width,host.height);return PanelViewport.of(d.left(),d.bodyTop(),d.contentWidth(),host.height-d.bodyTop()-28);}
 private void nav()throws Exception{var b=host.children().stream().filter(e->e instanceof Button v&&v.getMessage().getString().equals("Moderator log")).map(e->(Button)e).findFirst().orElseThrow();clickWidget(host,b);}
 private void click(String label)throws Exception{var p=MenuNavigation.active();var b=p.children().stream().filter(e->e instanceof Button v&&v.getMessage().getString().equals(label)).map(e->(Button)e).findFirst().orElseThrow(()->new AssertionError("Missing "+label));check(b.active,"Disabled "+label);clickWidget(p,b);}
 private void clickWidget(Screen p,AbstractWidget b)throws Exception{double x=b.getX()+b.getWidth()/2d,y=b.getY()+b.getHeight()/2d;if(p!=host){var v=panel();x=v.x(x+slide((WindowedScreen)p))+slide(host);y=v.y(y);}var w=host.menuWindow();var e=new MouseButtonEvent(w.screenX(x),w.screenY(y),new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(host.mouseClicked(e,false),"Missed "+b.getMessage().getString());host.mouseReleased(e);}
 private void move(Minecraft client,double x,double y)throws Exception{var v=panel();var w=host.menuWindow();double sx=w.screenX(v.x(x+slide(page()))+slide(host)),sy=w.screenY(v.y(y));var win=client.getWindow();var xf=MouseHandler.class.getDeclaredField("xpos");var yf=MouseHandler.class.getDeclaredField("ypos");xf.setAccessible(true);yf.setAccessible(true);xf.setDouble(client.mouseHandler,sx*win.getScreenWidth()/win.getGuiScaledWidth());yf.setDouble(client.mouseHandler,sy*win.getScreenHeight()/win.getGuiScaledHeight());}
 private void inspect(){var p=MenuNavigation.active();check(Minecraft.getInstance().gui.screen()==host,"Review lost dashboard host");for(var c:p.children())if(c instanceof AbstractWidget b){check(b.getX()>=0&&b.getY()>=0&&b.getRight()<=p.width&&b.getBottom()<=p.height,"Offscreen control");if(b instanceof SettingsButton w)check(w.fullLabelFits(),"Clipped label");}checks++;}
 private void unchanged()throws Exception{check(stored.equals(Files.readString(archive)),"Review wrote session archive");check(ledger.equals(DesignLook.JSON.toJson(mod.ledger.snapshot())),"Review changed wallet data");}
 public void onInitializeClient(){
  ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{if(screen instanceof DashboardScreen)ScreenEvents.afterExtract(screen).register((s,g,mx,my,delta)->{frames++;g.text(client.font,"OFFLINE SESSION REVIEW TEST - SAMPLE OWN BALANCE",8,client.getWindow().getGuiScaledHeight()-10,0xFFFFFFFF);});});
  ClientLifecycleEvents.CLIENT_STARTED.register(client->{try{mod=new EconomyTrackerClient();DesignManager.initialize(mod);access=DesignAccess.current();var a=new AccessOptions();a.reducedMotion=true;DesignAccess.install(a);folder=Files.createTempDirectory(game(),"session-review-");end=System.currentTimeMillis()/60000*60000-3600000;start=end-3600000;String note="Saved moderation note.\n".repeat(20);var log=ModeratorLog.empty().start("ArchiveMod",note,"Support",start).stop(end,3600000,ModeratorLog.State.STOPPED);id=log.sessions().getFirst().id();var store=new ModeratorStore(folder,"offline|review");store.save(log);archive=store.path();stored=Files.readString(archive);ModeratorSessions.open(folder,"offline|review");long[] times={start-60000,start+300000,start+900000,end,end+60000};long[] balances={10000000,11000000,9000000,50000000,999999999};for(int i=0;i<times.length;i++)mod.ledger.recordBalance(balances[i],times[i]);WalletHistoryService.open("offline|review",folder.resolve("wallet"),mod.ledger.balances());ledger=DesignLook.JSON.toJson(mod.ledger.snapshot());host=new DashboardScreen(mod);client.gui.setScreen(host);deadline=System.currentTimeMillis()+150000;}catch(Exception ex){throw new RuntimeException(ex);}});
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(mod==null||++ticks%6!=0||client.gui.overlay()!=null||frames==lastFrame)return;lastFrame=frames;try{if(System.currentTimeMillis()>deadline)throw new AssertionError("Review timeout "+step);run(client);}catch(Throwable ex){ex.printStackTrace();try{Files.writeString(game().resolve("probe-result.txt"),"FAIL "+ex);}catch(Exception ignored){}mod=null;client.stop();}});
 }
 private void run(Minecraft client)throws Exception{
  switch(step){
   case 0->{if(client.gui.screen()!=host){client.gui.setScreen(host);return;}for(int percent:new int[]{100,115,130}){var a=new AccessOptions();a.reducedMotion=true;a.textScale=percent;DesignAccess.install(a);for(int[] size:new int[][]{{320,240},{480,360},{960,700},{1280,720}}){host.init(size[0],size[1]);nav();inspect();click("View session");inspect();click("Back to sessions");}}var a=new AccessOptions();a.reducedMotion=true;DesignAccess.install(a);host.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());nav();click("Open");click("View session");step++;}
   case 1->{check(page().history()!=null&&page().history().from()==start&&page().history().until()==end,"Wrong session range");check(page().history().points().getLast().cents()==50000000,"Later readings leaked into stopped session");check(page().history().points().getFirst().time()==start-60000,"Original opening time lost");var p=page().balancePlot();move(client,p.left()+3,(p.top()+p.bottom())/2d);step++;}
   case 2->{check(page().balanceHover()!=null&&page().balanceHover().point().time()==start-60000,"Embedded hover lost exact opening reading");var b=page().balanceHoverBox();check(b!=null&&b.x()>=0&&b.y()>=0&&b.x()+b.width()<=page().width&&b.y()+b.height()<=page().height,"Tooltip clipped");Screenshot.grab(client,false);var p=panel();var w=host.menuWindow();for(int i=0;i<20;i++)check(host.mouseScrolled(w.screenX(p.x(100)),w.screenY(p.y(page().height-50)),0,-1),"Notes wheel not routed");check(page().noteOffset()>0,"Long notes cannot scroll");unchanged();step++;}
   case 3->{Screenshot.grab(client,false);click("Back to sessions");check(MenuNavigation.active() instanceof ModeratorLogScreen,"Back did not restore archive");ModeratorSessions.close();ModeratorSessions.open(folder,"offline|review");WalletHistoryService.close();WalletHistoryService.open("offline|review",folder.resolve("wallet"),mod.ledger.balances());nav();click("View session");step++;}
   case 4->{check(page().history()!=null&&page().history().points().getLast().cents()==50000000,"Saved review lost history after reopen");unchanged();ModeratorSessions.close();ModeratorSessions.open(folder,"offline|other-account");step++;}
   case 5->{check(page().history()==null&&page().balancePlot()==null&&page().balanceHover()==null,"Review leaked across account scopes");click("Back to sessions");check(((ModeratorLogScreen)MenuNavigation.active()).matchingSessions()==0,"Archive account switch retained rows");unchanged();DesignAccess.install(access);ModeratorSessions.close();WalletHistoryService.close();Files.writeString(game().resolve("probe-result.txt"),"PASS "+checks+" saved-session list/review layouts across four sizes and three text scales; native nested Open/View/Back routing, real stopped range and exclusion of later readings, original opening time/hover, bounded tooltip, long-note scrolling, read-only archive/wallet records, reopen after save/reload and account-scope clearing. Offline own-wallet samples and moderator notes only.");mod=null;client.stop();}
  }
 }
}
