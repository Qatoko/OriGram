package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogCell;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.Locale;

public final class OriGramAvatarExceptionsDialog {
    private final Context context;
    private final int account;
    private final Theme.ResourcesProvider provider;
    private final boolean ru;
    private final Runnable changed;
    private final MessagesController controller;
    private AlertDialog manager;
    private Adapter managerAdapter;
    private static int dp(float v){return AndroidUtilities.dp(v);}
    private String tr(String r,String e){return ru?r:e;}
    private int color(int key){return Theme.getColor(key,provider);}
    private OriGramAvatarExceptionsDialog(Context context,int account,Theme.ResourcesProvider provider,boolean ru,Runnable changed){
        this.context=context;this.account=account;this.provider=provider;this.ru=ru;this.changed=changed;
        controller=MessagesController.getInstance(account);
    }
    public static void show(Context context,int account,Theme.ResourcesProvider provider,boolean ru,Runnable changed){
        new OriGramAvatarExceptionsDialog(context,account,provider,ru,changed).open();
    }
    private TLObject peer(long id){
        if(id==0||DialogObject.isEncryptedDialog(id))return null;
        return id>0?controller.getUser(id):controller.getChat(-id);
    }
    private String name(long id){
        TLObject peer=peer(id);
        if(peer instanceof TLRPC.User)return UserObject.getUserName((TLRPC.User)peer);
        if(peer instanceof TLRPC.Chat)return ((TLRPC.Chat)peer).title;
        return tr("Чат ","Chat ")+id;
    }
    private TextView button(String title,Runnable run){
        TextView text=new TextView(context);text.setText(title);text.setTextSize(15);
        text.setTextColor(color(Theme.key_featuredStickers_addButton));text.setGravity(Gravity.CENTER);
        text.setMinHeight(dp(48));text.setOnClickListener(v->run.run());return text;
    }
    private LinearLayout panel(){
        LinearLayout l=new LinearLayout(context);l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(12),dp(4),dp(12),dp(8));return l;
    }
    private ListView list(){
        ListView list=new ListView(context);list.setDivider(null);list.setCacheColorHint(Color.TRANSPARENT);
        return list;
    }
    private void open(){
        LinearLayout body=panel();body.addView(button(tr("＋ Добавить исключение","＋ Add exception"),this::pick),
                new LinearLayout.LayoutParams(-1,dp(48)));
        ListView list=list();
        managerAdapter=new Adapter(false,new LinkedHashSet<>());
        managerAdapter.items.addAll(OriGramAvatarExceptions.ids());list.setAdapter(managerAdapter);
        TextView empty=new TextView(context);empty.setText(tr("Нет индивидуальных форм","No individual shapes"));
        empty.setGravity(Gravity.CENTER);empty.setTextColor(color(Theme.key_dialogTextGray2));empty.setTextSize(14);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(context);
        frame.addView(list,new android.widget.FrameLayout.LayoutParams(-1,-1));
        frame.addView(empty,new android.widget.FrameLayout.LayoutParams(-1,-1));
        list.setEmptyView(empty);
        body.addView(frame,new LinearLayout.LayoutParams(-1,dp(300)));
        list.setOnItemClickListener((parent,view,position,id)->edit(Collections.singletonList(managerAdapter.items.get(position))));
        manager=new AlertDialog.Builder(context,provider).setTitle(tr("Индивидуальные формы","Individual shapes"))
                .setView(body).setPositiveButton(tr("Закрыть","Close"),null).show();
    }
    private void reload(){
        managerAdapter.items.clear();managerAdapter.items.addAll(OriGramAvatarExceptions.ids());managerAdapter.notifyDataSetChanged();
        changed.run();
    }
    private void error(){Toast.makeText(context,tr("Не удалось сохранить исключения. Лимит: ","Could not save exceptions. Limit: ")+OriGramAvatarExceptions.LIMIT,Toast.LENGTH_SHORT).show();}
    private void pick(){
        final LinkedHashSet<Long> all=new LinkedHashSet<>(), selected=new LinkedHashSet<>();
        for(TLRPC.Dialog dialog:new ArrayList<>(controller.getAllDialogs())){
            TLObject p=peer(dialog.id);
            if(OriGramAvatarExceptions.peerId(p)!=dialog.id||dialog.id==0)continue;
            if(p instanceof TLRPC.User&&((TLRPC.User)p).self)continue;
            all.add(dialog.id);
        }
        LinearLayout body=panel();EditText search=new EditText(context);search.setSingleLine(true);
        search.setTextSize(16);search.setTextColor(color(Theme.key_dialogTextBlack));search.setHintTextColor(color(Theme.key_dialogTextGray2));
        search.setHint(tr("Поиск чатов","Search chats"));
        body.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        ListView list=list();Adapter adapter=new Adapter(true,selected);adapter.items.addAll(all);list.setAdapter(adapter);
        body.addView(list,new LinearLayout.LayoutParams(-1,dp(300)));
        AlertDialog picker=new AlertDialog.Builder(context,provider).setTitle(tr("Выберите чаты","Select chats"))
                .setView(body).setNegativeButton(tr("Отмена","Cancel"),null)
                .setPositiveButton(tr("Выбрать","Select"),null).show();
        View positive=picker.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        Runnable update=()->{positive.setEnabled(!selected.isEmpty());positive.setAlpha(selected.isEmpty()?.45f:1f);
            if(positive instanceof TextView)((TextView)positive).setText(tr("Выбрать","Select")+" · "+selected.size());};
        update.run();
        list.setOnItemClickListener((parent,view,position,id)->{
            long did=adapter.items.get(position);
            if(!selected.remove(did))selected.add(did);
            adapter.notifyDataSetChanged();update.run();
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                String query=s.toString().trim().toLowerCase(Locale.ROOT);
                adapter.items.clear();
                for(long did:all){
                    TLObject p=peer(did);
                    String username=p instanceof TLRPC.User?((TLRPC.User)p).username:p instanceof TLRPC.Chat?((TLRPC.Chat)p).username:null;
                    if(query.isEmpty()||name(did).toLowerCase(Locale.ROOT).contains(query)
                            ||username!=null&&username.toLowerCase(Locale.ROOT).contains(query.startsWith("@")?query.substring(1):query))
                        adapter.items.add(did);
                }
                adapter.notifyDataSetChanged();
            }
            public void afterTextChanged(Editable s){}
        });
        positive.setOnClickListener(v->{if(selected.isEmpty())return;picker.dismiss();edit(new ArrayList<>(selected));});
    }
    private void edit(java.util.List<Long> ids){
        long first=ids.get(0);TLObject peer=peer(first);
        int type=OriGramAvatarShape.typeForPeer(peer);if(type<0)type=first<0?DialogCell.ORIGRAM_AVATAR_GROUP:DialogCell.ORIGRAM_AVATAR_PERSON;
        OriGramAvatarExceptions.Entry existing=OriGramAvatarExceptions.get(first);
        OriGramAvatarShape initial=existing!=null?existing.shape:OriGramAvatarShape.get(type);
        int radius=existing!=null?existing.radius:DialogCell.getOriGramTypedAvatarRadius(type);
        String title=ids.size()==1?name(first):tr("Выбрано чатов: ","Selected chats: ")+ids.size();
        OriGramAvatarShapeEditor.showDraft(context,provider,ru,type,title,initial,radius,(shape,r)->{
            if(OriGramAvatarExceptions.set(ids,shape,r))reload();else error();
        });
    }
    private void remove(long id){
        new AlertDialog.Builder(context,provider).setTitle(tr("Убрать исключение?","Remove exception?"))
                .setMessage(name(id)+"\n"+tr("Будет применена форма категории.","The category shape will apply."))
                .setNegativeButton(tr("Отмена","Cancel"),null).setPositiveButton(tr("Убрать","Remove"),(d,w)->{
                    if(OriGramAvatarExceptions.remove(id))reload();else error();
                }).show();
    }
    private final class Adapter extends BaseAdapter {
        final ArrayList<Long> items=new ArrayList<>();
        final boolean picker;final LinkedHashSet<Long> selected;
        Adapter(boolean picker,LinkedHashSet<Long> selected){this.picker=picker;this.selected=selected;}
        public int getCount(){return items.size();}
        public Object getItem(int position){return items.get(position);}
        public long getItemId(int position){return items.get(position);}
        public boolean hasStableIds(){return true;}
        public View getView(int position,View convert,ViewGroup parent){
            Row row=convert instanceof Row?(Row)convert:new Row(picker);row.bind(items.get(position));return row;
        }
        final class Row extends LinearLayout {
            final BackupImageView photo;
            final AvatarDrawable placeholder=new AvatarDrawable();
            final TextView title,subtitle;
            final CheckBox check;
            final TextView delete;
            long id;
            Row(boolean picker){
                super(OriGramAvatarExceptionsDialog.this.context);setGravity(Gravity.CENTER_VERTICAL);setPadding(dp(6),0,dp(6),0);
                setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,dp(60)));
                photo=new BackupImageView(context);photo.getImageReceiver().setCurrentAccount(account);
                photo.getImageReceiver().setSuppressOriGramAvatarSnow(true);
                addView(photo,new LinearLayout.LayoutParams(dp(42),dp(42)));
                LinearLayout labels=new LinearLayout(context);labels.setOrientation(VERTICAL);labels.setGravity(Gravity.CENTER_VERTICAL);labels.setPadding(dp(12),0,dp(6),0);
                title=new TextView(context);title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);title.setTextColor(color(Theme.key_dialogTextBlack));title.setTextSize(15);
                subtitle=new TextView(context);subtitle.setTextColor(color(Theme.key_dialogTextGray2));subtitle.setTextSize(12);
                labels.addView(title,new LinearLayout.LayoutParams(-1,-2));labels.addView(subtitle,new LinearLayout.LayoutParams(-1,-2));
                addView(labels,new LinearLayout.LayoutParams(0,-1,1));
                if(picker){
                    check=new CheckBox(context);check.setClickable(false);check.setFocusable(false);
                    addView(check,new LinearLayout.LayoutParams(dp(42),dp(48)));delete=null;
                }else{
                    check=null;delete=button("×",()->remove(id));
                    delete.setContentDescription(tr("Убрать исключение","Remove exception"));
                    delete.setFocusable(false);addView(delete,new LinearLayout.LayoutParams(dp(40),dp(48)));
                }
            }
            void bind(long id){
                this.id=id;TLObject p=peer(id);
                title.setText(name(id));
                if(p instanceof TLRPC.User)placeholder.setInfo(account,(TLRPC.User)p);
                else if(p instanceof TLRPC.Chat)placeholder.setInfo(account,(TLRPC.Chat)p);
                else placeholder.setInfo(id,name(id),null);
                OriGramAvatarExceptions.Entry e=OriGramAvatarExceptions.get(id);
                if(p!=null)OriGramAvatarShape.applyTo(photo.getImageReceiver(),p,dp(21),dp(21));
                else{
                    photo.getImageReceiver().setOriGramAvatarShape(e==null?null:e.shape);
                    photo.setRoundRadius(e!=null&&e.shape!=null?0:e==null?dp(21):Math.round(dp(21)*e.radius/28f));
                }
                if(p!=null)photo.setForUserOrChat(p,placeholder);else photo.setImageDrawable(placeholder);
                int type=OriGramAvatarShape.typeForPeer(p);
                subtitle.setText(e!=null?(e.shape==null?tr("Округление ","Rounding ")+Math.round(e.radius*100/28f)+"%":tr("Своя форма","Custom shape"))
                        :type>=0?OriGramAvatarShapeEditor.label(type,ru):"");
                if(check!=null)check.setChecked(selected.contains(id));
            }
        }
    }
}
