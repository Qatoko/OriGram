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
    private int nativeRadius, selected=-1;
    private final OutlineView outline;
    private final OriGramCapsuleSlider slider;
    private final TextView undoButton, redoButton, removeButton, allButton;
    private static final class State {
        final OriGramAvatarShape shape; final int radius;
        State(OriGramAvatarShape shape,int radius){this.shape=shape;this.radius=radius;}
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
        OriGramAvatarShapeEditor editor=new OriGramAvatarShapeEditor(context,provider,ru,type);
        new AlertDialog.Builder(context,provider)
                .setTitle(label(type,ru))
                .setView(editor)
                .setNegativeButton(ru?"Отмена":"Cancel",null)
                .setPositiveButton(ru?"Готово":"Done",(d,w)->{
                    DialogCell.setOriGramTypedAvatarRadius(type,editor.nativeRadius);
                    OriGramAvatarShape.set(type,editor.shape);
                    changed.run();
                }).show();
    }

    private OriGramAvatarShapeEditor(Context context,Theme.ResourcesProvider provider,boolean ru,int type){
        super(context);
        this.provider=provider;this.ru=ru;this.type=type;
        shape=OriGramAvatarShape.get(type);nativeRadius=DialogCell.getOriGramTypedAvatarRadius(type);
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
            TextView button=button(names[i],()->{remember();shape=preset;selected=-1;refresh();});
            presets.addView(button,new LayoutParams(-2,dp(42)));
        }
        addView(strip,new LayoutParams(-1,dp(46)));
        LinearLayout row=new LinearLayout(context);
        undoButton=button(tr("Назад","Undo"),()->restore(undo,redo));
        redoButton=button(tr("Повтор","Redo"),()->restore(redo,undo));
        allButton=button(tr("Все точки","All points"),()->{selected=-1;refresh();});
        removeButton=button(tr("Удалить","Delete"),()->{
            if(shape==null||selected<0)return;
            OriGramAvatarShape next=shape.remove(selected);
            if(next!=shape){remember();shape=next;selected=-1;refresh();}
        });
        for(TextView b:new TextView[]{undoButton,redoButton,allButton,removeButton})
            row.addView(b,new LayoutParams(0,dp(40),1));
        addView(row);
        slider=new OriGramCapsuleSlider(context,provider,tr("Скругление","Rounding"),v->v+"%",v->{
            if(shape==null){
                int radius=Math.round(v*28/100f);
                if(radius!=nativeRadius){remember();nativeRadius=radius;}
            }else{
                int current=selected<0?mean():shape.radius(selected);
                if(current!=v){remember();shape=shape.round(selected,v);}
            }
            outline.invalidate();updateActions();
        },false,true);
        addView(slider,new LayoutParams(-1,-2));
        TextView hint=new TextView(context);hint.setTextSize(12);hint.setTextColor(color(Theme.key_dialogTextGray2));hint.setGravity(Gravity.CENTER);
        hint.setText(tr("Нажмите на край, чтобы добавить точку. Перетаскивайте точки, чтобы менять контур. Нажмите на точку для её скругления.",
                "Tap an edge to add a point. Drag points to reshape. Tap a point to round it separately."));
        addView(hint,new LayoutParams(-1,-2));
        refresh();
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
    private State state(){return new State(shape,nativeRadius);}
    private void push(ArrayList<State> list,State state){if(list.size()>=48)list.remove(0);list.add(state);}
    private void remember(){push(undo,state());redo.clear();}
    private void restore(ArrayList<State> from,ArrayList<State> to){
        if(from.isEmpty())return;push(to,state());State s=from.remove(from.size()-1);
        shape=s.shape;nativeRadius=s.radius;selected=-1;refresh();
    }
    private void updateActions(){
        undoButton.setEnabled(!undo.isEmpty());redoButton.setEnabled(!redo.isEmpty());
        removeButton.setEnabled(shape!=null&&shape.size()>3&&selected>=0);
        allButton.setEnabled(selected>=0);
        for(TextView b:new TextView[]{undoButton,redoButton,allButton,removeButton})b.setAlpha(b.isEnabled()?1f:.38f);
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
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawPath(path,paint);
            if(shape!=null){
                paint.setColor(color(Theme.key_dialogTextGray2));paint.setStrokeWidth(dp(1));
                for(int i=0;i<shape.size();i++){int j=(i+1)%shape.size();c.drawLine(px(i),py(i),px(j),py(j),paint);}
                paint.setStyle(Paint.Style.FILL);
                for(int i=0;i<shape.size();i++){
                    paint.setColor(color(Theme.key_dialogBackground));c.drawCircle(px(i),py(i),dp(i==selected?8:6),paint);
                    paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawCircle(px(i),py(i),dp(i==selected?5:3),paint);
                }
            }
            paint.setStyle(Paint.Style.FILL);
        }
        private float px(int i){return rect.left+shape.x(i)*rect.width();}
        private float py(int i){return rect.top+shape.y(i)*rect.height();}
        private int nearest(float x,float y){int best=-1;double distance=dp(23);for(int i=0;i<shape.size();i++){double d=Math.hypot(px(i)-x,py(i)-y);if(d<distance){best=i;distance=d;}}return best;}
        @Override public boolean onTouchEvent(MotionEvent event){
            float x=event.getX(),y=event.getY();bounds();
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(shape==null)return false;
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
                            OriGramAvatarShape next=shape.insert(edge,(bx-rect.left)/rect.width(),(by-rect.top)/rect.height());
                            if(next!=shape){shape=next;moving=edge+1;changed=true;}
                        }
                    }
                    selected=moving;refresh();return true;
                case MotionEvent.ACTION_MOVE:
                    if(moving>=0){
                        OriGramAvatarShape next=shape.move(moving,(x-rect.left)/rect.width(),(y-rect.top)/rect.height());
                        if(next!=shape){shape=next;changed=true;invalidate();}
                    }return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(event.getActionMasked()==MotionEvent.ACTION_CANCEL&&start!=null){shape=start.shape;nativeRadius=start.radius;selected=-1;}
                    else if(changed&&start!=null){push(undo,start);redo.clear();}
                    moving=-1;start=null;refresh();return true;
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
