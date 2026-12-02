package dev.dsmp.economy.ui;

import dev.dsmp.economy.EconomyTrackerClient;
import dev.dsmp.economy.moderation.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Independent moderator stopwatch and manually categorized notes archive. */
public final class ModeratorLogScreen extends WindowedScreen {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("MMM d, HH:mm:ss").withZone(ZoneId.systemDefault());
    private final EconomyTrackerClient mod;private final Screen parent;
    private String selectedId,noteDraft="",categoryDraft=ModeratorLog.GENERAL,filterDraft="",notice="Save entry stores notes and category. Start/Stop saves immediately.";
    private int offset;private EditBox note,category,filter;private boolean filterRefresh;
    private ModeratorService bound;private ModeratorLog seen;private List<ModeratorLog.Session> view=List.of();
    public ModeratorLogScreen(EconomyTrackerClient mod,Screen parent){super(Component.literal("Moderator log"));this.mod=mod;this.parent=parent;}
    private ModeratorService service(){return ModeratorSessions.current();}
    private List<ModeratorLog.Session> allSessions(){return service()==null?List.of():service().log().sessions();}
    private ModeratorLog.Session selected(){return allSessions().stream().filter(s->s.id().equals(selectedId)).findFirst().orElse(null);}
    public int matchingSessions(){return view.size();}
    private MenuLayout m(){return MenuLayout.of(width,height);}
    private int listTop(){return m().row(4)+6;}
    private int rows(){return Math.max(1,(height-58-listTop()-24)/22);}
    private void normalize(){offset=Math.clamp(offset,0,Math.max(0,view.size()-rows()));}
    private void load(ModeratorLog.Session entry){selectedId=entry==null?null:entry.id();noteDraft=entry==null?"":entry.note();categoryDraft=entry==null?ModeratorLog.GENERAL:entry.category();}
    private void button(int x,int y,int w,int h,String title,boolean selected,boolean active,Runnable action){var b=new SettingsButton(x,y,w,h,title,selected,mod.config.menuAccent,action);b.active=active;addRenderableWidget(b);}
    private EditBox field(int x,int y,int w,int h,String value,String title,String hint,int max,java.util.function.Consumer<String> responder){var field=new SettingsEditBox(font,x,y,w,h,Component.literal(title));field.setMaxLength(max);field.setValue(value);field.setHint(Component.literal(hint));field.setTooltip(Tooltip.create(Component.literal(title)));field.setResponder(responder);addRenderableWidget(field);return field;}
    private void followSaved(){var entry=selected();if(entry==null)return;if(service().log().findCategory(filterDraft).stream().noneMatch(s->s.id().equals(entry.id()))){filterDraft="";offset=allSessions().indexOf(entry);}load(entry);}
    @Override protected void initMenu(){
        var service=service();if(bound!=service){bound=service;filterDraft="";offset=0;load(null);}
        view=service==null?List.of():service.log().findCategory(filterDraft);
        if(selectedId!=null&&view.stream().noneMatch(s->s.id().equals(selectedId))||selectedId==null&&!view.isEmpty())load(view.isEmpty()?null:view.getFirst());
        normalize();filterRefresh=false;var m=m();boolean ready=service!=null&&service.ready(),running=service!=null&&service.log().active().isPresent();
        button(m.doneX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Done",true,true,this::onClose);button(m.cancelX(),m.actionY(),m.actionWidth(),m.buttonHeight(),"Cancel",false,true,this::onClose);
        int half=(m.contentWidth()-m.gap())/2;button(m.margin(),m.row(0),half,m.buttonHeight(),"START SESSION",true,ready&&!running,()->{var result=service.start(minecraft.getUser().getName(),selected()==null?noteDraft:"",categoryDraft);notice=result.message();if(result.saved()){filterDraft="";offset=0;load(service.log().active().orElseThrow());}rebuildWidgets();});
        button(m.margin()+half+m.gap(),m.row(0),half,m.buttonHeight(),"STOP SESSION",running,ready&&running,()->{boolean editingActive=selected()!=null&&selected().active();var result=editingActive?service.stop(noteDraft,categoryDraft):service.stop();notice=result.message();if(result.saved()&&editingActive)followSaved();rebuildWidgets();});
        int cw=(m.contentWidth()-m.gap()*2-70)/2;
        category=field(m.margin(),m.row(1),cw,m.buttonHeight(),categoryDraft,"Moderator category","General, Chat reports, Support...",ModeratorLog.MAX_CATEGORY,value->categoryDraft=value);
        filter=field(m.margin()+cw+m.gap(),m.row(1),cw,m.buttonHeight(),filterDraft,"Filter moderator categories","All categories",ModeratorLog.MAX_CATEGORY,value->{filterDraft=value;offset=0;filterRefresh=true;});
        button(width-m.margin()-70,m.row(1),70,m.buttonHeight(),"Clear filter",false,true,()->{filter.setValue("");refreshEditors();setFocused(filter);filter.setFocused(true);});
        note=field(m.margin(),m.row(2),m.contentWidth()-94,m.buttonHeight(),noteDraft,"Moderator notes",selected()==null?"Notes for your next session":"Notes for selected session",ModeratorLog.MAX_NOTE,value->noteDraft=value);
        button(width-m.margin()-88,m.row(2),88,m.buttonHeight(),"Save entry",false,ready&&selected()!=null,()->{var result=service.saveDetails(selectedId,noteDraft,categoryDraft);notice=result.message();if(result.saved())followSaved();rebuildWidgets();});
        button(width-m.margin()-100,m.row(3),100,m.buttonHeight(),"View session",false,selected()!=null,()->MenuNavigation.open(new SessionReviewScreen(mod,this,selectedId)));
        for(int i=0;i<rows()&&offset+i<view.size();i++){var entry=view.get(offset+i);button(width-m.margin()-56,listTop()+22+i*22,48,18,"Open",entry.id().equals(selectedId),true,()->{load(entry);rebuildWidgets();});}
        button(m.margin(),height-48,70,20,"Previous",false,offset>0,()->move(-rows()));button(m.margin()+76,height-48,70,20,"Next",false,offset+rows()<view.size(),()->move(rows()));seen=service==null?null:service.log();
    }
    private void move(int change){offset+=change;normalize();rebuildWidgets();}
    private void refreshEditors(){EditBox focused=note!=null&&note.isFocused()?note:category!=null&&category.isFocused()?category:filter!=null&&filter.isFocused()?filter:null;String title=focused==null?null:focused.getMessage().getString();int cursor=focused==null?0:focused.getCursorPosition();rebuildWidgets();if(title!=null)for(var child:children())if(child instanceof EditBox field&&field.getMessage().getString().equals(title)){setFocused(field);field.setFocused(true);field.moveCursorTo(Math.min(cursor,field.getValue().length()),false);break;}}
    @Override public void tick(){super.tick();var s=service();if(filterRefresh||s!=bound||s!=null&&s.log()!=seen)refreshEditors();}
    @Override protected void drawMenu(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(filterRefresh)refreshEditors();var m=m();var s=service();FestiveUi.background(g,width,height,mod.config);String live=s==null?"Join a multiplayer server":s.log().active().map(active->"Recording · "+ModeratorLog.duration(s.elapsed(active))).orElse("Ready");m.header(g,"Moderator log · "+live);
        int cw=(m.contentWidth()-m.gap()*2-70)/2;FestiveUi.text(g,"CATEGORY",m.margin(),m.row(1)-8,0xFFACBCD6,.52f,true);FestiveUi.text(g,"FILTER CATEGORIES",m.margin()+cw+m.gap(),m.row(1)-8,0xFFACBCD6,.52f,true);
        var selected=selected();int y=m.row(3);if(selected==null)FestiveUi.textFit(g,"Moderator: "+minecraft.getUser().getName()+" · Start a session to begin.",m.margin(),y+4,m.contentWidth(),0xFFBBCBE0,.8f,false);
        else{String label=selected.moderator()+" · "+ModeratorLog.duration(s.elapsed(selected))+" · "+selected.state().name().toLowerCase(Locale.ROOT)+" · "+selected.category();FestiveUi.textFit(g,label,m.margin(),y+2,m.contentWidth()-108,selected.active()?0xFF78E0B4:0xFFE0E6F4,.86f,true);String dates="Started "+DATE.format(Instant.ofEpochMilli(selected.startedAt()))+" · "+(selected.active()?"Running":"Ended "+DATE.format(Instant.ofEpochMilli(selected.endedAt())));FestiveUi.textFit(g,dates,m.margin(),y+15,m.contentWidth()-108,0xFF9FB0CD,.65f,false);}
        int top=listTop(),w=m.contentWidth();FestiveUi.panel(g,m.margin(),top,w,height-top-55,0x667BBC);FestiveUi.textFit(g,"MODERATOR SESSIONS · "+view.size()+" / "+allSessions().size(),m.margin()+9,top+7,w-18,0xFFAFBFDB,.68f,true);
        for(int i=0;i<rows()&&offset+i<view.size();i++){var entry=view.get(offset+i);int rowY=top+27+i*22;if(entry.id().equals(selectedId))g.fill(m.margin()+3,rowY-5,width-m.margin()-61,rowY+12,0x244BA8A7);FestiveUi.textFit(g,DATE.format(Instant.ofEpochMilli(entry.startedAt())),m.margin()+9,rowY,132,0xFFBBC9DF,.72f,false);FestiveUi.textFit(g,entry.moderator(),m.margin()+150,rowY,w-440,0xFFE5EAF5,.75f,true);FestiveUi.textFit(g,entry.category(),width-m.margin()-277,rowY,128,0xFF9CDBC8,.7f,false);FestiveUi.textFit(g,ModeratorLog.duration(s.elapsed(entry)),width-m.margin()-139,rowY,76,entry.active()?0xFF78E0B4:0xFFBBCAE0,.76f,false);}
        if(view.isEmpty())FestiveUi.textFit(g,s==null?"Join a multiplayer server to start a moderator log.":filterDraft.isBlank()?"No moderator sessions saved yet.":"No sessions match that category.",m.margin()+10,top+34,w-20,0xFFB1BED5,.8f,false);
        int count=view.size();FestiveUi.textFit(g,count==0?"0 sessions":(offset+1)+"–"+Math.min(count,offset+rows())+" of "+count,m.margin()+156,height-42,w-162,0xFFA9B9D3,.72f,false);
        if(count>rows()){int sy=top+24,sh=height-60-sy,thumb=Math.max(14,sh*rows()/count),scroll=sy+Math.round((sh-thumb)*offset/(float)(count-rows()));g.fill(width-m.margin()-4,sy,width-m.margin()-2,sy+sh,0x344B6483);UiSurfaces.fill(g,width-m.margin()-5,scroll,4,thumb,0xFF8B9FD0);}
        m.footer(g,s!=null&&s.issue()!=null?s.issue():notice);super.drawMenu(g,mx,my,delta);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){double lx=isEmbedded()?x:menuWindow().localX(x)-tabOffset(),ly=isEmbedded()?y:menuWindow().localY(y);if(dy==0||lx<m().margin()||lx>width-m().margin()||ly<listTop()||ly>height-55)return false;move(dy<0?3:-3);return true;}
    @Override public void onClose(){MenuNavigation.open(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
