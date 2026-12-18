package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Matrix;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.HorizontalScrollView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogCell;
import java.util.ArrayList;

/** A draft editor; only Done commits the outline and native radius. */
public final class OriGramAvatarShapeEditor extends LinearLayout {
    private final Theme.ResourcesProvider provider;
    private final boolean ru;
    private final int type;
    private final ArrayList<State> undo=new ArrayList<>(), redo=new ArrayList<>();
    private OriGramAvatarShape shape;
    private int nativeRadius, selected=-1, symmetry;
    private boolean previewOnly;
    private boolean magnets=true;
    private State sliderStart;
    private final TextView previewButton, rotateButton;
    private final ArrayList<PresetView> presetViews=new ArrayList<>();
    private final OutlineView outline;
    private final OriGramCapsuleSlider slider;
    private final TextView undoButton, redoButton, removeButton;
    private static final class State {
        final OriGramAvatarShape shape; final int radius, symmetry;
        State(OriGramAvatarShape shape,int radius,int symmetry){this.shape=shape;this.radius=radius;this.symmetry=symmetry;}
    }
    private static int dp(float x){return AndroidUtilities.dp(x);}
    private String tr(String r,String e){return ru?r:e;}
    private int color(int key){return Theme.getColor(key,provider);}
    public static String label(int type,boolean ru){
        String[] r={"Аккаунты","Группы","Каналы","Боты","Форумы"};
        String[] e={"Users","Groups","Channels","Bots","Forums"};
        return (ru?r:e)[type];
    }
    private static int sample(int type){
        int[] indexes={1,0,3,4,2};
        return OriGramPreviewAvatars.forSample(indexes[type]);
    }

    public static void show(Context context,Theme.ResourcesProvider provider,boolean ru,int type,Runnable changed){
        showDraft(context,provider,ru,type,label(type,ru),OriGramAvatarShape.get(type),
                DialogCell.getOriGramTypedAvatarRadius(type),(shape,radius)->{
                    DialogCell.setOriGramTypedAvatarRadius(type,radius);
                    OriGramAvatarShape.set(type,shape);
                    changed.run();
                });
    }

    public interface DraftSaved { void save(OriGramAvatarShape shape,int radius); }
    public static void showDraft(Context context,Theme.ResourcesProvider provider,boolean ru,int type,String title,
                                 OriGramAvatarShape initial,int radius,DraftSaved saved){
        OriGramAvatarShapeEditor editor=new OriGramAvatarShapeEditor(context,provider,ru,type,initial,radius);
        new AlertDialog.Builder(context,provider)
                .setTitle(title).setView(editor)
                .setNegativeButton(ru?"Отмена":"Cancel",null)
                .setPositiveButton(ru?"Готово":"Done",(d,w)->saved.save(editor.shape,editor.nativeRadius)).show();
    }

