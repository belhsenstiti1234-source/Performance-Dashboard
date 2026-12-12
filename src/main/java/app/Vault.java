package app;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

// Only the refresh token crosses stdin. Never put secrets in command-line arguments.
final class Vault {
    final Path path;
    Vault(Path db){path=db.resolveSibling(".dashboard-session");}
    boolean exists(){return Files.isRegularFile(path);}
    void clear() throws IOException {Files.deleteIfExists(path);}
    String read()throws Exception {return protect(Files.readString(path),false);}
    void save(String value)throws Exception {
        String encrypted=protect(value,true);
        Path tmp=Files.createTempFile(path.getParent(),"session",".tmp");
        try{
            Files.writeString(tmp,encrypted);
            Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    static String protect(String input,boolean encrypt)throws Exception{
        String script="$ErrorActionPreference='Stop'; $s=[Console]::ReadLine(); "+
            (encrypt?"ConvertFrom-SecureString (ConvertTo-SecureString $s -AsPlainText -Force)"
                    :"[System.Net.NetworkCredential]::new('',(ConvertTo-SecureString $s)).Password");
        var exe=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe");
        var p=new ProcessBuilder(exe.toString(),"-NoProfile","-NonInteractive","-Command",script)
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try{
            try(var out=p.getOutputStream()){out.write((input+"\r\n").getBytes(StandardCharsets.US_ASCII));}
            if(!p.waitFor(12,TimeUnit.SECONDS)||p.exitValue()!=0) throw new IOException();
            String result=new String(p.getInputStream().readAllBytes(),StandardCharsets.US_ASCII).strip();
            if(result.isBlank()||result.contains("\n"))throw new IOException();
            return result;
        }finally{p.destroyForcibly();}
    }
}
