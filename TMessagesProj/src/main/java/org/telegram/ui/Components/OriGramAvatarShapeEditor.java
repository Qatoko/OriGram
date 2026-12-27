package org.telegram.ui.Components;

import android.animation.LayoutTransition;
import android.animation.ValueAnimator;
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
import android.widget.ImageView;
import org.telegram.messenger.R;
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
    private boolean previewOnly=true, savedMatch;
    private float pointAlpha;
    private ValueAnimator pointAnimator;
    private final LinearLayout presets;
    private final HorizontalScrollView strip;
    private final TextView addPreset;
    private final ArrayList<PresetView> savedViews=new ArrayList<>(), orderedViews=new ArrayList<>();
    private final View trash;
    private boolean trashHovered, dragMoved;
    private float dragStartY;
    private float dragInitialLeft;
    private final LinearLayout presetRow;
    private final LayoutTransition presetTransition;
    private Bitmap dragBitmap;
    private final Paint dragPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private float dragX,dragY,dragRawX,dragRawY,dragRowX,dragRowY,dragStripX,dragStripY,dragScale=1f;
    private int dragOriginal;
    private ValueAnimator dragLift;
    private boolean edgePosted;
    private final Runnable edgeScroll=new Runnable(){
        @Override public void run(){
            edgePosted=false;
            if(draggingPreset==null||trashHovered)return;
            float speed=edgeSpeed();
            if(speed==0)return;
            int before=strip.getScrollX();strip.scrollBy(Math.round(speed),0);
            if(before!=strip.getScrollX()){updateDragTarget();presetRow.invalidate();scheduleEdgeScroll();}
        }
    };
    private State sliderStart;
    private final ArrayList<PresetView> presetViews=new ArrayList<>();
    private final OutlineView outline;
    private final ZoomOverview zoomOverview;
    private final OriGramCapsuleSlider slider, brushSlider;
    private final ToolIconView drawToolButton;
    private final TextView frameHint;
    private final OriGramSettingsCapsules.Group leftToolGroup;
    private final java.util.IdentityHashMap<ToolIconView,ValueAnimator> toolAnimations=new java.util.IdentityHashMap<>();
    private boolean lasso=true;
    private int brushSize=12, eraserSize=12;
    private final int photoAccount;
    private final org.telegram.tgnet.TLObject photoPeer;
    private final View undoButton, redoButton;
    private ToolIconView fitButton;
    private final ToolIconView eraserButton;
    private boolean erasing;
    private ChatAttachAlert importPicker;
    private int importGeneration;
    private PresetView draggingPreset;
    private float dragStartX;
    private int dragDestination;
    private boolean presetGesture;
    private final ToolIconView[] modes=new ToolIconView[3];
    private int mode;
    private DraftSaved liveSaved;
    private OriGramAvatarShape lastSavedShape;
    private int lastSavedRadius;
    private static final class State {
        final OriGramAvatarShape shape; final int radius, mode;
        final boolean preview, erasing;
        final OriGramAvatarShapeLibrary.PresetState library, expectedLibrary;
        State(OriGramAvatarShape shape,int radius,int mode,boolean preview,boolean erasing){
            this.shape=shape;this.radius=radius;this.mode=mode;this.preview=preview;this.erasing=erasing;
            library=null;expectedLibrary=null;
        }
        State(OriGramAvatarShapeLibrary.PresetState library,OriGramAvatarShapeLibrary.PresetState expected){
            this.library=library;expectedLibrary=expected;shape=null;radius=0;mode=0;preview=true;erasing=false;
        }
        boolean playsAnimation(){return shape!=null&&shape.isAnimated()&&mode==0&&preview;}
    }
    private static int dp(float x){return AndroidUtilities.dp(x);}
    private String tr(String r,String e){return ru?r:e;}
    private int color(int key){return Theme.getColor(key,provider);}
    public static String label(int type,boolean ru){
        String[] r={"Аккаунты","Группы","Каналы","Боты","Форумы","Избранное","Архив"};
        String[] e={"Users","Groups","Channels","Bots","Forums","Saved","Archive"};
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

    public static OriGramAvatarShapeEditor inline(Context context,Theme.ResourcesProvider provider,boolean ru,int type,DraftSaved saved){
        return inline(context,provider,ru,type,0,null,saved);
    }
    public static OriGramAvatarShapeEditor inline(Context context,Theme.ResourcesProvider provider,boolean ru,int type,int account,org.telegram.tgnet.TLObject peer,DraftSaved saved){
        OriGramAvatarShapeEditor editor=new OriGramAvatarShapeEditor(context,provider,ru,type,OriGramAvatarShape.get(type),DialogCell.getOriGramTypedAvatarRadius(type),account,peer);
        editor.lastSavedShape=editor.shape;editor.lastSavedRadius=editor.nativeRadius;editor.liveSaved=saved;
        return editor;
    }
    private void saveLive(){
        // A slow import must never overwrite a later edit, including in draft dialogs.
        importGeneration++;
        if(liveSaved==null||(sameShape(lastSavedShape,shape)&&lastSavedRadius==nativeRadius))return;
        lastSavedShape=shape;lastSavedRadius=nativeRadius;liveSaved.save(shape,nativeRadius);
    }
    private OriGramAvatarShapeEditor(Context context,Theme.ResourcesProvider provider,boolean ru,int type,
                                     OriGramAvatarShape initial,int radius){
        this(context,provider,ru,type,initial,radius,0,null);
    }
    private OriGramAvatarShapeEditor(Context context,Theme.ResourcesProvider provider,boolean ru,int type,
                                     OriGramAvatarShape initial,int radius,int account,org.telegram.tgnet.TLObject peer){
        super(context);
        this.provider=provider;this.ru=ru;this.type=type;photoAccount=account;photoPeer=peer;
        shape=initial;nativeRadius=radius;
        if(shape!=null&&shape.isMask()&&!shape.isAnimated())mode=1;
        setOrientation(VERTICAL);setPadding(dp(4),dp(4),dp(4),dp(8));
        outline=new OutlineView(context);
        zoomOverview=new ZoomOverview(context);
        zoomOverview.setVisibility(INVISIBLE);

        strip=new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        // Do not dim the shapes themselves at the scrolling edges.
        strip.setHorizontalFadingEdgeEnabled(false);
        strip.setClipChildren(true);
        strip.setFillViewport(true);
        presets=new LinearLayout(context);
        presets.setGravity(Gravity.CENTER);
        // Keep translated neighbours drawable until they reach the scrolling
        // viewport, rather than clipping them at the inner row.
        presets.setClipChildren(false);
        presets.setClipToPadding(false);
        strip.addView(presets,new HorizontalScrollView.LayoutParams(-2,-1));
        String[] names={tr("Обычная","Native"),tr("Квадрат","Square"),tr("Ромб","Diamond"),
                tr("Шестиугольник","Hexagon"),tr("Звезда","Star"),tr("Сердце","Heart")};
        OriGramAvatarShape[] shapes={null,OriGramAvatarShape.square(0),OriGramAvatarShape.polygon(4,false,15),
                OriGramAvatarShape.polygon(6,false,20),OriGramAvatarShape.polygon(5,true,20),OriGramAvatarShape.heart()};
        for(int i=0;i<names.length;i++){
            final OriGramAvatarShape preset=shapes[i];
            PresetView button=new PresetView(context,preset,names[i],null,OriGramAvatarShapeLibrary.standardId(i));
            button.setOnClickListener(v->{
                if(sameShape(shape,preset)&&(preset!=null||nativeRadius==28))return;
                remember();shape=preset;if(preset==null)nativeRadius=28;selected=-1;
                if(mode==2)mode=0;
                setPreview(true);updateModes();refresh();saveLive();animateOutline();
            });
            presetViews.add(button);
            configureDrag(button);
        }
        addPreset=toolButton("+",tr("Сохранить форму","Save shape"),this::saveCurrentPreset);
        addPreset.setVisibility(GONE);
        presets.addView(addPreset,new LayoutParams(dp(42),dp(44)));
        reloadSavedPresets();
        presetTransition=new LayoutTransition();
        presetTransition.setDuration(180);presetTransition.setAnimateParentHierarchy(false);
        presetTransition.enableTransitionType(LayoutTransition.CHANGING);
        presets.setLayoutTransition(presetTransition);

        LinearLayout tools=new LinearLayout(context);
        tools.setGravity(Gravity.CENTER_VERTICAL);tools.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        LinearLayout left=new LinearLayout(context),right=new LinearLayout(context);
        left.setOrientation(VERTICAL);right.setOrientation(VERTICAL);
        left.setGravity(Gravity.CENTER);right.setGravity(Gravity.CENTER);
        String[] modeNames={tr("По точкам","Points"),tr("Рисовать","Draw"),tr("Импорт","Import")};
        int[] modeIcons={R.drawable.origram_avatar_tool_points,R.drawable.media_draw,R.drawable.origram_avatar_tool_import};
        for(int i=0;i<3;i++){
            final int index=i;
            modes[i]=new ToolIconView(modeIcons[i],modeNames[i],()->selectMode(index));
            (i==2?right:left).addView(modes[i],new LayoutParams(-1,dp(38)));
        }
        drawToolButton=new ToolIconView(R.drawable.origram_avatar_tool_lasso,tr("Лассо","Lasso"),()->{lasso=!lasso;updateModes();refresh();});
        left.addView(drawToolButton,new LayoutParams(-1,dp(38)));
        eraserButton=new ToolIconView(R.drawable.origram_avatar_tool_eraser,tr("Ластик","Eraser"),()->{erasing=!erasing;updateModes();refresh();});
        left.addView(eraserButton,new LayoutParams(-1,dp(38)));
        undoButton=historyIcon(false,()->restore(undo,redo));
        redoButton=historyIcon(true,()->restore(redo,undo));
        right.addView(undoButton,new LayoutParams(dp(42),dp(38)));
        right.addView(redoButton,new LayoutParams(dp(42),dp(38)));
        fitButton=new ToolIconView(R.drawable.ori_native_resize,tr("Вписать форму","Fit shape"),this::fitCurrentShape);
        right.addView(fitButton,new LayoutParams(dp(42),dp(38)));
        leftToolGroup=groupSideTools(left,modes[0],modes[1],drawToolButton,eraserButton);
        groupSideTools(right,modes[2],fitButton,undoButton,redoButton);
        tools.addView(left,new LayoutParams(dp(52),-1));
        tools.addView(outline,new LayoutParams(0,-1,1f));
        // Keep the overview above the right tool capsule without resizing
        // or moving the editing viewport in the middle of a pinch.
        android.widget.FrameLayout rightRail=new android.widget.FrameLayout(context);
        rightRail.addView(right,new android.widget.FrameLayout.LayoutParams(-1,-1));
        rightRail.addView(zoomOverview,new android.widget.FrameLayout.LayoutParams(dp(38),dp(38),Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        tools.addView(rightRail,new LayoutParams(dp(52),-1));
        addView(tools,new LayoutParams(-1,dp(210)));
        presetRow=new LinearLayout(context){
            @Override protected void dispatchDraw(Canvas canvas){
                super.dispatchDraw(canvas);
                Bitmap bitmap=dragBitmap;
                if(bitmap==null)return;
                float cx=dragX+bitmap.getWidth()/2f,cy=dragY+bitmap.getHeight()/2f;
                canvas.save();canvas.scale(dragScale,dragScale,cx,cy);
                dragPaint.setAlpha(trashHovered?120:255);canvas.drawBitmap(bitmap,dragX,dragY,dragPaint);canvas.restore();
            }
        };
        presetRow.setLayoutDirection(LAYOUT_DIRECTION_LTR);presetRow.setGravity(Gravity.CENTER_VERTICAL);
        presetRow.setClipChildren(false);presetRow.setClipToPadding(false);
        trash=new View(context){
            final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                c.save();c.translate(getWidth()/2f-dp(12),getHeight()/2f-dp(12));c.scale(dp(24)/24f,dp(24)/24f);
                ink.setColor(trashHovered?0xffef5350:color(Theme.key_dialogTextGray2));ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(1.7f);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
                c.drawLine(4,6,20,6,ink);c.drawLine(9,3,15,3,ink);
                c.drawRoundRect(6,6,18,21,2,2,ink);c.drawLine(10,10,10,17,ink);c.drawLine(14,10,14,17,ink);c.restore();
            }
        };
        trash.setContentDescription(tr("Удалить форму","Delete shape"));trash.setVisibility(INVISIBLE);
        presetRow.addView(trash,new LayoutParams(dp(42),dp(44)));
        presetRow.addView(strip,new LayoutParams(0,dp(48),1f));
        addView(presetRow,new LayoutParams(-1,dp(48)));
        updateModes();
        slider=new OriGramCapsuleSlider(context,provider,tr("Скругление","Rounding"),v->v+"%",v->{
            if(shape==null){
                int newRadius=Math.round(v*28/100f);
                if(newRadius!=nativeRadius){if(sliderStart==null)remember();nativeRadius=newRadius;}
            }else{
                OriGramAvatarShape next=shape.round(selected,v);
                if(next!=shape){if(sliderStart==null)remember();shape=next;}
            }
            outline.invalidate();updateActions();if(sliderStart==null)saveLive();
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
                        if(action!=MotionEvent.ACTION_UP){shape=before.shape;nativeRadius=before.radius;refresh();}
                        else if(before.shape!=shape||before.radius!=nativeRadius){recordEdit(before);updateActions();saveLive();}
                    }
                }
                return handled;
            }
        };
        slider.setStepButtonsVisible(false);
        addView(slider,new LayoutParams(-1,-2));
        brushSlider=new OriGramCapsuleSlider(context,provider,tr("Размер кисти","Brush size"),v->v+"%",v->{
            if(erasing)eraserSize=v;else brushSize=v;outline.invalidate();
        },true,true){
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                if(event.getActionMasked()==MotionEvent.ACTION_DOWN)claimGesture();
                return super.dispatchTouchEvent(event);
            }
        };
        brushSlider.setStepButtonsVisible(false);
        addView(brushSlider,new LayoutParams(-1,-2));
        frameHint=new TextView(context);
        frameHint.setText(tr("Кисть и ластик создают статичную форму из кадра","Brush and eraser create a static shape from a frame"));
        frameHint.setTextSize(12);frameHint.setGravity(Gravity.CENTER);
        frameHint.setTextColor(color(Theme.key_dialogTextGray2));
        frameHint.setPadding(dp(12),dp(8),dp(12),dp(8));
        frameHint.setVisibility(GONE);
        addView(frameHint,new LayoutParams(-1,-2));
        refresh();
    }
    private OriGramSettingsCapsules.Group groupSideTools(LinearLayout column,View... controls){
        OriGramSettingsCapsules.Group group=OriGramSettingsCapsules.wrap(column,provider,null,controls);
        group.setPadding(dp(4),dp(4),dp(4),dp(4));
        group.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams outer=(LinearLayout.LayoutParams)group.getLayoutParams();
        outer.bottomMargin=0;
        group.setLayoutParams(outer);
        for(int i=0;i<controls.length;i++){
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(38));
            params.topMargin=i==0?0:dp(2);
            controls[i].setLayoutParams(params);
        }
        return group;
    }

    private boolean canAnimateTools(){
        return isAttachedToWindow()&&isLaidOut()&&isShown();
    }

    private void animateToolLayout(){
        if(!canAnimateTools())return;
        android.transition.TransitionSet transition=new android.transition.TransitionSet();
        transition.setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER);
        transition.addTransition(new android.transition.ChangeBounds());
        transition.addTransition(new android.transition.Fade());
        transition.setDuration(190);
        transition.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        transition.addTarget(leftToolGroup);
        for(ToolIconView button:modes)transition.addTarget(button);
        transition.addTarget(drawToolButton);transition.addTarget(eraserButton);
        if(slider!=null)transition.addTarget(slider);
        if(brushSlider!=null)transition.addTarget(brushSlider);
        if(frameHint!=null)transition.addTarget(frameHint);
        android.transition.TransitionManager.beginDelayedTransition(this,transition);
    }

    private void setToolSelected(ToolIconView button,boolean active){
        final boolean primary=button==modes[2];
        final int textColor=color(active||primary?Theme.key_featuredStickers_addButton:Theme.key_dialogTextBlack);
        final int fill=active?color(Theme.key_windowBackgroundWhite):primary?Theme.multAlpha(textColor,.14f):android.graphics.Color.TRANSPARENT;
        final boolean changed=button.isSelected()!=active;
        if(!changed&&button.getBackground() instanceof GradientDrawable&&toolAnimations.containsKey(button))return;
        ValueAnimator old=toolAnimations.remove(button);
        if(old!=null)old.cancel();
        final int fromText=button.iconColor;
        int fromFill=button.isSelected()?color(Theme.key_windowBackgroundWhite):android.graphics.Color.TRANSPARENT;
        if(android.os.Build.VERSION.SDK_INT>=24&&button.getBackground() instanceof GradientDrawable){
            android.content.res.ColorStateList current=((GradientDrawable)button.getBackground()).getColor();
            if(current!=null)fromFill=current.getDefaultColor();
        }
        final GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(12));
        button.setBackground(bg);button.setSelected(active);
        if(!changed||!canAnimateTools()){
            bg.setColor(fill);button.setIconColor(textColor);return;
        }
        final int startFill=fromFill;
        bg.setColor(startFill);
        final android.animation.ArgbEvaluator evaluator=new android.animation.ArgbEvaluator();
        ValueAnimator animator=ValueAnimator.ofFloat(0f,1f);
        animator.setDuration(170);animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        animator.addUpdateListener(a->{
            float t=(float)a.getAnimatedValue();
            bg.setColor((int)evaluator.evaluate(t,startFill,fill));
            button.setIconColor((int)evaluator.evaluate(t,fromText,textColor));
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator animation){
                if(toolAnimations.get(button)==animation)toolAnimations.remove(button);
            }
        });
        toolAnimations.put(button,animator);animator.start();
    }

    private void updateModes(){
        final int visibility=mode==1?VISIBLE:GONE;
        if(drawToolButton.getVisibility()!=visibility||eraserButton.getVisibility()!=visibility)animateToolLayout();
        drawToolButton.setVisibility(visibility);
        final int icon=lasso?R.drawable.origram_avatar_tool_lasso:R.drawable.photo_paint_brush;
        if(drawToolButton.iconRes!=icon){
            drawToolButton.animate().cancel();drawToolButton.setIcon(icon);
            if(canAnimateTools()&&visibility==VISIBLE){
                drawToolButton.setAlpha(.45f);
                drawToolButton.animate().alpha(1f).setDuration(150).start();
            }else drawToolButton.setAlpha(1f);
        }
        drawToolButton.setToolDescription(lasso?tr("Лассо, сменить на кисть","Lasso, switch to brush"):tr("Кисть, сменить на лассо","Brush, switch to lasso"));
        eraserButton.setVisibility(visibility);
        // Lasso/brush chooses a tool geometry for both drawing and erasing.
        // It is not a separate active mode and must stay neutral.
        setToolSelected(drawToolButton,false);
        setToolSelected(eraserButton,erasing);
        for(int i=0;i<modes.length;i++)setToolSelected(modes[i],i==mode);
        if(fitButton!=null)setToolSelected(fitButton,false);
    }
    private final class ToolIconView extends ImageView {
        private int iconRes,iconColor;
        ToolIconView(int icon,String description,Runnable action){
            super(OriGramAvatarShapeEditor.this.getContext());
            setScaleType(ScaleType.FIT_CENTER);
            setPadding(dp(6),dp(7),dp(6),dp(7));
            setIcon(icon);
            setIconColor(color(Theme.key_dialogTextBlack));
            setToolDescription(description);
            setOnClickListener(v->action.run());
        }
        void setIcon(int resource){
            iconRes=resource;setImageResource(resource);
        }
        void setIconColor(int value){
            iconColor=value;setColorFilter(value,android.graphics.PorterDuff.Mode.SRC_IN);
        }
        void setToolDescription(String description){
            setContentDescription(description);
            if(android.os.Build.VERSION.SDK_INT>=26)setTooltipText(description);
        }
    }

    private void selectMode(int index){
        if(index==2){openImport();return;}
        if(mode==index){
            if(index==0&&previewOnly){
                rememberAnimationPreviewExit();
                if(shape==null){remember();shape=OriGramAvatarShape.editableNative(nativeRadius);saveLive();}
                setPreview(false);refresh();
            }
            return;
        }
        rememberAnimationPreviewExit();
        erasing=false;mode=index;selected=-1;if(index==0&&shape==null){remember();shape=OriGramAvatarShape.editableNative(nativeRadius);saveLive();}setPreview(index!=0);updateModes();refresh();animateOutline();
    }
    private void openImport(){
        if(importPicker!=null)return;
        org.telegram.ui.ActionBar.BaseFragment host=org.telegram.ui.LaunchActivity.getLastFragment();
        if(host==null||host.getParentActivity()==null){importError();return;}
        final int generation=++importGeneration;
        final ChatAttachAlert picker=ChatAttachAlert.forAvatarShape(host.getParentActivity(),host,provider,tr("Выбрать форму","Choose shape"));
        importPicker=picker;
        final String[] selectedPath={null};
        picker.setDelegate(new ChatAttachAlert.ChatAttachViewDelegate(){
            @Override public boolean selectItemOnClicking(){return true;}
            @Override public void didPressedButton(int button,boolean arg,boolean notify,int scheduleDate,int scheduleRepeatPeriod,long effectId,boolean invertMedia,boolean forceDocument,long payStars){
                if(button!=7&&button!=8)return;
                if(selectedPath[0]!=null||importPicker!=picker)return;
                for(Object object:picker.getPhotoLayout().getSelectedPhotos().values()){
                    if(object instanceof org.telegram.messenger.MediaController.PhotoEntry){
                        org.telegram.messenger.MediaController.PhotoEntry entry=(org.telegram.messenger.MediaController.PhotoEntry)object;
                        if(!entry.isVideo&&entry.path!=null){selectedPath[0]=entry.path;break;}
                    }
                }
                if(selectedPath[0]==null){importError();return;}
                picker.dismiss(true);
            }
        });
        picker.setOnDismissListener(dialog->{
            if(importPicker==picker)importPicker=null;
            if(selectedPath[0]!=null&&generation==importGeneration&&isAttachedToWindow()){
                String path=selectedPath[0];
                android.net.Uri uri=path.startsWith("content://")||path.startsWith("file://")
                        ?android.net.Uri.parse(path):android.net.Uri.fromFile(new java.io.File(path));
                importImage(uri,generation);
            }
        });
        try{picker.init();picker.show();}
        catch(Exception e){
            importPicker=null;picker.onDestroy();org.telegram.messenger.FileLog.e(e);importError();
        }
    }
    private void importError(){
        android.widget.Toast.makeText(getContext(),tr("Не удалось импортировать форму. Выберите изображение с непустой областью","Could not import shape. Choose an image with a non-empty area"),android.widget.Toast.LENGTH_SHORT).show();
    }
    private void importImage(android.net.Uri uri,int generation){
        android.content.ContentResolver resolver=getContext().getContentResolver();
        new Thread(()->{
            Bitmap bitmap=null;
            try{
                if(android.os.Build.VERSION.SDK_INT>=28){
                    android.graphics.ImageDecoder.Source source=android.graphics.ImageDecoder.createSource(resolver,uri);
                    bitmap=android.graphics.ImageDecoder.decodeBitmap(source,(decoder,info,src)->{
                        decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                        android.util.Size size=info.getSize();
                        int longest=Math.max(size.getWidth(),size.getHeight());
                        if(longest>1024){
                            float scale=1024f/longest;
                            decoder.setTargetSize(Math.max(1,Math.round(size.getWidth()*scale)),Math.max(1,Math.round(size.getHeight()*scale)));
                        }
                    });
                }else{
                    android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
                    options.inJustDecodeBounds=true;
                    try(java.io.InputStream in=resolver.openInputStream(uri)){android.graphics.BitmapFactory.decodeStream(in,null,options);}
                    if(options.outWidth<=0||options.outHeight<=0)throw new IllegalArgumentException("Invalid image");
                    options.inSampleSize=1;while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>1024)options.inSampleSize*=2;
                    options.inJustDecodeBounds=false;
                    options.inPreferredConfig=Bitmap.Config.ARGB_8888;
                    try(java.io.InputStream in=resolver.openInputStream(uri)){bitmap=android.graphics.BitmapFactory.decodeStream(in,null,options);}
                }
            }catch(Exception e){org.telegram.messenger.FileLog.e(e);}
            final Bitmap image=bitmap;
            AndroidUtilities.runOnUIThread(()->{
                if(!isAttachedToWindow()||generation!=importGeneration){if(image!=null)image.recycle();return;}
                if(image==null){importError();return;}
                // Even a square source can need a smaller or displaced mask region.
                showImportCrop(image,generation,uri);
            });
        },"OriGramShapeImport").start();
    }
    private void showImportCrop(Bitmap image,int generation,android.net.Uri uri){
        LinearLayout content=new LinearLayout(getContext());content.setOrientation(VERTICAL);
        content.setPadding(dp(12),dp(18),dp(12),dp(12));
        TextView title=new TextView(getContext());
        title.setText(tr("Область формы","Shape area"));
        title.setTextSize(20);title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(color(Theme.key_dialogTextBlack));title.setGravity(Gravity.CENTER);
        if(android.os.Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
        content.addView(title,new LayoutParams(-1,-2));
        OriGramAvatarShapeCropView crop=new OriGramAvatarShapeCropView(getContext(),image,provider);
        crop.setContentDescription(tr("Квадратная область формы. Перемещайте рамку и изменяйте размер за углы","Square shape area. Drag the frame or resize its corners"));
        int height=Math.max(dp(160),Math.min(dp(300),getResources().getDisplayMetrics().heightPixels/2));
        LayoutParams cropParams=new LayoutParams(-1,height);cropParams.topMargin=dp(8);
        content.addView(crop,cropParams);
        TextView fit=button(tr("Вместить всё","Fit all"),()->{});
        GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(12));
        bg.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(color(Theme.key_featuredStickers_addButton),38));
        fit.setBackground(bg);fit.setTextColor(color(Theme.key_featuredStickers_addButton));
        fit.setOnClickListener(v->{
            crop.setFitAll(!crop.isFitAll());
            fit.setText(crop.isFitAll()?tr("Кадрировать","Crop"):tr("Вместить всё","Fit all"));
        });
        LayoutParams fitParams=new LayoutParams(-1,dp(44));fitParams.topMargin=dp(8);
        content.addView(fit,fitParams);
        LinearLayout actions=new LinearLayout(getContext());
        actions.setOrientation(HORIZONTAL);actions.setGravity(Gravity.CENTER);
        actions.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        OriGramActionButton cancel=new OriGramActionButton(getContext(),provider,OriGramActionButton.Kind.ACTION,tr("Отмена","Cancel"));
        OriGramActionButton apply=new OriGramActionButton(getContext(),provider,OriGramActionButton.Kind.ACTION,tr("Применить","Apply"));
        int accent=color(Theme.key_featuredStickers_addButton);
        apply.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16),Theme.multAlpha(accent,.24f),color(Theme.key_listSelector),0xFF000000));
        apply.setTextColor(accent);
        LayoutParams cancelParams=new LayoutParams(0,dp(48),1f);cancelParams.rightMargin=dp(4);
        LayoutParams applyParams=new LayoutParams(0,dp(48),1f);applyParams.leftMargin=dp(4);
        actions.addView(cancel,cancelParams);actions.addView(apply,applyParams);
        LayoutParams actionsParams=new LayoutParams(-1,-2);actionsParams.topMargin=dp(8);
        content.addView(actions,actionsParams);
        final AlertDialog dialog=new AlertDialog.Builder(getContext(),provider)
                .setView(content).setOnDismissListener(d->crop.release()).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        apply.setOnClickListener(v->{
            if(generation==importGeneration&&isAttachedToWindow()){
                apply.setEnabled(false);
                // Capture before dismissal releases the preview bitmap.
                float[] spec=crop.cropSpec();
                Bitmap mask=crop.createMask();
                dialog.dismiss();
                applyImportedMask(mask,generation,uri,spec);
            }else dialog.dismiss();
        });
        dialog.show();
    }
    private void applyImportedMask(Bitmap mask,int generation,android.net.Uri uri,float[] spec){
        final android.content.ContentResolver resolver=getContext().getContentResolver();
        new Thread(()->{
            OriGramAvatarShape result=null;
            try{
                result=OriGramAvatarAnimatedImport.decode(resolver,uri,spec);
                if(result==null)result=OriGramAvatarGifImport.decode(resolver,uri,spec);
                if(result==null)result=OriGramAvatarShape.fromMask(mask);
            }
            catch(Exception e){org.telegram.messenger.FileLog.e(e);}
            finally{mask.recycle();}
            final OriGramAvatarShape imported=result;
            AndroidUtilities.runOnUIThread(()->{
                if(!isAttachedToWindow()||generation!=importGeneration)return;
                if(imported==null){importError();return;}
                remember();shape=imported;selected=-1;mode=0;setPreview(true);updateModes();refresh();saveLive();animateOutline();
            });
        },"OriGramShapeMask").start();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();reloadSavedPresets();updateActions();}
    private static boolean sameShape(OriGramAvatarShape a,OriGramAvatarShape b){
        return a==b||(a!=null&&b!=null&&a.encode().equals(b.encode()));
    }
    private boolean matchesSaved(OriGramAvatarShapeLibrary.Entry entry){
        return sameShape(shape,entry.shape)&&(shape!=null||nativeRadius==entry.radius);
    }
    private boolean standardShape(){
        for(PresetView view:orderedViews)if(view.entry==null){
            if(shape==null&&view.preset==null&&nativeRadius==28)return true;
            if(shape==null&&nativeRadius==0&&view.id.equals(OriGramAvatarShapeLibrary.standardId(1)))return true;
            if(shape!=null&&view.preset!=null&&sameShape(shape,view.preset))return true;
        }
        return false;
    }
    private boolean hasSavedMatch(){
        for(PresetView view:savedViews)if(matchesSaved(view.entry))return true;
        return false;
    }
    private void fitCurrentShape(){
        if(shape==null||shape.isAnimated())return;
        OriGramAvatarShape fitted=shape.fit();
        if(sameShape(shape,fitted))return;
        remember();
        shape=fitted;selected=-1;
        refresh();saveLive();animateOutline();
    }
    private void saveCurrentPreset(){
        if(standardShape()||hasSavedMatch())return;
        if(savedViews.size()>=OriGramAvatarShapeLibrary.LIMIT)return;
        String base=tr("Форма","Shape");int suffix=1;
        while(!OriGramAvatarShapeLibrary.nameAvailable(base+" "+suffix,null))suffix++;
        OriGramAvatarShapeLibrary.PresetState before=OriGramAvatarShapeLibrary.snapshot();
        if(!OriGramAvatarShapeLibrary.add(base+" "+suffix,shape,nativeRadius)){
            android.widget.Toast.makeText(getContext(),tr("Не удалось сохранить форму","Could not save shape"),android.widget.Toast.LENGTH_SHORT).show();return;
        }
        push(undo,new State(before,OriGramAvatarShapeLibrary.snapshot()));redo.clear();
        reloadSavedPresets();updateActions();
        strip.post(()->strip.smoothScrollTo(Math.max(0,presets.getWidth()-strip.getWidth()),0));
    }
    private void claimGesture(){
        android.view.ViewParent parent=getParent();
        while(parent!=null){
            if(parent instanceof OriGramPreviewEditor.Panel){((OriGramPreviewEditor.Panel)parent).claimChildDrag();break;}
            parent=parent.getParent();
        }
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
    }
    private View historyIcon(boolean forward,Runnable action){
        View view=new View(getContext()){
            final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path arrow=new Path();
            @Override protected void onDraw(Canvas c){
                c.save();c.translate(getWidth()/2f-dp(12),getHeight()/2f-dp(12));c.scale(dp(24)/24f,dp(24)/24f);
                if(forward){c.translate(24,0);c.scale(-1,1);}
                ink.setColor(color(Theme.key_dialogTextBlack));ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(1.9f);
                ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
                arrow.rewind();arrow.moveTo(9,5);arrow.lineTo(3,10);arrow.lineTo(9,15);
                arrow.moveTo(3,10);arrow.lineTo(14,10);arrow.cubicTo(19,10,21,14,21,19);c.drawPath(arrow,ink);c.restore();
            }
        };
        view.setContentDescription(forward?tr("Повторить","Redo"):tr("Отменить","Undo"));view.setOnClickListener(v->action.run());return view;
    }
    private void configureDrag(PresetView item){
        item.setOnLongClickListener(v->{beginPresetDrag(item);return true;});
        item.setOnTouchListener((v,event)->presetTouch(item,event));
    }
    private void reloadSavedPresets(){
        ArrayList<OriGramAvatarShapeLibrary.Entry> entries=OriGramAvatarShapeLibrary.list();
        ArrayList<String> order=OriGramAvatarShapeLibrary.displayOrder();
        java.util.HashMap<String,PresetView> all=new java.util.HashMap<>();
        for(PresetView view:presetViews)all.put(view.id,view);
        for(PresetView view:savedViews)all.put(view.id,view);
        savedViews.clear();
        for(OriGramAvatarShapeLibrary.Entry entry:entries){
            PresetView view=all.get(entry.id);
            if(view==null||view.entry!=entry){
                view=new PresetView(getContext(),entry.shape,tr("Своя форма","Custom shape"),entry,entry.id);
                view.setOnClickListener(v->{
                    if(matchesSaved(entry))return;
                    remember();shape=entry.shape;nativeRadius=entry.radius;selected=-1;
                    if(shape!=null&&shape.isMask()&&!shape.isAnimated())mode=1;else if(mode==2||shape!=null&&shape.isAnimated())mode=0;
                    erasing=false;setPreview(true);updateModes();refresh();saveLive();animateOutline();
                });
                configureDrag(view);all.put(entry.id,view);
            }
            savedViews.add(view);
        }
        ArrayList<PresetView> next=new ArrayList<>();
        for(String id:order){PresetView view=all.get(id);if(view!=null)next.add(view);}
        for(int i=presets.getChildCount()-1;i>=0;i--){
            View child=presets.getChildAt(i);
            if(child instanceof PresetView&&!next.contains(child))presets.removeViewAt(i);
        }
        for(int i=0;i<next.size();i++){
            PresetView item=next.get(i);
            if(presets.indexOfChild(item)==i)continue;
            if(item.getParent()==presets)presets.removeView(item);
            presets.addView(item,i,new LayoutParams(dp(42),dp(44)));
        }
        orderedViews.clear();orderedViews.addAll(next);
    }
    private void beginPresetDrag(PresetView item){
        if(!presetGesture||!orderedViews.contains(item)||item.getWidth()<=0||item.getHeight()<=0)return;
        claimGesture();draggingPreset=item;dragOriginal=orderedViews.indexOf(item);dragDestination=dragOriginal;
        item.getParent().requestDisallowInterceptTouchEvent(true);
        // No layout transition or changing viewport width during a pointer sequence.
        presets.setLayoutTransition(null);
        int[] location=new int[2];
        presetRow.getLocationOnScreen(location);dragRowX=location[0];dragRowY=location[1];
        strip.getLocationOnScreen(location);dragStripX=location[0];dragStripY=location[1];
        item.getLocationOnScreen(location);dragInitialLeft=location[0];
        dragX=location[0]-dragRowX;dragY=location[1]-dragRowY;
        dragBitmap=Bitmap.createBitmap(item.getWidth(),item.getHeight(),Bitmap.Config.ARGB_8888);
        item.draw(new Canvas(dragBitmap));
        for(PresetView view:orderedViews){view.animate().cancel();view.dragOffset=0;view.setTranslationX(0);}
        item.setAlpha(0f);
        dragRawX=dragStartX;dragRawY=dragStartY;dragMoved=false;trashHovered=false;
        if(item.entry!=null){
            trash.setVisibility(VISIBLE);trash.setAlpha(0f);trash.animate().alpha(1f).setDuration(120).start();
        }else trash.setVisibility(INVISIBLE);
        dragScale=1f;dragLift=ValueAnimator.ofFloat(1f,1.10f);dragLift.setDuration(100);
        dragLift.addUpdateListener(v->{dragScale=(Float)v.getAnimatedValue();presetRow.invalidate();});dragLift.start();
        item.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        presetRow.invalidate();
    }
    private boolean overTrash(float rawX){
        // The entire vertical column is a drop target, not just the icon.
        return draggingPreset!=null&&draggingPreset.entry!=null&&trash.getVisibility()==VISIBLE
                &&rawX>=dragRowX+trash.getLeft()&&rawX<=dragRowX+trash.getRight();
    }
    private float edgeSpeed(){
        if(!dragMoved||trashHovered||dragRawY<dragStripY-dp(20)||dragRawY>dragStripY+strip.getHeight()+dp(20))return 0;
        float edge=dp(28),x=dragRawX-dragStripX;
        if(x<edge&&x>=0)return -Math.max(1,dp(9)*(1-x/edge));
        if(x>strip.getWidth()-edge&&x<=strip.getWidth())return Math.max(1,dp(9)*(1-(strip.getWidth()-x)/edge));
        return 0;
    }
    private void scheduleEdgeScroll(){
        if(!edgePosted&&edgeSpeed()!=0){edgePosted=true;strip.postOnAnimation(edgeScroll);}
    }
    private float slotCenter(int index){
        View slot=orderedViews.get(index);
        return slot.getLeft()+slot.getWidth()/2f;
    }
    private void updateDragTarget(){
        // The finger drives the ghost directly; scrolling only changes slot coordinates.
        float center=dragX+dragRowX+draggingPreset.getWidth()/2f
                -dragStripX+strip.getScrollX()-presets.getLeft();
        // Track the current insertion slot, not the original neighbour's
        // center. A symmetric 62% crossing threshold gives 24% hysteresis
        // between adjacent slots while keeping reversal responsive.
        int target=dragDestination;
        if(dragMoved&&!trashHovered){
            while(target+1<orderedViews.size()){
                float current=slotCenter(target),next=slotCenter(target+1);
                if(center<current+(next-current)*.62f)break;
                target++;
            }
            while(target>0){
                float current=slotCenter(target),previous=slotCenter(target-1);
                if(center>current-(current-previous)*.62f)break;
                target--;
            }
        }
        dragDestination=target;
        for(int i=0;i<orderedViews.size();i++)if(i!=dragOriginal){
            float offset=trashHovered?(i>dragOriginal?-dp(42):0)
                    :i>dragOriginal&&i<=target?-dp(42):i<dragOriginal&&i>=target?dp(42):0;
            PresetView other=orderedViews.get(i);
            // Compare against the animation target, not the current interpolated value.
            if(other.dragOffset!=offset){other.dragOffset=offset;other.animate().translationX(offset).setDuration(120).start();}
        }
    }
    private void updatePresetDrag(PresetView item,float rawX,float rawY){
        dragRawX=rawX;dragRawY=rawY;
        if(Math.hypot(rawX-dragStartX,rawY-dragStartY)>dp(8))dragMoved=true;
        boolean hover=dragMoved&&overTrash(rawX);
        if(hover!=trashHovered){trashHovered=hover;trash.invalidate();
            if(hover)item.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);}
        dragX=dragInitialLeft-dragRowX+rawX-dragStartX;
        updateDragTarget();scheduleEdgeScroll();presetRow.invalidate();
    }
    private void resetPresetDrag(){
        strip.removeCallbacks(edgeScroll);edgePosted=false;
        if(dragLift!=null){dragLift.cancel();dragLift=null;}
        for(PresetView view:orderedViews){view.animate().cancel();view.dragOffset=0;view.setTranslationX(0);view.setTranslationZ(0);view.setScaleX(1);view.setScaleY(1);view.setAlpha(1);view.setPressed(false);}
        trash.animate().cancel();trash.setVisibility(INVISIBLE);trashHovered=false;trash.invalidate();
        draggingPreset=null;presetGesture=false;dragBitmap=null;presetRow.invalidate();
    }
    private void finishPresetDrag(PresetView item,boolean delete,int target,boolean commit){
        java.util.HashMap<PresetView,Float> oldX=new java.util.HashMap<>();
        float oldScroll=strip.getScrollX();
        for(PresetView view:orderedViews){
            oldX.put(view,view==item?dragX+dragRowX-dragStripX+oldScroll-presets.getLeft()
                    :view.getLeft()+view.getTranslationX());
        }
        resetPresetDrag();
        if(item.getParent()!=null)item.getParent().requestDisallowInterceptTouchEvent(false);
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        if(commit&&(delete||target!=dragOriginal)){
            OriGramAvatarShapeLibrary.PresetState before=OriGramAvatarShapeLibrary.snapshot();
            if(OriGramAvatarShapeLibrary.editDisplay(item.id,target,delete)){
                push(undo,new State(before,OriGramAvatarShapeLibrary.snapshot()));redo.clear();reloadSavedPresets();
            }
        }
        updateActions();
        // Animate from the last visual positions to the committed layout, with
        // no intermediate frame in which the old positions are restored.
        androidx.core.view.OneShotPreDrawListener.add(presets,()->{
            if(draggingPreset!=null)return;
            for(PresetView view:orderedViews){
                Float x=oldX.get(view);if(x==null)continue;
                float offset=x-view.getLeft()+strip.getScrollX()-oldScroll;
                view.setTranslationX(offset);view.animate().translationX(0).setDuration(150).start();
            }
            presets.setLayoutTransition(presetTransition);
        });
        presets.requestLayout();
    }
    private boolean presetTouch(PresetView item,MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){presetGesture=true;dragStartX=event.getRawX();dragStartY=event.getRawY();return false;}
        if(draggingPreset!=item){
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)presetGesture=false;
            return false;
        }
        if(action==MotionEvent.ACTION_MOVE){claimGesture();updatePresetDrag(item,event.getRawX(),event.getRawY());return true;}
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
            boolean commit=action==MotionEvent.ACTION_UP;
            if(commit)updatePresetDrag(item,event.getRawX(),event.getRawY());
            boolean delete=commit&&dragMoved&&overTrash(event.getRawX());
            int target=dragMoved?dragDestination:dragOriginal;
            finishPresetDrag(item,delete,target,commit);return true;
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){
        importGeneration++;
        if(importPicker!=null){ChatAttachAlert picker=importPicker;importPicker=null;picker.dismiss(true);}
        if(draggingPreset!=null)resetPresetDrag();
        if(pointAnimator!=null){pointAnimator.cancel();pointAnimator=null;}
        pointAlpha=previewOnly?0f:1f;
        outline.animate().cancel();outline.setAlpha(1f);outline.setScaleX(1f);outline.setScaleY(1f);
        android.transition.TransitionManager.endTransitions(this);
        for(ValueAnimator animator:new ArrayList<>(toolAnimations.values())){animator.end();}
        toolAnimations.clear();
        drawToolButton.animate().cancel();drawToolButton.setAlpha(1f);
        presets.setLayoutTransition(presetTransition);
        presetGesture=false;super.onDetachedFromWindow();
    }
    private void setPreview(boolean preview){
        if(previewOnly==preview)return;
        previewOnly=preview;
        if(preview)selected=-1;
        if(pointAnimator!=null)pointAnimator.cancel();
        pointAnimator=ValueAnimator.ofFloat(pointAlpha,preview?0f:1f);
        pointAnimator.setDuration(150);
        pointAnimator.addUpdateListener(a->{pointAlpha=(float)a.getAnimatedValue();outline.invalidate();});
        pointAnimator.start();
    }
    private void animateOutline(){
        outline.animate().cancel();outline.setAlpha(.76f);outline.setScaleX(.97f);outline.setScaleY(.97f);
        outline.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start();
    }

    private TextView toolButton(String glyph,String description,Runnable action){
        TextView b=button(glyph,action);
        b.setTextSize(23);b.setPadding(0,0,0,0);b.setContentDescription(description);
        return b;
    }

    private final class PresetView extends View {
        final OriGramAvatarShape preset;
        final OriGramAvatarShapeLibrary.Entry entry;
        final String id;
        float dragOffset;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path=new Path();
        final Matrix matrix=new Matrix();
        final RectF rect=new RectF();
        PresetView(Context context,OriGramAvatarShape preset,String name,OriGramAvatarShapeLibrary.Entry entry,String id){
            super(context);this.preset=preset;this.entry=entry;this.id=id;setContentDescription(name);setFocusable(true);
        }
        boolean active(){
            if(entry!=null)return matchesSaved(entry);
            if(savedMatch)return false;
            if(preset==null||shape==null)return preset==shape;
            if(preset.isMask()||shape.isMask())return sameShape(preset,shape);
            if(preset.size()!=shape.size())return false;
            for(int i=0;i<shape.size();i++)
                if(Math.abs(preset.x(i)-shape.x(i))>.001f||Math.abs(preset.y(i)-shape.y(i))>.001f)return false;
            return true;
        }
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
            super.onSizeChanged(w,h,oldw,oldh);
            float side=dp(24),left=(w-side)/2,top=(h-side)/2;
            rect.set(left,top,left+side,top+side);path.rewind();
            if(preset==null){float r=entry==null?side/2:side*entry.radius/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
            else{preset.copyPath(path);matrix.setScale(side,side);matrix.postTranslate(left,top);path.transform(matrix);}
        }
        @Override protected void onDraw(Canvas c){
            if(preset!=null&&preset.isAnimated()){
                preset.currentFrame().copyPath(path);
                matrix.setScale(rect.width(),rect.height());matrix.postTranslate(rect.left,rect.top);path.transform(matrix);
                preset.scheduleFrame(this);
            }
            boolean active=isSelected();
            if(active){
                paint.setColor(color(Theme.key_featuredStickers_addButton));paint.setAlpha(42);
                c.drawRoundRect(dp(2),dp(2),getWidth()-dp(2),getHeight()-dp(2),dp(12),dp(12),paint);
            }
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
        if(shape.isMask())return 0;
        int sum=0;for(int i=0;i<shape.size();i++)sum+=shape.radius(i);
        return Math.round((float)sum/shape.size());
    }
    private State state(){return new State(shape,nativeRadius,mode,previewOnly,erasing);}
    private void push(ArrayList<State> list,State state){if(list.size()>=48)list.remove(0);list.add(state);}
    private void rememberAnimationPreviewExit(){
        State before=state();
        if(before.playsAnimation()){
            push(undo,before);redo.clear();
        }
    }
    private void recordEdit(State before){
        // A mode switch only pauses the preview; coalesce it with the first
        // actual edit so one undo returns the full original animation.
        State previous=undo.isEmpty()?null:undo.get(undo.size()-1);
        if(previous==null||!previous.playsAnimation()||previous.shape!=before.shape
                ||previous.radius!=before.radius||before.playsAnimation()){
            push(undo,before);
        }
        redo.clear();
    }
    private void remember(){recordEdit(state());}
    private void restore(ArrayList<State> from,ArrayList<State> to){
        if(from.isEmpty())return;
        State s=from.get(from.size()-1);
        if(s.library!=null){
            OriGramAvatarShapeLibrary.PresetState current=OriGramAvatarShapeLibrary.snapshot();
            if(!OriGramAvatarShapeLibrary.sameState(current,s.expectedLibrary)){
                // Another category changed the common library; never erase its later work.
                from.remove(from.size()-1);reloadSavedPresets();updateActions();return;
            }
            if(!OriGramAvatarShapeLibrary.restore(s.library))return;
            from.remove(from.size()-1);push(to,new State(current,OriGramAvatarShapeLibrary.snapshot()));reloadSavedPresets();updateActions();return;
        }
        from.remove(from.size()-1);push(to,state());
        final boolean changedShape=shape!=s.shape;
        shape=s.shape;nativeRadius=s.radius;selected=-1;
        // Undoing a shape edit must visibly restore animated content, not leave
        // it frozen in the brush/points renderer. Redo restores the exact mode.
        boolean replay=from==undo&&changedShape&&shape!=null&&shape.isAnimated();
        mode=replay?0:s.mode;erasing=!replay&&s.erasing;
        setPreview(replay||s.preview);
        updateModes();refresh();saveLive();animateOutline();
    }
    private void updateActions(){
        if(fitButton!=null){
            boolean enabled=shape!=null&&!shape.isAnimated();
            fitButton.setEnabled(enabled);
            fitButton.setAlpha(enabled?1f:.38f);
        }
        undoButton.setEnabled(!undo.isEmpty());redoButton.setEnabled(!redo.isEmpty());
        for(View b:new View[]{undoButton,redoButton}){
            float target=b.isEnabled()?1f:.38f;
            b.animate().alpha(target).setDuration(120).start();
        }
        savedMatch=hasSavedMatch();
        boolean canSave=!standardShape()&&!savedMatch&&savedViews.size()<OriGramAvatarShapeLibrary.LIMIT;
        int visibility=canSave?VISIBLE:GONE;
        if(addPreset.getVisibility()!=visibility)addPreset.setVisibility(visibility);
        for(PresetView v:presetViews){v.setSelected(v.active());v.invalidate();}
        for(PresetView v:savedViews){v.setSelected(v.active());v.invalidate();}
    }
    private void refresh(){
        boolean mask=shape!=null&&shape.isMask();
        final int roundingVisibility=mode==1||mask?GONE:VISIBLE;
        final int brushVisibility=mode==1&&!lasso?VISIBLE:GONE;
        final int hintVisibility=mode==1&&shape!=null&&shape.isAnimated()?VISIBLE:GONE;
        if(slider.getVisibility()!=roundingVisibility||brushSlider.getVisibility()!=brushVisibility||frameHint.getVisibility()!=hintVisibility)animateToolLayout();
        slider.setVisibility(roundingVisibility);
        slider.setCaption(!mask&&shape!=null&&selected>=0?tr("Скругление точки","Point rounding"):tr("Скругление","Rounding"));
        slider.setState(0,100,!mask&&shape!=null&&selected>=0?shape.radius(selected):mean());
        brushSlider.setVisibility(brushVisibility);
        frameHint.setVisibility(hintVisibility);
        brushSlider.setCaption(erasing?tr("Размер ластика","Eraser size"):tr("Размер кисти","Brush size"));
        brushSlider.setState(2,50,erasing?eraserSize:brushSize);
        updateActions();outline.invalidate();
    }

    private final class ZoomOverview extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Path path=new Path();
        private final Matrix matrix=new Matrix();
        private final RectF rect=new RectF();
        private final PreviewPhoto photo;
        private boolean photoAttached;
        ZoomOverview(Context context){
            super(context);
            photo=new PreviewPhoto(this,photoAccount,photoPeer,type);
            setContentDescription(tr("Полная аватарка, сбросить масштаб","Full avatar, reset zoom"));
            if(android.os.Build.VERSION.SDK_INT>=26)setTooltipText(getContentDescription());
            setOnClickListener(v->outline.resetZoom());
        }
        void showOverview(boolean show){
            int visibility=show?VISIBLE:INVISIBLE;
            if(getVisibility()==visibility)return;
            setVisibility(visibility);
            if(show&&isAttachedToWindow()&&!photoAttached){photo.attach();photoAttached=true;}
            else if(!show&&photoAttached){photo.detach();photoAttached=false;}
            if(show)invalidate();
        }
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();
            if(getVisibility()==VISIBLE&&!photoAttached){photo.attach();photoAttached=true;}
        }
        @Override protected void onDetachedFromWindow(){
            if(photoAttached){photo.detach();photoAttached=false;}
            super.onDetachedFromWindow();
        }
        @Override protected void onDraw(Canvas c){
            float inset=dp(3);
            rect.set(inset,inset,getWidth()-inset,getHeight()-inset);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color(Theme.key_windowBackgroundWhite));
            c.drawRoundRect(0,0,getWidth(),getHeight(),dp(12),dp(12),paint);
            path.rewind();
            if(shape==null){float r=rect.width()*nativeRadius/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
            else{
                OriGramAvatarShape shown=previewOnly&&mode!=1?shape.currentFrame():shape;
                shown.copyPath(path);matrix.setScale(rect.width(),rect.height());matrix.postTranslate(rect.left,rect.top);path.transform(matrix);
            }
            int save=c.save();c.clipPath(path);photo.draw(c,rect,paint);c.restoreToCount(save);
        }
    }

    private final class OutlineView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Path path=new Path();
        private final Matrix matrix=new Matrix();
        private final RectF rect=new RectF();
        private final PreviewPhoto photo;
        private int moving=-1;
        private State start;
        private boolean changed;
        private int pointer=-1;
        private float grabX,grabY,downX,downY;
        private boolean dragged, snappedX, snappedY;
        private boolean tapToPreview, previewTapPending, zoomGesture;
        private float zoom=1f, panX, panY, pinchDistance, pinchX, pinchY;
        private ValueAnimator zoomReset;
        private final Path drawStroke=new Path(), displayStroke=new Path();
        private final Matrix strokeMatrix=new Matrix();
        private int drawPointer=-1, drawPointCount;
        private float firstDrawX,firstDrawY,lastDrawX,lastDrawY;
        private void clearDrawStroke(){drawStroke.rewind();drawPointCount=0;}
        private void addDrawPoint(float x,float y){
            // Preserve the actual pointer trajectory outside the canvas. Clamping
            // each sample would draw an artificial stroke along the nearest edge.
            float nx=(x-rect.left)/rect.width(),ny=(y-rect.top)/rect.height();
            if(!Float.isFinite(nx)||!Float.isFinite(ny))return;
            if(drawPointCount==0){
                firstDrawX=nx;firstDrawY=ny;drawStroke.moveTo(nx,ny);
            }else{
                float dx=nx-lastDrawX,dy=ny-lastDrawY;
                if(dx*dx+dy*dy<.004f*.004f)return;
                drawStroke.lineTo(nx,ny);
            }
            lastDrawX=nx;lastDrawY=ny;drawPointCount++;
        }
        private OriGramAvatarShape drawResult(){
            int side=OriGramAvatarShape.MASK_SIDE;
            Bitmap bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
            try{
                Canvas canvas=new Canvas(bitmap);Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
                brush.setColor(android.graphics.Color.WHITE);
                if(shape!=null&&(shape.isMask()||erasing)){
                    Path previous=new Path();shape.copyPath(previous);Matrix m=new Matrix();m.setScale(side,side);previous.transform(m);canvas.drawPath(previous,brush);
                }else if(shape==null&&erasing){
                    float r=side*nativeRadius/56f;canvas.drawRoundRect(0,0,side,side,r,r,brush);
                }
                Path stroke=new Path();
                strokeMatrix.setScale(side,side);drawStroke.transform(strokeMatrix,stroke);
                // The raster canvas itself clips the brush footprint at its edge.
                canvas.clipRect(0,0,side,side);
                if(erasing)brush.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
                if(lasso){
                    stroke.setFillType(Path.FillType.WINDING);stroke.close();canvas.drawPath(stroke,brush);
                }else{
                    float diameter=side*(erasing?eraserSize:brushSize)/100f;
                    brush.setStrokeWidth(diameter);brush.setStrokeCap(Paint.Cap.ROUND);brush.setStrokeJoin(Paint.Join.ROUND);
                    brush.setStyle(Paint.Style.STROKE);canvas.drawPath(stroke,brush);
                    if(drawPointCount>0){brush.setStyle(Paint.Style.FILL);canvas.drawCircle(firstDrawX*side,firstDrawY*side,diameter/2f,brush);}
                }
                return OriGramAvatarShape.fromMask(bitmap);
            }finally{bitmap.recycle();}
        }
        private boolean drawTouch(MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(!rect.contains(event.getX(),event.getY()))return false;
                claimGesture();drawPointer=event.getPointerId(0);clearDrawStroke();addDrawPoint(event.getX(),event.getY());
                getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
            }
            if(drawPointer<0)return false;
            int idx=event.findPointerIndex(drawPointer);
            if(action==MotionEvent.ACTION_MOVE&&idx>=0){
                for(int i=0;i<event.getHistorySize();i++)addDrawPoint(event.getHistoricalX(idx,i),event.getHistoricalY(idx,i));
                addDrawPoint(event.getX(idx),event.getY(idx));invalidate();return true;
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
                if(action==MotionEvent.ACTION_UP&&idx>=0){
                    addDrawPoint(event.getX(idx),event.getY(idx));
                    if(!lasso||drawPointCount>=3){
                        OriGramAvatarShape next=drawResult();
                        if(next!=null&&!sameShape(shape,next)){remember();shape=next;selected=-1;refresh();saveLive();}
                        else if(next==null&&erasing)android.widget.Toast.makeText(getContext(),tr("Нельзя оставить аватарку полностью пустой","The avatar cannot be completely empty"),android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
                clearDrawStroke();drawPointer=-1;getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;
            }
            return true;
        }
        private final Runnable deletePoint=()->{
            if(pointer<0||moving<0||dragged||shape==null)return;
            OriGramAvatarShape next=shape.remove(moving);
            if(next==shape)return;
            shape=next;selected=-1;moving=-1;changed=true;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);refresh();
        };
        private final DashPathEffect guideDash=new DashPathEffect(new float[]{dp(4),dp(3)},0);
        OutlineView(Context context){super(context);photo=new PreviewPhoto(this,photoAccount,photoPeer,type);setContentDescription(tr("Контур аватарки","Avatar outline"));}
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();photo.attach();}
        private float baseSide(){return Math.max(1,Math.min(getWidth()-dp(8),getHeight()-dp(20)));}
        private void bounds(){
            float base=baseSide(),side=base*zoom;
            float limit=(side-base)/2f;
            panX=Math.max(-limit,Math.min(limit,panX));
            panY=Math.max(-limit,Math.min(limit,panY));
            float cx=getWidth()/2f+panX,cy=getHeight()/2f+panY;
            rect.set(cx-side/2f,cy-side/2f,cx+side/2f,cy+side/2f);
        }
        private void updateZoom(){
            bounds();
            zoomOverview.showOverview(zoom>1.001f);
            invalidate();
        }
        private void stopZoomReset(){
            if(zoomReset!=null){zoomReset.cancel();zoomReset=null;}
        }
        private void resetZoom(){
            stopZoomReset();
            final float z=zoom,x=panX,y=panY;
            zoomReset=ValueAnimator.ofFloat(0f,1f);
            zoomReset.setDuration(190);zoomReset.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
            zoomReset.addUpdateListener(a->{
                float t=(float)a.getAnimatedValue();
                zoom=1f+(z-1f)*(1f-t);panX=x*(1f-t);panY=y*(1f-t);
                updateZoom();
            });
            zoomReset.start();
        }
        private void cancelEditForZoom(){
            removeCallbacks(deletePoint);clearDrawStroke();drawPointer=-1;
            if(start!=null){
                shape=start.shape;nativeRadius=start.radius;setPreview(start.preview);
                selected=-1;
            }
            start=null;moving=-1;pointer=-1;changed=false;dragged=false;
            tapToPreview=previewTapPending=snappedX=snappedY=false;
            refresh();
        }
        private boolean handleZoom(MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                stopZoomReset();zoomGesture=false;pinchDistance=0;previewTapPending=false;
                return false;
            }
            if(action==MotionEvent.ACTION_POINTER_DOWN&&!zoomGesture){
                zoomGesture=true;cancelEditForZoom();claimGesture();
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if(!zoomGesture)return false;
            if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
                zoomGesture=false;pinchDistance=0;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            }
            int excluded=action==MotionEvent.ACTION_POINTER_UP?event.getActionIndex():-1;
            int first=-1,second=-1;
            for(int i=0;i<event.getPointerCount();i++){
                if(i==excluded)continue;
                if(first<0)first=i;else{second=i;break;}
            }
            if(second<0){pinchDistance=0;return true;}
            float ax=event.getX(first),ay=event.getY(first),bx=event.getX(second),by=event.getY(second);
            float focusX=(ax+bx)/2f,focusY=(ay+by)/2f;
            float distance=Math.max(1f,(float)Math.hypot(ax-bx,ay-by));
            if(action==MotionEvent.ACTION_MOVE&&pinchDistance>0f){
                float old=zoom;
                zoom=Math.max(1f,Math.min(5f,zoom*distance/pinchDistance));
                float ratio=zoom/old;
                // Keep the same point of the avatar under the pinch centroid.
                panX=focusX-getWidth()/2f-(pinchX-getWidth()/2f-panX)*ratio;
                panY=focusY-getHeight()/2f-(pinchY-getHeight()/2f-panY)*ratio;
                updateZoom();
            }
            pinchDistance=distance;pinchX=focusX;pinchY=focusY;
            return true;
        }
        @Override protected void onDraw(Canvas c){
            bounds();path.rewind();
            if(zoomOverview.getVisibility()==VISIBLE)zoomOverview.invalidate();
            if(shape==null){float r=rect.width()*nativeRadius/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
            else{
                OriGramAvatarShape shown=previewOnly&&mode!=1?shape.currentFrame():shape;
                shown.copyPath(path);matrix.setScale(rect.width(),rect.height());matrix.postTranslate(rect.left,rect.top);path.transform(matrix);
                if(previewOnly&&mode!=1)shape.scheduleFrame(this);
            }
            int save=c.save();c.clipPath(path);
            photo.draw(c,rect,paint);
            c.restoreToCount(save);
            if(mode==1){
                if(drawPointCount>0){
                    // Preview and saved mask share the same trajectory, rounded
                    // joins and canvas clipping. Never draw into the tool columns.
                    int clip=c.save();c.clipRect(rect);
                    float diameter=rect.width()*(erasing?eraserSize:brushSize)/100f;
                    paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(lasso?dp(2):diameter);
                    paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
                    paint.setColor(color(Theme.key_featuredStickers_addButton));
                    strokeMatrix.setScale(rect.width(),rect.height());strokeMatrix.postTranslate(rect.left,rect.top);
                    displayStroke.rewind();drawStroke.transform(strokeMatrix,displayStroke);
                    if(lasso&&drawPointCount>2)displayStroke.close();
                    c.drawPath(displayStroke,paint);
                    if(!lasso){
                        paint.setStyle(Paint.Style.FILL);
                        c.drawCircle(rect.left+firstDrawX*rect.width(),rect.top+firstDrawY*rect.height(),diameter/2f,paint);
                    }
                    paint.setStyle(Paint.Style.FILL);c.restoreToCount(clip);
                }
                return;
            }
            if(mode==2||pointAlpha<=0f)return;
            int overlay=pointAlpha<1f?c.saveLayerAlpha(0,0,getWidth(),getHeight(),Math.round(pointAlpha*255)):-1;
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawPath(path,paint);
            if(shape!=null&&shape.isMask()){
                float[] frame=shape.maskFrame();
                paint.setColor(color(Theme.key_featuredStickers_addButton));paint.setStrokeWidth(dp(1.5f));
                path.rewind();for(int i=0;i<4;i++){float x=rect.left+frame[2*i]*rect.width(),y=rect.top+frame[2*i+1]*rect.height();if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}path.close();
                c.drawPath(path,paint);paint.setStyle(Paint.Style.FILL);
                for(int i=0;i<4;i++){float x=rect.left+frame[2*i]*rect.width(),y=rect.top+frame[2*i+1]*rect.height();
                    paint.setColor(color(Theme.key_dialogBackground));c.drawCircle(x,y,dp(i==moving?8:6),paint);
                    paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawCircle(x,y,dp(i==moving?5:3),paint);}
            }else if(shape!=null){
                if(dragged&&moving>=0&&(snappedX||snappedY)){
                    paint.setColor(color(Theme.key_featuredStickers_addButton));paint.setAlpha(190);
                    paint.setStrokeWidth(dp(1));paint.setPathEffect(guideDash);
                    if(snappedX)c.drawLine(rect.centerX(),rect.top-dp(8),rect.centerX(),rect.bottom+dp(8),paint);
                    if(snappedY)c.drawLine(rect.left-dp(8),rect.centerY(),rect.right+dp(8),rect.centerY(),paint);
                    paint.setPathEffect(null);paint.setAlpha(255);
                }
                paint.setColor(color(Theme.key_dialogTextGray2));paint.setStrokeWidth(dp(1));
                for(int i=0;i<shape.size();i++){int j=(i+1)%shape.size();c.drawLine(px(i),py(i),px(j),py(j),paint);}
                paint.setStyle(Paint.Style.FILL);
                for(int i=0;i<shape.size();i++){
                    paint.setColor(color(Theme.key_dialogBackground));c.drawCircle(px(i),py(i),dp(i==selected?8:6),paint);
                    paint.setColor(color(Theme.key_featuredStickers_addButton));c.drawCircle(px(i),py(i),dp(i==selected?5:3),paint);
                }
            }
            paint.setStyle(Paint.Style.FILL);
            if(overlay!=-1)c.restoreToCount(overlay);
        }
        @Override protected void onDetachedFromWindow(){
            photo.detach();stopZoomReset();zoomGesture=false;pinchDistance=0;previewTapPending=false;
            removeCallbacks(deletePoint);clearDrawStroke();drawPointer=-1;
            if(start!=null){shape=start.shape;nativeRadius=start.radius;selected=-1;start=null;moving=-1;pointer=-1;}
            super.onDetachedFromWindow();
        }
        private boolean frameTouch(MotionEvent event,float x,float y){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                float[] frame=shape.maskFrame();
                int closest=-1;double distance=dp(23);
                for(int i=0;i<4;i++){
                    double d=Math.hypot(rect.left+frame[2*i]*rect.width()-x,rect.top+frame[2*i+1]*rect.height()-y);
                    if(d<distance){distance=d;closest=i;}
                }
                if(closest<0&&!rect.contains(x,y))return false;
                claimGesture();getParent().requestDisallowInterceptTouchEvent(true);
                moving=closest;pointer=event.getPointerId(0);start=state();changed=false;
                if(moving>=0){grabX=rect.left+frame[2*moving]*rect.width()-x;grabY=rect.top+frame[2*moving+1]*rect.height()-y;}
                invalidate();return true;
            }
            if(pointer<0)return false;
            if(action==MotionEvent.ACTION_MOVE&&moving>=0){
                if(previewOnly){rememberAnimationPreviewExit();setPreview(false);updateActions();}
                float nx=(x+grabX-rect.left)/rect.width(),ny=(y+grabY-rect.top)/rect.height();
                OriGramAvatarShape next=shape.moveMaskCorner(moving,nx,ny);
                if(next!=shape){shape=next;changed=true;invalidate();}
                // Rebase at the actual corner so overshooting the limit does
                // not create a dead zone when the finger reverses direction.
                float[] frame=shape.maskFrame();
                grabX=rect.left+frame[2*moving]*rect.width()-x;
                grabY=rect.top+frame[2*moving+1]*rect.height()-y;
                return true;
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
                if(action==MotionEvent.ACTION_UP){
                    if(previewOnly){rememberAnimationPreviewExit();setPreview(false);updateActions();}
                    if(start!=null&&changed&&!sameShape(start.shape,shape)){recordEdit(start);saveLive();}
                }
                else if(start!=null)shape=start.shape;
                start=null;moving=-1;pointer=-1;changed=false;getParent().requestDisallowInterceptTouchEvent(false);refresh();return true;
            }
            return true;
        }
        private float px(int i){return rect.left+shape.x(i)*rect.width();}
        private float py(int i){return rect.top+shape.y(i)*rect.height();}
        private int nearest(float x,float y){int best=-1;double distance=dp(23);for(int i=0;i<shape.size();i++){double d=Math.hypot(px(i)-x,py(i)-y);if(d<distance){best=i;distance=d;}}return best;}
        @Override public boolean onTouchEvent(MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN)importGeneration++;
            if(handleZoom(event))return true;
            int idx=action==MotionEvent.ACTION_DOWN?0:event.findPointerIndex(pointer);
            if(idx<0)idx=0;
            float x=event.getX(idx),y=event.getY(idx);bounds();
            if(mode==1){
                if(drawTouch(event))return true;
                if(action==MotionEvent.ACTION_DOWN){claimGesture();getParent().requestDisallowInterceptTouchEvent(true);}
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            }
            if(mode==2)return false;
            if(shape!=null&&shape.isMask()){
                if(frameTouch(event,x,y))return true;
                if(action==MotionEvent.ACTION_DOWN){claimGesture();getParent().requestDisallowInterceptTouchEvent(true);}
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            }
            if(previewTapPending){
                if(action==MotionEvent.ACTION_UP){
                    previewTapPending=false;getParent().requestDisallowInterceptTouchEvent(false);
                    if(shape==null){remember();shape=OriGramAvatarShape.editableNative(nativeRadius);saveLive();}
                    setPreview(false);refresh();
                }else if(action==MotionEvent.ACTION_CANCEL){previewTapPending=false;getParent().requestDisallowInterceptTouchEvent(false);}
                return true;
            }
            switch(action){
                case MotionEvent.ACTION_DOWN:
                    if(previewOnly){
                        claimGesture();getParent().requestDisallowInterceptTouchEvent(true);
                        previewTapPending=rect.contains(x,y);
                        return true;
                    }
                    if(shape==null)return false;
                    pointer=event.getPointerId(0);downX=x;downY=y;dragged=false;snappedX=snappedY=false;tapToPreview=false;
                    claimGesture();getParent().requestDisallowInterceptTouchEvent(true);
                    moving=nearest(x,y);start=state();changed=false;
                    if(moving>=0)postDelayed(deletePoint,android.view.ViewConfiguration.getLongPressTimeout());
                    if(moving<0&&shape.size()<OriGramAvatarShape.MAX_POINTS){
                        float best=dp(22),bx=0,by=0;int edge=-1;
                        for(int i=0;i<shape.size();i++){
                            int j=(i+1)%shape.size();float ax=px(i),ay=py(i),dx=px(j)-ax,dy=py(j)-ay;
                            float t=Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy)));
                            float nx=ax+t*dx,ny=ay+t*dy,d=(float)Math.hypot(nx-x,ny-y);
                            if(d<best){best=d;edge=i;bx=nx;by=ny;}
                        }
                        if(edge>=0){
                            int target=edge+1;
                            OriGramAvatarShape next=shape.insert(edge,(bx-rect.left)/rect.width(),(by-rect.top)/rect.height());
                            if(next!=shape){shape=next;moving=target;changed=true;}
                        }
                    }
                    tapToPreview=moving<0;
                    selected=moving;
                    if(moving>=0){grabX=px(moving)-x;grabY=py(moving)-y;}
                    refresh();return true;
                case MotionEvent.ACTION_MOVE:
                    if(pointer>=0&&!dragged&&Math.hypot(x-downX,y-downY)>android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()){
                        dragged=true;removeCallbacks(deletePoint);
                    }
                    if(moving>=0&&pointer>=0){
                        if(dragged){
                            float nx=(x+grabX-rect.left)/rect.width(),ny=(y+grabY-rect.top)/rect.height();
                            // Preserve the original finger-to-point offset. Each axis has its own release threshold.
                            float rawX=nx,rawY=ny;
                            boolean wantX=Math.abs(nx-.5f)*rect.width()<=dp(snappedX?10:6);
                            boolean wantY=Math.abs(ny-.5f)*rect.height()<=dp(snappedY?10:6);
                            if(wantX)nx=.5f;
                            if(wantY)ny=.5f;
                            OriGramAvatarShape next=shape.move(moving,nx,ny);
                            if(next==shape&&((wantX&&Math.abs(shape.x(moving)-.5f)>.0001f)
                                    ||(wantY&&Math.abs(shape.y(moving)-.5f)>.0001f)))
                                next=shape.move(moving,rawX,rawY);
                            if(next!=shape){shape=next;changed=true;}
                            snappedX=wantX&&Math.abs(shape.x(moving)-.5f)<.0001f;
                            snappedY=wantY&&Math.abs(shape.y(moving)-.5f)<.0001f;
                            invalidate();
                        }
                    }return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    removeCallbacks(deletePoint);
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(action!=MotionEvent.ACTION_UP&&start!=null){shape=start.shape;nativeRadius=start.radius;selected=-1;}
                    else if(action==MotionEvent.ACTION_UP){
                        if(pointer>=0&&tapToPreview&&!dragged&&!changed)setPreview(true);
                        if(changed&&start!=null){recordEdit(start);saveLive();}
                    }
                    moving=-1;pointer=-1;start=null;dragged=false;tapToPreview=false;snappedX=snappedY=false;refresh();return true;
            }
            return true;
        }
    }

    /** Same identity as the selected real preview row; demo cats only for missing roles. */
    private static final class PreviewPhoto {
        final Bitmap demo;
        final org.telegram.messenger.ImageReceiver receiver;
        final AvatarDrawable system;
        PreviewPhoto(View owner,int account,org.telegram.tgnet.TLObject peer,int type){
            if(type>=DialogCell.ORIGRAM_AVATAR_SAVED){
                demo=null;receiver=null;system=new AvatarDrawable();
                system.setAvatarType(type==DialogCell.ORIGRAM_AVATAR_ARCHIVE
                        ?AvatarDrawable.AVATAR_TYPE_ARCHIVED:AvatarDrawable.AVATAR_TYPE_SAVED);
                system.setRoundRadius(-2);
            }else if(peer==null){system=null;demo=OriGramPreviewAvatars.bitmap(owner.getContext(),sample(type));receiver=null;}
            else{
                system=null;
                demo=null;receiver=new org.telegram.messenger.ImageReceiver(owner);
                receiver.setCurrentAccount(account);receiver.setAllowLoadingOnAttachedOnly(true);
                AvatarDrawable placeholder=new AvatarDrawable();placeholder.setInfo(account,peer);
                receiver.setRoundRadius(0);receiver.setForUserOrChat(peer,placeholder);
            }
        }
        void attach(){if(receiver!=null)receiver.onAttachedToWindow();}
        void detach(){if(receiver!=null)receiver.onDetachedFromWindow();}
        void draw(Canvas canvas,RectF rect,Paint paint){
            if(system!=null){
                int save=canvas.save();canvas.translate(rect.left,rect.top);
                int side=dp(56);canvas.scale(rect.width()/side,rect.height()/side);
                system.setBounds(0,0,side,side);system.draw(canvas);canvas.restoreToCount(save);
            }else if(receiver!=null){receiver.setImageCoords(rect);receiver.draw(canvas);}
            else if(demo!=null)canvas.drawBitmap(demo,null,rect,paint);
        }
    }

    /** Compact live photo thumbnail in the parent settings page. */
    public static View thumbnail(Context context,Theme.ResourcesProvider provider,boolean ru,int type,Runnable open){
        return thumbnail(context,provider,ru,type,0,null,open);
    }
    public static View thumbnail(Context context,Theme.ResourcesProvider provider,boolean ru,int type,int account,org.telegram.tgnet.TLObject peer,Runnable open){
        LinearLayout row=new LinearLayout(context);row.setOrientation(HORIZONTAL);row.setGravity(Gravity.CENTER);
        GradientDrawable bg=new GradientDrawable();bg.setColor(Theme.getColor(Theme.key_windowBackgroundWhite,provider));bg.setCornerRadius(dp(18));row.setBackground(bg);
        View picture=new View(context){
            final Path path=new Path();final Matrix matrix=new Matrix();final RectF rect=new RectF();
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            final PreviewPhoto photo=new PreviewPhoto(this,account,peer,type);
            @Override protected void onAttachedToWindow(){super.onAttachedToWindow();photo.attach();}
            @Override protected void onDetachedFromWindow(){photo.detach();super.onDetachedFromWindow();}
            @Override protected void onDraw(Canvas c){
                rect.set(0,0,getWidth(),getHeight());path.rewind();
                OriGramAvatarShape shape=OriGramAvatarShape.get(type);
                if(shape==null){float r=getWidth()*DialogCell.getOriGramTypedAvatarRadius(type)/56f;path.addRoundRect(rect,r,r,Path.Direction.CW);}
                else{shape.currentFrame().copyPath(path);matrix.setScale(getWidth(),getHeight());path.transform(matrix);shape.scheduleFrame(this);}
                int save=c.save();c.clipPath(path);
                photo.draw(c,rect,paint);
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