    private OriGramAvatarShapeEditor(Context context,Theme.ResourcesProvider provider,boolean ru,int type,
                                     OriGramAvatarShape initial,int radius){
        super(context);
        this.provider=provider;this.ru=ru;this.type=type;
        shape=initial;nativeRadius=radius;
        setOrientation(VERTICAL);setPadding(dp(16),dp(4),dp(16),dp(8));
        outline=new OutlineView(context);
        addView(outline,new LayoutParams(-1,dp(210)));
        HorizontalScrollView strip=new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setFillViewport(true);
        LinearLayout presets=new LinearLayout(context);
        presets.setGravity(Gravity.CENTER);
        strip.addView(presets,new HorizontalScrollView.LayoutParams(-2,-1));
        String[] names={tr("Обычная","Native"),tr("Квадрат","Square"),tr("Ромб","Diamond"),
                tr("Шестиугольник","Hexagon"),tr("Звезда","Star"),tr("Сердце","Heart")};
        OriGramAvatarShape[] shapes={null,OriGramAvatarShape.square(0),OriGramAvatarShape.polygon(4,false,15),
                OriGramAvatarShape.polygon(6,false,20),OriGramAvatarShape.polygon(5,true,20),OriGramAvatarShape.heart()};
        for(int i=0;i<names.length;i++){
            final OriGramAvatarShape preset=shapes[i];
            PresetView button=new PresetView(context,preset,names[i]);
            button.setOnClickListener(v->{
                if(shape==preset)return;
                remember();shape=preset;selected=-1;previewOnly=false;
                if(shape==null||shape.mirrorPairs(symmetry)==null)symmetry=0;
                refresh();
            });
            presetViews.add(button);
            presets.addView(button,new LayoutParams(dp(42),dp(44)));
        }
        addView(strip,new LayoutParams(-1,dp(48)));
        LinearLayout tools=new LinearLayout(context);
        tools.setGravity(Gravity.CENTER);
        undoButton=toolButton("↶",tr("Отменить","Undo"),()->restore(undo,redo));
        redoButton=toolButton("↷",tr("Повторить","Redo"),()->restore(redo,undo));
        previewButton=toolButton("◉",tr("Предпросмотр","Preview"),()->{
            previewOnly=!previewOnly;selected=-1;refresh();
        });
        rotateButton=toolButton("⋯",tr("Другие действия","More actions"),this::openToolsMenu);
        removeButton=toolButton("×",tr("Удалить точку","Delete point"),()->{
            if(shape==null||selected<0)return;
            OriGramAvatarShape next=shape.removeMirrored(selected,symmetry);
            if(next!=shape){remember();shape=next;selected=-1;refresh();}
        });
        for(TextView b:new TextView[]{undoButton,redoButton,previewButton,rotateButton,removeButton})
            tools.addView(b,new LayoutParams(dp(44),dp(40)));
        addView(tools,new LayoutParams(-1,dp(42)));
        slider=new OriGramCapsuleSlider(context,provider,tr("Скругление","Rounding"),v->v+"%",v->{
            if(shape==null){
                int newRadius=Math.round(v*28/100f);
                if(newRadius!=nativeRadius){if(sliderStart==null)remember();nativeRadius=newRadius;}
            }else{
                OriGramAvatarShape next=shape.roundMirrored(selected,v,symmetry);
                if(next!=shape){if(sliderStart==null)remember();shape=next;}
            }
            outline.invalidate();updateActions();
        },true,true){
            private boolean ignoreMultiTouch;
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                int action=event.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN){ignoreMultiTouch=false;sliderStart=state();}
                if(ignoreMultiTouch)return true;
                boolean handled;
                if(action==MotionEvent.ACTION_POINTER_DOWN){
                    MotionEvent cancel=MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    handled=super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    ignoreMultiTouch=true;
                }else handled=super.dispatchTouchEvent(event);
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
                    State before=sliderStart;sliderStart=null;
                    if(before!=null){
                        if(action!=MotionEvent.ACTION_UP){shape=before.shape;nativeRadius=before.radius;symmetry=before.symmetry;refresh();}
                        else if(before.shape!=shape||before.radius!=nativeRadius){push(undo,before);redo.clear();updateActions();}
                    }
                }
                return handled;
            }
        };
        slider.setStepButtonsVisible(false);
        addView(slider,new LayoutParams(-1,-2));
        refresh();
    }
    private void openSymmetryMenu(){
            if(shape==null)return;
            android.widget.PopupMenu menu=new android.widget.PopupMenu(getContext(),rotateButton);
            String[] labels={tr("Без симметрии","No symmetry"),tr("Вертикальная","Vertical"),tr("Горизонтальная","Horizontal")};
            for(int j=0;j<labels.length;j++)menu.getMenu().add(0,j,j,labels[j]);
            menu.getMenu().setGroupCheckable(0,true,true);
            menu.getMenu().findItem(symmetry).setChecked(true);
            menu.setOnMenuItemClickListener(item->{
                int mode=item.getItemId();
                if(mode==symmetry)return true;
                if(mode!=0&&shape.mirrorPairs(mode)==null){
                    android.widget.Toast.makeText(getContext(),tr("Контур несимметричен относительно этой оси","Outline is not symmetric about this axis"),android.widget.Toast.LENGTH_SHORT).show();
                    return true;
                }
                remember();symmetry=mode;
                if(mode!=0)shape=shape.symmetric(mode);
                refresh();return true;
            });menu.show();
    }
    private void replaceShape(OriGramAvatarShape next,int nextSymmetry,boolean keepSelection){
        if(next==shape&&nextSymmetry==symmetry)return;
        remember();shape=next;symmetry=nextSymmetry;
        if(!keepSelection)selected=-1;
        previewOnly=false;refresh();
    }

    private void openLibrary(){
        new LibraryDialog().show();
    }

    private void applyLibraryEntry(OriGramAvatarShapeLibrary.Entry entry){
        if(shape==entry.shape&&nativeRadius==entry.radius)return;
        remember();shape=entry.shape;nativeRadius=entry.radius;selected=-1;previewOnly=false;
        if(shape==null||shape.mirrorPairs(symmetry)==null)symmetry=0;
        refresh();
    }

    private final class LibraryDialog {
        private final LinearLayout rows=new LinearLayout(getContext());
        private AlertDialog dialog;
        void show(){
            rows.setOrientation(VERTICAL);
            rows.setPadding(dp(12),dp(4),dp(12),dp(8));
            android.widget.ScrollView scroll=new android.widget.ScrollView(getContext());
            scroll.setFillViewport(false);
            scroll.addView(rows,new android.widget.ScrollView.LayoutParams(-1,-2));
            reload();
            dialog=new AlertDialog.Builder(getContext(),provider).setTitle(tr("Мои формы","My shapes"))
                    .setView(scroll).setPositiveButton(tr("Закрыть","Close"),null).show();
        }
        void reload(){
            rows.removeAllViews();
            ArrayList<OriGramAvatarShapeLibrary.Entry> entries=OriGramAvatarShapeLibrary.list();
            TextView save=button(tr("＋ Сохранить текущую форму","＋ Save current shape"),()->editName(null));
            save.setEnabled(entries.size()<OriGramAvatarShapeLibrary.LIMIT);
            save.setAlpha(save.isEnabled()?1f:.45f);
            rows.addView(save,new LayoutParams(-1,dp(48)));
            if(entries.isEmpty()){
                TextView empty=new TextView(getContext());empty.setText(tr("Сохранённые фигуры появятся здесь. Их можно использовать для любой категории аватарок.","Saved shapes appear here. Use them with any avatar category."));
                empty.setTextSize(13);empty.setTextColor(color(Theme.key_dialogTextGray2));empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(12),dp(12),dp(12),dp(12));
                rows.addView(empty,new LayoutParams(-1,-2));
            }
            for(OriGramAvatarShapeLibrary.Entry entry:entries){
                LinearLayout row=new LinearLayout(getContext());
                row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),0,dp(2),0);
                View picture=new View(getContext()){
                    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
                    final Path path=new Path();final RectF rect=new RectF();final Matrix matrix=new Matrix();
                    @Override protected void onDraw(Canvas c){
                        rect.set(0,0,getWidth(),getHeight());path.rewind();
                        if(entry.shape==null){float r=getWidth()*entry.radius/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
                        else{entry.shape.copyPath(path);matrix.setScale(getWidth(),getHeight());path.transform(matrix);}
                        int save=c.save();c.clipPath(path);
                        if(outline.photo!=null)c.drawBitmap(outline.photo,null,rect,paint);
                        else{paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawRect(rect,paint);}
                        c.restoreToCount(save);
                    }
                };
                row.addView(picture,new LayoutParams(dp(42),dp(42)));
                LinearLayout name=new LinearLayout(getContext());name.setOrientation(VERTICAL);name.setGravity(Gravity.CENTER_VERTICAL);
                name.setPadding(dp(12),0,dp(4),0);
                TextView title=new TextView(getContext());title.setText(entry.name);title.setTextSize(15);
                title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setTextColor(color(Theme.key_dialogTextBlack));
                TextView info=new TextView(getContext());info.setTextSize(12);info.setTextColor(color(Theme.key_dialogTextGray2));
                info.setText(entry.shape==null?tr("Округление ","Rounding ")+Math.round(entry.radius*100/28f)+"%"
                        :tr("Точек: ","Points: ")+entry.shape.size());
                name.addView(title,new LayoutParams(-1,-2));name.addView(info,new LayoutParams(-1,-2));
                row.addView(name,new LayoutParams(0,dp(60),1));
                View.OnClickListener apply=v->{applyLibraryEntry(entry);if(dialog!=null)dialog.dismiss();};
                name.setOnClickListener(apply);picture.setOnClickListener(apply);
                TextView more=button("⋯",()->{});
                more.setContentDescription(tr("Управление формой: ","Manage shape: ")+entry.name);
                more.setOnClickListener(v->openEntryMenu(more,entry));
                row.addView(more,new LayoutParams(dp(40),dp(48)));
                rows.addView(row,new LayoutParams(-1,dp(64)));
            }
        }
        void openEntryMenu(View anchor,OriGramAvatarShapeLibrary.Entry entry){
            android.widget.PopupMenu menu=new android.widget.PopupMenu(getContext(),anchor);
            menu.getMenu().add(0,0,0,tr("Переименовать","Rename"));
            menu.getMenu().add(0,1,1,tr("Удалить","Delete"));
            menu.setOnMenuItemClickListener(item->{
                if(item.getItemId()==0)editName(entry);
                else new AlertDialog.Builder(getContext(),provider).setTitle(tr("Удалить форму?","Delete shape?"))
                        .setMessage(entry.name+"\n"+tr("Уже применённые формы не изменятся.","Already applied shapes will not change."))
                        .setNegativeButton(tr("Отмена","Cancel"),null)
                        .setPositiveButton(tr("Удалить","Delete"),(d,w)->{
                            if(OriGramAvatarShapeLibrary.remove(entry.id))reload();else showLibraryError();
                        }).show();
                return true;
            });menu.show();
        }
        void editName(OriGramAvatarShapeLibrary.Entry entry){
            final OriGramAvatarShape snapshot=shape;
            final int snapshotRadius=nativeRadius;
            android.widget.EditText input=new android.widget.EditText(getContext());
            input.setSingleLine(true);input.setTextSize(16);input.setTextColor(color(Theme.key_dialogTextBlack));
            input.setHintTextColor(color(Theme.key_dialogTextGray2));input.setHint(tr("Название формы","Shape name"));
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(OriGramAvatarShapeLibrary.NAME_LIMIT)});
            String base=tr("Форма","Shape");String proposed=entry==null?base+" 1":entry.name;
            if(entry==null){
                int suffix=2;
                while(!OriGramAvatarShapeLibrary.nameAvailable(proposed,null))proposed=base+" "+suffix++;
            }
            input.setText(proposed);input.selectAll();
            LinearLayout panel=new LinearLayout(getContext());panel.setPadding(dp(20),dp(4),dp(20),dp(8));
            panel.addView(input,new LayoutParams(-1,-2));
            AlertDialog nameDialog=new AlertDialog.Builder(getContext(),provider)
                    .setTitle(entry==null?tr("Сохранить форму","Save shape"):tr("Переименовать","Rename"))
                    .setView(panel).setNegativeButton(tr("Отмена","Cancel"),null)
                    .setPositiveButton(tr("Сохранить","Save"),null).show();
            nameDialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
                String name=input.getText().toString().trim();
                if(!OriGramAvatarShapeLibrary.nameAvailable(name,entry==null?null:entry.id)){
                    input.setError(name.isEmpty()?tr("Введите название","Enter a name"):tr("Название уже используется","Name already used"));return;
                }
                boolean ok=entry==null?OriGramAvatarShapeLibrary.add(name,snapshot,snapshotRadius):OriGramAvatarShapeLibrary.rename(entry.id,name);
                if(!ok){showLibraryError();return;}
                nameDialog.dismiss();reload();
            });
            input.requestFocus();
        }
        void showLibraryError(){
            android.widget.Toast.makeText(getContext(),tr("Не удалось изменить библиотеку форм","Could not update shape library"),android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void openToolsMenu(){
        android.widget.PopupMenu menu=new android.widget.PopupMenu(getContext(),rotateButton);
        if(shape==null)menu.getMenu().add(0,0,0,tr("Редактировать контур","Edit outline"));
        else menu.getMenu().add(0,1,1,tr("Симметрия","Symmetry"));
        menu.getMenu().add(0,2,2,tr("Магниты","Snapping")).setCheckable(true).setChecked(magnets);
        menu.getMenu().add(0,3,3,tr("Мои формы","My shapes"));
        menu.setOnMenuItemClickListener(item->{
            switch(item.getItemId()){
                case 0:
                    remember();shape=OriGramAvatarShape.editableNative(nativeRadius);
                    selected=-1;previewOnly=false;symmetry=0;refresh();break;
                case 1:openSymmetryMenu();break;
                case 2:magnets=!magnets;outline.invalidate();break;
                case 3:openLibrary();break;
            }
            return true;
        });menu.show();
    }

    private TextView toolButton(String glyph,String description,Runnable action){
        TextView b=button(glyph,action);
        b.setTextSize(23);b.setPadding(0,0,0,0);b.setContentDescription(description);
        return b;
    }

    private final class PresetView extends View {
        final OriGramAvatarShape preset;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path=new Path();
        final Matrix matrix=new Matrix();
        final RectF rect=new RectF();
        PresetView(Context context,OriGramAvatarShape preset,String name){
            super(context);this.preset=preset;setContentDescription(name);setFocusable(true);
        }
        boolean active(){
            if(preset==null||shape==null)return preset==shape;
            if(preset.size()!=shape.size())return false;
            for(int i=0;i<shape.size();i++)
                if(Math.abs(preset.x(i)-shape.x(i))>.001f||Math.abs(preset.y(i)-shape.y(i))>.001f)return false;
            return true;
        }
        @Override protected void onDraw(Canvas c){
            boolean active=active();
            if(active){
                paint.setColor(color(Theme.key_featuredStickers_addButton));paint.setAlpha(42);
                c.drawRoundRect(dp(2),dp(2),getWidth()-dp(2),getHeight()-dp(2),dp(12),dp(12),paint);
            }
            float side=dp(24),left=(getWidth()-side)/2,top=(getHeight()-side)/2;
            rect.set(left,top,left+side,top+side);path.rewind();
            if(preset==null)path.addCircle(rect.centerX(),rect.centerY(),side/2,Path.Direction.CW);
            else{preset.copyPath(path);matrix.setScale(side,side);matrix.postTranslate(left,top);path.transform(matrix);}
            paint.setColor(color(active?Theme.key_featuredStickers_addButton:Theme.key_dialogTextBlack));paint.setAlpha(255);
            c.drawPath(path,paint);
        }
    }

    private TextView button(String title,Runnable action){
        TextView b=new TextView(getContext());b.setText(title);b.setTextSize(13);b.setGravity(Gravity.CENTER);
        b.setTextColor(color(Theme.key_dialogTextBlack));b.setPadding(dp(7),0,dp(7),0);
        b.setOnClickListener(v->action.run());return b;
    }
    private int mean(){
        if(shape==null)return Math.round(nativeRadius*100/28f);
        int sum=0;for(int i=0;i<shape.size();i++)sum+=shape.radius(i);
        return Math.round((float)sum/shape.size());
    }
    private State state(){return new State(shape,nativeRadius,symmetry);}
    private void push(ArrayList<State> list,State state){if(list.size()>=48)list.remove(0);list.add(state);}
    private void remember(){push(undo,state());redo.clear();}
    private void restore(ArrayList<State> from,ArrayList<State> to){
        if(from.isEmpty())return;push(to,state());State s=from.remove(from.size()-1);
        shape=s.shape;nativeRadius=s.radius;symmetry=s.symmetry;selected=-1;refresh();
    }
    private void updateActions(){
        undoButton.setEnabled(!undo.isEmpty());redoButton.setEnabled(!redo.isEmpty());
        boolean point=shape!=null&&selected>=0&&!previewOnly;
        removeButton.setVisibility(point?View.VISIBLE:View.GONE);
        removeButton.setEnabled(point&&shape.removeMirrored(selected,symmetry)!=shape);
        previewButton.setText(previewOnly?"◎":"◉");
        previewButton.setContentDescription(previewOnly?tr("Показать точки","Show points"):tr("Скрыть точки","Hide points"));
        for(TextView b:new TextView[]{undoButton,redoButton,removeButton})b.setAlpha(b.isEnabled()?1f:.38f);
        for(PresetView v:presetViews){v.setSelected(v.active());v.invalidate();}
    }
    private void refresh(){
        slider.setCaption(shape!=null&&selected>=0?tr("Скругление точки","Point rounding"):tr("Скругление","Rounding"));
        slider.setState(0,100,shape!=null&&selected>=0?shape.radius(selected):mean());
        updateActions();outline.invalidate();
    }

    private final class OutlineView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Path path=new Path();
        private final Matrix matrix=new Matrix();
        private final RectF rect=new RectF();
        private final Bitmap photo;
        private int moving=-1;
        private State start;
        private boolean changed;
        private int pointer=-1;
        private float grabX,grabY,downX,downY;
        private boolean dragged, snappedX, snappedY;
        private final DashPathEffect guideDash=new DashPathEffect(new float[]{dp(4),dp(3)},0);
        OutlineView(Context context){super(context);photo=OriGramPreviewAvatars.bitmap(context,sample(type));setContentDescription(tr("Контур аватарки","Avatar outline"));}
        private void bounds(){float side=Math.max(1,Math.min(getWidth()-dp(36),getHeight()-dp(32)));rect.set((getWidth()-side)/2,(getHeight()-side)/2,(getWidth()+side)/2,(getHeight()+side)/2);}
        @Override protected void onDraw(Canvas c){
            bounds();path.rewind();
            if(shape==null){float r=rect.width()*nativeRadius/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
            else{shape.copyPath(path);matrix.setScale(rect.width(),rect.height());matrix.postTranslate(rect.left,rect.top);path.transform(matrix);}
            int save=c.save();c.clipPath(path);
            if(photo!=null)c.drawBitmap(photo,null,rect,paint);
            else{paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawRect(rect,paint);}
            c.restoreToCount(save);
            if(previewOnly)return;
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawPath(path,paint);
            if(shape!=null){
                if(dragged&&moving>=0&&(snappedX||snappedY)){
                    paint.setColor(color(Theme.key_featuredStickers_addButton));paint.setAlpha(190);
                    paint.setStrokeWidth(dp(1));paint.setPathEffect(guideDash);
                    if(snappedX)c.drawLine(rect.centerX(),rect.top-dp(8),rect.centerX(),rect.bottom+dp(8),paint);
                    if(snappedY)c.drawLine(rect.left-dp(8),rect.centerY(),rect.right+dp(8),rect.centerY(),paint);
                    paint.setPathEffect(null);paint.setAlpha(255);
                }
                int[] pairs=shape.mirrorPairs(symmetry);
                int linked=selected>=0&&pairs!=null?pairs[selected]:-1;
                paint.setColor(color(Theme.key_dialogTextGray2));paint.setStrokeWidth(dp(1));
                for(int i=0;i<shape.size();i++){int j=(i+1)%shape.size();c.drawLine(px(i),py(i),px(j),py(j),paint);}
                paint.setStyle(Paint.Style.FILL);
                for(int i=0;i<shape.size();i++){
                    paint.setColor(color(Theme.key_dialogBackground));c.drawCircle(px(i),py(i),dp(i==selected||i==linked?8:6),paint);
                    paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawCircle(px(i),py(i),dp(i==selected||i==linked?5:3),paint);
                }
            }
            paint.setStyle(Paint.Style.FILL);
        }
        private float px(int i){return rect.left+shape.x(i)*rect.width();}
        private float py(int i){return rect.top+shape.y(i)*rect.height();}
        private int nearest(float x,float y){int best=-1;double distance=dp(23);for(int i=0;i<shape.size();i++){double d=Math.hypot(px(i)-x,py(i)-y);if(d<distance){best=i;distance=d;}}return best;}
        @Override public boolean onTouchEvent(MotionEvent event){
            int action=event.getActionMasked();
            int idx=action==MotionEvent.ACTION_DOWN?0:event.findPointerIndex(pointer);
            if(idx<0)idx=0;
            float x=event.getX(idx),y=event.getY(idx);bounds();
            switch(action){
                case MotionEvent.ACTION_DOWN:
                    if(shape==null||previewOnly)return false;
                    pointer=event.getPointerId(0);downX=x;downY=y;dragged=false;snappedX=snappedY=false;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    moving=nearest(x,y);start=state();changed=false;
                    if(moving<0&&shape.size()<OriGramAvatarShape.MAX_POINTS){
                        float best=dp(22),bx=0,by=0;int edge=-1;
                        for(int i=0;i<shape.size();i++){
                            int j=(i+1)%shape.size();float ax=px(i),ay=py(i),dx=px(j)-ax,dy=py(j)-ay;
                            float t=Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy)));
                            float nx=ax+t*dx,ny=ay+t*dy,d=(float)Math.hypot(nx-x,ny-y);
                            if(d<best){best=d;edge=i;bx=nx;by=ny;}
                        }
                        if(edge>=0){
                            int target=shape.insertedIndex(edge,symmetry);
                            OriGramAvatarShape next=shape.insertMirrored(edge,(bx-rect.left)/rect.width(),(by-rect.top)/rect.height(),symmetry);
                            if(next!=shape){shape=next;moving=target;changed=true;}
                        }
                    }
                    selected=moving;
                    if(moving>=0){grabX=px(moving)-x;grabY=py(moving)-y;}
                    refresh();return true;
                case MotionEvent.ACTION_MOVE:
                    if(moving>=0&&pointer>=0){
                        if(!dragged)dragged=Math.hypot(x-downX,y-downY)>android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                        if(dragged){
                            float nx=(x+grabX-rect.left)/rect.width(),ny=(y+grabY-rect.top)/rect.height();
                            // Preserve the original finger-to-point offset. Each axis has its own release threshold.
                            float rawX=nx,rawY=ny;
                            boolean wantX=magnets&&Math.abs(nx-.5f)*rect.width()<=dp(snappedX?10:6);
                            boolean wantY=magnets&&Math.abs(ny-.5f)*rect.height()<=dp(snappedY?10:6);
                            if(wantX)nx=.5f;
                            if(wantY)ny=.5f;
                            OriGramAvatarShape next=shape.moveMirrored(moving,nx,ny,symmetry);
                            if(next==shape&&((wantX&&Math.abs(shape.x(moving)-.5f)>.0001f)
                                    ||(wantY&&Math.abs(shape.y(moving)-.5f)>.0001f)))
                                next=shape.moveMirrored(moving,rawX,rawY,symmetry);
                            if(next!=shape){shape=next;changed=true;}
                            snappedX=wantX&&Math.abs(shape.x(moving)-.5f)<.0001f;
                            snappedY=wantY&&Math.abs(shape.y(moving)-.5f)<.0001f;
                            invalidate();
                        }
                    }return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(action!=MotionEvent.ACTION_UP&&start!=null){shape=start.shape;nativeRadius=start.radius;symmetry=start.symmetry;selected=-1;}
                    else if(changed&&start!=null){push(undo,start);redo.clear();}
                    moving=-1;pointer=-1;start=null;dragged=false;snappedX=snappedY=false;refresh();return true;
            }
            return true;
        }
    }

    /** Compact live photo thumbnail in the parent settings page. */
    public static View thumbnail(Context context,Theme.ResourcesProvider provider,boolean ru,int type,Runnable open){
        LinearLayout row=new LinearLayout(context);row.setOrientation(HORIZONTAL);row.setGravity(Gravity.CENTER);
        GradientDrawable bg=new GradientDrawable();bg.setColor(Theme.getColor(Theme.key_windowBackgroundWhite,provider));bg.setCornerRadius(dp(18));row.setBackground(bg);
        View picture=new View(context){
            final Path path=new Path();final Matrix matrix=new Matrix();final RectF rect=new RectF();
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            final Bitmap photo=OriGramPreviewAvatars.bitmap(context,sample(type));
            @Override protected void onDraw(Canvas c){
                rect.set(0,0,getWidth(),getHeight());path.rewind();
                OriGramAvatarShape shape=OriGramAvatarShape.get(type);
                if(shape==null){float r=getWidth()*DialogCell.getOriGramTypedAvatarRadius(type)/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
                else{shape.copyPath(path);matrix.setScale(getWidth(),getHeight());path.transform(matrix);}
                int save=c.save();c.clipPath(path);
                if(photo!=null)c.drawBitmap(photo,null,rect,paint);
                else{paint.setColor(Theme.getColor(Theme.key_featuredStickers_addButton,provider));c.drawRect(rect,paint);}
                c.restoreToCount(save);
            }
        };
        row.addView(picture,new LayoutParams(dp(32),dp(32)));
        TextView label=new TextView(context);label.setText(label(type,ru));label.setTextSize(14);label.setGravity(Gravity.CENTER);
        label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText,provider));label.setPadding(dp(8),0,0,0);
        row.addView(label,new LayoutParams(-2,dp(54)));
        row.setTag(Integer.valueOf(type));row.setOnClickListener(v->open.run());return row;
    }
}
