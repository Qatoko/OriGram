package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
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

public final class OriGramAvatarExceptionsDialog {
    private final Context context;
    private final int account;
    private final Theme.ResourcesProvider provider;
    private final boolean ru;
    private final Runnable changed;
    private final MessagesController controller;
    private AlertDialog manager;
    private Adapter managerAdapter;
    private org.telegram.ui.DialogsActivity activePicker;
    private static int dp(float v){return AndroidUtilities.dp(v);}
    private String tr(String r,String e){return ru?r:e;}
    private int color(int key){return Theme.getColor(key,provider);}
    private OriGramAvatarExceptionsDialog(Context context,int account,Theme.ResourcesProvider provider,boolean ru,Runnable changed){
        this.context=context;this.account=account;this.provider=provider;this.ru=ru;this.changed=changed;
        controller=MessagesController.getInstance(account);
    }
    public static void show(Context context,int account,Theme.ResourcesProvider provider,boolean ru,Runnable changed){
        new OriGramAvatarExceptionsDialog(context,account,provider,ru,changed).pick();
    }
    private TLObject peer(long id){
        if(id==0||DialogObject.isEncryptedDialog(id))return null;
        return id>0?controller.getUser(id):controller.getChat(-id);
    }
    private String name(long id){
        TLObject peer=peer(id);
        if(peer instanceof TLGen_User)return UserObject.getUserName((TLGen_User)peer);
        if(peer instanceof TLGen_Chat)return ((TLGen_Chat)peer).title;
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
        if(managerAdapter!=null){managerAdapter.items.clear();managerAdapter.items.addAll(OriGramAvatarExceptions.ids());managerAdapter.notifyDataSetChanged();}
        changed.run();
    }
    private void error(){Toast.makeText(context,tr("Не удалось сохранить исключения. Лимит: ","Could not save exceptions. Limit: ")+OriGramAvatarExceptions.LIMIT,Toast.LENGTH_SHORT).show();}
    private void pick(){
        if(manager!=null&&manager.isShowing())manager.dismiss();
        if(activePicker!=null)return;
        org.telegram.ui.ActionBar.BaseFragment host=org.telegram.ui.LaunchActivity.getLastFragment();
        if(host==null||host.getParentActivity()==null){open();return;}
        android.os.Bundle args=new android.os.Bundle();
        args.putBoolean("onlySelect",true);
        args.putInt("dialogsType",org.telegram.ui.DialogsActivity.DIALOGS_TYPE_FORWARD);
        args.putBoolean("oriGramAvatarPeerSelection",true);
        args.putBoolean("checkCanWrite",false);
        args.putBoolean("canSelectTopics",false);
        args.putBoolean("allowGlobalSearch",false);
        args.putString("oriGramAvatarSelectionTitle",tr("Выберите чаты","Select chats"));
        args.putString("oriGramAvatarManageTitle",tr("Индивидуальные формы","Individual shapes"));
        org.telegram.ui.DialogsActivity picker=new org.telegram.ui.DialogsActivity(args){
            @Override public void onFragmentDestroy(){
                if(activePicker==this)activePicker=null;
                super.onFragmentDestroy();
            }
        };
        picker.setCurrentAccount(account);
        picker.setOriGramAvatarManageAction(this::open);
        picker.setDelegate((fragment,dids,message,param,notify,scheduleDate,scheduleRepeatPeriod,topics)->{
            LinkedHashSet<Long> selected=new LinkedHashSet<>();
            for(org.telegram.messenger.MessagesStorage.TopicKey key:dids){
                TLObject p=peer(key.dialogId);
                if(OriGramAvatarExceptions.peerId(p)==key.dialogId&&key.dialogId!=0
                        &&!(p instanceof TLGen_User&&((TLGen_User)p).self))selected.add(key.dialogId);
            }
            if(selected.isEmpty())return false;
            edit(new ArrayList<>(selected),fragment::finishFragment);
            // Keep selection when the user cancels the shape editor.
            return false;
        });
        activePicker=picker;
        if(!host.presentFragment(picker)){activePicker=null;open();}
    }
    private void edit(java.util.List<Long> ids){edit(ids,null);}
    private void edit(java.util.List<Long> ids,Runnable saved){
        long first=ids.get(0);TLObject peer=peer(first);
        int type=OriGramAvatarShape.typeForPeer(peer);if(type<0)type=first<0?DialogCell.ORIGRAM_AVATAR_GROUP:DialogCell.ORIGRAM_AVATAR_PERSON;
        OriGramAvatarExceptions.Entry existing=OriGramAvatarExceptions.get(first);
        OriGramAvatarShape initial=existing!=null?existing.shape:OriGramAvatarShape.get(type);
        int radius=existing!=null?existing.radius:DialogCell.getOriGramTypedAvatarRadius(type);
        String title=ids.size()==1?name(first):tr("Выбрано чатов: ","Selected chats: ")+ids.size();
        OriGramAvatarShapeEditor.showDraft(context,provider,ru,type,title,initial,radius,(shape,r)->{
            if(OriGramAvatarExceptions.set(ids,shape,r)){reload();if(saved!=null)saved.run();}else error();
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
                if(p instanceof TLGen_User)placeholder.setInfo(account,(TLGen_User)p);
                else if(p instanceof TLGen_Chat)placeholder.setInfo(account,(TLGen_Chat)p);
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
