package dev.dsmp.economy.lyrics;

public final class LyricsPlacement {
    private LyricsPlacement(){}
    public record Bounds(int x,int y,int width,int height,float scale){public boolean contains(double x,double y){return x>=this.x&&y>=this.y&&x<this.x+width&&y<this.y+height;}}
    public static Bounds bounds(LyricsOptions o,int width,int height){
        float s=Math.min(o.scale()/100f,Math.min(Math.max(1,width-12)/(float)o.width(),Math.max(1,height-12)/(float)o.height()));
        int w=Math.min(width,(int)Math.ceil(o.width()*s)),h=Math.min(height,(int)Math.ceil(o.height()*s)),dx=width-w,dy=height-h,col=o.position()%3,row=o.position()/3;
        int x=o.freePosition()?(int)Math.round(o.x()*dx):col==0?6:col==1?dx/2:dx-6,y=o.freePosition()?(int)Math.round(o.y()*dy):row==0?6:row==1?dy/2:dy-6;
        return new Bounds(Math.clamp(x,0,dx),Math.clamp(y,0,dy),w,h,s);
    }
    public static LyricsOptions atPixels(LyricsOptions o,double x,double y,int width,int height){var b=bounds(o,width,height);int dx=width-b.width(),dy=height-b.height();return o.at(dx==0?0:x/dx,dy==0?0:y/dy);}
}
