package dev.dsmp.economy.wallethistory;

import dev.dsmp.economy.core.Ledger;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class BalanceHoverTest {
    private static final long NOW=400L*86_400_000;
    private static final BalanceHover.Plot PLOT=new BalanceHover.Plot(10,20,111,80);
    private BalanceWindow window(Ledger.Point... points){return BalanceWindow.of(List.of(points),1,NOW);}
    @Test void snapsToRealReadingAndKeepsExactLongAmount(){
        var a=new Ledger.Point(NOW-86_400_000,12345);var b=new Ledger.Point(NOW,9_007_199_254_740_993L);
        var w=window(a,b);
        assertEquals(a,BalanceHover.nearest(w,PLOT,35,40).orElseThrow().point());
        assertEquals(b,BalanceHover.nearest(w,PLOT,85,40).orElseThrow().point());
        assertEquals(110,BalanceHover.nearest(w,PLOT,85,40).orElseThrow().x());
    }
    @Test void latestReadingWinsDistanceAndPixelTies(){
        var a=new Ledger.Point(NOW-86_400_000,100);var b=new Ledger.Point(NOW,200);
        assertEquals(b,BalanceHover.nearest(window(a,b),PLOT,60,40).orElseThrow().point());
        var c=new Ledger.Point(NOW-1,300);
        assertEquals(b,BalanceHover.nearest(window(c,b),PLOT,110,40).orElseThrow().point());
    }
    @Test void emptyAndOutsidePlotNeverShowStaleReadings(){
        var w=window(new Ledger.Point(NOW,100));
        for(double[] xy:new double[][]{{9,40},{111,40},{50,19},{50,81},{Double.NaN,40},{50,Double.POSITIVE_INFINITY}})
            assertTrue(BalanceHover.nearest(w,PLOT,xy[0],xy[1]).isEmpty());
        assertTrue(BalanceHover.nearest(window(),PLOT,50,40).isEmpty());
        assertTrue(BalanceHover.nearest(w,new BalanceHover.Plot(10,20,10,80),10,40).isEmpty());
    }
    @Test void allRangesPreserveActualOpeningTimestamp(){
        for(int days:BalanceWindow.DAYS){
            long start=NOW-days*86_400_000L;var anchor=new Ledger.Point(start-50_000,700);
            var w=BalanceWindow.of(List.of(anchor,new Ledger.Point(NOW,900)),days,NOW);
            var selected=BalanceHover.nearest(w,PLOT,10,40).orElseThrow();
            assertEquals(anchor,selected.point());assertEquals(10,selected.x());assertTrue(selected.point().time()<w.from());
        }
    }
    @Test void singletonAndFlatReadingsRemainInspectable(){
        var point=new Ledger.Point(NOW-300,0);
        assertEquals(point,BalanceHover.nearest(window(point),PLOT,10,20).orElseThrow().point());
        assertEquals(point,BalanceHover.nearest(window(new Ledger.Point(NOW-86_400_000,0),point),PLOT,110,80).orElseThrow().point());
    }
    @Test void tooltipStaysWithinBodyAtEveryEdge(){
        for(int[] bounds:new int[][]{{160,70,630,330},{200,80,950,490},{220,60,300,100}})
            for(int x:new int[]{bounds[0],bounds[2],(bounds[0]+bounds[2])/2})
                for(int y:new int[]{bounds[1],bounds[3],(bounds[1]+bounds[3])/2}){
                    var box=BalanceHover.tooltip(x,y,240,56,bounds[0],bounds[1],bounds[2],bounds[3]);
                    assertTrue(box.x()>=bounds[0]&&box.y()>=bounds[1]);
                    assertTrue(box.x()+box.width()<=bounds[2]&&box.y()+box.height()<=bounds[3]);
                }
    }
}
