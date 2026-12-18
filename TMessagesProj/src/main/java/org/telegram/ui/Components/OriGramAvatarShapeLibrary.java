package org.telegram.ui.Components;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.FileLog;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.UUID;

/** Independent immutable snapshots: deleting a preset never changes applied avatars. */
public final class OriGramAvatarShapeLibrary {
    private static final String KEY="origram_avatar_shape_library_v1";
    public static final int LIMIT=64, NAME_LIMIT=48;
    private static ArrayList<Entry> entries;
    public static final class Entry {
        public final String id,name;
        public final OriGramAvatarShape shape;
        public final int radius;
        private Entry(String id,String name,OriGramAvatarShape shape,int radius) {
            this.id=id;this.name=name;this.shape=shape;this.radius=radius;
        }
    }
    private static void load(){
        if(entries!=null)return;
        entries=new ArrayList<>();
        String value=MessagesController.getGlobalMainSettings().getString(KEY,"[]");
        if(value.length()>300000)return;
        try{
            JSONArray array=new JSONArray(value);
            java.util.HashSet<String> ids=new java.util.HashSet<>();
            for(int i=0;i<array.length()&&entries.size()<LIMIT;i++){
                JSONObject o=array.optJSONObject(i);if(o==null)continue;
                String id=o.optString("id"),name=o.optString("name").trim();
                int radius=o.optInt("radius",-1);
                if(id.isEmpty()||id.length()>64||ids.contains(id)||name.isEmpty()||name.length()>NAME_LIMIT||radius<0||radius>28)continue;
                String encoded=o.optString("outline","");
                OriGramAvatarShape shape=OriGramAvatarShape.decode(encoded);
                if(!encoded.isEmpty()&&shape==null)continue;
                ids.add(id);entries.add(new Entry(id,name,shape,radius));
            }
        }catch(Exception ex){FileLog.e(ex);}
    }
    private static boolean persist(ArrayList<Entry> next){
        try{
            JSONArray array=new JSONArray();
            for(Entry entry:next){
                JSONObject o=new JSONObject();
                o.put("id",entry.id);o.put("name",entry.name);o.put("radius",entry.radius);
                o.put("outline",entry.shape==null?"":entry.shape.encode());array.put(o);
            }
            MessagesController.getGlobalMainSettings().edit().putString(KEY,array.toString()).apply();
            entries=next;
            return true;
        }catch(Exception ex){FileLog.e(ex);return false;}
    }
    public static synchronized ArrayList<Entry> list(){
        load();return new ArrayList<>(entries);
    }
    private static int index(String id){
        for(int i=0;i<entries.size();i++)if(entries.get(i).id.equals(id))return i;
        return -1;
    }
    public static synchronized boolean nameAvailable(String name,String except){
        load();if(name==null)return false;
        name=name.trim();
        if(name.isEmpty()||name.length()>NAME_LIMIT)return false;
        for(Entry entry:entries)
            if(!entry.id.equals(except)&&entry.name.equalsIgnoreCase(name))return false;
        return true;
    }
    public static synchronized boolean add(String name,OriGramAvatarShape shape,int radius){
        load();if(entries.size()>=LIMIT||!nameAvailable(name,null))return false;
        ArrayList<Entry> next=new ArrayList<>(entries);
        next.add(0,new Entry(UUID.randomUUID().toString(),name.trim(),shape,Math.max(0,Math.min(28,radius))));
        return persist(next);
    }
    /** Display order is reversed relative to the stored newest-first list. */
    public static synchronized boolean moveDisplay(String id,int position){
        load();int from=index(id);if(from<0||position<0||position>=entries.size())return false;
        int to=entries.size()-1-position;if(from==to)return true;
        ArrayList<Entry> next=new ArrayList<>(entries);Entry entry=next.remove(from);next.add(to,entry);return persist(next);
    }
    public static synchronized boolean rename(String id,String name){
        load();int i=index(id);if(i<0||!nameAvailable(name,id))return false;
        Entry old=entries.get(i);ArrayList<Entry> next=new ArrayList<>(entries);
        next.set(i,new Entry(id,name.trim(),old.shape,old.radius));
        return persist(next);
    }
    public static synchronized boolean remove(String id){
        load();int i=index(id);if(i<0)return false;
        ArrayList<Entry> next=new ArrayList<>(entries);next.remove(i);return persist(next);
    }
}
