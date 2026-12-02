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
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Native front-screen layout following the approved full-scene prototype.
 * Both scene Views stay attached to separate containers. Rear mode never
 * uses the ScrollView or its measured height, scroll position or focus.
 */
final class MainScreen {
    private static final int PAGE=0xfffafbf8, INK=0xff263c33, MUTED=0xff6e8174;
    private static final int ACCENT=0xff345d47, GREEN=0xff527e60, BORDER=0xffe1e7df;
    private static final int WHITE=0xffffffff, PILL=0xffe3ebdf;
    private final Context context;
    private final FrameLayout root;
    private final ScrollView scroll;
    private final VillageView rearScene;
    private final LinearLayout page, header, settings;
    private final FrameLayout preview;
    private final ImageView cameraOverlay;
    private final TextView themePill, weatherLabel, cityValue, themeValue;
    private final Switch keepSwitch, lockSwitch;
    private final java.util.function.Consumer<Boolean> keepChanged;
    private boolean rear, updating;
    private int insetLeft,insetTop,insetRight,insetBottom;

    MainScreen(Context context,VillageView village,VillageView rearScene,Runnable city,Runnable theme,
               java.util.function.Consumer<Boolean> keep,java.util.function.Consumer<Boolean> lockVisibility,Runnable project,Runnable diagnostics){
        this.context=context;keepChanged=keep;this.rearScene=rearScene;
        root=new FrameLayout(context);root.setBackgroundColor(PAGE);
        scroll=new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        page=vertical();page.setBackgroundColor(PAGE);
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        root.addView(rearScene,new FrameLayout.LayoutParams(-1,-1));
        rearScene.setVisibility(View.GONE);
        header=new LinearLayout(context);header.setOrientation(LinearLayout.HORIZONTAL);header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles=vertical();
        TextView title=text("像素世界",26,INK,true);titles.addView(title);
        TextView en=text("PIXEL WORLD",11,MUTED,false);en.setLetterSpacing(.12f);titles.addView(en);
        header.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        themePill=text("田园小屋",12,ACCENT,false);
        themePill.setPadding(dp(10),dp(7),dp(10),dp(7));themePill.setBackground(shape(PILL,7,0));
        header.addView(themePill,new LinearLayout.LayoutParams(-2,-2));
        add(page,header,-2,0,16);

        preview=new FrameLayout(context);
        preview.setBackground(shape(0xff95acb9,12,0));preview.setClipToOutline(true);
        preview.addView(village,new FrameLayout.LayoutParams(-1,-1));
        cameraOverlay=new ImageView(context);cameraOverlay.setImageResource(R.drawable.rear_camera_preview);
        cameraOverlay.setScaleType(ImageView.ScaleType.FIT_XY);
        cameraOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        preview.addView(cameraOverlay,new FrameLayout.LayoutParams(-1,-1));
        add(page,preview,dp(200),0,0);

        settings=vertical();add(page,settings,-2,0,0);
        LinearLayout summary=new LinearLayout(context);summary.setGravity(Gravity.CENTER_VERTICAL);
        weatherLabel=text("天气待同步",12,MUTED,false);
        weatherLabel.setMaxLines(2);weatherLabel.setEllipsize(TextUtils.TruncateAt.END);
        summary.addView(weatherLabel,new LinearLayout.LayoutParams(0,-2,1));
        TextView previewLabel=text("背屏预览",12,MUTED,false);
        summary.addView(previewLabel);add(settings,summary,-2,10,0);

        section(settings,"世界设置");
        LinearLayout world=card();
        cityValue=row(world,"天气城市","选择城市",city);
        divider(world);
        themeValue=row(world,"场景主题","田园小屋",theme);
        divider(world);
        // No unsupported manual time override: reflect the actual live behavior.
        infoRow(world,"昼夜同步","自动跟随");
        add(settings,world,-2,0,0);

        section(settings,"背屏设置");
        LinearLayout rearSettings=card();
        keepSwitch=settingSwitch("应用辅助常亮",keepChanged);
        rearSettings.addView(keepSwitch,new LinearLayout.LayoutParams(-1,-2));
        divider(rearSettings);
        lockSwitch=settingSwitch("锁屏时允许背屏显示",lockVisibility);
        rearSettings.addView(lockSwitch,new LinearLayout.LayoutParams(-1,-2));
        TextView lockHint=text("兼容性选项：如果锁屏后恢复原生背屏，可关闭此项进行对照。",12,MUTED,false);
        add(rearSettings,lockHint,-2,0,10);
        divider(rearSettings);
        infoRow(rearSettings,"投屏及常亮服务","MRSS");
        add(settings,rearSettings,-2,0,0);

        Button projectButton=button("投放到背屏",true,project);
        add(settings,projectButton,dp(50),18,0);
        LinearLayout footer=new LinearLayout(context);footer.setGravity(Gravity.CENTER_VERTICAL);
        TextView hint=text("使用 MRSS 快捷开关",12,MUTED,false);
        footer.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
        Button log=button("故障诊断 ›",false,diagnostics);
        footer.addView(log,new LinearLayout.LayoutParams(-2,dp(48)));
        add(settings,footer,-2,4,0);
        TextView attribution=text("天气数据：Open-Meteo · CC BY 4.0",11,MUTED,false);
        add(settings,attribution,-2,2,0);

        scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->resizePreview());
        applyPadding();
    }

    View root(){return root;}
    VillageView activeScene(VillageView front){return rear?rearScene:front;}
    void setSafeInsets(int l,int t,int r,int b){
        insetLeft=l;insetTop=t;insetRight=r;insetBottom=b;
        applyPadding();resizePreview();
    }
    void setRearMode(boolean enabled){
        if(rear==enabled)return;
        rear=enabled;
        // Switch only sibling visibility, never resize or reparent the active rear scene.
        if(rear){
            rearScene.setVisibility(View.VISIBLE);
            scroll.setVisibility(View.GONE);
        }else{
            scroll.setVisibility(View.VISIBLE);
            rearScene.setVisibility(View.GONE);
            resizePreview();
        }
        root.requestLayout();
    }
    void update(String theme,String city,String status,boolean keep,boolean lockVisibility){
        setText(themePill,theme);
        setText(themeValue,theme);
        setText(cityValue,city==null?"选择城市":city);
        String summary=city==null?status:city.split(" · ",2)[0]+" · "+status;
        setText(weatherLabel,summary);
        updating=true;
        try{
            if(keepSwitch.isChecked()!=keep)keepSwitch.setChecked(keep);
            if(lockSwitch.isChecked()!=lockVisibility)lockSwitch.setChecked(lockVisibility);
        }
        finally{updating=false;}
    }
    private Switch settingSwitch(String title,java.util.function.Consumer<Boolean> changed){
        Switch control=new Switch(context);
        control.setText(title);control.setTextSize(14);control.setTextColor(INK);
        control.setMinHeight(dp(52));control.setGravity(Gravity.CENTER_VERTICAL);
        control.setThumbTintList(ColorStateList.valueOf(WHITE));
        control.setTrackTintList(new ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},
            new int[]{GREEN,0xffcfd7ce}));
        control.setOnCheckedChangeListener((button,checked)->{if(!updating)changed.accept(checked);});
        return control;
    }
    private void applyPadding(){
        // Insets are applied to the main UI only; rear scene uses its own cutout logic.
        scroll.setPadding(insetLeft,insetTop,insetRight,insetBottom);
        page.setPadding(dp(16),dp(20),dp(16),dp(12));
    }
    private void resizePreview(){
        if(rear)return;
        int w=scroll.getWidth()-scroll.getPaddingLeft()-scroll.getPaddingRight()-page.getPaddingLeft()-page.getPaddingRight();
        int h=Math.round(w*202f/320f);
        if(w<=0||h<=0)return;
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)preview.getLayoutParams();
        if(lp.height!=h){lp.height=h;preview.setLayoutParams(lp);}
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
    private void section(LinearLayout parent,String s){
        TextView title=text(s,12,MUTED,true);add(parent,title,-2,18,8);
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
    private void infoRow(LinearLayout parent,String title,String value){
        LinearLayout row=rowBase(parent,title);TextView val=text(value,13,MUTED,false);
        val.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(12);row.addView(val,lp);
    }
    private Button button(String title,boolean primary,Runnable click){
        Button b=new Button(context);b.setText(title);b.setAllCaps(false);b.setTextSize(primary?15:13);
        b.setTextColor(primary?WHITE:ACCENT);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));
        b.setPadding(dp(12),0,dp(12),0);b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary?0x30ffffff:0x15527e60),shape(primary?ACCENT:Color.TRANSPARENT,10,0),shape(WHITE,10,0)));
        b.setOnClickListener(v->click.run());return b;
    }
}
