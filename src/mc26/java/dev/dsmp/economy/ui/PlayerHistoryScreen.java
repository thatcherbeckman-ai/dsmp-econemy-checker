package dev.dsmp.economy.ui;

import dev.dsmp.economy.EconomyTrackerClient;
import dev.dsmp.economy.core.*;
import dev.dsmp.economy.history.PlayerHistory;
import dev.dsmp.economy.privacy.TrackingControls;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.math.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Searchable ranked in-game player totals and retained individual histories. Never edits the ledger. */
public final class PlayerHistoryScreen extends WindowedScreen {
    private final EconomyTrackerClient mod;private final Screen parent;
    private Ledger.Snapshot snapshot;private PlayerHistory history;private List<PlayerHistory.Row> matches=List.of();
    private final List<PlayerHistoryRow> buttons=new ArrayList<>();private SettingsButton previous,next;private EditBox search;
    private String query="",selected;private int offset,entryOffset,ticks;private boolean entries,hidden;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("MMM d HH:mm:ss").withZone(ZoneId.systemDefault());
    public PlayerHistoryScreen(EconomyTrackerClient mod,Screen parent){super(Component.literal("Players"));this.mod=mod;this.parent=parent;refresh();}
    private boolean blocked(){return TrackingControls.current().playerResultsHidden;}
    private void refresh(){hidden=blocked();snapshot=hidden?null:mod.ledger.snapshot();history=PlayerHistory.from(hidden?new Ledger().snapshot():snapshot);matches=history.find(query);if(selected!=null&&history.player(selected).isEmpty())selected=null;}
    public int firstVisibleRank(){return matches.isEmpty()?0:matches.get(offset).rank();}
    public int matchingPlayers(){return matches.size();}
    public String selectedPlayer(){return selected;}
    private MenuLayout m(){return MenuLayout.of(width,height);}
    private int tableTop(){return m().row(2);}
    private int visibleRows(){return Math.max(1,(height-58-tableTop()-22)/22);}
    private PlayerHistory.Row row(){return selected==null?null:history.player(selected).orElse(null);}
    private PlayerHistory.Chart chart(){return history.chart(row());}
    private int size(){return selected==null?matches.size():chart().entries().size();}
    private void button(int x,int y,int w,int h,String text,boolean selected,Runnable action){addRenderableWidget(new SettingsButton(x,y,w,h,text,selected,mod.config.menuAccent,action));}
    @Override protected void initMenu(){
        refresh();buttons.clear();previous=next=null;search=null;var m=m();
        button(m.doneX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Done",true,this::onClose);button(m.cancelX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Cancel",false,this::onClose);
        if(hidden)return;
        if(selected==null){
            search=new SettingsEditBox(font,m.margin(),m.row(0),m.contentWidth()-80,m.buttonHeight(),Component.literal("Search players"));search.setMaxLength(32);search.setValue(query);search.setHint(Component.literal("Search players by name"));search.setResponder(value->{query=value;matches=history.find(query);offset=0;updateRows();});addRenderableWidget(search);
            button(width-m.margin()-74,m.row(0),74,m.buttonHeight(),"Clear",false,()->{search.setValue("");setFocused(search);search.setFocused(true);});
            for(int i=0;i<visibleRows();i++){var b=new PlayerHistoryRow(m.margin()+4,tableTop()+22+i*22,m.contentWidth()-14,22,this::select);buttons.add(b);addRenderableWidget(b);}
        }else{
            button(m.x(0,3),m.row(0),m.cellWidth(0,3),m.buttonHeight(),"All players",false,()->{selected=null;rebuildWidgets();});
            button(m.x(1,3),m.row(0),m.cellWidth(1,3),m.buttonHeight(),"Chart",!entries,()->{entries=false;rebuildWidgets();});
            button(m.x(2,3),m.row(0),m.cellWidth(2,3),m.buttonHeight(),"Saved results",entries,()->{entries=true;rebuildWidgets();});
        }
        if(selected==null||entries){previous=new SettingsButton(m.margin(),height-48,70,20,"Previous",false,mod.config.menuAccent,()->move(-visibleRows()));next=new SettingsButton(m.margin()+76,height-48,70,20,"Next",false,mod.config.menuAccent,()->move(visibleRows()));addRenderableWidget(previous);addRenderableWidget(next);}
        updateRows();
    }
    private void select(PlayerHistory.Row row){selected=row.name();entries=false;entryOffset=0;rebuildWidgets();}
    private void move(int delta){if(selected==null)offset=PlayerHistory.clamp(offset+delta,size(),visibleRows());else entryOffset=PlayerHistory.clamp(entryOffset+delta,size(),visibleRows());updateRows();}
    private void updateRows(){
        offset=PlayerHistory.clamp(offset,matches.size(),visibleRows());for(int i=0;i<buttons.size();i++)buttons.get(i).data(offset+i<matches.size()?matches.get(offset+i):null);
        if(previous!=null){int current=selected==null?offset:entryOffset;current=PlayerHistory.clamp(current,size(),visibleRows());if(selected!=null)entryOffset=current;previous.active=current>0;next.active=current+visibleRows()<size();}
    }
    @Override public void tick(){super.tick();if(++ticks%20!=0)return;boolean privacy=blocked();if(privacy!=hidden){rebuildWidgets();return;}if(!privacy){var latest=mod.ledger.snapshot();if(!latest.equals(snapshot)){boolean wasDetail=selected!=null;refresh();if(wasDetail&&selected==null)rebuildWidgets();else updateRows();}}}
    @Override protected void drawMenu(GuiGraphicsExtractor g,int mx,int my,float delta){
        var m=m();FestiveUi.background(g,width,height,mod.config);m.header(g,"Players · saved in-game currency results");
        if(hidden){FestiveUi.textFit(g,"Player results are hidden in Tracking controls.",m.margin(),m.row(1),m.contentWidth(),0xFFC4CDE0,.86f,true);m.footer(g,"Change Player results in Tracking controls to display this history.");super.drawMenu(g,mx,my,delta);return;}
        if(selected==null){
            FestiveUi.textFit(g,history.rows().size()+" players · "+history.up()+" up · "+history.down()+" down · "+matches.size()+" matching",m.margin(),m.row(1)+6,m.contentWidth(),0xFFBBC8E1,.78f,false);
            table(g,"NET · THEIR SIDE");if(matches.isEmpty())FestiveUi.textFit(g,query.isBlank()?"No saved players on this account/server yet.":"No player names match your search.",m.margin()+10,tableTop()+34,m.contentWidth()-20,0xFFB4BED3,.82f,false);
        }else{
            var row=row();FestiveUi.textFit(g,"#"+row.rank()+"  "+row.name(),m.margin(),m.row(1)+4,m.contentWidth()/2,0xFFE9EDF9,1f,true);FestiveUi.textFit(g,Money.format(row.net(),true)+" · their net",m.margin()+m.contentWidth()/2,m.row(1)+4,m.contentWidth()/2,PlayerHistoryRow.color(row.net()),.95f,true);
            if(entries)drawEntries(g);else drawChart(g);
        }
        if(selected==null||entries){int count=size(),start=selected==null?offset:entryOffset;FestiveUi.textFit(g,count==0?"0 records":(start+1)+"–"+Math.min(count,start+visibleRows())+" of "+count,m.margin()+154,height-42,m.contentWidth()-160,0xFFABBAD3,.72f,false);scrollbar(g,start,count);}
        m.footer(g,selected==null?"Rank 1 = most gained. Click a player to open their chart. Scroll to browse.":"Charts use saved results only; totals include older activity and your player resets.");super.drawMenu(g,mx,my,delta);
    }
    private void table(GuiGraphicsExtractor g,String end){var m=m();int y=tableTop();FestiveUi.panel(g,m.margin(),y,m.contentWidth(),height-y-55,0x4B659B);FestiveUi.text(g,"#",m.margin()+12,y+7,0xFFA6B6CE,.65f,true);FestiveUi.text(g,"PLAYER",m.margin()+72,y+7,0xFFA6B6CE,.65f,true);FestiveUi.textFit(g,"SAVED ENTRIES",width-m.margin()-225,y+7,88,0xFFA6B6CE,.6f,true);FestiveUi.textFit(g,end,width-m.margin()-144,y+7,135,0xFFA6B6CE,.6f,true);}
    private void drawEntries(GuiGraphicsExtractor g){var m=m();int y=tableTop();FestiveUi.panel(g,m.margin(),y,m.contentWidth(),height-y-55,0x4B659B);FestiveUi.text(g,"SAVED RESULTS · NEWEST FIRST",m.margin()+9,y+7,0xFFA6B6CE,.67f,true);var values=chart().entries();for(int i=0;i<visibleRows()&&entryOffset+i<values.size();i++){var entry=values.get(entryOffset+i);int ry=y+27+i*22;FestiveUi.textFit(g,DATE.format(Instant.ofEpochMilli(entry.time())),m.margin()+10,ry,m.contentWidth()-160,0xFFD5DFF0,.8f,false);FestiveUi.textFit(g,Money.format(entry.playerDelta(),true),width-m.margin()-140,ry,126,PlayerHistoryRow.color(entry.playerDelta()),.82f,true);}if(values.isEmpty())FestiveUi.textFit(g,"No detailed entries remain for this player. Their saved total is shown above.",m.margin()+10,y+36,m.contentWidth()-20,0xFFB4BED3,.78f,false);}
    private void scrollbar(GuiGraphicsExtractor g,int start,int count){if(count<=visibleRows())return;var m=m();int y=tableTop()+23,h=height-60-y,x=width-m.margin()-6,thumb=Math.max(14,h*visibleRows()/count),top=y+Math.round((h-thumb)*start/(float)(count-visibleRows()));g.fill(x,y,x+2,y+h,0x304B6586);UiSurfaces.fill(g,x-1,top,4,thumb,0xFF8B9FD0);}
    private void drawChart(GuiGraphicsExtractor g){
        var m=m();var data=chart();int x=m.margin(),y=tableTop(),w=m.contentWidth(),h=height-y-38;FestiveUi.panel(g,x,y,w,h,0x4B659B);FestiveUi.textFit(g,"NET HISTORY · "+data.entries().size()+" RETAINED RESULTS",x+10,y+9,w-20,0xFFB0BED6,.72f,true);
        if(data.points().isEmpty()){FestiveUi.textFit(g,"No detailed history remains for this player.",x+12,y+44,w-24,0xFFC2CDE2,.86f,true);FestiveUi.textFit(g,"Saved total: "+Money.format(data.net(),true),x+12,y+65,w-24,PlayerHistoryRow.color(data.net()),1f,true);return;}
        int left=x+12,right=x+w-12,top=y+48,bottom=y+h-48,color=PlayerHistoryRow.color(data.net());var points=data.points();BigInteger min=BigInteger.ZERO,max=BigInteger.ZERO;for(var point:points){min=min.min(point.cents());max=max.max(point.cents());}BigInteger span=max.subtract(min);
        FestiveUi.textFit(g,money(max),left,y+29,(w-24)/2,0xFF9DADC7,.65f,false);FestiveUi.textFit(g,money(min),left,bottom+6,(w-24)/2,0xFF9DADC7,.65f,false);
        for(int i=0;i<4;i++){int gy=top+(bottom-top)*i/3;g.fill(left,gy,right,gy+1,0x204F6383);}int zero=bottom-(int)Math.round(fraction(BigInteger.ZERO,min,span)*(bottom-top));g.fill(left,zero,right,zero+1,0x576D829E);
        int previous=-1;for(int px=0;px<right-left;px++){double at=px/(double)Math.max(1,right-left-1)*(points.size()-1);int a=Math.min(points.size()-1,(int)at),b=Math.min(points.size()-1,a+1);double t=at-a;t=t*t*(3-2*t);double av=fraction(points.get(a).cents(),min,span),bv=fraction(points.get(b).cents(),min,span);int gy=bottom-(int)Math.round((av+(bv-av)*t)*(bottom-top));g.fill(left+px,Math.min(gy,zero),left+px+1,Math.max(gy,zero)+1,0x24000000|color&0xFFFFFF);g.fill(left+px,previous<0?gy:Math.min(previous,gy),left+px+1,(previous<0?gy:Math.max(previous,gy))+1,color);previous=gy;}
        UiSurfaces.fill(g,right-4,previous-2,5,5,color);FestiveUi.textFit(g,"Opening carry: "+money(data.opening()),left,y+h-24,w-24,0xFFB2BED2,.7f,false);FestiveUi.textFit(g,"Oldest retained → newest · result order",left,y+h-12,w-24,0xFF9EADC6,.62f,false);
    }
    private static double fraction(BigInteger value,BigInteger min,BigInteger span){return span.signum()==0?.5:value.subtract(min).doubleValue()/span.doubleValue();}
    private static String money(BigInteger value){return value.bitLength()<64?Money.format(value.longValue(),true):(value.signum()>0?"+":"-")+"$"+new BigDecimal(value.abs()).movePointLeft(2).stripTrailingZeros().toPlainString();}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){if(hidden||dy==0||selected!=null&&!entries)return false;double lx=isEmbedded()?x:menuWindow().localX(x)-tabOffset(),ly=isEmbedded()?y:menuWindow().localY(y);if(lx<m().margin()||lx>width-m().margin()||ly<tableTop()||ly>height-55)return false;if(selected==null)offset=PlayerHistory.scroll(offset,dy,size(),visibleRows());else entryOffset=PlayerHistory.scroll(entryOffset,dy,size(),visibleRows());updateRows();return true;}
    @Override public void onClose(){MenuNavigation.open(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
