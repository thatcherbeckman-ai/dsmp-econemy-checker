package dev.dsmp.economy.moderation;

import java.nio.file.Path;
import java.io.IOException;
import java.util.function.*;

/** Client-thread lifecycle and monotonic stopwatch, separate from all transaction tracking. */
public final class ModeratorService {
    public record Action(boolean saved,String message){}
    private final ModeratorStore store;private final LongSupplier wall,nano;private ModeratorLog log=ModeratorLog.empty();private String issue;private boolean readable,closed,timing;private long baseNano,baseElapsed,savedNano;
    public ModeratorService(Path folder,String scope){this(folder,scope,System::currentTimeMillis,System::nanoTime);}
    public ModeratorService(Path folder,String scope,LongSupplier wall,LongSupplier nano){this.store=new ModeratorStore(folder,scope);this.wall=wall;this.nano=nano;try{log=store.load();readable=true;if(log.active().isPresent())commit(log.recover());}catch(IOException|RuntimeException ex){readable=false;issue="Moderator archive unavailable; existing file retained.";}savedNano=nano.getAsLong();}
    public ModeratorLog log(){return log;}
    public String issue(){return issue;}
    public boolean ready(){return readable&&!closed;}
    public long elapsed(ModeratorLog.Session session){if(!session.active()||!timing||log.active().isEmpty()||!log.active().get().id().equals(session.id()))return session.elapsedMillis();long delta=Math.max(0,nano.getAsLong()-baseNano)/1_000_000L;try{return Math.max(session.elapsedMillis(),Math.addExact(baseElapsed,delta));}catch(ArithmeticException ex){return Long.MAX_VALUE;}}
    public Action start(String moderator,String note){return start(moderator,note,ModeratorLog.GENERAL);}
    public Action start(String moderator,String note,String category){var result=change(()->log.start(moderator,note,category,wall.getAsLong()),"Moderator session started.");if(result.saved){baseNano=nano.getAsLong();baseElapsed=0;timing=true;}return result;}
    public Action stop(){return stop(ModeratorLog.State.STOPPED);}
    public Action stop(String note){return stop(note,null);}
    public Action stop(String note,String category){var result=change(()->{var active=log.active().orElseThrow(()->new IllegalArgumentException("No moderator session is running."));return log.details(active.id(),note,category==null?active.category():category).stop(wall.getAsLong(),elapsed(active),ModeratorLog.State.STOPPED);},"Moderator session and note saved.");if(result.saved)timing=false;return result;}
    private Action stop(ModeratorLog.State reason){var result=change(()->{var active=log.active().orElseThrow(()->new IllegalArgumentException("No moderator session is running."));return log.stop(wall.getAsLong(),elapsed(active),reason);},"Moderator session stopped and saved.");if(result.saved)timing=false;return result;}
    public Action saveNote(String id,String note){return change(()->{var next=log;var active=log.active();if(active.isPresent())next=next.progress(wall.getAsLong(),elapsed(active.get()));return next.note(id,note);},"Moderator note saved.");}
    public Action saveDetails(String id,String note,String category){return change(()->{var next=log;var active=log.active();if(active.isPresent())next=next.progress(wall.getAsLong(),elapsed(active.get()));return next.details(id,note,category);},"Moderator note and category saved.");}
    public void tick(){if(ready()&&log.active().isPresent()&&nano.getAsLong()-savedNano>=30_000_000_000L){var active=log.active().get();change(()->log.progress(wall.getAsLong(),elapsed(active)),"");savedNano=nano.getAsLong();}}
    public void close(){if(ready()&&log.active().isPresent())stop(ModeratorLog.State.DISCONNECTED);closed=true;timing=false;}
    private Action change(Supplier<ModeratorLog> next,String message){if(!ready())return new Action(false,issue!=null?issue:"Moderator log is not open.");try{commit(next.get());return new Action(true,message);}catch(IllegalArgumentException ex){return new Action(false,ex.getMessage());}catch(IOException ex){issue="Could not save moderator log. Retry; previous records retained.";return new Action(false,issue);}}
    private void commit(ModeratorLog next)throws IOException{store.save(next);log=next;issue=null;savedNano=nano.getAsLong();}
}
