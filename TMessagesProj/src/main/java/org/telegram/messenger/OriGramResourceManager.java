package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import java.io.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Explicit foreground fetch of public, data-only resources from our catalogue.
 * No join, bot token, external URL requests, executable payloads or chat uploads.
 * Telegram cache is only a transfer staging area; committed music is app-private. */
public final class OriGramResourceManager implements NotificationCenter.NotificationCenterDelegate {
    public static final String CHANNEL="OriGram_Resource_Manager";
    private static final long MAX_BYTES=12L*1024*1024;
    private static final Pattern HEADER=Pattern.compile("OriGramResourceV1 pvs\\.music\\.([a-z_]+) ([1-9][0-9]{0,8})");
    private static final String[] ROLES={"menu","battle","battle_alt","boss","night","fog","water","shop","finale"};
    private final Context app;
    private final int account;
    private final SharedPreferences prefs;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ArrayList<Entry> queue=new ArrayList<>();
    private boolean running,observing;
    private volatile int generation;
    private int request,done,failed;
    private long channelId;
    private Entry active;
    private String attach;
    private Listener listener;
    private final Runnable timeout=()->finish("TIMEOUT");
    public interface Listener {void changed(String status,boolean running);}
    private static final class Entry {
        final String role,credit,license,source;
        final int version;
        final TLRPC.Message message;
        final TLRPC.Document doc;
        Entry(String role,int version,String credit,String license,String source,TLRPC.Message message,TLRPC.Document doc){
            this.role=role;this.version=version;this.credit=credit;this.license=license;this.source=source;
            this.message=message;this.doc=doc;
        }
    }
    public OriGramResourceManager(Context context,int account){
        app=context.getApplicationContext();this.account=account;prefs=preferences(app);
    }
    private static SharedPreferences preferences(Context c){
        return c.getSharedPreferences("origram_resource_manager_v1",Context.MODE_PRIVATE);
    }
    private static File root(Context c){return new File(c.getFilesDir(),"origram_resources/pvs_music");}
    private static boolean roleValid(String role){return Arrays.asList(ROLES).contains(role);}
    public static File localMusic(Context c,String role){
        if(!roleValid(role))return null;
        String name=preferences(c).getString(role+".file","");
        if(name==null||!name.matches(Pattern.quote(role)+"_[0-9]+_[0-9]+\\.(ogg|mp3)"))return null;
        File file=new File(root(c),name);
        return file.isFile()&&file.length()>0&&file.length()<=MAX_BYTES?file:null;
    }
    public static String credits(Context c){
        StringBuilder out=new StringBuilder();SharedPreferences p=preferences(c);
        for(String role:ROLES){
            if(localMusic(c,role)==null)continue;
            String value=p.getString(role+".credit","");
            if(value!=null&&!value.isEmpty())out.append("\n").append(role).append(": ").append(value).append("\n");
        }
        return out.toString();
    }
    private boolean valid(){return UserConfig.isValidAccount(account)&&UserConfig.getInstance(account).isClientActivated()&&UserConfig.selectedAccount==account;}
    private void report(String status){if(listener!=null)listener.changed(status,running);}
    private void arm(long delay){main.removeCallbacks(timeout);main.postDelayed(timeout,delay);}
    public void start(Listener callback){
        if(running)return;
        listener=callback;done=failed=0;queue.clear();generation++;running=true;
        if(!valid()){finish("ACCOUNT_UNAVAILABLE");return;}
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
            input.channel_id=chat.id;input.access_hash=chat.access_hash;req.peer=input;req.limit=100;
            report("CATALOG");arm(30000);
            request=ConnectionsManager.getInstance(account).sendRequest(req,(response,error)->AndroidUtilities.runOnUIThread(()->{
                if(!running||ticket!=generation)return;
                request=0;
                if(!valid()||!(response instanceof TLRPC.messages_Messages)){finish("CATALOG_UNAVAILABLE");return;}
                HashMap<String,Entry> latest=new HashMap<>();
                for(TLRPC.Message item:((TLRPC.messages_Messages)response).messages){
                    Entry e=parse(item,channelId);
                    if(e==null)continue;
                    Entry previous=latest.get(e.role);
                    if(previous==null||e.version>previous.version||e.version==previous.version&&e.message.id>previous.message.id)latest.put(e.role,e);
                }
                for(String role:ROLES){
                    Entry e=latest.get(role);
                    if(e==null)continue;
                    if(localMusic(app,role)!=null&&e.version<=prefs.getInt(role+".version",0))continue;
                    queue.add(e);
                }
                if(latest.isEmpty()){finish("NO_TAGGED_TRACKS");return;}
                if(queue.isEmpty()){finish("UP_TO_DATE");return;}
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
        String[] lines=item.message.trim().split("\\r?\\n");
        if(lines.length!=4)return null;
        Matcher h=HEADER.matcher(lines[0].trim());
        if(!h.matches()||!roleValid(h.group(1)))return null;
        String credit=field(lines[1],"credit: "),license=field(lines[2],"license: "),source=field(lines[3],"source: ");
        if(credit==null||credit.length()>250||license==null||source==null||source.length()>400||!source.startsWith("https://"))return null;
        if(!Arrays.asList("CC0 1.0","CC BY 3.0","CC BY 4.0","Public Domain").contains(license))return null;
        String name=FileLoader.getDocumentFileName(doc);
        if(name==null||!name.toLowerCase(Locale.ROOT).matches(".*\\.(ogg|mp3)"))return null;
        return new Entry(h.group(1),Integer.parseInt(h.group(2)),credit,license,source,item,doc);
    }
    private static String field(String line,String prefix){
        if(!line.startsWith(prefix))return null;
        String s=line.substring(prefix.length()).trim();return s.isEmpty()?null:s;
    }
    private void next(){
        if(!running)return;
        active=null;attach=null;
        if(!valid()){finish("ACCOUNT_UNAVAILABLE");return;}
        if(queue.isEmpty()){finish("UPDATED "+done+" / FAILED "+failed);return;}
        active=queue.remove(0);
        attach=FileLoader.getAttachFileName(active.doc);
        if(attach==null||attach.isEmpty()){failed++;next();return;}
        report("DOWNLOAD "+active.role);arm(120000);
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
            if(total>0)report("DOWNLOAD "+active.role+" "+Math.max(0,Math.min(100,100*((Number)args[1]).longValue()/total))+"%");
        }
    }
    private void copy(File source){
        final Entry e=active;final int ticket=generation;
        attach=null;arm(30000);report("VERIFY "+e.role);
        new Thread(()->{
            File temp=null,ready=null;
            try{
                if(source==null||!source.isFile()||source.length()!=e.doc.size)throw new IOException("size");
                File dir=root(app);
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("directory");
                temp=File.createTempFile("pvs_",".part",dir);
                String ext;
                try(BufferedInputStream in=new BufferedInputStream(new FileInputStream(source));FileOutputStream out=new FileOutputStream(temp)){
                    in.mark(4);byte[] magic=new byte[4];
                    if(in.read(magic)!=4)throw new IOException("header");
                    if(magic[0]=='O'&&magic[1]=='g'&&magic[2]=='g'&&magic[3]=='S')ext="ogg";
                    else if(magic[0]=='I'&&magic[1]=='D'&&magic[2]=='3'||(magic[0]&255)==255&&(magic[1]&224)==224)ext="mp3";
                    else throw new IOException("format");
                    in.reset();byte[] buffer=new byte[32768];long count=0;int n;
                    while((n=in.read(buffer))!=-1){
                        if(ticket!=generation)throw new IOException("cancelled");
                        count+=n;if(count>MAX_BYTES)throw new IOException("limit");out.write(buffer,0,n);
                    }
                    if(count!=e.doc.size)throw new IOException("size");
                    out.getFD().sync();
                }
                if(ticket!=generation)throw new IOException("cancelled");
                ready=new File(dir,e.role+"_"+e.version+"_"+e.message.id+"."+ext);
                if(!temp.renameTo(ready))throw new IOException("rename");
                final File result=ready;
                main.post(()->complete(ticket,e,result));ready=null;
            }catch(IOException|RuntimeException ex){
                main.post(()->complete(ticket,e,null));
            }finally{if(temp!=null)temp.delete();if(ready!=null)ready.delete();}
        },"OriGram-resource-copy").start();
    }
    private void complete(int ticket,Entry e,File result){
        if(ticket!=generation||!running||active!=e){return;}
        if(result!=null){
            boolean saved=prefs.edit().putString(e.role+".file",result.getName()).putInt(e.role+".version",e.version)
                    .putString(e.role+".credit",e.credit+" · "+e.license+"\n"+e.source).commit();
            if(saved){
                done++;
                // Explicit refresh only outside battle. Current ExoPlayer may
                // still own its open descriptor; Linux keeps that readable.
                File[] files=root(app).listFiles();
                if(files!=null)for(File old:files)if(!old.equals(result)&&old.getName().matches(Pattern.quote(e.role)+"_[0-9]+_[0-9]+\\.(ogg|mp3)"))old.delete();
            }else {failed++;result.delete();}
        }else failed++;
        next();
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
