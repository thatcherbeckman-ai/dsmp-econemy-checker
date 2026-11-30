package dev.dsmp.economy.moderation;

import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;

/** Independent moderator-tool lifecycle. No message listeners or payment hooks. */
public final class ModeratorSessions {
    private static ModeratorService current;private static boolean initialized;
    private ModeratorSessions(){}
    public static ModeratorService current(){return current;}
    public static void initialize(){if(initialized)return;initialized=true;
        ClientPlayConnectionEvents.JOIN.register((handler,sender,client)->{var server=client.getCurrentServer();open(FabricLoader.getInstance().getConfigDir().resolve("economy-tracker/moderator-log"),server==null?null:server.ip.toLowerCase(Locale.ROOT)+"|"+client.getUser().getProfileId());});
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->close());ClientLifecycleEvents.CLIENT_STOPPING.register(client->close());ClientTickEvents.END_CLIENT_TICK.register(client->{if(current!=null)current.tick();});
    }
    public static void open(Path folder,String scope){close();if(scope!=null)current=new ModeratorService(folder,scope);}
    public static void close(){if(current!=null)current.close();current=null;}
}
