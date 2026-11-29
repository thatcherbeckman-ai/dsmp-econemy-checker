package dev.dsmp.economy.history;

import dev.dsmp.economy.core.Ledger;
import org.junit.jupiter.api.Test;
import java.math.BigInteger;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PlayerHistoryTest {
    private static void add(Ledger ledger,String name,long cents,long time){ledger.recordBet(new Ledger.Bet(UUID.randomUUID().toString(),name,cents,time));}
    @Test void ranksEveryPlayerByTheirOwnTotalAndKeepsZeroAndStableTies(){
        var l=new Ledger();add(l,"Down",-500,1);add(l,"Zulu",100,2);add(l,"Alex",100,3);add(l,"Even",1,4);add(l,"Even",-1,5);var h=PlayerHistory.from(l.snapshot());
        assertEquals(List.of("Alex","Zulu","Even","Down"),h.rows().stream().map(PlayerHistory.Row::name).toList());assertEquals(List.of(1,2,3,4),h.rows().stream().map(PlayerHistory.Row::rank).toList());assertEquals(2,h.up());assertEquals(1,h.down());assertEquals(-500,h.rows().getLast().net());
    }
    @Test void nameSearchIsCaseInsensitiveSubstringAndPreservesGlobalRank(){
        var l=new Ledger();add(l,"Alex_One",300,1);add(l,"Steve",200,2);add(l,"aLeX_Two",-100,3);var h=PlayerHistory.from(l.snapshot());assertEquals(List.of(1,3),h.find("  aLEX_ ").stream().map(PlayerHistory.Row::rank).toList());assertTrue(h.find("nobody").isEmpty());assertEquals(3,h.find(null).size());assertEquals("aLeX_Two",h.player("alex_two").orElseThrow().name());
    }
    @Test void historyKeepsRecordOrderEvenWithEqualOrRolledBackTimes(){
        var l=new Ledger();add(l,"Alex",100,200);add(l,"alex",-40,200);add(l,"ALEX",20,100);var h=PlayerHistory.from(l.snapshot());var c=h.chart(h.rows().getFirst());assertEquals(List.of(BigInteger.ZERO,BigInteger.valueOf(100),BigInteger.valueOf(60),BigInteger.valueOf(80)),c.points().stream().map(PlayerHistory.Point::cents).toList());assertEquals(List.of(20L,-40L,100L),c.entries().stream().map(Ledger.Bet::playerDelta).toList());assertEquals(80,c.net());assertEquals(3,h.rows().getFirst().retainedEntries());
    }
    @Test void playerResetIsRespectedWithoutChangingSavedTotalsOrHistory(){
        var l=new Ledger();add(l,"Alex",100,100);l.resetPlayerNet("Alex");var before=l.snapshot();var h=PlayerHistory.from(before);assertEquals(1,h.rows().size());assertEquals(0,h.rows().getFirst().net());assertEquals(BigInteger.valueOf(-100),h.chart(h.rows().getFirst()).opening());assertEquals(BigInteger.ZERO,h.chart(h.rows().getFirst()).points().getLast().cents());assertEquals(before,l.snapshot());
        add(l,"Alex",-25,200);var changed=PlayerHistory.from(l.snapshot());assertEquals(-25,changed.player("alex").orElseThrow().net());
    }
    @Test void missingOldDetailsDoNotRemovePlayersOrInventGraphs(){
        var l=new Ledger();add(l,"OldPlayer",500,1);for(int i=0;i<501;i++)add(l,"Active",1,i+2);var h=PlayerHistory.from(l.snapshot());var old=h.player("oldplayer").orElseThrow();assertEquals(500,old.net());assertEquals(0,old.retainedEntries());assertTrue(h.chart(old).points().isEmpty());assertEquals(BigInteger.valueOf(500),h.chart(old).opening());var active=h.chart(h.player("active").orElseThrow());assertEquals(500,active.entries().size());assertEquals(BigInteger.ONE,active.opening());assertEquals(BigInteger.valueOf(501),active.points().getLast().cents());
    }
    @Test void wideOpeningCarryDoesNotOverflowLongArithmetic(){
        var l=new Ledger();add(l,"Alex",Long.MAX_VALUE-10,1);for(int i=0;i<499;i++)add(l,"Other",-1,i+2);add(l,"Alex",-100,501);var h=PlayerHistory.from(l.snapshot());var c=h.chart(h.player("alex").orElseThrow());assertEquals(BigInteger.valueOf(Long.MAX_VALUE-10),c.opening());assertEquals(BigInteger.valueOf(Long.MAX_VALUE-110),c.points().getLast().cents());
        var s=l.snapshot();var unusual=new Ledger.Snapshot(s.version(),List.of(new Ledger.PlayerNet("Alex",Long.MAX_VALUE)),List.of(new Ledger.Bet("retained","Alex",-100,1)),s.profitPoints(),s.balances(),s.seenIds(),s.moneyIn(),s.moneyOut(),s.rakebackNets(),s.balanceBaseline(),s.paymentBets(),null,s.graphProfitBaseline(),s.profitMoneyInBaseline(),s.profitMoneyOutBaseline());var wide=PlayerHistory.from(unusual);assertEquals(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.valueOf(100)),wide.chart(wide.rows().getFirst()).opening());
    }
    @Test void scrollingClampsAtBothEndsAndHandlesTinyOrNonFiniteInput(){assertEquals(3,PlayerHistory.scroll(0,-1,100,10));assertEquals(90,PlayerHistory.scroll(89,-1,100,10));assertEquals(0,PlayerHistory.scroll(1,1,100,10));assertEquals(0,PlayerHistory.scroll(0,-1,2,10));assertEquals(5,PlayerHistory.scroll(5,Double.NaN,100,10));assertEquals(0,PlayerHistory.clamp(-50,100,10));assertEquals(90,PlayerHistory.clamp(Integer.MAX_VALUE,100,10));}
    @Test void emptyAndSingleEntryHistoriesAreImmutableAndReadOnly(){
        assertTrue(PlayerHistory.from(new Ledger().snapshot()).rows().isEmpty());var l=new Ledger();add(l,"Alex",-100,1);var saved=l.snapshot();var h=PlayerHistory.from(saved);var c=h.chart(h.rows().getFirst());assertThrows(UnsupportedOperationException.class,()->h.rows().clear());assertThrows(UnsupportedOperationException.class,()->c.points().clear());assertThrows(UnsupportedOperationException.class,()->c.entries().clear());assertEquals(saved,l.snapshot());
    }
}
