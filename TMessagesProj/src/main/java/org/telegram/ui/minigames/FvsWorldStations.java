package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.messenger.OriGramSettingsStrings;

/** Small, accessible world objects replace the hub toolbar and menu cards.
 * Positions use the same normalized scene coordinates as other landmarks. */
final class FvsWorldStations extends ViewGroup {
    private enum Kind { EXIT, WORKSHOP, RETURN, DEFENSE, ATTACK, CATALOG, SIGN, WALLET, ALMANAC, SHOP, DUAL, HOME }
    private static final class Slot {
        final Kind kind;
        final float x,y,w,h;
        String label;
        final int tint;
        final Runnable action;
        Slot(Kind kind,float x,float y,float w,float h,String label,int tint,Runnable action){
            this.kind=kind;this.x=x;this.y=y;this.w=w;this.h=h;this.label=label;this.tint=tint;this.action=action;
        }
    }
    private final java.util.ArrayList<Slot> slots=new java.util.ArrayList<>();
    private static final int GREEN=0xff4f7968,WARM=0xff9a735b,STONE=0xff627c80;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    FvsWorldStations(Context c,FvsWorldCamera.Zone zone,int balance,Runnable back,Runnable settings,
            Runnable catalog,Runnable almanac,java.util.function.Consumer<CvsRoute> route,Runnable shop,Runnable dual,Runnable residence){
        super(c);setClipChildren(false);setClipToPadding(false);
        if(zone==FvsWorldCamera.Zone.CENTER){
            add(Kind.EXIT,137,221,182,89,text("minigames_exit"),GREEN,back);
            add(Kind.WORKSHOP,863,221,182,89,text("fvs_world_settings"),WARM,settings);
            return;
        }
        boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
        boolean library=zone==FvsWorldCamera.Zone.ALMANAC;
        int tint=library?STONE:freedom?GREEN:WARM;
        if(library){
            add(Kind.RETURN,863,220,182,88,text("fvs_world_return_home"),tint,back);
            add(Kind.WORKSHOP,137,220,182,88,text("fvs_world_settings"),tint,settings);
            add(Kind.SIGN,500,151,320,57,text("fvs_world_almanac"),tint,null);
            add(Kind.CATALOG,500,326,290,182,text("fvs_army_catalog"),tint,catalog);
        }else{
            add(Kind.RETURN,FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.CAMP_DOOR_X),
                    FvsAccountHomeLayout.CAMP_DOOR_BOTTOM,FvsAccountHomeLayout.CAMP_DOOR_W,
                    FvsAccountHomeLayout.CAMP_DOOR_H,text("fvs_world_return_home"),tint,back);
            add(Kind.SHOP,FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.SHOP_X),
                    FvsAccountHomeLayout.shopY(freedom),FvsAccountHomeLayout.SHOP_W,FvsAccountHomeLayout.SHOP_H,text("fvs_faction_shop"),tint,shop);
            add(Kind.HOME,FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.RESIDENCE_X),
                    FvsAccountHomeLayout.residenceY(freedom),FvsAccountHomeLayout.RESIDENCE_W,FvsAccountHomeLayout.RESIDENCE_H,text("fvs_faction_home"),tint,residence);
            add(Kind.DUAL,500,190,180,60,text("fvs_faction_dual"),tint,dual);
            CvsCampaign faction=freedom?CvsCampaign.CHATS:CvsCampaign.BOTS;
            for(CvsRoute r:CvsRoute.values())if(r.mentor==faction){
                boolean defense=r.mode==CvsCampaign.CHATS;
                add(defense?Kind.DEFENSE:Kind.ATTACK,FvsPortalGeometry.routeX(r)*1000,FvsAccountHomeLayout.ROUTE_Y,FvsAccountHomeLayout.ROUTE_W,FvsAccountHomeLayout.ROUTE_H,
                        text(r.role()),tint,()->route.accept(r));
            }
        }
    }
    void updateBalance(FvsCurrency currency,int balance){
        for(int i=0;i<slots.size();i++)if(slots.get(i).kind==Kind.WALLET){
            Slot s=slots.get(i);s.label=text(currency.title)+"  "+balance;
            View v=getChildAt(i);v.setContentDescription(s.label);v.invalidate();
        }
    }
    private void add(Kind kind,float x,float y,float w,float h,String label,int tint,Runnable action){
        Slot slot=new Slot(kind,x,y,w,h,label,tint,action);
        slots.add(slot);addView(new Station(getContext(),slot),new LayoutParams(0,0));
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        for(int i=0;i<slots.size();i++){
            Slot s=slots.get(i);
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(s.w*w/1000f)),MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(s.h*h/500f)),MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        for(int i=0;i<slots.size();i++){
            Slot s=slots.get(i);View v=getChildAt(i);
            int w=v.getMeasuredWidth(),h=v.getMeasuredHeight();
            int x=Math.round(s.x*(r-l)/1000f-w*.5f),y=Math.round(s.y*(b-t)/500f-h);
            v.layout(x,y,x+w,y+h);
        }
    }
    private static final class Station extends View {
        private final Slot slot;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Station(Context c,Slot s){
            super(c);slot=s;
            setContentDescription(s.label);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setFocusable(true);
            if(s.action!=null)setOnClickListener(v->s.action.run());
        }
        private void box(Canvas c,float l,float t,float r,float b,float radius,int color){
            p.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,p);
        }
        private void oval(Canvas c,float l,float t,float r,float b,int color){
            p.setColor(color);c.drawOval(l,t,r,b,p);
        }
        private void line(Canvas c,float x,float y,float x2,float y2,float stroke,int color){
            p.setColor(color);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);
        }
        private void polygon(Canvas c,int color,float... xy){
            path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
            path.close();p.setColor(color);c.drawPath(path,p);
        }
        private void label(Canvas c,float x,float y,float size,float maxWidth,int color){
            p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setColor(color);p.setTextSize(size);
            float width=p.measureText(slot.label);
            if(width>maxWidth)p.setTextSize(size*maxWidth/width);
            c.drawText(slot.label,x,y,p);
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            // Exterior return is the real door painted by the environment.
            if(slot.kind==Kind.RETURN&&slot.h==FvsAccountHomeLayout.CAMP_DOOR_H)return;
            int saved=c.save();
            boolean door=slot.kind==Kind.DEFENSE||slot.kind==Kind.ATTACK||slot.kind==Kind.CATALOG;
            boolean wallet=slot.kind==Kind.WALLET;
            boolean shop=slot.kind==Kind.SHOP;
            boolean residence=slot.kind==Kind.HOME;
            float w=200,h=door||shop||residence?150:84;
            // Same world projection as foundations and background, not a second fit-inside scale.
            if(residence||shop||slot.kind==Kind.DEFENSE||slot.kind==Kind.ATTACK)c.scale(getWidth()/w,getHeight()/h);
            else {float scale=Math.min(getWidth()/w,getHeight()/h);c.translate((getWidth()-w*scale)*.5f,getHeight()-h*scale);c.scale(scale,scale);}
            int ink=0xff554b3c,cream=0xffeee0c2,tint=slot.tint;
            if(residence&&tint==WARM){
                // Security service quarters: rectangular module, recessed entry and vents.
                oval(c,4,132,195,150,0x35616d5d);
                polygon(c,0xff87958e,151,35,194,12,194,116,151,140);
                box(c,10,35,151,140,2,0xffa9b5ad);
                polygon(c,0xffc7cfbf,10,35,53,12,194,12,151,35);
                box(c,7,33,155,42,1,0xff52686a);
                box(c,18,57,65,91,2,0xff52686a);box(c,22,61,61,87,1,0xff83a0a2);
                line(c,42,61,42,87,1.8f,0xff52686a);
                box(c,80,74,128,140,2,0xff506265);box(c,85,79,123,136,1,0xff778b89);
                line(c,104,80,104,135,1.5f,0xff52686a);
                box(c,112,104,117,112,1,cream);
                for(int i=0;i<4;i++)polygon(c,0xff586c70,160,52+i*12,184,39+i*12,184,43+i*12,160,56+i*12);
                box(c,36,43,137,61,2,0xff5d7071);label(c,86,56,13,94,cream);
                polygon(c,0xff9aaba6,73,140,135,140,144,148,65,148);
            }else if(residence){
                // Three visible planes, with the foundation touching the
                // authored ground pad. The rear corner rises with the roof.
                oval(c,4,132,197,149,0x35616d5d);
                polygon(c,0xff8b795f,152,49,193,32,193,116,152,140);
                box(c,15,50,154,139,3,0xff735941);
                box(c,21,55,150,134,2,0xffd5c6a4);
                polygon(c,0xffab9b80,152,125,193,104,193,116,152,140);
                polygon(c,0xff688272,9,51,80,12,121,0,193,34,154,51);
                polygon(c,tint,80,12,121,0,193,34,154,51);
                polygon(c,0xff486155,9,51,154,51,193,34,193,40,154,57,9,57);
                box(c,27,79,57,109,3,ink);box(c,31,83,53,105,2,0xff8caeaa);
                line(c,42,83,42,105,2,cream);
                box(c,85,81,126,135,3,ink);box(c,90,85,121,132,2,tint);
                oval(c,109,107,115,113,cream);
                polygon(c,0xff647d76,164,68,183,59,183,89,164,99);
                line(c,173,64,173,94,1.8f,cream);
                box(c,49,56,133,75,3,0xffe6d4ad);label(c,91,69,14,77,ink);
                box(c,17,113,62,133,3,0xff977e5e);
                for(int i=0;i<3;i++){oval(c,20+i*13,104,34+i*13,119,0xff7a9873);oval(c,25+i*13,104,30+i*13,109,0xffe5c785);}
                box(c,77,132,133,140,2,0xffb49b77);
            }else if(shop&&tint==WARM){
                // A fixed service kiosk, not the Freedom van mirrored.
                oval(c,4,132,196,150,0x35616d5d);
                polygon(c,0xff7f9290,161,29,193,13,193,121,161,143);
                box(c,10,29,162,143,3,0xffa9b4aa);
                polygon(c,0xffc7d0c6,10,29,42,13,193,13,161,29);
                box(c,10,27,162,38,1,0xff52686a);
                box(c,25,48,147,102,3,0xff52686a);box(c,30,53,142,97,2,0xff8ca9a6);
                for(int i=0;i<3;i++){box(c,38+i*33,66,59+i*33,91,2,0xffd0d5c3);box(c,40+i*33,63,57+i*33,68,1,0xff697e7c);}
                box(c,20,99,151,111,2,0xff697f7d);box(c,40,115,131,136,2,0xff5d7071);label(c,86,129,15,86,cream);
                box(c,166,45,185,69,2,0xff52686a);oval(c,171,51,180,59,0xffb5d899);
            }else if(shop){
                // A parked service van, the physical entrance to the faction shop.
                oval(c,4,126,196,148,0x35616d5d);
                box(c,10,42,144,125,9,0xff66523e);
                box(c,16,48,140,119,5,tint);
                polygon(c,tint,140,67,169,67,190,95,190,124,140,124);
                polygon(c,0xffa4beb7,146,73,166,73,181,94,146,94);
                box(c,143,96,189,125,4,tint);
                box(c,28,58,126,100,4,0xffe6d4ad);
                box(c,31,62,123,83,3,0xff70563e);
                for(int i=0;i<5;i++)box(c,31+i*18,61,40+i*18,74,1,cream);
                label(c,77,95,15,92,ink);
                box(c,7,111,193,124,3,0xff82735d);
                oval(c,26,111,60,145,ink);oval(c,34,119,52,137,0xffb6a48b);
                oval(c,148,111,182,145,ink);oval(c,156,119,174,137,0xffb6a48b);
            }else if(door){
                // Campaign doors are cut into the shared pavilion facade.
                // The catalog retains its separate interior exhibit frame.
                if(slot.kind==Kind.CATALOG){
                    oval(c,9,134,191,150,0x36616d5d);
                    box(c,15,34,185,142,8,0xff9f937a);
                    box(c,23,41,177,142,6,0xffc7b89a);
                }else{
                    box(c,28,26,172,146,3,0xffa79c83);
                    box(c,31,31,169,143,3,0xff7c705d);
                    box(c,36,37,164,144,3,0xffb5aa90);
                    box(c,24,142,176,149,1,0xff8c806c);
                }
                box(c,43,50,157,138,7,ink);
                box(c,49,56,151,134,5,tint);
                if(tint==WARM&&slot.kind!=Kind.CATALOG){
                    box(c,51,58,99,133,2,0xff879c98);box(c,101,58,149,133,2,0xff718784);
                    line(c,100,58,100,133,2,ink);box(c,91,98,96,109,1,cream);box(c,104,98,109,109,1,cream);
                }else{for(int i=0;i<3;i++)line(c,70+i*30,59,70+i*30,129,1.8f,ink);oval(c,133,98,141,106,cream);}
                if(slot.kind==Kind.CATALOG)polygon(c,0xff746550,6,38,100,2,194,38);
                box(c,21,24,179,51,4,0xffe6d4ad);
                label(c,100,42,16,146,ink);
                if(slot.kind==Kind.DEFENSE){
                    polygon(c,cream,89,72,100,68,111,72,110,86,100,94,90,86);
                }else if(slot.kind==Kind.ATTACK){
                    line(c,88,87,111,72,3,cream);line(c,111,72,102,72,3,cream);line(c,111,72,109,82,3,cream);
                }else{
                    polygon(c,cream,84,72,100,76,116,72,116,91,100,95,84,91);
                    line(c,100,77,100,94,2,ink);
                }
            }else if(wallet){
                oval(c,10,71,190,84,0x30616c59);
                box(c,24,19,176,77,5,0xffa4967e);
                box(c,30,15,170,59,6,0xff73553d);
                box(c,35,20,165,54,4,cream);label(c,100,42,18,119,ink);
            }else{
                // The exchange sign stands on two feet; the other signs are
                // mounted to the actual rear wall.
                box(c,10,12,190,76,8,0x32616c59);
                box(c,8,8,192,72,7,0xff695440);
                box(c,14,14,186,66,5,slot.kind==Kind.SIGN?cream:tint);
                oval(c,18,18,24,24,0xffcbb38e);oval(c,176,56,182,62,0xffcbb38e);
                boolean title=slot.kind==Kind.SIGN;
                if(title){label(c,100,47,19,153,ink);}
                else{
                    if(slot.kind==Kind.WORKSHOP){
                        for(int i=0;i<6;i++){
                            float angle=(float)(i*Math.PI/3);
                            line(c,100+(float)Math.cos(angle)*7,27+(float)Math.sin(angle)*7,
                                    100+(float)Math.cos(angle)*11,27+(float)Math.sin(angle)*11,3,cream);
                        }
                        oval(c,91,18,109,36,cream);oval(c,96,23,104,31,tint);
                    }else if(slot.kind==Kind.DUAL){
                        line(c,86,24,114,24,3,cream);line(c,114,24,106,17,3,cream);
                        line(c,114,33,86,33,3,cream);line(c,86,33,94,40,3,cream);
                    }else if(slot.kind==Kind.ALMANAC){
                        polygon(c,cream,89,20,100,23,111,20,111,34,100,37,89,34);
                        line(c,100,23,100,36,1.5f,tint);
                    }else{
                        line(c,89,28,111,28,3,cream);
                        line(c,89,28,97,20,3,cream);line(c,89,28,97,36,3,cream);
                    }
                    label(c,100,55,15,155,cream);
                }
            }
            if(slot.action!=null&&isPressed()&&!shop&&!residence){
                box(c,door?16:9,door?34:9,door?184:191,door?142:71,6,0x22ffffff);
            }
            c.restoreToCount(saved);
        }
    }
}
