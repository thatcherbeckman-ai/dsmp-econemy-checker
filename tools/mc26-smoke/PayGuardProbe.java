package dev.dsmp.economy.probe;
import dev.dsmp.economy.*;
import dev.dsmp.economy.ui.*;
import dev.dsmp.economy.payguard.*;
import dev.dsmp.economy.design.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Offline UI, event-hook and one-shot release checks. Test transport never reaches a server. */
public final class PayGuardProbe implements ClientModInitializer {
 private EconomyTrackerClient mod;private int ticks,step,checks,sends;private long deadline;private String ledger;private PaymentGate gate=new PaymentGate();private Object context=new Object();private final AtomicLong clock=new AtomicLong();private PayConfirmationScreen screen;private PaymentGate.Pending pending;
 private Path game(){return Path.of(System.getProperty("user.dir"));}
 private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 private void open(Minecraft client){clock.set(0);pending=gate.begin(PayRequest.parse("pay SamplePlayer 1B").orElseThrow(),context,0);var captured=pending;screen=new PayConfirmationScreen(captured,clock::get,()->gate.current(captured,context),()->{check(gate.send(captured,context,clock.get(),command->{check(command.equals("pay SamplePlayer 1B"),"Approved command changed");check(gate.consumeRelease(command,context),"Exact one-shot release unavailable");check(!gate.consumeRelease(command,context),"Release usable twice");sends++;}),"UI submitted before timer or with stale context");client.gui.setScreen(null);},()->gate.cancel(captured));client.gui.setScreen(screen);}
 private Button button(String prefix){return screen.children().stream().filter(e->e instanceof Button b&&b.getMessage().getString().startsWith(prefix)).map(e->(Button)e).findFirst().orElseThrow();}
 private void click(String prefix){var b=button(prefix);var event=new MouseButtonEvent(b.getX()+b.getWidth()/2d,b.getY()+b.getHeight()/2d,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(event,false);screen.mouseReleased(event);}
 private void inspect(){check(screen.getTitle().getString().contains("$20,000,000")&&screen.getTitle().getString().contains("$1,020,000,000"),"Tax/total missing from payment review");for(var child:screen.children())if(child instanceof AbstractWidget w){check(w.getX()>=0&&w.getY()>=0&&w.getRight()<=screen.width&&w.getBottom()<=screen.height,"Payment controls offscreen");}check(screen.getFocused()==button("CANCEL"),"Confirm received default focus");checks++;}
 public void onInitializeClient(){
  ScreenEvents.AFTER_INIT.register((client,s,w,h)->{if(s instanceof PayConfirmationScreen)ScreenEvents.afterExtract(s).register((page,g,mx,my,delta)->g.text(client.font,"OFFLINE PAYMENT GUARD TEST - NO PAYMENT SENT",8,client.getWindow().getGuiScaledHeight()-10,0xFFFFFFFF));});
  ClientLifecycleEvents.CLIENT_STARTED.register(client->{mod=new EconomyTrackerClient();DesignManager.initialize(mod);ledger=DesignLook.JSON.toJson(mod.ledger.snapshot());open(client);deadline=System.currentTimeMillis()+150000;});
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(mod==null||++ticks%15!=0||client.gui.overlay()!=null)return;try{if(System.currentTimeMillis()>deadline)throw new AssertionError("Pay guard timeout at "+step);run(client);}catch(Throwable ex){ex.printStackTrace();try{Files.writeString(game().resolve("probe-result.txt"),"FAIL "+ex);}catch(Exception ignored){}mod=null;client.stop();}});
 }
 private void run(Minecraft client)throws Exception{
  switch(step){
   case 0->{if(client.gui.screen()!=screen){open(client);return;}var original=DesignAccess.current();for(int scale:new int[]{100,115,130}){var access=new AccessOptions();access.textScale=scale;DesignAccess.install(access);for(int[] size:new int[][]{{320,240},{480,360},{960,700},{1280,720}}){screen.init(size[0],size[1]);inspect();check(!button("CONFIRM").active,"Confirm unlocked early");click("CONFIRM");check(sends==0,"Early pointer sent payment");button("CONFIRM").onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(sends==0,"Direct button event bypassed lock");}}DesignAccess.install(original);screen.init(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());check(ClientSendMessageEvents.ALLOW_COMMAND.invoker().allowSendCommandMessage("pay SamplePlayer 999M"),"Below-threshold command blocked");check(ClientSendMessageEvents.ALLOW_COMMAND.invoker().allowSendCommandMessage("bal"),"Unrelated command blocked");check(!ClientSendMessageEvents.ALLOW_COMMAND.invoker().allowSendCommandMessage("pay SamplePlayer 1B"),"Real registered event failed to block exact 1B payment without a valid connection");check(!ClientSendMessageEvents.ALLOW_COMMAND.invoker().allowSendCommandMessage("pay SamplePlayer all"),"Ambiguous amount was allowed");step++;}
   case 1->{Screenshot.grab(client,false);clock.set(2_999_999_999L);screen.tick();check(!button("CONFIRM").active,"Three-second boundary unlocked early");click("CONFIRM");check(sends==0,"Early boundary sent payment");screen.init(screen.width,screen.height);check(!button("CONFIRM").active,"Resize bypassed timer");clock.set(3_000_000_000L);screen.tick();check(button("CONFIRM").active&&sends==0,"Expiry automatically sent or failed to unlock");step++;}
   case 2->{Screenshot.grab(client,false);var old=screen;click("CONFIRM");check(sends==1&&gate.pending()==null,"Explicit confirm did not send exactly once");old.children().stream().filter(e->e instanceof Button b&&b.getMessage().getString().startsWith("CONFIRM")).map(e->(Button)e).findFirst().orElseThrow().onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));check(sends==1,"Double click sent twice");open(client);click("CANCEL");check(gate.pending()==null&&sends==1&&client.gui.screen()!=screen,"Cancel did not discard");open(client);screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE,0,0));check(gate.pending()==null&&sends==1&&client.gui.screen()!=screen,"Esc sent payment or kept request");open(client);client.gui.setScreen(new DashboardScreen(mod));check(gate.pending()==null&&sends==1,"Replacing screen did not cancel");open(client);context=new Object();screen.tick();check(gate.pending()==null&&sends==1&&client.gui.screen()!=screen,"Connection change did not cancel");check(ledger.equals(DesignLook.JSON.toJson(mod.ledger.snapshot())),"Confirmation changed the local ledger");Files.writeString(game().resolve("probe-result.txt"),"PASS "+checks+" payment-modal layouts at four sizes and three text scales; real Fabric command-hook rejection and inclusive 1B boundary and below-threshold pass-through, real pointer lock/confirmation, direct-event early guard, exact three-second boundary, resize preservation, no timer auto-send, one-shot fake transport, repeat click, Cancel/Esc/replacement/context cancellation and unchanged ledger. No real server payment was made.");mod=null;client.stop();}
  }
 }
}
