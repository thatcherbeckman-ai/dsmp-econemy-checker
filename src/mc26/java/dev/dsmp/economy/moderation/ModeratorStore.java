package dev.dsmp.economy.moderation;

import com.google.gson.Gson;
import dev.dsmp.economy.design.DesignFiles;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.io.IOException;
import java.util.HexFormat;

/** Versioned local moderator archive, isolated by server and account. */
public final class ModeratorStore {
    private static final Gson JSON=new Gson();private static final int MAX_BYTES=2_097_152;
    private record Data(int version,ModeratorLog log){}
    private final Path file;
    public ModeratorStore(Path folder,String scope){if(scope==null||scope.isBlank())throw new IllegalArgumentException("Missing moderator scope.");try{file=folder.resolve(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(scope.getBytes(StandardCharsets.UTF_8)))+".json");}catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}}
    public Path path(){return file;}
    public ModeratorLog load()throws IOException{if(Files.isSymbolicLink(file)||Files.isSymbolicLink(file.getParent()))throw new IOException("Moderator log path is a symbolic link.");if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return ModeratorLog.empty();if(!Files.isRegularFile(file)||Files.size(file)>MAX_BYTES)throw new IOException("Invalid moderator log file.");try{var data=JSON.fromJson(Files.readString(file),Data.class);if(data==null||data.version<1||data.version>2||data.log==null)throw new IllegalArgumentException("Unsupported moderator archive.");return new ModeratorLog(data.log.sessions());}catch(RuntimeException ex){throw new IOException("Moderator archive unreadable; original retained.",ex);}}
    public void save(ModeratorLog log)throws IOException{String json=JSON.toJson(new Data(2,log));if(json.getBytes(StandardCharsets.UTF_8).length+1>MAX_BYTES)throw new IOException("Moderator archive is full; old sessions retained.");DesignFiles.write(file,json);}
}
