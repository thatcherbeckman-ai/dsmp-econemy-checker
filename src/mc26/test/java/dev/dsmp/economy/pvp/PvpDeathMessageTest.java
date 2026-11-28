package dev.dsmp.economy.pvp;

import org.junit.jupiter.api.Test;
import net.minecraft.network.chat.Component;
import static org.junit.jupiter.api.Assertions.*;

class PvpDeathMessageTest {
    @Test void structuredMeleeDeathCapturesWinnerAndVictim(){
        var result=PvpDeathMessage.read(Component.translatable("death.attack.player",Component.literal("Steve"),Component.literal("Alex"))).orElseThrow();assertEquals("Alex",result.winner());assertEquals("Steve",result.loser());assertTrue(PvpDeathMessage.read(Component.translatable("death.attack.player.item",Component.literal("Steve"),Component.literal("Alex"),Component.literal("Sword"))).isPresent());
    }
    @Test void paymentsChatGuessesMobsAndInvalidParticipantsAreNotFights(){
        for(String text:new String[]{"Alex paid you $ 100","You paid Steve $ 200","Steve was slain by Alex","<Alex> Steve was slain by Alex"})assertTrue(PvpDeathMessage.read(Component.literal(text)).isEmpty());
        for(String key:new String[]{"death.attack.mob","death.attack.arrow","death.fell.accident.generic","chat.type.text"})assertTrue(PvpDeathMessage.read(Component.translatable(key,Component.literal("Steve"),Component.literal("Alex"))).isEmpty());
        assertTrue(PvpDeathMessage.read(Component.translatable("death.attack.player",Component.literal("Steve"),Component.literal("Steve"))).isEmpty());assertTrue(PvpDeathMessage.read(Component.translatable("death.attack.player",Component.literal("Steve"),Component.literal("Custom Mob"))).isEmpty());
    }
}
