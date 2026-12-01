package dev.dsmp.economy.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dsmp.economy.lyrics.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

/** Full-screen draft canvas: dragging and one-pixel nudges use the live HUD's coordinates. */
public final class LyricsPlacementScreen extends Screen {
    private final Screen parent;private final Consumer<LyricsOptions> accept;private final int accent;private LyricsOptions draft;private boolean dragging;private double grabX,grabY;
    public LyricsPlacementScreen(Screen parent,LyricsOptions draft,int accent,Consumer<LyricsOptions> accept){super(Component.literal("Lyrics placement"));this.parent=parent;this.draft=draft;this.accent=accent;this.accept=accept;}
    public LyricsOptions previewOptions(){return draft;}
    public LyricsPlacement.Bounds previewBounds(){return LyricsPlacement.bounds(draft,width,height);}
    @Override protected void init(){dragging=false;addRenderableWidget(new SettingsButton(8,8,90,20,"Apply position",true,accent,()->{accept.accept(draft);MenuNavigation.open(parent);}));addRenderableWidget(new SettingsButton(104,8,70,20,"Cancel",false,accent,this::onClose));}
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0x60081216);var b=previewBounds();g.pose().pushMatrix();g.pose().translate(b.x(),b.y());g.pose().scale(b.scale());try{LyricsHud.card(g,draft,LyricsHud.sampleTrack(),LyricsHud.sample(),"",true);}finally{g.pose().popMatrix();}
        if(dragging||b.contains(mx,my))UiSurfaces.cardOutline(g,b.x(),b.y(),b.width(),b.height(),0xFF7CE3B4);
        FestiveUi.textFit(g,"Drag to move · arrows: 1 px · Shift: 10 px · wheel: resize · Esc: cancel",8,height-16,width-16,0xFFEAF1FF,.7f,false);super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){if(super.mouseClicked(e,doubleClick))return true;var b=previewBounds();if(e.buttonInfo().button()==InputConstants.MOUSE_BUTTON_LEFT&&b.contains(e.x(),e.y())){dragging=true;grabX=e.x()-b.x();grabY=e.y()-b.y();return true;}return false;}
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){if(dragging){draft=LyricsPlacement.atPixels(draft,e.x()-grabX,e.y()-grabY,width,height);return true;}return super.mouseDragged(e,dx,dy);}
    @Override public boolean mouseReleased(MouseButtonEvent e){if(dragging){dragging=false;return true;}return super.mouseReleased(e);}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){if(previewBounds().contains(x,y)){var b=previewBounds();draft=draft.style(draft.scale()+(dy>0?5:dy<0?-5:0),draft.width(),draft.opacity(),draft.palette(),draft.shadow());draft=LyricsPlacement.atPixels(draft,b.x(),b.y(),width,height);return true;}return super.mouseScrolled(x,y,dx,dy);}
    @Override public boolean keyPressed(KeyEvent e){int n=(e.modifiers()&InputConstants.MOD_SHIFT)!=0?10:1,dx=0,dy=0;switch(e.key()){case InputConstants.KEY_LEFT->dx=-n;case InputConstants.KEY_RIGHT->dx=n;case InputConstants.KEY_UP->dy=-n;case InputConstants.KEY_DOWN->dy=n;default->{return super.keyPressed(e);}}var b=previewBounds();draft=LyricsPlacement.atPixels(draft,b.x()+dx,b.y()+dy,width,height);return true;}
    @Override public void onClose(){MenuNavigation.open(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
