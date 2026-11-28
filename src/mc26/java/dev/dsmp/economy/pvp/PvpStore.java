package dev.dsmp.economy.pvp;

import com.google.gson.Gson;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import dev.dsmp.economy.design.DesignFiles;

/** Bounded, account/server-scoped storage with atomic replacement. */
public final class PvpStore {
    private static final Gson JSON=new Gson();private static final int MAX_BYTES=2_097_152;
    private record Data(int version,PvpJournal journal){}
    private final Path file;
    public PvpStore(Path folder,String scope){if(scope==null||scope.isBlank())throw new IllegalArgumentException("Missing PvP scope.");try{file=folder.resolve(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(scope.getBytes(StandardCharsets.UTF_8)))+".json");}catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}}
    public Path path(){return file;}
    public PvpJournal load()throws IOException{
        if(Files.isSymbolicLink(file.getParent())||Files.isSymbolicLink(file))throw new IOException("PvP journal path is a symbolic link.");
        if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return PvpJournal.empty();
        if(!Files.isRegularFile(file)||Files.size(file)>MAX_BYTES)throw new IOException("Invalid PvP journal file.");
        try{var data=JSON.fromJson(Files.readString(file),Data.class);if(data==null||data.version!=1||data.journal==null)throw new IllegalArgumentException("Unsupported journal.");return new PvpJournal(data.journal.sessions());}catch(RuntimeException ex){throw new IOException("PvP journal unreadable; original retained.",ex);}
    }
    public void save(PvpJournal journal)throws IOException{String text=JSON.toJson(new Data(1,journal));if(text.getBytes(StandardCharsets.UTF_8).length+1>MAX_BYTES)throw new IOException("PvP journal is full; older records retained.");DesignFiles.write(file,text);}
}
