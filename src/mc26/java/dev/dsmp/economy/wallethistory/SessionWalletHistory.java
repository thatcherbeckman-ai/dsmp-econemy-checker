package dev.dsmp.economy.wallethistory;

import dev.dsmp.economy.core.Ledger;
import java.util.*;

/** A read-only time slice of the account's retained wallet samples. No derived results. */
public record SessionWalletHistory(long from,long until,List<Ledger.Point> points,boolean openingKnown) {
    public SessionWalletHistory {points=List.copyOf(points);}
    public static SessionWalletHistory of(List<Ledger.Point> readings,long from,long until){
        if(from<0||until<from)throw new IllegalArgumentException("Invalid session time range");
        var sorted=new TreeMap<Long,Long>();for(var p:readings)if(p.time()>=0&&p.time()<=until)sorted.put(p.time(),p.cents());
        var anchor=sorted.floorEntry(from);var selected=new ArrayList<Ledger.Point>();
        if(anchor!=null&&anchor.getKey()<from)selected.add(new Ledger.Point(anchor.getKey(),anchor.getValue()));
        for(var e:sorted.subMap(from,true,until,true).entrySet())selected.add(new Ledger.Point(e.getKey(),e.getValue()));
        return new SessionWalletHistory(from,until,selected,anchor!=null);
    }
    public double position(long time){return Math.clamp((time-from)/(double)Math.max(1,until-from),0,1);}
    public int pixelX(BalanceHover.Plot plot,long time){return plot.left()+(int)Math.round(position(time)*Math.max(0,plot.right()-plot.left()-1));}
    public Optional<BalanceHover.Selection> nearest(BalanceHover.Plot plot,double mx,double my){
        if(!plot.contains(mx,my))return Optional.empty();BalanceHover.Selection selected=null;double distance=Double.POSITIVE_INFINITY;
        for(var point:points){int x=pixelX(plot,point.time());double d=Math.abs(x-mx);if(d<=distance){selected=new BalanceHover.Selection(point,x);distance=d;}}
        return Optional.ofNullable(selected);
    }
    public String coverage(){return points.isEmpty()?"No saved balance readings for this session":points.getLast().time()<from?"Only an earlier opening reading is available":openingKnown?"Saved readings · hover for exact balance and time":"Partial history · no opening balance reading";}
}
