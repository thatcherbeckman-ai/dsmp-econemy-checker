package dev.dsmp.economy.history;

import dev.dsmp.economy.core.Ledger;
import java.math.BigInteger;
import java.util.*;

/** Immutable, read-only projection of already-saved in-game results. */
public final class PlayerHistory {
    public record Row(int rank,String name,long net,int retainedEntries) {}
    public record Point(long time,BigInteger cents) {}
    public record Chart(List<Point> points,List<Ledger.Bet> entries,BigInteger opening,long net) {
        public Chart { points=List.copyOf(points);entries=List.copyOf(entries); }
    }
    private final List<Row> rows;
    private final Map<String,List<Ledger.Bet>> entries;
    private PlayerHistory(List<Row> rows,Map<String,List<Ledger.Bet>> entries){this.rows=List.copyOf(rows);this.entries=Map.copyOf(entries);}
    public static PlayerHistory from(Ledger.Snapshot snapshot){
        var baselines=new HashMap<String,Long>();if(snapshot.displayBaselines()!=null)for(var p:snapshot.displayBaselines())baselines.put(key(p.player()),p.cents());
        var retained=new HashMap<String,List<Ledger.Bet>>();var oldestFirst=new ArrayList<>(snapshot.bets());Collections.reverse(oldestFirst);
        for(var entry:oldestFirst)retained.computeIfAbsent(key(entry.player()),k->new ArrayList<>()).add(entry);
        var players=new ArrayList<Ledger.PlayerNet>();for(var p:snapshot.players())players.add(new Ledger.PlayerNet(p.player(),Math.subtractExact(p.cents(),baselines.getOrDefault(key(p.player()),0L))));
        players.sort(Comparator.comparingLong(Ledger.PlayerNet::cents).reversed().thenComparing(Ledger.PlayerNet::player,String.CASE_INSENSITIVE_ORDER));
        var rows=new ArrayList<Row>();for(var p:players)rows.add(new Row(rows.size()+1,p.player(),p.cents(),retained.getOrDefault(key(p.player()),List.of()).size()));
        retained.replaceAll((k,v)->List.copyOf(v));return new PlayerHistory(rows,retained);
    }
    public List<Row> rows(){return rows;}
    public List<Row> find(String query){String q=query==null?"":query.strip().toLowerCase(Locale.ROOT);return q.isEmpty()?rows:rows.stream().filter(row->key(row.name).contains(q)).toList();}
    public Optional<Row> player(String name){if(name==null)return Optional.empty();return rows.stream().filter(row->row.name.equalsIgnoreCase(name)).findFirst();}
    public Chart chart(Row row){
        var saved=entries.getOrDefault(key(row.name),List.of());BigInteger sum=BigInteger.ZERO;for(var entry:saved)sum=sum.add(BigInteger.valueOf(entry.playerDelta()));
        BigInteger opening=BigInteger.valueOf(row.net).subtract(sum),value=opening;var points=new ArrayList<Point>();
        if(!saved.isEmpty()){points.add(new Point(saved.getFirst().time(),opening));for(var entry:saved){value=value.add(BigInteger.valueOf(entry.playerDelta()));points.add(new Point(entry.time(),value));}}
        var newestFirst=new ArrayList<>(saved);Collections.reverse(newestFirst);return new Chart(points,newestFirst,opening,row.net);
    }
    public long up(){return rows.stream().filter(row->row.net>0).count();}
    public long down(){return rows.stream().filter(row->row.net<0).count();}
    public static int scroll(int current,double wheel,int count,int visible){if(!Double.isFinite(wheel)||wheel==0)return clamp(current,count,visible);long next=(long)current+(wheel<0?3:-3);return clamp((int)Math.clamp(next,0,Integer.MAX_VALUE),count,visible);}
    public static int clamp(int offset,int count,int visible){return Math.clamp(offset,0,Math.max(0,count-Math.max(1,visible)));}
    private static String key(String name){return name.toLowerCase(Locale.ROOT);}
}
