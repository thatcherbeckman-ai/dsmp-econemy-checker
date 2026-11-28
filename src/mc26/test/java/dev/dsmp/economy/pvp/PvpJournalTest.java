package dev.dsmp.economy.pvp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PvpJournalTest {
    @TempDir Path folder;
    @Test void startAndStopGateRecordsAndKeepIndependentArchives(){
        var empty=PvpJournal.empty();assertThrows(IllegalArgumentException.class,()->empty.record("Alex","Steve",PvpJournal.Source.MANUAL,10));
        var first=empty.start("Round one",100).record("Alex","Steve",PvpJournal.Source.MANUAL,200);assertEquals(0,empty.sessions().size());assertThrows(IllegalArgumentException.class,()->first.start("again",201));
        var saved=first.stop(300,false);assertEquals(200,saved.sessions().getFirst().elapsed(1_000_000));assertThrows(IllegalArgumentException.class,()->saved.record("Alex","Steve",PvpJournal.Source.MANUAL,400));
        var next=saved.start("Round two",400).record("Steve","Alex",PvpJournal.Source.PLAYER_DEATH,500);assertEquals(2,next.sessions().size());assertEquals("Alex",next.sessions().get(1).fights().getFirst().winner());assertEquals("Steve",next.active().orElseThrow().fights().getFirst().winner());assertEquals(300,next.active().orElseThrow().elapsed(700));
    }
    @Test void playerTotalsCountActualFightsAndMergeNameCase(){
        var s=PvpJournal.empty().start("Practice",100).record("Alex","Steve",PvpJournal.Source.MANUAL,200).record("steve","ALEX",PvpJournal.Source.MANUAL,300).record("Alex","Third",PvpJournal.Source.MANUAL,400).active().orElseThrow();
        assertEquals(List.of(new PvpJournal.Player("Alex",2,1),new PvpJournal.Player("Steve",1,1),new PvpJournal.Player("Third",0,1)),s.players());assertEquals(3,s.fights().size());
    }
    @Test void recoveryEndsAtLastCheckpointAndDoesNotCountOfflineTime(){
        var running=PvpJournal.empty().start("Practice",100).checkpoint(30_100);var restored=running.recover();assertTrue(restored.active().isEmpty());assertTrue(restored.sessions().getFirst().interrupted());assertEquals(30_000,restored.sessions().getFirst().elapsed(999_999));assertEquals(restored,restored.recover());assertEquals("25:01:01",PvpJournal.duration(90_061_000));
    }
    @Test void invalidPlayersAndClockRollbackCannotBreakHistory(){
        var current=PvpJournal.empty().start("",100);for(String name:new String[]{"","Bad name","name$","abcdefghijklmnopq","bad\nname"})assertThrows(IllegalArgumentException.class,()->current.record(name,"Steve",PvpJournal.Source.MANUAL,200));assertThrows(IllegalArgumentException.class,()->current.record("Steve","sTeVe",PvpJournal.Source.MANUAL,200));assertThrows(IllegalArgumentException.class,()->current.start("Bad\nname",300));
        var saved=current.record("Alex","Steve",PvpJournal.Source.MANUAL,90).stop(80,false);assertEquals(100,saved.sessions().getFirst().endedAt());assertEquals(100,saved.sessions().getFirst().fights().getFirst().time());
    }
    @Test void listsAreImmutableAndMalformedArchivesAreRejected(){
        var journal=PvpJournal.empty().start("Test",100);assertThrows(UnsupportedOperationException.class,()->journal.sessions().clear());assertThrows(UnsupportedOperationException.class,()->journal.active().orElseThrow().fights().clear());assertThrows(IllegalArgumentException.class,()->new PvpJournal(List.of(journal.sessions().getFirst(),journal.sessions().getFirst())));
        var s=journal.sessions().getFirst();assertThrows(IllegalArgumentException.class,()->new PvpJournal(List.of(new PvpJournal.Session(s.id(),s.label(),100,99,0,false,List.of()))));
    }
    @Test void roundTripAndAccountServerIsolation()throws Exception{
        var one=new PvpStore(folder,"server|account1");var two=new PvpStore(folder,"server|account2");var other=new PvpStore(folder,"other|account1");var journal=PvpJournal.empty().start("Practice",100).record("Alex","Steve",PvpJournal.Source.MANUAL,150).stop(200,false);one.save(journal);assertEquals(journal,one.load());assertEquals(PvpJournal.empty(),two.load());assertNotEquals(one.path(),other.path());
    }
    @Test void corruptOversizeAndSymlinkFilesAreNeverOverwritten()throws Exception{
        var store=new PvpStore(folder,"scope");Files.writeString(store.path(),"broken");assertThrows(IOException.class,store::load);assertEquals("broken",Files.readString(store.path()));Files.writeString(store.path()," ".repeat(2_097_153));assertThrows(IOException.class,store::load);assertThrows(IOException.class,()->store.save(PvpJournal.empty()));Files.delete(store.path());var target=folder.resolve("target");Files.writeString(target,"retained");Files.createSymbolicLink(store.path(),target);assertThrows(IOException.class,store::load);assertThrows(IOException.class,()->store.save(PvpJournal.empty()));assertEquals("retained",Files.readString(target));
    }
    @Test void unsupportedVersionsAndMalformedRecordsAreRetained()throws Exception{
        var store=new PvpStore(folder,"scope");for(String json:List.of("null","{}","{\"version\":2,\"journal\":{\"sessions\":[]}}","{\"version\":1,\"journal\":{\"sessions\":[null]}}")){Files.writeString(store.path(),json);assertThrows(IOException.class,store::load);assertEquals(json,Files.readString(store.path()));}
    }
    @Test void servicePersistsOnlyStartedSessionsAndStopsOnDisconnect()throws Exception{
        PvpSessions.close(1);assertFalse(PvpSessions.ready());PvpSessions.death("Alex","Steve",10);assertTrue(PvpSessions.journal().sessions().isEmpty());
        try{PvpSessions.open(folder,"scope",100);assertTrue(PvpSessions.ready());PvpSessions.death("Alex","Steve",200);assertTrue(PvpSessions.journal().sessions().isEmpty());PvpSessions.start("Fights",300);PvpSessions.death("Alex","Steve",400);PvpSessions.record("Steve","Alex",450);PvpSessions.tick(40_000);PvpSessions.close(40_100);PvpSessions.open(folder,"scope",50_000);assertTrue(PvpSessions.journal().active().isEmpty());assertEquals(2,PvpSessions.journal().totalFights());PvpSessions.death("Alex","Steve",60_000);assertEquals(2,PvpSessions.journal().totalFights());assertEquals(39_800,PvpSessions.journal().sessions().getFirst().elapsed(100_000));}finally{PvpSessions.close(100_000);}
    }
    @Test void failedSaveDoesNotApplyTheRecordAndRetryWorks()throws Exception{
        try{PvpSessions.open(folder,"scope",100);PvpSessions.start("Practice",200);var file=new PvpStore(folder,"scope").path();String before=Files.readString(file);Files.delete(file);Files.createDirectory(file);assertTrue(PvpSessions.record("Alex","Steve",300).contains("Could not save"));assertEquals(0,PvpSessions.journal().totalFights());Files.delete(file);Files.writeString(file,before);assertEquals("Fight saved.",PvpSessions.record("Alex","Steve",400));assertNull(PvpSessions.problem());assertEquals(1,new PvpStore(folder,"scope").load().totalFights());}finally{PvpSessions.close(500);}
    }
    @Test void badJournalKeepsServiceReadOnly()throws Exception{
        var file=new PvpStore(folder,"scope").path();Files.writeString(file,"corrupt");try{PvpSessions.open(folder,"scope",100);assertFalse(PvpSessions.ready());PvpSessions.start("Practice",200);PvpSessions.record("Alex","Steve",300);assertTrue(PvpSessions.journal().sessions().isEmpty());assertEquals("corrupt",Files.readString(file));}finally{PvpSessions.close(400);}
    }
    @Test void archiveLimitsRejectNewRecordsWithoutRemovingOldOnes(){
        var journal=PvpJournal.empty();for(int i=0;i<PvpJournal.MAX_SESSIONS;i++)journal=journal.start("Practice",100+i).stop(101+i,false);var full=journal;assertThrows(IllegalArgumentException.class,()->full.start("extra",2000));assertEquals(PvpJournal.MAX_SESSIONS,full.sessions().size());
        var fights=new ArrayList<PvpJournal.Fight>();for(int i=0;i<PvpJournal.MAX_FIGHTS;i++)fights.add(new PvpJournal.Fight(UUID.randomUUID().toString(),100+i,"Alex","Steve",PvpJournal.Source.MANUAL));
        var record=new PvpJournal.Session(UUID.randomUUID().toString(),"Full",100,100+PvpJournal.MAX_FIGHTS,0,false,fights);var fullFights=new PvpJournal(List.of(record));assertThrows(IllegalArgumentException.class,()->fullFights.record("Alex","Steve",PvpJournal.Source.MANUAL,20_000));assertEquals(PvpJournal.MAX_FIGHTS,fullFights.totalFights());
    }
}
