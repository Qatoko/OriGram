package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.FileLog;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.Iterator;

/** Local, peer-wide exceptions. Signed peer IDs distinguish users from chats. */
public final class OriGramAvatarExceptions {
    private static final String KEY="origram_avatar_peer_exceptions_v1";
    public static final int LIMIT=512;
    private static LinkedHashMap<Long,Entry> entries;
    public static final class Entry {
        public final OriGramAvatarShape shape;
        public final int radius;
        Entry(OriGramAvatarShape shape,int radius){this.shape=shape;this.radius=radius;}
    }
    public static long peerId(TLObject peer){
        if(OriGramAvatarShape.typeForPeer(peer)<0)return 0;
        if(peer instanceof TLGen_User)return ((TLGen_User)peer).id;
        if(peer instanceof TLGen_Chat)return -((TLGen_Chat)peer).id;
        return 0;
    }
    private static void load(){
        if(entries!=null)return;
        entries=new LinkedHashMap<>();
        String value=MessagesController.getGlobalMainSettings().getString(KEY,"{}");
        if(value.length()>2200000)return;
        try{
            JSONObject data=new JSONObject(value);
            Iterator<String> keys=data.keys();
            while(keys.hasNext()&&entries.size()<LIMIT){
                String key=keys.next();long id;
                try{id=Long.parseLong(key);}catch(NumberFormatException ex){continue;}
                JSONObject obj=data.optJSONObject(key);
                if(id==0||obj==null)continue;
                int radius=obj.optInt("radius",-1);if(radius<0||radius>28)continue;
                String encoded=obj.optString("outline","");
                OriGramAvatarShape shape=OriGramAvatarShape.decode(encoded);
                if(!encoded.isEmpty()&&shape==null)continue;
                entries.put(id,new Entry(shape,radius));
            }
        }catch(Exception ex){FileLog.e(ex);}
    }
    public static synchronized Entry get(TLObject peer){
        long id=peerId(peer);
        if(id==0)return null;
        load();return entries.get(id);
    }
    public static synchronized Entry get(long id){load();return entries.get(id);}
    public static synchronized ArrayList<Long> ids(){load();return new ArrayList<>(entries.keySet());}
    public static synchronized int count(){load();return entries.size();}
    private static boolean persist(LinkedHashMap<Long,Entry> next){
        try{
            JSONObject data=new JSONObject();
            for(java.util.Map.Entry<Long,Entry> item:next.entrySet()){
                JSONObject obj=new JSONObject();Entry e=item.getValue();
                obj.put("radius",e.radius);obj.put("outline",e.shape==null?"":e.shape.encode());
                data.put(Long.toString(item.getKey()),obj);
            }
            String serialized=data.toString();
            if(serialized.length()>2200000)return false;
            MessagesController.getGlobalMainSettings().edit().putString(KEY,serialized).apply();
            entries=next;return true;
        }catch(Exception ex){FileLog.e(ex);return false;}
    }
    public static synchronized boolean set(Collection<Long> ids,OriGramAvatarShape shape,int radius){
        load();LinkedHashMap<Long,Entry> next=new LinkedHashMap<>(entries);
        Entry entry=new Entry(shape,Math.max(0,Math.min(28,radius)));
        for(Long id:ids)if(id!=null&&id!=0)next.put(id,entry);
        return next.size()<=LIMIT&&persist(next);
    }
    public static synchronized boolean remove(long id){
        load();if(!entries.containsKey(id))return true;
        LinkedHashMap<Long,Entry> next=new LinkedHashMap<>(entries);next.remove(id);return persist(next);
    }
}
