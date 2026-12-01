package dev.dsmp.economy.lyrics;

import java.util.*;
import java.util.regex.Pattern;

/** Immutable bounded LRC data. Times come from the provider, never estimated from line counts. */
public record LyricsDocument(List<Line> lines,boolean instrumental) {
    public record Line(long millis,String text){}
    private static final Pattern STAMP=Pattern.compile("\\[(\\d{1,4}):([0-5]\\d)(?:[.:](\\d{1,3}))?]");
    private static final Pattern OFFSET=Pattern.compile("(?im)^\\[offset:([+-]?\\d{1,6})]\\s*$");
    public LyricsDocument{lines=List.copyOf(lines);if(lines.size()>4000)throw new IllegalArgumentException("Too many lyric lines");}
    public static LyricsDocument parse(String lrc,boolean instrumental){
        if(lrc==null)return new LyricsDocument(List.of(),instrumental);
        if(lrc.length()>400_000)throw new IllegalArgumentException("Lyrics too large");
        long offset=0;var offsetMatch=OFFSET.matcher(lrc);if(offsetMatch.find())offset=Math.clamp(Long.parseLong(offsetMatch.group(1)),-60_000,60_000);
        var sorted=new TreeMap<Long,String>();
        for(String raw:lrc.split("\\R",8001)){
            var match=STAMP.matcher(raw);var times=new ArrayList<Long>();int end=0;
            while(match.find()&&times.size()<20){String fraction=match.group(3);long ms=fraction==null?0:Long.parseLong((fraction+"00").substring(0,3));times.add(Math.max(0,Long.parseLong(match.group(1))*60_000+Long.parseLong(match.group(2))*1000+ms+offset));end=match.end();}
            if(times.isEmpty())continue;String text=clean(raw.substring(end));for(long time:times)sorted.put(time,text);
            if(sorted.size()>4000)throw new IllegalArgumentException("Too many lyric lines");
        }
        return new LyricsDocument(sorted.entrySet().stream().map(e->new Line(e.getKey(),e.getValue())).toList(),instrumental);
    }
    public static String clean(String text){return text.replaceAll("[\\p{Cc}\\p{Cf}§]","").strip().codePoints().limit(240).collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append).toString();}
    public int indexAt(long millis){int lo=0,hi=lines.size()-1,result=-1;while(lo<=hi){int mid=(lo+hi)>>>1;if(lines.get(mid).millis()<=millis){result=mid;lo=mid+1;}else hi=mid-1;}return result;}
    public static LyricsDocument empty(){return new LyricsDocument(List.of(),false);}
}
