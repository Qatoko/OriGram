package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.SweepGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.EditText;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import java.util.function.IntConsumer;

/** Shared color sheet. Draft changes are local until Apply; swatches are explicitly saved. */
public final class OriGramDecorColorSheet {
    private static int dp(float v){return AndroidUtilities.dp(v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private OriGramDecorColorSheet(){}
    public static void show(Context context,Theme.ResourcesProvider provider,String key,IntConsumer apply){
        BottomSheet sheet=new BottomSheet(context,true,provider);
        sheet.setOriGramDragHandle(true);
        sheet.setBackgroundColor(OriGramSettingsCapsules.controlSurfaceColor(provider));
        ScrollView scroll=new ScrollView(context);scroll.setFillViewport(false);
        LinearLayout content=new LinearLayout(context);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16),dp(12),dp(16),dp(16));scroll.addView(content);
        content.setFocusableInTouchMode(true);
        sheet.setOriGramNavigationScroll(scroll);
        int foreground=Theme.getColor(Theme.key_windowBackgroundWhiteBlackText,provider);
        TextView title=new TextView(context);title.setText(text("decor_custom_color"));title.setTextSize(17);title.setTextColor(foreground);title.setGravity(Gravity.CENTER);
        content.addView(title,new LinearLayout.LayoutParams(-1,dp(36)));
        final float[] hsv=new float[3];Color.colorToHSV(OriGramDecorColors.lastColor(key),hsv);
        EditText sample=new EditText(context);
        sample.setGravity(Gravity.CENTER);sample.setTextSize(14);sample.setSingleLine(true);
        sample.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        sample.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        sample.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        sample.setSelectAllOnFocus(true);sample.setPadding(dp(12),0,dp(12),0);
        sample.setContentDescription("HEX");
        final boolean[] syncing={false};
        final Runnable updateTint=()->{int color=Color.HSVToColor(hsv);sample.setTextColor(androidx.core.graphics.ColorUtils.calculateLuminance(color)>.45f?Color.BLACK:Color.WHITE);sample.setBackground(circle(color,dp(18),0));};
        final Runnable updateSample=()->{
            syncing[0]=true;
            sample.setText(String.format(java.util.Locale.US,"#%06X",Color.HSVToColor(hsv)&0xffffff));
            sample.setError(null);
            syncing[0]=false;
            updateTint.run();
        };
        Wheel wheel=new Wheel(context,hsv,updateSample);
        content.addView(wheel,new LinearLayout.LayoutParams(-1,dp(210)));
        OriGramCapsuleSlider brightness=new OriGramCapsuleSlider(context,provider,text("decor_color_brightness"),
                v->v+"%",v->{hsv[2]=v/100f;wheel.invalidate();updateSample.run();},true,true);
        brightness.setState(0,100,Math.round(hsv[2]*100));
        brightness.setLabelIcon(org.telegram.messenger.R.drawable.msg_brightness_high);
        content.addView(brightness,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams sampleParams=new LinearLayout.LayoutParams(-1,dp(36));sampleParams.topMargin=dp(6);
        content.addView(sample,sampleParams);updateSample.run();
        sample.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence value,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence value,int start,int before,int count){}
            @Override public void afterTextChanged(Editable value){
                if(syncing[0])return;
                sample.setError(null);
                Integer color=parseHex(value.toString());
                if(color==null)return;
                Color.colorToHSV(color,hsv);
                brightness.setState(0,100,Math.round(hsv[2]*100));
                wheel.invalidate();updateTint.run();
            }
        });
        sample.setOnEditorActionListener((view,action,event)->{
            if(action!=EditorInfo.IME_ACTION_DONE)return false;
            if(parseHex(sample.getText().toString())==null){sample.setError("#RRGGBB");return true;}
            updateSample.run();AndroidUtilities.hideKeyboard(sample);content.requestFocus();return true;
        });
        TextView label=new TextView(context);label.setText(text("decor_saved_colors"));label.setTextColor(foreground);label.setTextSize(13);label.setGravity(Gravity.CENTER);content.addView(label,new LinearLayout.LayoutParams(-1,dp(40)));
        android.widget.HorizontalScrollView swatchScroll=new android.widget.HorizontalScrollView(context);swatchScroll.setFillViewport(true);swatchScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER);swatchScroll.addView(row,new android.widget.FrameLayout.LayoutParams(-2,-1));content.addView(swatchScroll,new LinearLayout.LayoutParams(-1,dp(44)));
        Swatch[] chips=new Swatch[OriGramDecorColors.SLOT_COUNT];
        Runnable refresh=()->{for(int i=0;i<chips.length;i++){int c=OriGramDecorColors.slot(i);chips[i].setSwatch(c);chips[i].setContentDescription(c==0?text("decor_save_color"):String.format(java.util.Locale.US,"#%06X",c&0xffffff));}};
        for(int i=0;i<chips.length;i++){final int index=i;Swatch chip=chips[i]=new Swatch(context,foreground,OriGramSettingsCapsules.sectionSurfaceColor(provider));chip.setFocusable(true);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(30),dp(30));lp.leftMargin=dp(2);lp.rightMargin=dp(2);row.addView(chip,lp);
            chip.setOnClickListener(v->{int c=OriGramDecorColors.slot(index);if(c==0){OriGramDecorColors.saveSlot(index,Color.HSVToColor(hsv));refresh.run();}else{Color.colorToHSV(c,hsv);brightness.setState(0,100,Math.round(hsv[2]*100));wheel.invalidate();updateSample.run();}});
            chip.setOnLongClickListener(v->{
                final int saved=OriGramDecorColors.slot(index);
                if(saved==0)return false;
                org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay menu=sheet.getSimpleMenuOverlay();
                if(menu.getVisibility()==View.VISIBLE)return true;
                org.telegram.ui.ActionBar.SimpleButtonMenuHost host=new org.telegram.ui.ActionBar.SimpleButtonMenuHost(menu,null,provider){
                    @Override public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable createMenuGlass(View owner){return null;}
                    @Override public void setMenuGlassFrostedProgress(float progress){}
                    @Override public int getMenuAnchorTint(){return saved;}
                    @Override public float getMenuAnchorCornerRadius(){return dp(15);}
                };
                host.setButton(chip);
                org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup=new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(context,provider);
                TextView remove=new TextView(context);
                remove.setText(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Delete));
                remove.setTextSize(15);remove.setGravity(Gravity.CENTER_VERTICAL);remove.setMinHeight(dp(48));remove.setMinWidth(dp(156));remove.setPadding(dp(16),dp(8),dp(16),dp(8));
                remove.setTextColor(Theme.getColor(Theme.key_text_RedBold,provider));
                OriGramInlineLabelIcon.apply(remove,org.telegram.messenger.R.drawable.msg_delete);
                remove.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector,provider),Theme.RIPPLE_MASK_ALL));
                remove.setOnClickListener(item->{menu.close(true);if(OriGramDecorColors.slot(index)==saved){OriGramDecorColors.deleteSlot(index);refresh.run();}});
                popup.addView(remove,new LinearLayout.LayoutParams(-1,-2));menu.open(host,popup);return true;
            });
        }refresh.run();
        OriGramActionButton done=new OriGramActionButton(context,provider,OriGramActionButton.Kind.ACTION,text("decor_apply_color"));done.setOnClickListener(v->{if(parseHex(sample.getText().toString())==null){sample.setError("#RRGGBB");sample.requestFocus();AndroidUtilities.showKeyboard(sample);return;}AndroidUtilities.hideKeyboard(sample);apply.accept(Color.HSVToColor(hsv));sheet.dismiss();});
        done.setOnLongClickListener(v->{
            if(OriGramDecorColors.savedCount()==0)return false;
            org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay menu=sheet.getSimpleMenuOverlay();
            if(menu.getVisibility()==View.VISIBLE)return true;
            org.telegram.ui.ActionBar.SimpleButtonMenuHost host=new org.telegram.ui.ActionBar.SimpleButtonMenuHost(menu,null,provider){
                @Override public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable createMenuGlass(View owner){return null;}
                @Override public void setMenuGlassFrostedProgress(float progress){}
                @Override public int getMenuAnchorTint(){return OriGramDecorColors.accent();}
                @Override public float getMenuAnchorCornerRadius(){return dp(20);}
            };
            host.setButton(done);
            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup=new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(context,provider);
            TextView all=new TextView(context);
            all.setText(text("decor_use_all_colors"));all.setTextSize(15);
            all.setTextColor(foreground);all.setGravity(Gravity.CENTER_VERTICAL);
            all.setMinHeight(dp(48));all.setMinWidth(dp(156));all.setPadding(dp(16),dp(8),dp(16),dp(8));
            OriGramInlineLabelIcon.apply(all,org.telegram.messenger.R.drawable.msg_palette);
            all.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector,provider),Theme.RIPPLE_MASK_ALL));
            all.setOnClickListener(item->{
                menu.close(true);
                if(OriGramDecorColors.savedCount()==0)return;
                AndroidUtilities.hideKeyboard(sample);
                apply.accept(OriGramDecorColors.APPLY_ALL_SAVED);
                sheet.dismiss();
            });
            popup.addView(all,new LinearLayout.LayoutParams(-1,-2));menu.open(host,popup);return true;
        });
        LinearLayout.LayoutParams doneParams=new LinearLayout.LayoutParams(-1,-2);doneParams.topMargin=dp(8);content.addView(done,doneParams);
        sheet.setCustomView(scroll);content.requestFocus();sheet.show();
    }
    private static Integer parseHex(String value){
        String hex=value.trim();
        if(hex.startsWith("#"))hex=hex.substring(1);
        if(!hex.matches("[0-9a-fA-F]{6}"))return null;
        return 0xff000000|Integer.parseInt(hex,16);
    }
    private static final class Swatch extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int foreground,surface;
        private int color;
        Swatch(Context context,int foreground,int surface){super(context);this.foreground=foreground;this.surface=surface;}
        void setSwatch(int color){this.color=color;setBackground(circle(color==0?surface:color,dp(100),color==0?foreground:0));invalidate();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(color!=0)return;
            float x=getWidth()/2f,y=getHeight()/2f,r=AndroidUtilities.dpf2(4);
            paint.setColor(foreground);paint.setStrokeWidth(AndroidUtilities.dpf2(1.6f));paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(x-r,y,x+r,y,paint);canvas.drawLine(x,y-r,x,y+r,paint);
        }
    }
    private static GradientDrawable circle(int color,int radius,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);if(border!=0)d.setStroke(dp(1),border);return d;}
    private static final class Wheel extends View{
        final float[] hsv;final Runnable changed;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);Shader hue,saturation;float cx,cy,r;
        Wheel(Context c,float[] hsv,Runnable changed){super(c);this.hsv=hsv;this.changed=changed;setContentDescription(text("decor_custom_color"));}
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){cx=w/2f;cy=h/2f;r=Math.max(1,Math.min(w,h)/2f-dp(10));hue=new SweepGradient(cx,cy,new int[]{Color.RED,Color.YELLOW,Color.GREEN,Color.CYAN,Color.BLUE,Color.MAGENTA,Color.RED},null);saturation=new RadialGradient(cx,cy,r,Color.WHITE,0x00ffffff,Shader.TileMode.CLAMP);}
        @Override protected void onDraw(Canvas c){if(hue==null)return;p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setShader(hue);c.drawCircle(cx,cy,r,p);p.setShader(saturation);c.drawCircle(cx,cy,r,p);p.setShader(null);p.setColor(Math.round((1-hsv[2])*255)<<24);c.drawCircle(cx,cy,r,p);double a=Math.toRadians(hsv[0]);float x=cx+(float)Math.cos(a)*r*hsv[1],y=cy+(float)Math.sin(a)*r*hsv[1];p.setColor(Color.BLACK);c.drawCircle(x,y,dp(7),p);p.setColor(Color.WHITE);c.drawCircle(x,y,dp(5.5f),p);p.setColor(Color.HSVToColor(hsv));c.drawCircle(x,y,dp(3.5f),p);}
        @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_MOVE){float x=e.getX()-cx,y=e.getY()-cy;if(a==MotionEvent.ACTION_DOWN&&Math.hypot(x,y)>r+dp(10))return false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);hsv[0]=(float)((Math.toDegrees(Math.atan2(y,x))+360)%360);hsv[1]=(float)Math.min(1,Math.hypot(x,y)/r);invalidate();changed.run();return true;}if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);return true;}return true;}
    }
}
