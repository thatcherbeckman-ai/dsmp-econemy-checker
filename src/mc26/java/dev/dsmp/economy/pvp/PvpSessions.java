package dev.dsmp.economy.pvp;

import java.nio.file.Path;
import java.io.IOException;

/** Client-thread service, independent of economy tracking and payment processing. */
public final class PvpSessions {
    private static PvpJournal journal=PvpJournal.empty();private static PvpStore store;private static String problem;private static boolean writable;private static long checkpoint;
    private PvpSessions(){}
    public static void open(Path folder,String scope,long now){close(now);if(scope==null)return;store=new PvpStore(folder,scope);try{journal=store.load();writable=true;if(journal.active().isPresent())commit(journal.recover());}catch(IOException|RuntimeException ex){problem="PvP journal unavailable; existing file retained.";writable=false;}checkpoint=now;}
    public static PvpJournal journal(){return journal;}
    public static boolean ready(){return store!=null&&writable;}
    public static String problem(){return problem;}
    public static String start(String label,long now){return change(()->journal.start(label,now),"Session started. Record each fight result in PvP sessions.");}
    public static String stop(long now){return change(()->journal.stop(now,false),"Session stopped and saved.");}
    public static String record(String winner,String loser,long now){return change(()->journal.record(winner,loser,PvpJournal.Source.MANUAL,now),"Fight saved.");}
    public static void death(String winner,String loser,long now){if(!ready()||journal.active().isEmpty())return;change(()->journal.record(winner,loser,PvpJournal.Source.PLAYER_DEATH,now),"");}
    public static void tick(long now){if(ready()&&journal.active().isPresent()&&now-checkpoint>=30_000){change(()->journal.checkpoint(now),"");checkpoint=now;}}
    private static String change(java.util.function.Supplier<PvpJournal> next,String message){if(!ready())return problem!=null?problem:"Join your configured server to use PvP sessions.";try{commit(next.get());return message;}catch(IllegalArgumentException ex){return ex.getMessage();}catch(IOException ex){problem="Could not save PvP journal. Retry; unsaved changes were not applied.";return problem;}}
    private static void commit(PvpJournal next)throws IOException{store.save(next);journal=next;problem=null;}
    public static void close(long now){if(ready()&&journal.active().isPresent())stop(now);store=null;journal=PvpJournal.empty();problem=null;writable=false;checkpoint=0;}
}
