package dev.dsmp.economy.lyrics;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.*;

/** Independent public overlay preferences; no account credentials or lyric text are stored. */
public record LyricsOptions(boolean enabled,boolean hidePaused,int lines,int scale,int width,int opacity,int palette,int offset,int position,boolean freePosition,double x,double y,boolean shadow) {
    public LyricsOptions{
        lines=lines==1||lines==5?lines:3;scale=Math.clamp(scale,50,150);width=Math.clamp(width,200,600);opacity=Math.clamp(opacity,0,100);palette=Math.clamp(palette,0,5);offset=Math.clamp(offset,-10_000,10_000);position=Math.clamp(position,0,8);
        x=Double.isFinite(x)?Math.clamp(x,0,1):0;y=Double.isFinite(y)?Math.clamp(y,0,1):0;
    }
    public static LyricsOptions defaults(){return new LyricsOptions(false,true,3,100,360,80,0,0,7,false,0,0,true);}
    public LyricsOptions display(boolean enabled,boolean hide,int lines,int offset){return new LyricsOptions(enabled,hide,lines,scale,width,opacity,palette,offset,position,freePosition,x,y,shadow);}
    public LyricsOptions style(int scale,int width,int opacity,int palette,boolean shadow){return new LyricsOptions(enabled,hidePaused,lines,scale,width,opacity,palette,offset,position,freePosition,x,y,shadow);}
    public LyricsOptions anchor(int position){return new LyricsOptions(enabled,hidePaused,lines,scale,width,opacity,palette,offset,position,false,x,y,shadow);}
    public LyricsOptions at(double x,double y){return new LyricsOptions(enabled,hidePaused,lines,scale,width,opacity,palette,offset,position,true,x,y,shadow);}
    public int height(){return 42+lines*20;}
    public static LyricsOptions load(Path file)throws IOException{
        if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return defaults();
        if(Files.isSymbolicLink(file)||!Files.isRegularFile(file)||Files.size(file)>8192)throw new IOException("Invalid lyrics preferences.");
        try{var value=new Gson().fromJson(Files.readString(file),LyricsOptions.class);if(value==null)throw new IllegalArgumentException();return value;}catch(RuntimeException ex){throw new IOException("Could not read lyrics preferences.",ex);}
    }
    public void save(Path file)throws IOException{
        if(Files.isSymbolicLink(file))throw new IOException("Invalid lyrics preferences.");
        var dir=file.toAbsolutePath().getParent();Files.createDirectories(dir);var stage=Files.createTempFile(dir,"lyrics-",".tmp");
        try{Files.writeString(stage,new Gson().toJson(this)+"\n");try{Files.move(stage,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(stage,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(stage);}
    }
}
