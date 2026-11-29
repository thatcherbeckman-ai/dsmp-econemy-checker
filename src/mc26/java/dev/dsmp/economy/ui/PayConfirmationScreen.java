package dev.dsmp.economy.ui;

import dev.dsmp.economy.payguard.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.*;

/** Standalone payment modal; closing or replacing it cancels, and countdown expiry never sends. */
public final class PayConfirmationScreen extends Screen {
    public record Layout(float x,float y,float scale){public int x(float local){return Math.round(x+local*scale);}public int y(float local){return Math.round(y+local*scale);}public int size(float value){return Math.max(1,Math.round(value*scale));}}
    private final PaymentGate.Pending pending;private final LongSupplier clock;private final BooleanSupplier valid;private final Runnable approve,cancel;
    private Layout layout;private Button confirm;private boolean resolved;
    public PayConfirmationScreen(PaymentGate.Pending pending,LongSupplier clock,BooleanSupplier valid,Runnable approve,Runnable cancel){super(Component.literal("Confirm payment to "+pending.request().recipient()+": "+pending.request().fullAmount()+", tax "+pending.request().fullTax()+", total "+pending.request().fullTotal()));this.pending=pending;this.clock=clock;this.valid=valid;this.approve=approve;this.cancel=cancel;}
    public PaymentGate.Pending pending(){return pending;}
    public Layout paymentLayout(){return layout;}
    @Override protected void init(){float scale=Math.min(1.25f,Math.min((width-24)/420f,(height-24)/340f));layout=new Layout((width-420*scale)/2,(height-340*scale)/2,Math.max(.1f,scale));
        var dismiss=new PayButton(layout.x(26),layout.y(284),layout.size(177),layout.size(34),false);confirm=new PayButton(layout.x(217),layout.y(284),layout.size(177),layout.size(34),true);addRenderableWidget(dismiss);addRenderableWidget(confirm);setFocused(dismiss);refresh();
    }
    private void refresh(){if(confirm==null)return;int seconds=pending.secondsRemaining(clock.getAsLong());confirm.active=!resolved&&seconds==0&&valid.getAsBoolean();confirm.setMessage(Component.literal(seconds>0?"CONFIRM ("+seconds+")":"CONFIRM"));}
    @Override public void tick(){if(!valid.getAsBoolean()){onClose();return;}refresh();}
    private void confirm(){if(resolved||!valid.getAsBoolean()||pending.secondsRemaining(clock.getAsLong())!=0)return;resolved=true;approve.run();}
    private void dismiss(){if(!resolved){resolved=true;cancel.run();}}
    @Override public void onClose(){dismiss();if(minecraft.gui.screen()==this)minecraft.gui.setScreen(null);}
    @Override public void removed(){dismiss();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){}
    private static void centered(GuiGraphicsExtractor g,String text,int y,int room,int color,float scale,boolean bold){float fit=Math.min(scale,room/(float)Math.max(1,MenuText.width(text,bold)));FestiveUi.text(g,text,210-Math.round(MenuText.width(text,bold)*fit/2),y,color,fit,bold);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        refresh();g.fill(0,0,width,height,0x83000000);g.pose().pushMatrix();g.pose().translate(layout.x,layout.y);g.pose().scale(layout.scale);
        UiSurfaces.shadow(g,-3,-3,426,346);UiSurfaces.card(g,0,0,420,340,0xF90C091D);UiSurfaces.cardOutline(g,0,0,420,340,0xFF7861C9);g.fill(1,0,419,1,0xFFCC9F54);
        centered(g,"You are about to pay",25,370,0xFFE9E6F4,1.6f,true);String recipient=pending.request().recipient();
        UiSurfaces.card(g,76,60,50,50,0xFF191429);UiSurfaces.cardOutline(g,76,60,50,50,0xFF463566);var connection=minecraft.getConnection();var player=connection==null?null:connection.getPlayerInfoIgnoreCase(recipient);
        if(player!=null)net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g,player.getSkin(),79,63,44);else FestiveUi.text(g,"?",94,75,0xFFAA9ECB,2.3f,true);
        FestiveUi.textFit(g,recipient,140,76,252,0xFFF0EBFA,1.9f,true);centered(g,pending.request().shortAmount(),138,366,0xFFE6AD39,4f,true);centered(g,pending.request().fullAmount(),188,370,0xFFADA6C3,1.02f,false);
        centered(g,"Tax (2%): "+pending.request().fullTax(),213,370,0xFFB7AECF,1f,false);centered(g,"Total cost: "+pending.request().fullTotal(),237,370,0xFFECC46B,1.15f,true);
        centered(g,pending.secondsRemaining(clock.getAsLong())>0?"Review the recipient, tax and total":"Click Confirm to submit this payment",264,360,0xFF8F88A8,.7f,false);g.pose().popMatrix();super.extractRenderState(g,mx,my,delta);
    }
    private final class PayButton extends Button {
        private final boolean approval;
        PayButton(int x,int y,int w,int h,boolean approval){super(x,y,w,h,Component.literal(approval?"CONFIRM":"CANCEL"),b->{if(approval)PayConfirmationScreen.this.confirm();else onClose();},DEFAULT_NARRATION);this.approval=approval;}
        @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta){int x=getX(),y=getY(),w=getWidth(),h=getHeight();UiSurfaces.card(g,x,y,w,h,0xFF090714);if(approval){int progress=(int)Math.round((w-2)*pending.progress(clock.getAsLong()));g.fill(x+1,y+1,x+1+progress,y+h-1,active?0x553C2B0C:0x442D2110);}UiSurfaces.cardOutline(g,x,y,w,h,isFocused()||isHovered()?0xFF9C83D9:approval&&active?0xFFAE8640:0xFF3E2E5D);String value=getMessage().getString();float scale=Math.min(layout.scale*.83f,(w-12)/(float)Math.max(1,MenuText.width(value)));FestiveUi.text(g,value,x+(w-Math.round(MenuText.width(value)*scale))/2,y+(h-Math.round(8*scale))/2,active?0xFFE6DDF4:0xFF625874,scale,false);}
    }
}
