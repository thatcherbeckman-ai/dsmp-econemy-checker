package dev.dsmp.economy.pvp;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import java.util.Optional;

/** Accept only structured vanilla melee player-kill notices; text/payments are never fight evidence. */
public final class PvpDeathMessage {
    public record Result(String winner,String loser){}
    private PvpDeathMessage(){}
    public static Optional<Result> read(Component message){
        if(message.getContents() instanceof TranslatableContents t&&(t.getKey().equals("death.attack.player")||t.getKey().equals("death.attack.player.item"))){var args=t.getArgs();if(args.length>=2&&args[0] instanceof Component victim&&args[1] instanceof Component killer){String winner=killer.getString(),loser=victim.getString();if(winner.matches("[A-Za-z0-9_]{1,16}")&&loser.matches("[A-Za-z0-9_]{1,16}")&&!winner.equalsIgnoreCase(loser))return Optional.of(new Result(winner,loser));}}
        return Optional.empty();
    }
}
