package dev.dsmp.economy.ui;

import dev.dsmp.economy.EconomyTrackerClient;
import dev.dsmp.economy.pvp.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Manual session controls and a scrollable archive of actual fight results. */
public final class PvpSessionsScreen extends WindowedScreen {
    private final EconomyTrackerClient mod;private final Screen parent;
    private String label="",winner="",loser="",selectedId,notice="Saved immediately. Vanilla melee kill notices record during a session; add other fights manually.";
    private int tab,offset;private long lastSecond=-1;private int seenSessions=-1,seenFights=-1;
    private PvpJournal.Session cachedSession;private List<PvpJournal.Player> cachedPlayers=List.of();
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("MMM d, HH:mm").withZone(ZoneId.systemDefault());
    public PvpSessionsScreen(EconomyTrackerClient mod,Screen parent){super(Component.literal("PvP sessions"));this.mod=mod;this.parent=parent;}
    private PvpJournal.Session selected(){var sessions=PvpSessions.journal().sessions();if(sessions.isEmpty())return null;return sessions.stream().filter(s->s.id().equals(selectedId)).findFirst().orElse(sessions.getFirst());}
    private int rows(){return Math.max(1,(height-listTop()-62)/18);}
    private int listTop(){return MenuLayout.of(width,height).row(4);}
    private List<PvpJournal.Player> players(){var s=selected();if(cachedSession!=s){cachedSession=s;cachedPlayers=s==null?List.of():s.players();}return cachedPlayers;}
    private int count(){var s=selected();return tab==0?PvpSessions.journal().sessions().size():s==null?0:tab==1?s.fights().size():players().size();}
    private void change(Runnable action){action.run();offset=Math.clamp(offset,0,Math.max(0,count()-rows()));rebuildWidgets();}
    private void button(int x,int y,int w,int h,String title,boolean selected,boolean active,Runnable action){var b=new SettingsButton(x,y,w,h,title,selected,mod.config.menuAccent,action);b.active=active;addRenderableWidget(b);}
    private void field(int x,int y,int w,int h,String value,String hint,int max,java.util.function.Consumer<String> set){var field=new SettingsEditBox(font,x,y,w,h,Component.literal(hint));field.setMaxLength(max);field.setValue(value);field.setHint(Component.literal(hint));field.setResponder(set);addRenderableWidget(field);}
    @Override protected void initMenu(){
        var m=MenuLayout.of(width,height);var s=selected();if(s!=null)selectedId=s.id();int half=(m.contentWidth()-m.gap())/2;
        button(m.doneX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Done",true,true,this::onClose);button(m.cancelX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Cancel",false,true,this::onClose);
        field(m.margin(),m.row(0),half,m.buttonHeight(),label,"Session name (optional)",48,value->label=value);
        int bw=(half-m.gap())/2,bx=m.margin()+half+m.gap();boolean running=PvpSessions.journal().active().isPresent();
        button(bx,m.row(0),bw,m.buttonHeight(),"Start session",true,PvpSessions.ready()&&!running,()->change(()->{notice=PvpSessions.start(label,System.currentTimeMillis());selectedId=null;offset=0;tab=1;}));
        button(bx+bw+m.gap(),m.row(0),bw,m.buttonHeight(),"Stop & save",running,PvpSessions.ready()&&running,()->change(()->notice=PvpSessions.stop(System.currentTimeMillis())));
        String[] modes={"Sessions","Fights","Players"};for(int i=0;i<3;i++){int target=i;button(m.x(i,3),m.row(1),m.cellWidth(i,3),m.buttonHeight(),modes[i],tab==i,true,()->change(()->{tab=target;offset=0;}));}
        button(m.margin(),m.row(2),82,m.buttonHeight(),"Newer session",false,s!=null&&PvpSessions.journal().sessions().indexOf(s)>0,()->select(-1));
        button(m.margin()+88,m.row(2),82,m.buttonHeight(),"Older session",false,s!=null&&PvpSessions.journal().sessions().indexOf(s)+1<PvpSessions.journal().sessions().size(),()->select(1));
        field(m.x(0,3),m.row(3),m.cellWidth(0,3),m.buttonHeight(),winner,"Fight winner",16,value->winner=value);
        field(m.x(1,3),m.row(3),m.cellWidth(1,3),m.buttonHeight(),loser,"Defeated player",16,value->loser=value);
        button(m.x(2,3),m.row(3),m.cellWidth(2,3),m.buttonHeight(),"Save fight",true,PvpSessions.ready()&&running&&s!=null&&s.active(),()->change(()->{notice=PvpSessions.record(winner.trim(),loser.trim(),System.currentTimeMillis());if(notice.equals("Fight saved.")){winner="";loser="";tab=1;offset=0;}}));
        int bottom=height-49;button(m.margin(),bottom,62,20,"Previous",false,offset>0,()->change(()->offset-=rows()));button(m.margin()+68,bottom,62,20,"Next",false,offset+rows()<count(),()->change(()->offset+=rows()));
        if(tab==0){var sessions=PvpSessions.journal().sessions();for(int i=0;i<rows()&&i+offset<sessions.size();i++){var record=sessions.get(i+offset);int y=listTop()+22+i*18;button(width-m.margin()-48,y-3,40,16,"Open",record.id().equals(selectedId),true,()->change(()->{selectedId=record.id();tab=1;offset=0;}));}}
        seenSessions=PvpSessions.journal().sessions().size();seenFights=PvpSessions.journal().totalFights();
    }
    private void select(int delta){var list=PvpSessions.journal().sessions();var s=selected();if(s==null)return;change(()->{selectedId=list.get(Math.clamp(list.indexOf(s)+delta,0,list.size()-1)).id();offset=0;});}
    @Override public void tick(){super.tick();long second=System.currentTimeMillis()/1000;if(second!=lastSecond){lastSecond=second;if(seenSessions!=PvpSessions.journal().sessions().size()||seenFights!=PvpSessions.journal().totalFights())rebuildWidgets();}}
    @Override protected void drawMenu(GuiGraphicsExtractor g,int mx,int my,float delta){
        var m=MenuLayout.of(width,height);FestiveUi.background(g,width,height,mod.config);m.header(g,"PvP sessions · actual fight records");var s=selected();long now=System.currentTimeMillis();
        String summary=s==null?"No sessions yet":s.label()+" · "+s.fights().size()+" fights · "+PvpJournal.duration(s.elapsed(now))+(s.active()?" · RECORDING":s.interrupted()?" · interrupted":" · saved");
        FestiveUi.textFit(g,summary,m.margin()+182,m.row(2)+7,m.contentWidth()-182,s!=null&&s.active()?0xFF6DE4B4:0xFFD8DDEF,.72f,true);
        int y=listTop(),w=m.contentWidth();FestiveUi.panel(g,m.margin(),y,w,height-y-56,0x647DD9);
        String heading=tab==0?"SAVED SESSIONS":tab==1?"FIGHT HISTORY · NEWEST FIRST":"PLAYER RESULTS · FIGHT WINS / DEFEATS";FestiveUi.text(g,heading,m.margin()+8,y+6,0xFFAAB9D6,.68f,true);
        int n=count();offset=Math.clamp(offset,0,Math.max(0,n-rows()));
        for(int i=0;i<rows()&&offset+i<n;i++){int index=offset+i,ry=y+22+i*18;String left,right;int color=0xFFDCE6F7;
            if(tab==0){var entry=PvpSessions.journal().sessions().get(index);left=entry.label()+" · "+DATE.format(Instant.ofEpochMilli(entry.startedAt()));right=entry.fights().size()+" fights";}
            else if(tab==1){var fight=s.fights().get(s.fights().size()-1-index);left=fight.winner()+" beat "+fight.loser();right=PvpJournal.duration(fight.time()-s.startedAt())+" · "+(fight.source()==PvpJournal.Source.MANUAL?"manual":"kill notice");}
            else{var player=players().get(index);left=player.name();right=player.wins()+" wins / "+player.losses()+" defeats";color=0xFF79E6B7;}
            int rightSpace=tab==0?64:172,extra=tab==0?52:0;
            FestiveUi.textFit(g,left,m.margin()+8,ry,w-rightSpace-extra-24,0xFFDCE6F7,.76f,false);FestiveUi.textFit(g,right,width-m.margin()-rightSpace-extra,ry,rightSpace-8,color,.72f,false);
        }
        if(n==0)FestiveUi.textFit(g,s==null?"Join your configured server, then press Start session.":"No fight records in this session yet.",m.margin()+8,y+25,w-16,0xFFADB9D0,.76f,false);
        FestiveUi.textFit(g,n==0?"0 records":(offset+1)+"–"+Math.min(n,offset+rows())+" of "+n,m.margin()+142,height-43,w-150,0xFFAAB9D6,.7f,false);
        m.footer(g,PvpSessions.problem()!=null?PvpSessions.problem():notice);super.drawMenu(g,mx,my,delta);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){if(dy==0)return false;change(()->offset+=(dy<0?1:-1)*3);return true;}
    @Override public void onClose(){MenuNavigation.open(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
