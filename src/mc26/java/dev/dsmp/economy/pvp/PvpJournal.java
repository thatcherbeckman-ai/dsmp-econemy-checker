package dev.dsmp.economy.pvp;

import java.util.*;

/** A fight journal. No payments, stakes, balances or settlement heuristics enter these records. */
public record PvpJournal(List<Session> sessions) {
    public static final int MAX_SESSIONS=500,MAX_FIGHTS=10_000;
    public enum Source { MANUAL, PLAYER_DEATH }
    public record Fight(String id,long time,String winner,String loser,Source source) {}
    public record Session(String id,String label,long startedAt,long updatedAt,long endedAt,boolean interrupted,List<Fight> fights) {
        public Session { fights=List.copyOf(fights); }
        public boolean active(){return endedAt==0;}
        public long elapsed(long now){return Math.max(0,(active()?Math.max(updatedAt,now):endedAt)-startedAt);}
        public List<Player> players(){
            var names=new TreeMap<String,String>();var counts=new HashMap<String,int[]>();
            for(var fight:fights){for(String name:List.of(fight.winner,fight.loser)){String key=name.toLowerCase(Locale.ROOT);names.putIfAbsent(key,name);counts.computeIfAbsent(key,k->new int[2]);}counts.get(fight.winner.toLowerCase(Locale.ROOT))[0]++;counts.get(fight.loser.toLowerCase(Locale.ROOT))[1]++;}
            var result=new ArrayList<Player>();for(var entry:names.entrySet()){var count=counts.get(entry.getKey());result.add(new Player(entry.getValue(),count[0],count[1]));}
            result.sort(Comparator.comparingInt(Player::wins).reversed().thenComparingInt(Player::losses).thenComparing(Player::name,String.CASE_INSENSITIVE_ORDER));return List.copyOf(result);
        }
    }
    public record Player(String name,int wins,int losses) {}
    public PvpJournal { sessions=List.copyOf(sessions);validate(sessions); }
    public static PvpJournal empty(){return new PvpJournal(List.of());}
    public Optional<Session> active(){return sessions.stream().filter(Session::active).findFirst();}
    public PvpJournal start(String label,long now){
        if(active().isPresent())throw new IllegalArgumentException("Stop the current session first.");
        if(sessions.size()>=MAX_SESSIONS)throw new IllegalArgumentException("Session archive is full. Back up the journal before starting a new archive.");
        if(now<1)throw new IllegalArgumentException("Invalid session time.");
        label=label==null?"":label.trim();if(label.isEmpty())label="PvP session "+(sessions.size()+1);checkLabel(label);
        var result=new ArrayList<>(sessions);result.addFirst(new Session(UUID.randomUUID().toString(),label,now,now,0,false,List.of()));return new PvpJournal(result);
    }
    public PvpJournal record(String winner,String loser,Source source,long now){
        var current=active().orElseThrow(()->new IllegalArgumentException("Start a session before recording fights."));
        if(totalFights()>=MAX_FIGHTS)throw new IllegalArgumentException("Fight archive is full. No older records have been removed.");
        checkName(winner);checkName(loser);if(winner.equalsIgnoreCase(loser))throw new IllegalArgumentException("Winner and defeated player must be different.");
        var fights=new ArrayList<>(current.fights);long at=Math.max(current.updatedAt,now);fights.add(new Fight(UUID.randomUUID().toString(),at,winner,loser,Objects.requireNonNull(source)));
        return replace(new Session(current.id,current.label,current.startedAt,at,0,false,fights));
    }
    public PvpJournal checkpoint(long now){var current=active();if(current.isEmpty()||now<=current.get().updatedAt)return this;var s=current.get();return replace(new Session(s.id,s.label,s.startedAt,now,0,false,s.fights));}
    public PvpJournal stop(long now,boolean interrupted){var s=active().orElseThrow(()->new IllegalArgumentException("No active session."));long end=Math.max(s.updatedAt,now);return replace(new Session(s.id,s.label,s.startedAt,end,end,interrupted,s.fights));}
    public PvpJournal recover(){return active().map(s->stop(s.updatedAt,true)).orElse(this);}
    public int totalFights(){return sessions.stream().mapToInt(s->s.fights.size()).sum();}
    private PvpJournal replace(Session session){var copy=new ArrayList<>(sessions);for(int i=0;i<copy.size();i++)if(copy.get(i).id.equals(session.id)){copy.set(i,session);return new PvpJournal(copy);}throw new IllegalArgumentException("Session not found.");}
    private static void checkName(String name){if(name==null||!name.matches("[A-Za-z0-9_]{1,16}"))throw new IllegalArgumentException("Use Minecraft player names (1-16 letters, digits or underscores).");}
    private static void checkLabel(String label){if(label==null||label.isBlank()||label.length()>48||label.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Use a session name of 1-48 characters.");}
    private static void validate(List<Session> sessions){
        if(sessions.size()>MAX_SESSIONS)throw new IllegalArgumentException("Too many sessions.");var ids=new HashSet<String>();int count=0,active=0;
        for(var s:sessions){if(s==null)throw new IllegalArgumentException("Missing session.");uuid(s.id,ids);checkLabel(s.label);if(s.startedAt<1||s.updatedAt<s.startedAt||s.endedAt<0||s.endedAt!=0&&s.endedAt!=s.updatedAt||s.interrupted&&s.active())throw new IllegalArgumentException("Invalid session times.");if(s.active()&&++active>1)throw new IllegalArgumentException("Multiple active sessions.");long previous=s.startedAt;for(var f:s.fights){if(f==null)throw new IllegalArgumentException("Missing fight.");uuid(f.id,ids);checkName(f.winner);checkName(f.loser);if(f.winner.equalsIgnoreCase(f.loser)||f.source==null||f.time<previous||f.time>s.updatedAt)throw new IllegalArgumentException("Invalid fight record.");previous=f.time;if(++count>MAX_FIGHTS)throw new IllegalArgumentException("Too many fights.");}}
    }
    private static void uuid(String id,Set<String> ids){if(id==null||!UUID.fromString(id).toString().equals(id)||!ids.add(id))throw new IllegalArgumentException("Invalid or duplicate record ID.");}
    public static String duration(long millis){long seconds=Math.max(0,millis)/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);}
}
