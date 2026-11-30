package dev.dsmp.economy.moderation;

import java.util.*;

/** Standalone moderator time-and-notes records. No game transactions enter this model. */
public record ModeratorLog(List<Session> sessions) {
    public static final int MAX_SESSIONS=1_000,MAX_NOTE=512;
    public enum State { RUNNING, STOPPED, DISCONNECTED, RECOVERED }
    public record Session(String id,String moderator,long startedAt,long updatedAt,long endedAt,long elapsedMillis,State state,String note) {
        public boolean active(){return state==State.RUNNING;}
    }
    public ModeratorLog {
        sessions=List.copyOf(sessions);if(sessions.size()>MAX_SESSIONS)throw new IllegalArgumentException("Moderator archive is full. Back it up before starting a separate archive.");
        int active=0;var ids=new HashSet<String>();for(var s:sessions){if(s==null||s.id==null||!UUID.fromString(s.id).toString().equals(s.id)||!ids.add(s.id))throw new IllegalArgumentException("Invalid moderator session ID.");
            if(s.moderator==null||!s.moderator.matches("[A-Za-z0-9_]{1,16}")||s.state==null||s.startedAt<1||s.updatedAt<s.startedAt||s.elapsedMillis<0||s.active()&&s.endedAt!=0||!s.active()&&s.endedAt!=s.updatedAt||s.active()&&++active>1)throw new IllegalArgumentException("Invalid moderator session.");checkNote(s.note);
        }
    }
    public static ModeratorLog empty(){return new ModeratorLog(List.of());}
    public Optional<Session> active(){return sessions.stream().filter(Session::active).findFirst();}
    public ModeratorLog start(String moderator,String note,long now){if(active().isPresent())throw new IllegalArgumentException("Stop the current moderator session first.");var copy=new ArrayList<>(sessions);copy.addFirst(new Session(UUID.randomUUID().toString(),moderator,now,now,0,0,State.RUNNING,note));return new ModeratorLog(copy);}
    public ModeratorLog progress(long now,long elapsed){var s=active().orElseThrow(()->new IllegalArgumentException("No moderator session is running."));return replace(new Session(s.id,s.moderator,s.startedAt,Math.max(s.updatedAt,now),0,Math.max(s.elapsedMillis,elapsed),State.RUNNING,s.note));}
    public ModeratorLog stop(long now,long elapsed,State reason){if(reason==null||reason==State.RUNNING)throw new IllegalArgumentException("Invalid stop reason.");var s=active().orElseThrow(()->new IllegalArgumentException("No moderator session is running."));long end=Math.max(s.updatedAt,now);return replace(new Session(s.id,s.moderator,s.startedAt,end,end,Math.max(s.elapsedMillis,elapsed),reason,s.note));}
    public ModeratorLog note(String id,String text){checkNote(text);var s=sessions.stream().filter(v->v.id.equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Moderator session not found."));return replace(new Session(s.id,s.moderator,s.startedAt,s.updatedAt,s.endedAt,s.elapsedMillis,s.state,text));}
    public ModeratorLog recover(){return active().map(s->stop(s.updatedAt,s.elapsedMillis,State.RECOVERED)).orElse(this);}
    private ModeratorLog replace(Session next){var copy=new ArrayList<>(sessions);for(int i=0;i<copy.size();i++)if(copy.get(i).id.equals(next.id)){copy.set(i,next);return new ModeratorLog(copy);}throw new IllegalArgumentException("Moderator session not found.");}
    private static void checkNote(String note){if(note==null||note.length()>MAX_NOTE||note.chars().anyMatch(c->Character.isISOControl(c)&&c!='\n'))throw new IllegalArgumentException("Use notes of at most 512 characters.");}
    public static String duration(long millis){long seconds=Math.max(0,millis)/1_000;return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);}
}
