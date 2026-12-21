package org.telegram.messenger;

import android.content.Context;
import java.io.*;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Immutable, authenticated data packages. Telegram downloads are staging only.
 * A version becomes visible only after its complete archive has been checked and extracted. */
public final class OriGramPvSPacks {
    public enum Pack {
        EFFECTS(13,2,30318861L,30537841L,879,"b844dc7d86b4d946b7aed5e4469c26f40387527c48373cacc75af7ca7454dfc2"),
        MUSIC(15,1,159508296L,159498922L,59,"43e2f4e569993ffc991a2bc9c4b8e77f2b42940fb81ca5e7c96e15dd8286fa57"),
        MODELS(17,1,14607L,30914L,2,"b76efb119110b565306249bf384f67d95f11b2a63bed83a3fa2c3f40c84af553");
        public final int messageId,version,entries;
        public final long bytes,unpackedBytes;
        public final String sha256;
        Pack(int messageId,int version,long bytes,long unpackedBytes,int entries,String sha256){
            this.messageId=messageId;this.version=version;this.bytes=bytes;
            this.unpackedBytes=unpackedBytes;this.entries=entries;this.sha256=sha256;
        }
    }
    interface Current { boolean valid(); }
    private OriGramPvSPacks(){}
    private static File root(Context c){return new File(c.getFilesDir(),"origram_resources/pvs_packs");}
    private static File destination(Context c,Pack pack){
        return new File(root(c),pack.name().toLowerCase(Locale.ROOT)+"_"+pack.version+"_"+pack.sha256);
    }
    public static File directory(Context c,Pack pack){
        File dir=destination(c,pack);
        return new File(dir,".ready").isFile()?dir:null;
    }
    public static boolean installed(Context c,Pack pack){return directory(c,pack)!=null;}
    public static File file(Context c,Pack pack,String relative){
        File dir=directory(c,pack);
        if(dir==null)return null;
        File file=new File(dir,relative);
        try{
            if(!file.getCanonicalPath().startsWith(dir.getCanonicalPath()+File.separator))return null;
        }catch(IOException e){return null;}
        return file.isFile()?file:null;
    }
    /** Remove committed data versions only; never touch another installer's temporary stage. */
    static synchronized boolean clearInstalled(Context c){
        File dir=root(c);File[] children=dir.listFiles();if(children==null)return !dir.exists();
        boolean ok=true;
        for(File child:children){
            String name=child.getName();
            if(!name.matches("[a-z_]+_[0-9]+_[a-f0-9]{64}"))continue;
            delete(child);if(child.exists())ok=false;
        }
        return ok;
    }
    static void delete(File file){
        if(file==null)return;
        if(file.isDirectory()){
            File[] children=file.listFiles();
            if(children!=null)for(File child:children)delete(child);
        }
        file.delete();
    }
    private static void check(Current current)throws IOException{
        if(!current.valid())throw new IOException("cancelled");
    }
    private static boolean allowed(Pack pack,String name){
        if(name.startsWith("/")||name.indexOf('\\')>=0||name.indexOf(':')>=0)return false;
        for(String part:name.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))return false;
        if(pack==Pack.MODELS)return name.equals("manifest.json")||name.equals("models/plukh.fvp");
        if(name.equals("manifest.json")||name.equals("README.txt"))return true;
        if(name.startsWith("licenses/")&&name.endsWith(".txt"))return true;
        if(pack==Pack.MUSIC)return name.startsWith("music/")&&name.endsWith(".ogg");
        return name.equals("library_index.json")||name.equals("candidate_events.json")
                ||((name.startsWith("sfx/")||name.startsWith("ambient/")||name.startsWith("library/"))&&name.endsWith(".ogg"));
    }
    static File stage(Context context,Pack pack,File source,Current current)throws Exception{
        if(source==null||!source.isFile()||source.length()!=pack.bytes)throw new IOException("archive size");
        File root=root(context);
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("directory");
        File zip=null,dir=null;
        boolean complete=false;
        try{
            zip=File.createTempFile("pvs_zip_",".part",root);
            byte[] buffer=new byte[32768];
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new BufferedInputStream(new FileInputStream(source));FileOutputStream out=new FileOutputStream(zip)){
                long size=0;int n;
                while((n=in.read(buffer))!=-1){
                    check(current);size+=n;
                    if(size>pack.bytes)throw new IOException("archive limit");
                    hash.update(buffer,0,n);out.write(buffer,0,n);
                }
                if(size!=pack.bytes)throw new IOException("archive size");
            }
            String digest=String.format(Locale.ROOT,"%064x",new java.math.BigInteger(1,hash.digest()));
            if(!pack.sha256.equals(digest))throw new IOException("archive SHA-256");
            check(current);
            dir=File.createTempFile("pvs_stage_",".tmp",root);
            if(!dir.delete()||!dir.mkdir())throw new IOException("stage directory");
            String prefix=dir.getCanonicalPath()+File.separator;
            HashSet<String> names=new HashSet<>();
            long total=0;
            try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){
                ZipEntry entry;
                while((entry=in.getNextEntry())!=null){
                    check(current);
                    String name=entry.getName();
                    if(entry.isDirectory()||!allowed(pack,name)||!names.add(name)||names.size()>pack.entries)
                        throw new IOException("zip entry");
                    File outFile=new File(dir,name);
                    if(!outFile.getCanonicalPath().startsWith(prefix))throw new IOException("zip path");
                    File parent=outFile.getParentFile();
                    if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("zip directory");
                    long size=0;int n;
                    try(FileOutputStream out=new FileOutputStream(outFile)){
                        while((n=in.read(buffer))!=-1){
                            check(current);size+=n;total+=n;
                            if(total>pack.unpackedBytes||size>12L*1024*1024)throw new IOException("zip limit");
                            out.write(buffer,0,n);
                        }
                    }
                    if(size<=0||entry.getSize()>=0&&entry.getSize()!=size)throw new IOException("entry size");
                    in.closeEntry();
                }
            }
            if(total!=pack.unpackedBytes||names.size()!=pack.entries||!names.contains("manifest.json"))
                throw new IOException("incomplete pack");
            check(current);
            if(!new File(dir,".ready").createNewFile())throw new IOException("ready marker");
            complete=true;
            return dir;
        }finally{
            if(zip!=null)zip.delete();
            if(!complete)delete(dir);
        }
    }
    static synchronized boolean commit(Context c,Pack pack,File staged){
        if(staged==null)return false;
        if(installed(c,pack))return true;
        return staged.renameTo(destination(c,pack));
    }
}
