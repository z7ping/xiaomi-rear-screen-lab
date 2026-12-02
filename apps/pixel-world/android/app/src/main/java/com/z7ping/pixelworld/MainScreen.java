package com.z7ping.pixelworld;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Native front-screen dashboard; the dedicated rear Activity has its own view. */
final class MainScreen {
    private static final int PAGE=0xfffafbf8, INK=0xff263c33, MUTED=0xff6e8174;
    private static final int ACCENT=0xff345d47, BORDER=0xffe1e7df;
    private static final int WHITE=0xffffffff, PILL=0xffe3ebdf;
    private final Context context;
    private final FrameLayout root, previewSlot, preview;
    private final LinearLayout page;
    private final TextView weatherLabel,cityValue,themeValue;
    private final Button timeButton,weatherButton,seasonButton;
    private int insetLeft,insetTop,insetRight,insetBottom;

    MainScreen(Context context,VillageView village,Runnable city,Runnable theme,
               java.util.function.IntConsumer previewChoice,Runnable rearSettings,Runnable project,Runnable diagnostics){
        this.context=context;
        root=new FrameLayout(context);root.setBackgroundColor(PAGE);
        page=vertical();page.setBackgroundColor(PAGE);
        root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles=vertical();
        TextView title=text("像素世界",26,INK,true);titles.addView(title);
        TextView en=text("PIXEL WORLD",11,MUTED,false);en.setLetterSpacing(.12f);titles.addView(en);
        header.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        Button settingsButton=button("背屏设置",false,rearSettings);
        header.addView(settingsButton,new LinearLayout.LayoutParams(-2,dp(48)));
        add(page,header,-2,0,8);

        LinearLayout world=card();
        cityValue=row(world,"天气城市","选择城市",city);
        divider(world);
        themeValue=row(world,"场景主题","田园小屋",theme);
        add(page,world,-2,0,8);

        // Allocate only remaining height to preview; fit the original 320:202
        // composition inside it without clipping, including landscape/short windows.
        previewSlot=new FrameLayout(context);
        page.addView(previewSlot,new LinearLayout.LayoutParams(-1,0,1));
        preview=new FrameLayout(context);
        preview.setBackground(shape(0xff95acb9,12,0));preview.setClipToOutline(true);
        preview.addView(village,new FrameLayout.LayoutParams(-1,-1));
        ImageView cameraOverlay=new ImageView(context);cameraOverlay.setImageResource(R.drawable.rear_camera_preview);
        cameraOverlay.setScaleType(ImageView.ScaleType.FIT_XY);
        cameraOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        preview.addView(cameraOverlay,new FrameLayout.LayoutParams(-1,-1));
        previewSlot.addView(preview,new FrameLayout.LayoutParams(0,0,Gravity.CENTER));
        previewSlot.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)->resizePreview());

        LinearLayout summary=new LinearLayout(context);summary.setGravity(Gravity.CENTER_VERTICAL);
        weatherLabel=text("天气待同步",12,MUTED,false);
        weatherLabel.setSingleLine(true);weatherLabel.setEllipsize(TextUtils.TruncateAt.END);
        summary.addView(weatherLabel,new LinearLayout.LayoutParams(0,-2,1));
        TextView previewLabel=text("背屏预览 · 仅主屏",12,MUTED,false);
        summary.addView(previewLabel);add(page,summary,-2,6,2);

        LinearLayout controls=new LinearLayout(context);controls.setGravity(Gravity.CENTER_VERTICAL);
        timeButton=button("昼夜 · 自动",false,()->previewChoice.accept(0));
        weatherButton=button("天气 · 自动",false,()->previewChoice.accept(1));
        seasonButton=button("季节 · 自动",false,()->previewChoice.accept(2));
        for(Button control:new Button[]{timeButton,weatherButton,seasonButton}){
            control.setSingleLine(true);control.setEllipsize(TextUtils.TruncateAt.END);
            controls.addView(control,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        add(page,controls,-2,0,6);

        Button projectButton=button("投放到背屏",true,project);
        add(page,projectButton,dp(50),0,0);
        LinearLayout footer=new LinearLayout(context);footer.setGravity(Gravity.CENTER_VERTICAL);
        TextView hint=text("Open-Meteo · CC BY 4.0",11,MUTED,false);
        hint.setSingleLine(true);hint.setEllipsize(TextUtils.TruncateAt.END);
        footer.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
        Button log=button("故障诊断 ›",false,diagnostics);
        footer.addView(log,new LinearLayout.LayoutParams(-2,dp(48)));
        add(page,footer,-2,2,0);
        applyPadding();
    }

    View root(){return root;}
    void setSafeInsets(int l,int t,int r,int b){
        insetLeft=l;insetTop=t;insetRight=r;insetBottom=b;
        applyPadding();
    }
    void update(String theme,String city,String status,boolean keep,boolean lockVisibility){
        setText(themeValue,theme);
        setText(cityValue,city==null?"选择城市":city);
        String summary=city==null?status:city.split(" · ",2)[0]+" · "+status;
        setText(weatherLabel,summary);
    }
    void setPreviewLabels(String time,String weather,String season){
        setText(timeButton,"昼夜 · "+time);
        setText(weatherButton,"天气 · "+weather);
        setText(seasonButton,"季节 · "+season);
    }
    private void applyPadding(){
        root.setPadding(insetLeft,insetTop,insetRight,insetBottom);
        page.setPadding(dp(16),dp(12),dp(16),dp(8));
    }
    private void resizePreview(){
        int w=previewSlot.getWidth(),h=previewSlot.getHeight();
        if(w<=0||h<=0)return;
        int width=Math.min(w,Math.round(h*320f/202f));
        int height=Math.min(h,Math.round(width*202f/320f));
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)preview.getLayoutParams();
        if(lp.width!=width||lp.height!=height){lp.width=width;lp.height=height;preview.setLayoutParams(lp);}
    }
    private int dp(float n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(context);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private GradientDrawable shape(int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView text(String value,float size,int color,boolean bold){
        TextView t=new TextView(context);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private void setText(TextView v,String s){if(!s.contentEquals(v.getText()))v.setText(s);}
    private void add(LinearLayout parent,View child,int height,int top,int bottom){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height);p.topMargin=dp(top);p.bottomMargin=dp(bottom);parent.addView(child,p);
    }
    private LinearLayout card(){
        LinearLayout v=vertical();v.setBackground(shape(WHITE,12,BORDER));v.setPadding(dp(12),0,dp(12),0);return v;
    }
    private void divider(LinearLayout v){
        View line=new View(context);line.setBackgroundColor(0xffedf0eb);
        v.addView(line,new LinearLayout.LayoutParams(-1,Math.max(1,dp(1))));
    }
    private LinearLayout rowBase(LinearLayout parent,String title){
        LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(52));
        TextView key=text(title,14,INK,false);row.addView(key,new LinearLayout.LayoutParams(-2,-2));
        parent.addView(row,new LinearLayout.LayoutParams(-1,-2));return row;
    }
    private TextView row(LinearLayout parent,String title,String value,Runnable click){
        LinearLayout row=rowBase(parent,title);
        TextView val=text(value,13,ACCENT,false);val.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);val.setSingleLine();val.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(0,-2,1);vp.leftMargin=dp(12);
        row.addView(val,vp);
        TextView arrow=text("›",22,MUTED,false);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-2,-2);ap.leftMargin=dp(8);row.addView(arrow,ap);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x15527e60),null,shape(WHITE,4,0)));
        row.setFocusable(true);row.setOnClickListener(v->click.run());
        return val;
    }
    private Button button(String title,boolean primary,Runnable click){
        Button b=new Button(context);b.setText(title);b.setAllCaps(false);b.setTextSize(primary?15:13);
        b.setTextColor(primary?WHITE:ACCENT);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));
        b.setPadding(dp(12),0,dp(12),0);b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary?0x30ffffff:0x15527e60),shape(primary?ACCENT:Color.TRANSPARENT,10,0),shape(WHITE,10,0)));
        b.setOnClickListener(v->click.run());return b;
    }
}
