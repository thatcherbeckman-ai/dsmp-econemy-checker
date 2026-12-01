package dev.dsmp.economy.wallethistory;

import dev.dsmp.economy.core.Ledger;
import java.util.Optional;

/** Read-only chart hit testing. Tooltips always select an actual saved reading. */
public final class BalanceHover {
    private BalanceHover(){}
    public record Plot(int left,int top,int right,int bottom) {
        public boolean contains(double x,double y){return Double.isFinite(x)&&Double.isFinite(y)&&right>left&&bottom>=top&&x>=left&&x<right&&y>=top&&y<=bottom;}
        public int x(BalanceWindow window,long time){return left+(int)Math.round(window.position(time)*Math.max(0,right-left-1));}
    }
    public record Selection(Ledger.Point point,int x){}
    public record Box(int x,int y,int width,int height){}
    public static Optional<Selection> nearest(BalanceWindow window,Plot plot,double mouseX,double mouseY){
        if(!plot.contains(mouseX,mouseY))return Optional.empty();
        Selection best=null;double distance=Double.POSITIVE_INFINITY;
        for(var point:window.points()){
            int x=plot.x(window,point.time());double next=Math.abs(x-mouseX);
            // Latest saved reading wins when several readings share a pixel or are equally near.
            if(next<distance||next==distance&&(best==null||point.time()>=best.point().time())){best=new Selection(point,x);distance=next;}
        }
        return Optional.ofNullable(best);
    }
    public static Box tooltip(int mouseX,int mouseY,int requestedWidth,int requestedHeight,int left,int top,int right,int bottom){
        int width=Math.clamp(requestedWidth,0,Math.max(0,right-left)),height=Math.clamp(requestedHeight,0,Math.max(0,bottom-top));
        int x=mouseX+12,y=mouseY-height-10;
        if(x+width>right)x=mouseX-width-12;
        if(y<top)y=mouseY+12;
        return new Box(Math.clamp(x,left,Math.max(left,right-width)),Math.clamp(y,top,Math.max(top,bottom-height)),width,height);
    }
}
