package dev.dsmp.economy.probe;

import dev.dsmp.economy.*;
import dev.dsmp.economy.ui.*;
import dev.dsmp.economy.design.*;
import dev.dsmp.economy.wallethistory.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;

/** Offline own-wallet hover checks through actual native rendering and viewport coordinates. */
public final class BalanceHoverProbe implements ClientModInitializer {
 private EconomyTrackerClient mod;private DashboardScreen host;private AccessOptions access;private int ticks,step,index,checks,frames,lastFrame=-1;private long deadline;private String ledger;private double targetX,targetY;private int lastMouseX,lastMouseY;
 private static final int[][] SIZES={{320,240},{480,360},{960,700},{1280,720}};
 private Path game(){return Path.of(System.getProperty("user.dir"));}
 private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 private void click(String label){var b=host.children().stream().filter(e->e instanceof Button v&&v.getMessage().getString().equals(label)).map(e->(Button)e).findFirst().orElseThrow();var w=host.menuWindow();var event=new MouseButtonEvent(w.screenX(b.getX()+b.getWidth()/2d),w.screenY(b.getY()+b.getHeight()/2d),new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(host.mouseClicked(event,false),"Missed "+label);host.mouseReleased(event);}
 private void move(Minecraft client,double localX,double localY)throws Exception{
  var w=host.menuWindow();double sx=w.screenX(localX),sy=w.screenY(localY);var window=client.getWindow();
  var x=MouseHandler.class.getDeclaredField("xpos");var y=MouseHandler.class.getDeclaredField("ypos");x.setAccessible(true);y.setAccessible(true);
  x.setDouble(client.mouseHandler,sx*window.getScreenWidth()/window.getGuiScaledWidth());y.setDouble(client.mouseHandler,sy*window.getScreenHeight()/window.getGuiScaledHeight());
 }
 private void baseline(){ledger=DesignLook.JSON.toJson(mod.ledger.snapshot());}
 private void unchanged(){check(ledger.equals(DesignLook.JSON.toJson(mod.ledger.snapshot())),"Hover changed wallet data");}
 private void newHost(Minecraft client){host=new DashboardScreen(mod);client.gui.setScreen(host);baseline();}
 private void inspect(){var p=host.balancePlot();check(p!=null,"No graph at layout "+index);check(host.balanceHover()!=null&&host.balanceHoverBox()!=null,"Hover missing at layout "+index+" native mouse "+lastMouseX+","+lastMouseY+" plot "+p+" window "+host.menuWindow()+" handler "+Minecraft.getInstance().mouseHandler.xpos()+","+Minecraft.getInstance().mouseHandler.ypos());var w=host.menuWindow();double mx=(int)w.localX((int)w.screenX(targetX)),my=(int)w.localY((int)w.screenY(targetY));var period=BalanceWindow.of(WalletHistoryService.points(mod.ledger),host.balanceDays(),System.currentTimeMillis());var expected=BalanceHover.nearest(period,p,mx,my).orElseThrow();check(expected.equals(host.balanceHover()),"Wrong saved balance/time at layout "+index);var b=host.balanceHoverBox();var d=MenuLayout.Dashboard.of(host.width,host.height);check(b.x()>=d.left()&&b.y()>=d.bodyTop()&&b.x()+b.width()<=host.width-8&&b.y()+b.height()<=host.height-29,"Tooltip clipped at layout "+index);unchanged();checks++;}
 public void onInitializeClient(){
  ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{if(screen instanceof DashboardScreen)ScreenEvents.afterExtract(screen).register((s,g,mx,my,delta)->{frames++;lastMouseX=mx;lastMouseY=my;g.text(client.font,"OFFLINE BALANCE HOVER TEST - SAMPLE WALLET",8,client.getWindow().getGuiScaledHeight()-10,0xFFFFFFFF);});});
  ClientLifecycleEvents.CLIENT_STARTED.register(client->{try{mod=new EconomyTrackerClient();DesignManager.initialize(mod);WalletHistoryService.close();access=DesignAccess.current();var options=new AccessOptions();options.reducedMotion=true;DesignAccess.install(options);long now=System.currentTimeMillis(),day=86_400_000L;long[] ages={366*day,300*day,20*day,3*day,18*3_600_000L,9*3_600_000L,120_000};for(int i=0;i<ages.length;i++)mod.ledger.recordBalance(100_000_000_000L+i*7_654_321_123L,now-ages[i]);newHost(client);deadline=System.currentTimeMillis()+180000;}catch(Exception ex){throw new RuntimeException(ex);}});
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(mod==null||++ticks%4!=0||client.gui.overlay()!=null||frames==lastFrame)return;lastFrame=frames;try{if(System.currentTimeMillis()>deadline)throw new AssertionError("Hover timeout at "+step+"/"+index);run(client);}catch(Throwable ex){ex.printStackTrace();try{Files.writeString(game().resolve("probe-result.txt"),"FAIL "+ex);}catch(Exception ignored){}mod=null;client.stop();}});
 }
 private void run(Minecraft client)throws Exception{
  switch(step){
   case 0->{if(client.gui.screen()!=host){client.gui.setScreen(host);return;}if(index==48){host.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());click("1D");move(client,0,0);step=4;return;}var options=new AccessOptions();options.reducedMotion=true;options.textScale=new int[]{100,115,130}[index/16];DesignAccess.install(options);int[] size=SIZES[index/4%4];host.init(size[0],size[1]);click(BalanceWindow.DAYS.get(index%4)+"D");move(client,0,0);step=1;}
   case 1->{check(host.balanceHover()==null,"Hover persisted outside graph");var p=host.balancePlot();check(p!=null,"Graph absent at "+index);targetX=p.left()+(p.right()-p.left())*.25;targetY=(p.top()+p.bottom())/2d;move(client,targetX,targetY);step=2;}
   case 2->{inspect();var p=host.balancePlot();targetX=p.right()-3;targetY=(p.top()+p.bottom())/2d;move(client,targetX,targetY);step=3;}
   case 3->{inspect();index++;step=0;}
   case 4->{var p=host.balancePlot();targetX=p.left()+(p.right()-p.left())*.55;targetY=(p.top()+p.bottom())/2d;move(client,targetX,targetY);step=5;}
   case 5->{inspect();Screenshot.grab(client,false);click("7D");move(client,0,0);step=6;}
   case 6->{var p=host.balancePlot();targetX=p.left()+2;targetY=(p.top()+p.bottom())/2d;move(client,targetX,targetY);step=7;}
   case 7->{inspect();check(host.balanceHover().point().time()<System.currentTimeMillis()-7*86_400_000L,"Opening timestamp replaced");Screenshot.grab(client,false);click("HUD modules");step=8;}
   case 8->{check(host.balanceHover()==null&&host.balanceHoverBox()==null&&host.balancePlot()==null,"Stale hover after navigation");unchanged();mod=new EconomyTrackerClient();mod.ledger.recordBalance(12345,System.currentTimeMillis()-60_000);newHost(client);move(client,0,0);step=9;}
   case 9->{var p=host.balancePlot();targetX=(p.left()+p.right())/2d;targetY=(p.top()+p.bottom())/2d;move(client,targetX,targetY);step=10;}
   case 10->{inspect();check(host.balanceHover().point().cents()==12345,"Singleton amount wrong");mod=new EconomyTrackerClient();newHost(client);step=11;}
   case 11->{check(host.balancePlot()==null&&host.balanceHover()==null&&host.balanceHoverBox()==null,"Empty chart shows hover");unchanged();DesignAccess.install(access);Files.writeString(game().resolve("probe-result.txt"),"PASS "+checks+" own-wallet hover checks across all four ranges, four viewport sizes and three text scales, actual scaled native mouse routing, exact saved balances/timestamps, body-bounded tooltips, opening timestamps, singleton/empty charts, cleared hover after navigation and unchanged wallet records. Offline synthetic own-wallet readings only.");mod=null;client.stop();}
  }
 }
}
