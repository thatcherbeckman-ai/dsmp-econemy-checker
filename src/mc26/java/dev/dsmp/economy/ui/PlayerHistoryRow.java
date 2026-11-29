package dev.dsmp.economy.ui;

import dev.dsmp.economy.history.PlayerHistory;
import dev.dsmp.economy.core.Money;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Full-width table row with native keyboard activation and narration. */
final class PlayerHistoryRow extends Button {
    private PlayerHistory.Row row;
    PlayerHistoryRow(int x,int y,int width,int height,java.util.function.Consumer<PlayerHistory.Row> open){super(x,y,width,height,Component.empty(),b->{var button=(PlayerHistoryRow)b;if(button.row!=null)open.accept(button.row);},DEFAULT_NARRATION);}
    void data(PlayerHistory.Row value){row=value;visible=active=value!=null;setMessage(Component.literal(value==null?"":"Open #"+value.rank()+" "+value.name()+", net "+Money.full(value.net(),true)));}
    @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(row==null)return;int x=getX(),y=getY(),w=getWidth(),h=getHeight();
        if(isHovered()||isFocused())UiSurfaces.card(g,x,y,w,h,0x554D6B9B);else if(row.rank()%2==0)g.fill(x,y,x+w,y+h,0x12000000);
        g.fill(x,y+h-1,x+w,y+h,0x203D5672);int ty=y+(h-8)/2;
        FestiveUi.textFit(g,Integer.toString(row.rank()),x+7,ty,34,0xFF9FAFC7,.74f,false);
        UiSurfaces.fill(g,x+45,y+(h-15)/2,15,15,0xFF000000|FestiveUi.palette().secondary);FestiveUi.text(g,row.name().substring(0,1).toUpperCase(java.util.Locale.ROOT),x+49,y+(h-9)/2,0xFFF1EEFF,.7f,true);
        FestiveUi.textFit(g,row.name(),x+68,ty,w-300,0xFFE3EAF8,.82f,true);
        FestiveUi.textFit(g,Integer.toString(row.retainedEntries()),x+w-215,ty,65,0xFFB0BED4,.76f,false);
        FestiveUi.textFit(g,Money.format(row.net(),true),x+w-134,ty,126,color(row.net()),.82f,true);
    }
    static int color(long net){return net>0?0xFF6DE4A5:net<0?0xFFF07B91:0xFFB3BDD0;}
}
