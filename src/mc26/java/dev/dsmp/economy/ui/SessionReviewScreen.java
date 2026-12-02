package dev.dsmp.economy.ui;

import dev.dsmp.economy.EconomyTrackerClient;
import dev.dsmp.economy.core.Money;
import dev.dsmp.economy.moderation.*;
import dev.dsmp.economy.wallethistory.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Reopens one existing session's metadata, notes and retained own-wallet history. */
public final class SessionReviewScreen extends WindowedScreen {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("MMM d, uuuu HH:mm:ss z").withZone(ZoneId.systemDefault());
    private final EconomyTrackerClient mod;private final Screen parent;private final ModeratorService bound;private final String id;
    private SessionWalletHistory history;private BalanceHover.Plot plot;private BalanceHover.Selection hover;private BalanceHover.Box tooltip;
    private long cachedSecond=-1,cachedEnd=-1;private int noteOffset,noteCount,noteRows;
    public SessionReviewScreen(EconomyTrackerClient mod,Screen parent,String id){super(Component.literal("Session review"));this.mod=mod;this.parent=parent;this.id=id;bound=ModeratorSessions.current();}
    private ModeratorLog.Session session(){return bound==null||bound!=ModeratorSessions.current()||!bound.ready()?null:bound.log().sessions().stream().filter(s->s.id().equals(id)).findFirst().orElse(null);}
    public SessionWalletHistory history(){return session()==null?null:history;}
    public BalanceHover.Plot balancePlot(){return plot;}
    public BalanceHover.Selection balanceHover(){return hover;}
    public BalanceHover.Box balanceHoverBox(){return tooltip;}
    public int noteOffset(){return noteOffset;}
    private int graphTop(){return m().top()+58;}
    private int graphHeight(){return Math.clamp(height-graphTop()-126,104,168);}
    private int notesTop(){return graphTop()+graphHeight()+10;}
    private MenuLayout m(){return MenuLayout.of(width,height);}
    @Override protected void initMenu(){var m=m();addRenderableWidget(new SettingsButton(m.cancelX()-28,m.actionY(),m.actionWidth()+28,m.buttonHeight(),"Back to sessions",false,mod.config.menuAccent,this::onClose));}
    private SessionWalletHistory range(ModeratorLog.Session s){long now=System.currentTimeMillis(),end=s.active()?Math.max(s.updatedAt(),now):s.endedAt();if(history==null||cachedSecond!=now/1000||!s.active()&&cachedEnd!=end){history=SessionWalletHistory.of(WalletHistoryService.points(mod.ledger),s.startedAt(),end);cachedSecond=now/1000;cachedEnd=end;}return history;}
    @Override protected void drawMenu(GuiGraphicsExtractor g,int mx,int my,float delta){
        plot=null;hover=null;tooltip=null;var m=m();FestiveUi.background(g,width,height,mod.config);m.header(g,"Saved session review");var s=session();
        if(s==null){history=null;FestiveUi.textFit(g,"This session is unavailable for the current account/server.",m.margin(),m.top()+20,m.contentWidth(),0xFFB7C9DE,.85f,false);m.footer(g,"Return to the session list to choose another entry.");super.drawMenu(g,mx,my,delta);return;}
        var range=range(s);String state=s.state().name().toLowerCase(Locale.ROOT);FestiveUi.textFit(g,s.moderator()+" · "+ModeratorLog.duration(bound.elapsed(s))+" · "+state,m.margin(),m.top()+2,m.contentWidth(),0xFFE5EBF6,.92f,true);
        FestiveUi.textFit(g,"Started "+date(s.startedAt())+" · "+(s.active()?"Running":"Ended "+date(s.endedAt())),m.margin(),m.top()+20,m.contentWidth(),0xFFB8C7DC,.64f,false);
        FestiveUi.textFit(g,"Category: "+s.category(),m.margin(),m.top()+36,m.contentWidth(),0xFFA8DBC9,.72f,false);
        graph(g,range,mx,my);notes(g,s.note());
        m.footer(g,WalletHistoryService.error()!=null?"Balance history file unavailable; showing retained local readings.":"Read-only saved session · balance readings remain in your existing wallet history.");super.drawMenu(g,mx,my,delta);
        if(hover!=null)tooltip(g,mx,my);
    }
    private static String date(long time){return DATE.format(Instant.ofEpochMilli(time));}
    private int y(long value,double low,double high){return plot.bottom()-(int)Math.round((high==low?.5:((double)value-low)/(high-low))*(plot.bottom()-plot.top()));}
    private void graph(GuiGraphicsExtractor g,SessionWalletHistory range,int mx,int my){
        var m=m();int x=m.margin(),top=graphTop(),w=m.contentWidth(),h=graphHeight();FestiveUi.panel(g,x,top,w,h,0x6C8CC7);
        FestiveUi.textFit(g,"YOUR SAVED BALANCE",x+10,top+8,w-20,0xFFD0DEEF,.72f,true);FestiveUi.textFit(g,range.coverage(),x+10,top+23,w-20,0xFF9EB4CE,.62f,false);
        if(range.points().isEmpty())return;
        plot=new BalanceHover.Plot(x+12,top+41,x+w-12,top+h-22);for(int i=0;i<4;i++){int gy=plot.top()+(plot.bottom()-plot.top())*i/3;g.fill(plot.left(),gy,plot.right(),gy+1,0x253F6583);}
        var points=range.points();double low=points.stream().mapToLong(dev.dsmp.economy.core.Ledger.Point::cents).min().orElse(0),high=points.stream().mapToLong(dev.dsmp.economy.core.Ledger.Point::cents).max().orElse(0);int segment=0,first=range.pixelX(plot,points.getFirst().time()),last=range.pixelX(plot,points.getLast().time()),previous=-1;
        if(first==last){int gy=y(points.getLast().cents(),low,high);UiSurfaces.fill(g,last-2,gy-2,5,5,0xFF7AE2C0);}
        else for(int px=first;px<=last;px++){
            double position=(px-plot.left())/(double)Math.max(1,plot.right()-plot.left()-1);while(segment+1<points.size()-1&&range.position(points.get(segment+1).time())<position)segment++;
            var a=points.get(segment);var b=points.get(segment+1);double ax=range.position(a.time()),bx=range.position(b.time()),t=bx==ax?1:Math.clamp((position-ax)/(bx-ax),0,1);
            // Interpolate only the connecting visual; hover retains the exact saved long value.
            int gy=(int)Math.round(y(a.cents(),low,high)+(y(b.cents(),low,high)-y(a.cents(),low,high))*t);g.fill(px,gy,px+1,plot.bottom(),0x2869D7B2);g.fill(px,previous<0?gy:Math.min(previous,gy),px+1,(previous<0?gy:Math.max(previous,gy))+1,0xFF7AE2C0);previous=gy;
        }
        FestiveUi.textFit(g,date(range.from()),plot.left(),top+h-13,w/2-16,0xFF9EB4CE,.52f,false);FestiveUi.textFit(g,date(range.until()),x+w/2,top+h-13,w/2-14,0xFF9EB4CE,.52f,false);
        hover=range.nearest(plot,mx,my).orElse(null);if(hover!=null){int gy=y(hover.point().cents(),low,high);g.fill(hover.x(),plot.top(),hover.x()+1,plot.bottom()+1,0x99C5B6FC);UiSurfaces.fill(g,hover.x()-2,gy-2,5,5,0xFFFFFFFF);}
    }
    private void notes(GuiGraphicsExtractor g,String value){
        var m=m();int top=notesTop(),bottom=height-31;FestiveUi.panel(g,m.margin(),top,m.contentWidth(),bottom-top,0x7471AF);FestiveUi.text(g,"SAVED NOTES",m.margin()+10,top+8,0xFFBDCCDF,.65f,true);
        float scale=.8f*dev.dsmp.economy.design.DesignAccess.scale();var lines=font.split(MenuText.text(value.isBlank()?"No notes saved for this session.":value,false),(int)((m.contentWidth()-30)/scale));noteCount=lines.size();noteRows=Math.max(1,(int)((bottom-top-31)/(12*scale)));noteOffset=Math.clamp(noteOffset,0,Math.max(0,noteCount-noteRows));
        g.enableScissor(m.margin()+6,top+23,width-m.margin()-6,bottom-4);g.pose().pushMatrix();g.pose().translate(m.margin()+10,top+25);g.pose().scale(scale);try{for(int i=0;i<noteRows&&noteOffset+i<noteCount;i++)g.text(font,lines.get(noteOffset+i),0,i*12,0xFFDDE7F7,false);}finally{g.pose().popMatrix();g.disableScissor();}
        if(noteCount>noteRows){int sh=bottom-top-30,thumb=Math.max(10,sh*noteRows/noteCount),sy=top+24+(sh-thumb)*noteOffset/(noteCount-noteRows);UiSurfaces.fill(g,width-m.margin()-6,sy,3,thumb,0xFF94AEDC);}
    }
    private void tooltip(GuiGraphicsExtractor g,int mx,int my){
        String amount=Money.full(hover.point().cents(),false),time=date(hover.point().time()),label=hover.point().time()<history.from()?"Opening reading · before session":"Saved balance reading";
        int wanted=Math.max(MenuText.width(amount,true),Math.max(MenuText.width(time,false),MenuText.width(label,false)))+22;tooltip=BalanceHover.tooltip(mx,my,wanted,56,m().margin(),m().top(),width-m().margin(),height-28);var b=tooltip;
        UiSurfaces.card(g,b.x(),b.y(),b.width(),b.height(),0xFC101827);UiSurfaces.cardOutline(g,b.x(),b.y(),b.width(),b.height(),0xBFAE97EE);
        float scale=dev.dsmp.economy.design.DesignAccess.scale();int room=(int)((b.width()-18)/scale);FestiveUi.textFit(g,amount,b.x()+9,b.y()+8,room,0xFFFFFFFF,.88f,true);FestiveUi.textFit(g,time,b.x()+9,b.y()+25,room,0xFFD3E2F1,.65f,false);FestiveUi.textFit(g,label,b.x()+9,b.y()+40,room,0xFFB9ACC9,.6f,false);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){double lx=isEmbedded()?x:menuWindow().localX(x)-tabOffset(),ly=isEmbedded()?y:menuWindow().localY(y);if(session()==null||dy==0||lx<m().margin()||lx>width-m().margin()||ly<notesTop()||ly>height-31)return false;noteOffset=Math.clamp(noteOffset+(dy<0?2:-2),0,Math.max(0,noteCount-noteRows));return true;}
    @Override public void onClose(){MenuNavigation.open(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
