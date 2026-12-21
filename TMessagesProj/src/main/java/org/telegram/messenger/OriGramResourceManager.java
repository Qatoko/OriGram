package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import java.io.*;
import java.util.*;
import java.security.MessageDigest;
import org.telegram.messenger.OriGramMusicCatalog.Song;
import org.telegram.messenger.OriGramPvSPacks.Pack;

/** Explicit foreground fetch of public, data-only resources from our catalogue.
 * No join, bot token, external URL requests, executable payloads or chat uploads.
 * Telegram cache is only a transfer staging area; committed music is app-private. */
public final class OriGramResourceManager implements NotificationCenter.NotificationCenterDelegate {
    public static final String CHANNEL="OriGram_Resource_Manager";
    private static final long MAX_BYTES=12L*1024*1024;
    private final Context app;
    private final int account;
    private final SharedPreferences prefs;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ArrayList<Entry> queue=new ArrayList<>();
    private boolean running,observing;
    private volatile int generation;
    private int request,done,failed;
    private long channelId;
    private long downloadedBytes;
    /** Actual bytes reported by Telegram for the current attachment; main thread. */
    public long downloadedBytes(){return downloadedBytes;}
    private Entry active;
    private String attach;
    private Listener listener;
    private final Runnable timeout=()->finish("TIMEOUT");
    public interface Listener {void changed(String status,boolean running);}
    private static final class Entry {
        final Song song;
        final Pack pack;
        final TLRPC.Message message;
        final TLRPC.Document doc;
        Entry(Song song,TLRPC.Message message,TLRPC.Document doc){this(song,null,message,doc);}
        Entry(Song song,Pack pack,TLRPC.Message message,TLRPC.Document doc){
            this.song=song;this.pack=pack;this.message=message;this.doc=doc;
        }
        String title(){return pack==null?song.title:pack.name()+" v"+pack.version;}
    }
    public OriGramResourceManager(Context context,int account){
        app=context.getApplicationContext();this.account=account;prefs=preferences(app);
    }
    private static SharedPreferences preferences(Context c){
        return c.getSharedPreferences("origram_resource_manager_v1",Context.MODE_PRIVATE);
    }
    private static File root(Context c){return new File(c.getFilesDir(),"origram_resources/pvs_music");}
    private static File path(Context c,Song song){
        return new File(root(c),song.id+"_"+song.version+"_"+song.sha256+".ogg");
    }
    public static File localMusic(Context c,Song song){
        File packed=OriGramPvSPacks.file(c,Pack.MUSIC,song.packPath());
        if(packed!=null&&packed.length()==song.bytes)return packed;
        File file=path(c,song);
        return file.length()==song.bytes&&file.isFile()?file:null;
    }
    public static boolean packedMusic(Context c,Song song){
        File f=OriGramPvSPacks.file(c,Pack.MUSIC,song.packPath());
        return f!=null&&f.length()==song.bytes;
    }
    public boolean remove(Song song){
        return !running&&valid()&&path(app,song).delete();
    }
    public static String credits(Context c){
        StringBuilder out=new StringBuilder("Ondrosik — Instrumental Music Vol. 1 · "+OriGramMusicCatalog.LICENSE+"\n"+OriGramMusicCatalog.SOURCE+"\n");
        for(Song song:OriGramMusicCatalog.ALL)if(localMusic(c,song)!=null)
            out.append(song.credit).append(" · ").append(song.license).append("\n").append(song.source).append("\n");
        if(OriGramPvSPacks.installed(c,Pack.EFFECTS))
            out.append("\nComputer hum — dav0r · CC0 1.0\nhttps://freesound.org/people/dav0r/sounds/381258/\n")
               .append("800 Game Sound Effects · CC0 1.0 · full source list in the package licenses folder\n");
        return out.toString();
    }
    private boolean valid(){return UserConfig.isValidAccount(account)&&UserConfig.getInstance(account).isClientActivated()&&UserConfig.selectedAccount==account;}
    private void report(String status){if(listener!=null)listener.changed(status,running);}
    private void arm(long delay){main.removeCallbacks(timeout);main.postDelayed(timeout,delay);}
    public void start(String list,Listener callback){start(list,null,null,callback);}
    public void prepare(Set<Song> songs,Listener callback){
        start(null,new HashSet<>(songs),null,callback);
    }
    public void startPack(Pack pack,Listener callback){start(null,null,pack,callback);}
    private void start(String list,Set<Song> selected,Pack pack,Listener callback){
        if(running||list!=null&&!OriGramMusicCatalog.LISTS.contains(list))return;
        listener=callback;done=failed=0;downloadedBytes=0;queue.clear();generation++;running=true;
        if(!valid()){finish("ACCOUNT_UNAVAILABLE");return;}
        if(pack!=null&&OriGramPvSPacks.installed(app,pack)){finish("UP_TO_DATE");return;}
        report("RESOLVING @"+CHANNEL);arm(30000);
        final int ticket=generation;
        // Force resolution rather than trusting a cached username mapping.
        MessagesController.getInstance(account).getUserNameResolver().resolve(CHANNEL,null,true,peer->{
            if(!running||ticket!=generation)return;
            if(peer==null||peer>=0||!valid()){finish("CHANNEL_UNAVAILABLE");return;}
            TLRPC.Chat chat=MessagesController.getInstance(account).getChat(-peer);
            if(chat==null||!ChatObject.isChannel(chat)||chat.megagroup){finish("CHANNEL_UNAVAILABLE");return;}
            long pinned=prefs.getLong("channel_id",0);
            if(pinned!=0&&pinned!=chat.id){finish("CHANNEL_ID_CHANGED");return;}
            if(pinned==0&&!prefs.edit().putLong("channel_id",chat.id).commit()){finish("CACHE_ERROR");return;}
            channelId=chat.id;
            TLRPC.TL_messages_getHistory req=new TLRPC.TL_messages_getHistory();
            TLRPC.TL_inputPeerChannel input=new TLRPC.TL_inputPeerChannel();
            input.channel_id=chat.id;input.access_hash=chat.access_hash;req.peer=input;
            // offset_id is exclusive: request the exact public message, not the latest 100 posts.
            req.limit=pack==null?100:1;
            if(pack!=null)req.offset_id=pack.messageId+1;
            report("CATALOG");arm(30000);
            request=ConnectionsManager.getInstance(account).sendRequest(req,(response,error)->AndroidUtilities.runOnUIThread(()->{
                if(!running||ticket!=generation)return;
                request=0;
                if(!valid()||!(response instanceof TLRPC.messages_Messages)){finish("CATALOG_UNAVAILABLE");return;}
                if(pack!=null){
                    for(TLRPC.Message item:((TLRPC.messages_Messages)response).messages){
                        if(item==null||item.id!=pack.messageId||item.peer_id==null||item.peer_id.channel_id!=channelId)continue;
                        TLRPC.Document doc=MessageObject.getDocument(item);
                        if(doc!=null&&doc.size==pack.bytes){queue.add(new Entry(null,pack,item,doc));break;}
                    }
                    if(queue.isEmpty()){finish("PACK_MISSING_OR_SIZE_MISMATCH");return;}
                }else{
                    HashMap<String,Entry> latest=new HashMap<>();
                    for(TLRPC.Message item:((TLRPC.messages_Messages)response).messages){
                        Entry e=parse(item,channelId);
                        if(e!=null&&e.song.in(list))latest.putIfAbsent(e.song.id,e);
                    }
                    int missing=0;
                    for(Song song:OriGramMusicCatalog.ALL){
                        if(selected!=null&&!selected.contains(song)||!song.in(list)||localMusic(app,song)!=null)continue;
                        Entry e=latest.get(song.id);
                        if(e==null)missing++;else queue.add(e);
                    }
                    failed=missing;
                    if(queue.isEmpty()){finish(missing>0?"MISSING "+missing:"UP_TO_DATE");return;}
                }
                NotificationCenter center=NotificationCenter.getInstance(account);
                center.addObserver(this,NotificationCenter.fileLoaded);
                center.addObserver(this,NotificationCenter.fileLoadFailed);
                center.addObserver(this,NotificationCenter.fileLoadProgressChanged);
                observing=true;next();
            }));
        });
    }
    private static Entry parse(TLRPC.Message item,long channelId){
        if(item==null||item.id<=0||item.peer_id==null||item.peer_id.channel_id!=channelId||item.message==null)return null;
        TLRPC.Document doc=MessageObject.getDocument(item);
        if(doc==null||doc.size<=0||doc.size>MAX_BYTES)return null;
        Song song=OriGramMusicCatalog.match(item.message,doc.size);
        return song==null?null:new Entry(song,item,doc);
    }
    private void next(){
        if(!running)return;
        active=null;attach=null;
        if(!valid()){finish("ACCOUNT_UNAVAILABLE");return;}
        if(queue.isEmpty()){finish("UPDATED "+done+" / FAILED "+failed);return;}
        active=queue.remove(0);downloadedBytes=0;
        attach=FileLoader.getAttachFileName(active.doc);
        if(attach==null||attach.isEmpty()){failed++;next();return;}
        report("DOWNLOAD "+active.title());arm(120000);
        FileLoader loader=FileLoader.getInstance(account);
        File cached=loader.getPathToAttach(active.doc,true);
        if(cached!=null&&cached.isFile()&&cached.length()==active.doc.size){copy(cached);return;}
        loader.loadFile(active.doc,new MessageObject(account,active.message,false,false),FileLoader.PRIORITY_NORMAL,1);
    }
    @Override public void didReceivedNotification(int id,int eventAccount,Object... args){
        if(!running||eventAccount!=account||active==null||args.length==0||!Objects.equals(attach,args[0]))return;
        if(id==NotificationCenter.fileLoaded){
            if(args.length>1&&args[1] instanceof File)copy((File)args[1]);
            else {File file=FileLoader.getInstance(account).getPathToAttach(active.doc,true);copy(file);}
        }else if(id==NotificationCenter.fileLoadFailed){failed++;next();}
        else if(id==NotificationCenter.fileLoadProgressChanged&&args.length>=3&&args[1] instanceof Number&&args[2] instanceof Number){
            long total=((Number)args[2]).longValue();
            if(total>0){
                downloadedBytes=Math.max(0,Math.min(active.doc.size,((Number)args[1]).longValue()));
                arm(120000);
                report("DOWNLOAD "+active.title()+" "+Math.max(0,Math.min(100,100*((Number)args[1]).longValue()/total))+"%");
            }
        }
    }
    private void copy(File source){
        final Entry e=active;final int ticket=generation;
        if(source!=null&&source.isFile()&&source.length()==e.doc.size)downloadedBytes=e.doc.size;
        attach=null;arm(e.pack==null?30000:180000);report("VERIFY "+e.title());
        if(e.pack!=null){
            new Thread(()->{
                File staged=null;
                try{
                    staged=OriGramPvSPacks.stage(app,e.pack,source,()->ticket==generation);
                    final File result=staged;
                    main.post(()->complete(ticket,e,result));staged=null;
                }catch(Exception ex){
                    FileLog.e(ex);
                    main.post(()->complete(ticket,e,null));
                }finally{if(staged!=null)OriGramPvSPacks.delete(staged);}
            },"OriGram-pvs-pack").start();
            return;
        }
        new Thread(()->{
            File temp=null;
            try{
                if(source==null||!source.isFile()||source.length()!=e.doc.size)throw new IOException("size");
                File dir=root(app);
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("directory");
                temp=File.createTempFile("pvs_",".part",dir);
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                try(BufferedInputStream in=new BufferedInputStream(new FileInputStream(source));FileOutputStream out=new FileOutputStream(temp)){
                    byte[] buffer=new byte[32768];long count=0;int n;
                    while((n=in.read(buffer))!=-1){
                        if(ticket!=generation)throw new IOException("cancelled");
                        count+=n;if(count>MAX_BYTES)throw new IOException("limit");hash.update(buffer,0,n);out.write(buffer,0,n);
                    }
                    if(count!=e.doc.size)throw new IOException("size");
                    String digest=String.format(Locale.ROOT,"%064x",new java.math.BigInteger(1,hash.digest()));
                    if(!digest.equals(e.song.sha256))throw new IOException("sha256");
                    out.getFD().sync();
                }
                if(ticket!=generation)throw new IOException("cancelled");
                final File result=temp;
                main.post(()->complete(ticket,e,result));temp=null;
            }catch(IOException|RuntimeException|java.security.NoSuchAlgorithmException ex){
                main.post(()->complete(ticket,e,null));
            }finally{if(temp!=null)temp.delete();}
        },"OriGram-resource-copy").start();
    }
    private void complete(int ticket,Entry e,File result){
        if(ticket!=generation||!running||active!=e||!valid()){
            cleanup(e,result);
            if(ticket==generation&&running)finish("ACCOUNT_UNAVAILABLE");
            return;
        }
        if(e.pack!=null){
            if(result!=null&&OriGramPvSPacks.commit(app,e.pack,result))done++;
            else failed++;
            // If renamed, the old staging path no longer exists. Concurrent install also cleans up.
            cleanup(e,result);
        }else if(result!=null&&result.renameTo(path(app,e.song)))done++;
        else {failed++;cleanup(e,result);}
        next();
    }
    private void cleanup(Entry e,File result){
        if(result==null)return;
        if(e.pack==null)result.delete();
        else Utilities.globalQueue.postRunnable(()->OriGramPvSPacks.delete(result));
    }
    /** Call on a worker with no active game or installer. Does not remove shared Telegram cache. */
    public static boolean clearLocalGameResources(Context context){
        boolean ok=OriGramPvSPacks.clearInstalled(context);
        File music=root(context);OriGramPvSPacks.delete(music);
        return ok&&!music.exists();
    }
    public boolean running(){return running;}
    public void cancel(){if(running)finish("CANCELLED");}
    private void finish(String status){
        running=false;generation++;main.removeCallbacks(timeout);
        if(request!=0){ConnectionsManager.getInstance(account).cancelRequest(request,true);request=0;}
        if(observing){
            NotificationCenter center=NotificationCenter.getInstance(account);
            center.removeObserver(this,NotificationCenter.fileLoaded);
            center.removeObserver(this,NotificationCenter.fileLoadFailed);
            center.removeObserver(this,NotificationCenter.fileLoadProgressChanged);
            observing=false;
        }
        // Do not cancel a shared Telegram cache transfer that another UI may own.
        queue.clear();active=null;attach=null;report(status);listener=null;
    }
}
