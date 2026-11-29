package dev.dsmp.economy.payguard;

import dev.dsmp.economy.ui.PayConfirmationScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Cancels a large /pay before transmission; only a delayed explicit confirmation can release it. */
public final class PayGuard {
    private static final PaymentGate GATE=new PaymentGate();private static boolean installed;private static Context context;
    private record Context(ClientPacketListener connection,Object level,UUID account){}
    private PayGuard(){}
    private static Context context(){var client=Minecraft.getInstance();var connection=client.getConnection();if(connection==null||client.level==null){context=null;return null;}var account=client.getUser().getProfileId();if(context==null||context.connection!=connection||context.level!=client.level||!context.account.equals(account))context=new Context(connection,client.level,account);return context;}
    public static void initialize(){if(installed)return;installed=true;ClientSendMessageEvents.ALLOW_COMMAND.register(PayGuard::allow);ClientTickEvents.END_CLIENT_TICK.register(PayGuard::tick);ClientPlayConnectionEvents.DISCONNECT.register((h,c)->clear());ClientLifecycleEvents.CLIENT_STOPPING.register(c->clear());}
    private static boolean allow(String command){
        var binding=context();if(GATE.consumeRelease(command,binding))return true;
        try{var request=PayRequest.parse(command);if(request.isEmpty()||!request.get().requiresConfirmation())return true;if(binding==null){notice("Payment cancelled: no active server connection.");return false;}GATE.begin(request.get(),binding,System.nanoTime());return false;}
        catch(IllegalArgumentException ex){notice(ex.getMessage());return false;}
    }
    private static void tick(Minecraft client){var pending=GATE.pending();if(pending==null)return;if(!GATE.current(pending,context())){GATE.cancel(pending);if(client.gui.screen() instanceof PayConfirmationScreen)client.gui.setScreen(null);return;}
        if(!(client.gui.screen() instanceof PayConfirmationScreen screen&&screen.pending()==pending)){var shown=GATE.startReview(pending,System.nanoTime());client.gui.setScreen(new PayConfirmationScreen(shown,System::nanoTime,()->GATE.current(shown,context()),()->confirm(shown),()->GATE.cancel(shown)));}
    }
    private static void confirm(PaymentGate.Pending candidate){var client=Minecraft.getInstance();if(!(client.gui.screen() instanceof PayConfirmationScreen screen)||screen.pending()!=candidate)return;var binding=context();if(!GATE.current(candidate,binding)){GATE.cancel(candidate);client.gui.setScreen(null);return;}
        try{GATE.send(candidate,binding,System.nanoTime(),command->{client.gui.setScreen(null);binding.connection.sendCommand(command);});}catch(RuntimeException ex){notice("Payment could not be submitted. Check the server response before trying again.");}
    }
    private static void notice(String message){Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal("[Economy Tracker] "+message));}
    private static void clear(){GATE.clear();context=null;}
}
