package dev.dsmp.economy.wallethistory;

import dev.dsmp.economy.core.Ledger;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SessionWalletHistoryTest {
    private static Ledger.Point p(long time,long value){return new Ledger.Point(time,value);}
    @Test void includesSessionBoundariesAndLatestOpeningButNothingAfterEnd(){
        var input=List.of(p(50,1),p(99,2),p(100,3),p(150,4),p(200,5),p(201,6));var view=SessionWalletHistory.of(input,100,200);assertEquals(List.of(p(100,3),p(150,4),p(200,5)),view.points());assertTrue(view.openingKnown());assertEquals(0,view.position(100));assertEquals(1,view.position(200));assertEquals(6,input.size());
        assertEquals(List.of(p(99,2),p(150,4)),SessionWalletHistory.of(List.of(p(50,1),p(99,2),p(150,4),p(201,6)),100,200).points());
    }
    @Test void preservesActualOpeningTimestampAndReportsPartialOrMissingHistory(){
        var opening=SessionWalletHistory.of(List.of(p(20,100),p(150,200)),100,200);assertEquals(20,opening.points().getFirst().time());assertTrue(opening.openingKnown());assertEquals(0,opening.position(20));
        assertTrue(SessionWalletHistory.of(List.of(p(20,100)),100,200).coverage().contains("earlier"));var partial=SessionWalletHistory.of(List.of(p(150,500)),100,200);assertFalse(partial.openingKnown());assertTrue(partial.coverage().contains("Partial"));assertTrue(SessionWalletHistory.of(List.of(p(201,500)),100,200).points().isEmpty());
    }
    @Test void sortsDeduplicatesAndReturnsImmutableRealReadings(){
        var input=new ArrayList<>(List.of(p(170,100),p(110,200),p(170,300),p(-1,900)));var view=SessionWalletHistory.of(input,100,200);assertEquals(List.of(p(110,200),p(170,300)),view.points());input.clear();assertEquals(2,view.points().size());assertThrows(UnsupportedOperationException.class,()->view.points().clear());
    }
    @Test void hoverKeepsExactSavedValueAndOriginalTimeAndLatestTie(){
        var view=SessionWalletHistory.of(List.of(p(50,9_007_199_254_740_993L),p(200,700)),100,200);var plot=new BalanceHover.Plot(10,20,111,80);
        var first=view.nearest(plot,10,30).orElseThrow();assertEquals(50,first.point().time());assertEquals(9_007_199_254_740_993L,first.point().cents());assertEquals(p(200,700),view.nearest(plot,60,30).orElseThrow().point());assertTrue(view.nearest(plot,111,30).isEmpty());assertTrue(view.nearest(plot,10,Double.NaN).isEmpty());
    }
    @Test void zeroDurationSingletonEmptyAndInvalidRangesAreHandled(){
        var same=SessionWalletHistory.of(List.of(p(100,500),p(101,700)),100,100);assertEquals(List.of(p(100,500)),same.points());assertEquals(0,same.position(100));var plot=new BalanceHover.Plot(10,20,111,80);assertEquals(500,same.nearest(plot,80,40).orElseThrow().point().cents());assertTrue(SessionWalletHistory.of(List.of(),100,200).nearest(plot,20,40).isEmpty());assertThrows(IllegalArgumentException.class,()->SessionWalletHistory.of(List.of(),200,100));assertThrows(IllegalArgumentException.class,()->SessionWalletHistory.of(List.of(),-1,100));
    }
    @Test void completedRangeDoesNotExpandWhenNewerWalletReadingsArrive(){
        var earlier=SessionWalletHistory.of(List.of(p(100,100),p(200,200)),100,200);var later=SessionWalletHistory.of(List.of(p(100,100),p(200,200),p(300,900)),100,200);assertEquals(earlier,later);
    }
}
