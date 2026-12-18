package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
    private int gridDivisions;
    private boolean snapToGrid=true;
    private State sliderStart;
    private final TextView symmetryButton, previewButton, editButton, rotateButton;
    private final OutlineView outline;
    private final OriGramCapsuleSlider slider;
    private final TextView undoButton, redoButton, removeButton, allButton;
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
        LinearLayout presets=new LinearLayout(context);
        strip.addView(presets,new HorizontalScrollView.LayoutParams(-2,-2));
        String[] names={tr("Обычная","Native"),tr("Квадрат","Square"),tr("Ромб","Diamond"),
                tr("Шестиугольник","Hexagon"),tr("Звезда","Star"),tr("Сердце","Heart")};
        OriGramAvatarShape[] shapes={null,OriGramAvatarShape.square(0),OriGramAvatarShape.polygon(4,false,15),
                OriGramAvatarShape.polygon(6,false,20),OriGramAvatarShape.polygon(5,true,20),OriGramAvatarShape.heart()};
        for(int i=0;i<names.length;i++){
            final OriGramAvatarShape preset=shapes[i];
            TextView button=button(names[i],()->{
                if(shape==preset)return;
                remember();shape=preset;selected=-1;previewOnly=false;
                if(shape==null||shape.mirrorPairs(symmetry)==null)symmetry=0;
                refresh();
            });
            presets.addView(button,new LayoutParams(-2,dp(42)));
        }
        TextView library=button(tr("Мои формы","My shapes"),this::openLibrary);
        presets.addView(library,new LayoutParams(-2,dp(42)));
        addView(strip,new LayoutParams(-1,dp(46)));
        LinearLayout tools=new LinearLayout(context);
        editButton=button(tr("Точки","Edit points"),()->{
            if(shape==null){remember();shape=OriGramAvatarShape.editableNative(nativeRadius);}
            previewOnly=false;selected=-1;refresh();
        });
        symmetryButton=button("",this::openSymmetryMenu);
        rotateButton=button("⋯",this::openToolsMenu);
        rotateButton.setContentDescription(tr("Инструменты формы","Shape tools"));
        previewButton=button(tr("Просмотр","Preview"),()->{previewOnly=!previewOnly;refresh();});
        tools.addView(editButton,new LayoutParams(0,dp(40),1));
        tools.addView(symmetryButton,new LayoutParams(0,dp(40),1.5f));
        tools.addView(rotateButton,new LayoutParams(dp(40),dp(40)));
        tools.addView(previewButton,new LayoutParams(0,dp(40),1.2f));
        addView(tools);
        LinearLayout row=new LinearLayout(context);
        undoButton=button(tr("Назад","Undo"),()->restore(undo,redo));
        redoButton=button(tr("Повтор","Redo"),()->restore(redo,undo));
        allButton=button(tr("Все точки","All points"),()->{selected=-1;refresh();});
        removeButton=button(tr("Удалить","Delete"),()->{
            if(shape==null||selected<0)return;
            OriGramAvatarShape next=shape.removeMirrored(selected,symmetry);
            if(next!=shape){remember();shape=next;selected=-1;refresh();}
        });
        for(TextView b:new TextView[]{undoButton,redoButton,allButton,removeButton})
            row.addView(b,new LayoutParams(0,dp(40),1));
        addView(row);
        slider=new OriGramCapsuleSlider(context,provider,tr("Скругление","Rounding"),v->v+"%",v->{
            if(shape==null){
                int radius=Math.round(v*28/100f);
                if(radius!=nativeRadius){if(sliderStart==null)remember();nativeRadius=radius;}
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
        addView(slider,new LayoutParams(-1,-2));
        TextView hint=new TextView(context);hint.setTextSize(12);hint.setTextColor(color(Theme.key_dialogTextGray2));hint.setGravity(Gravity.CENTER);
        hint.setText(tr("Нажмите на край, чтобы добавить точку. Перетаскивайте точки, чтобы менять контур. Нажмите на точку для её скругления.",
                "Tap an edge to add a point. Drag points to reshape. Tap a point to round it separately."));
        addView(hint,new LayoutParams(-1,-2));
        refresh();
    }
    private void openSymmetryMenu(){
            if(shape==null)return;
            android.widget.PopupMenu menu=new android.widget.PopupMenu(getContext(),symmetryButton);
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
        String[] labels={tr("Создать фигуру","Generate shape"),tr("Направляющие","Grid"),
                tr("Привязка к сетке","Snap to grid"),tr("Координаты точки","Point coordinates"),
                tr("Повернуть на 90°","Rotate 90°"),tr("Отразить по горизонтали","Flip horizontally"),
                tr("Отразить по вертикали","Flip vertically"),tr("Вписать в область","Fit to bounds"),tr("Мои формы","My shapes")};
        for(int j=0;j<labels.length;j++)menu.getMenu().add(0,j,j,labels[j]);
        menu.getMenu().findItem(2).setCheckable(true).setChecked(snapToGrid);
        menu.getMenu().findItem(3).setEnabled(shape!=null&&selected>=0);
        for(int j=4;j<=7;j++)menu.getMenu().findItem(j).setEnabled(shape!=null);
        menu.setOnMenuItemClickListener(item->{
            switch(item.getItemId()){
                case 0:openGenerator();break;
                case 1:openGridMenu();break;
                case 2:snapToGrid=!snapToGrid;if(snapToGrid&&gridDivisions==0)gridDivisions=8;outline.invalidate();break;
                case 3:openCoordinates();break;
                case 4:replaceShape(shape.rotateQuarter(),symmetry==0?0:3-symmetry,true);break;
                case 5:replaceShape(shape.flip(true),symmetry,true);break;
                case 6:replaceShape(shape.flip(false),symmetry,true);break;
                case 7:OriGramAvatarShape fit=shape.fit();replaceShape(fit,fit.mirrorPairs(symmetry)==null?0:symmetry,true);break;
                case 8:openLibrary();break;
            }
            return true;
        });menu.show();
    }

    private void openGridMenu(){
        android.widget.PopupMenu menu=new android.widget.PopupMenu(getContext(),rotateButton);
        int[] grids={0,4,8,10,16};
        for(int j=0;j<grids.length;j++){
            int n=grids[j];
            menu.getMenu().add(0,j,j,n==0?tr("Без сетки","No grid"):n+" × "+n).setCheckable(true).setChecked(gridDivisions==n);
        }
        menu.getMenu().setGroupCheckable(0,true,true);
        menu.setOnMenuItemClickListener(item->{gridDivisions=grids[item.getItemId()];previewOnly=false;outline.invalidate();refresh();return true;});
        menu.show();
    }

    private void openCoordinates(){
        if(shape==null||selected<0)return;
        final OriGramAvatarShape before=shape;
        final int index=selected;
        final float[] coordinates={before.x(index),before.y(index)};
        LinearLayout panel=new LinearLayout(getContext());panel.setOrientation(VERTICAL);panel.setPadding(dp(16),dp(8),dp(16),dp(8));
        OriGramCapsuleSlider x=new OriGramCapsuleSlider(getContext(),provider,"X",v->v+"%",v->coordinates[0]=v/100f,true,true);
        OriGramCapsuleSlider y=new OriGramCapsuleSlider(getContext(),provider,"Y",v->v+"%",v->coordinates[1]=v/100f,true,true);
        x.setState(0,100,Math.round(coordinates[0]*100));y.setState(0,100,Math.round(coordinates[1]*100));
        panel.addView(x,new LayoutParams(-1,-2));panel.addView(y,new LayoutParams(-1,-2));
        new AlertDialog.Builder(getContext(),provider).setTitle(tr("Координаты точки","Point coordinates"))
                .setView(panel).setNegativeButton(tr("Отмена","Cancel"),null)
                .setPositiveButton(tr("Применить","Apply"),(d,w)->{
                    if(shape!=before||selected!=index)return;
                    OriGramAvatarShape next=before.moveMirrored(index,coordinates[0],coordinates[1],symmetry);
                    if(next==before&&(Math.abs(before.x(index)-coordinates[0])>.005f||Math.abs(before.y(index)-coordinates[1])>.005f)){
                        android.widget.Toast.makeText(getContext(),tr("Положение недоступно для этого контура","Position is not valid for this outline"),android.widget.Toast.LENGTH_SHORT).show();
                    }
                    replaceShape(next,symmetry,true);
                }).show();
    }

    private void openGenerator(){
        new Generator(getContext()).show();
    }

    private final class Generator {
        private final LinearLayout panel;
        private final View preview;
        private final OriGramCapsuleSlider countSlider,depthSlider,roundSlider;
        private final TextView mode;
        private boolean star;
        private int count=5,depth=49,rounding=20;
        private OriGramAvatarShape generated;
        Generator(Context context){
            panel=new LinearLayout(context);panel.setOrientation(VERTICAL);panel.setPadding(dp(16),dp(4),dp(16),dp(8));
            preview=new View(context){
                final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
                final Path path=new Path();final Matrix matrix=new Matrix();final RectF bounds=new RectF();
                @Override protected void onDraw(Canvas c){
                    if(generated==null)return;
                    float side=Math.max(1,Math.min(getWidth()-dp(20),getHeight()-dp(20)));
                    bounds.set((getWidth()-side)/2,(getHeight()-side)/2,(getWidth()+side)/2,(getHeight()+side)/2);
                    generated.copyPath(path);matrix.setScale(side,side);matrix.postTranslate(bounds.left,bounds.top);path.transform(matrix);
                    int save=c.save();c.clipPath(path);
                    if(outline.photo!=null)c.drawBitmap(outline.photo,null,bounds,p);
                    else{p.setColor(color(Theme.key_featuredStickers_addButton));c.drawRect(bounds,p);}
                    c.restoreToCount(save);
                }
            };
            panel.addView(preview,new LayoutParams(-1,dp(144)));
            mode=button("",()->toggleMode());
            panel.addView(mode,new LayoutParams(-1,dp(42)));
            countSlider=new OriGramCapsuleSlider(context,provider,tr("Вершины","Vertices"),v->String.valueOf(v),v->{count=v;regenerate();},true,true);
            depthSlider=new OriGramCapsuleSlider(context,provider,tr("Глубина","Depth"),v->v+"%",v->{depth=v;regenerate();},true,true);
            roundSlider=new OriGramCapsuleSlider(context,provider,tr("Скругление","Rounding"),v->v+"%",v->{rounding=v;regenerate();},true,true);
            panel.addView(countSlider,new LayoutParams(-1,-2));panel.addView(depthSlider,new LayoutParams(-1,-2));panel.addView(roundSlider,new LayoutParams(-1,-2));
            syncMode();depthSlider.setState(10,75,depth);roundSlider.setState(0,100,rounding);
            regenerate();
        }
        private void toggleMode(){star=!star;count=Math.min(count,star?16:32);syncMode();regenerate();}
        private void syncMode(){
            mode.setText(star?tr("Звезда · сменить","Star · switch"):tr("Многоугольник · сменить","Polygon · switch"));
            countSlider.setState(3,star?16:32,count);depthSlider.setVisibility(star?View.VISIBLE:View.GONE);
        }
        private void regenerate(){generated=OriGramAvatarShape.polygon(count,star,rounding,depth);preview.invalidate();}
        void show(){
            new AlertDialog.Builder(getContext(),provider).setTitle(tr("Создать фигуру","Generate shape"))
                    .setView(panel).setNegativeButton(tr("Отмена","Cancel"),null)
                    .setPositiveButton(tr("Применить","Apply"),(d,w)->{
                        replaceShape(generated,generated.mirrorPairs(symmetry)==null?0:symmetry,false);
                    }).show();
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
        removeButton.setEnabled(shape!=null&&selected>=0&&!previewOnly&&shape.removeMirrored(selected,symmetry)!=shape);
        allButton.setEnabled(selected>=0);
        editButton.setEnabled(shape==null||previewOnly);
        symmetryButton.setEnabled(shape!=null&&!previewOnly);
        rotateButton.setEnabled(true);
        symmetryButton.setText(symmetry==1?tr("Ось ↔","Mirror ↔"):symmetry==2?tr("Ось ↕","Mirror ↕"):tr("Симметрия","Symmetry"));
        previewButton.setText(previewOnly?tr("Редактор","Edit"):tr("Просмотр","Preview"));
        for(TextView b:new TextView[]{undoButton,redoButton,allButton,removeButton,editButton,symmetryButton,rotateButton})b.setAlpha(b.isEnabled()?1f:.38f);
    }
    private void refresh(){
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
        private boolean dragged;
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
            if(gridDivisions>0){
                paint.setColor(color(Theme.key_dialogTextGray2));paint.setAlpha(70);paint.setStrokeWidth(dp(1));
                for(int j=0;j<=gridDivisions;j++){
                    float f=j/(float)gridDivisions;
                    float x=rect.left+f*rect.width(),y=rect.top+f*rect.height();
                    c.drawLine(x,rect.top,x,rect.bottom,paint);c.drawLine(rect.left,y,rect.right,y,paint);
                }
                paint.setAlpha(255);
            }
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawPath(path,paint);
            if(shape!=null){
                if(symmetry!=0){
                    paint.setColor(color(Theme.key_featuredStickers_addButton));paint.setAlpha(110);paint.setStrokeWidth(dp(1));
                    if(symmetry==1)c.drawLine(rect.centerX(),rect.top-dp(8),rect.centerX(),rect.bottom+dp(8),paint);
                    else c.drawLine(rect.left-dp(8),rect.centerY(),rect.right+dp(8),rect.centerY(),paint);
                    paint.setAlpha(255);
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
                    pointer=event.getPointerId(0);downX=x;downY=y;dragged=false;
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
                            if(gridDivisions>0&&snapToGrid){
                                float sx=Math.round(nx*gridDivisions)/(float)gridDivisions;
                                float sy=Math.round(ny*gridDivisions)/(float)gridDivisions;
                                if(Math.abs(sx-nx)*rect.width()<=dp(6))nx=sx;
                                if(Math.abs(sy-ny)*rect.height()<=dp(6))ny=sy;
                            }
                            OriGramAvatarShape next=shape.moveMirrored(moving,nx,ny,symmetry);
                            if(next!=shape){shape=next;changed=true;invalidate();}
                        }
                    }return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(action!=MotionEvent.ACTION_UP&&start!=null){shape=start.shape;nativeRadius=start.radius;symmetry=start.symmetry;selected=-1;}
                    else if(changed&&start!=null){push(undo,start);redo.clear();}
                    moving=-1;pointer=-1;start=null;refresh();return true;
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
