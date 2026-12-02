package com.z7ping.pixelworld;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Display;
import android.view.View;
import android.view.WindowInsets;
import java.time.ZonedDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

final class VillageView extends View {
    private final Paint paint=new Paint();
    private static final Typeface CLOCK_TYPEFACE=Typeface.create(Typeface.MONOSPACE,Typeface.BOLD);
    private WeatherClient.Place place;
    private WeatherClient.Snapshot weather;
    private boolean failed,busy;
    private WorldState.PreviewTime previewTime=WorldState.PreviewTime.LIVE;
    private WorldState.PreviewWeather previewWeather=WorldState.PreviewWeather.LIVE;
    private WorldState.PreviewSeason previewSeason=WorldState.PreviewSeason.LIVE;
    void setPreview(WorldState.PreviewTime time,WorldState.PreviewWeather weather,WorldState.PreviewSeason season){
        previewTime=time;previewWeather=weather;previewSeason=season;invalidate();
    }
    private Runnable displayStateListener;
    void setDisplayStateListener(Runnable listener) { displayStateListener=listener; }
    private void notifyDisplayState() {
        if (displayStateListener!=null) displayStateListener.run();
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); notifyDisplayState(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); notifyDisplayState(); }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        notifyDisplayState();
    }
    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        notifyDisplayState();
    }
    private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("HH:mm");
    VillageView(Context context){super(context);setFocusable(true);setContentDescription("像素世界，点击设置城市，长按打开设置");setBackgroundColor(Color.BLACK);}
    void update(WeatherClient.Place p,WeatherClient.Snapshot w,boolean f,boolean b){place=p;weather=w;failed=f;busy=b;}
    private WorldTheme theme=new CottageTheme();
    void setTheme(WorldTheme theme){this.theme=theme;invalidate();}
    private void text(Canvas c,String value,float x,float y,float size,int color,boolean bold,float maxWidth){
        if(maxWidth<=0)return;
        paint.setAntiAlias(true);paint.setColor(color);paint.setTextSize(size);paint.setTypeface(bold?CLOCK_TYPEFACE:Typeface.DEFAULT);
        if(paint.measureText(value)>maxWidth){
            if(maxWidth<=paint.measureText("…"))return;
            int count=paint.breakText(value,true,maxWidth-paint.measureText("…"),null);value=value.substring(0,count)+"…";
        }
        c.drawText(value,x,y,paint);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(getWidth()<=0||getHeight()<=0)return;
        boolean rear=getDisplay()!=null&&getDisplay().getDisplayId()!=Display.DEFAULT_DISPLAY;
        int l=0,t=0,r=0,b=0;
        WindowInsets wi=getRootWindowInsets();
        if(rear&&wi!=null&&wi.getDisplayCutout()!=null){
            android.view.DisplayCutout dc=wi.getDisplayCutout();
            l=dc.getSafeInsetLeft();t=dc.getSafeInsetTop();r=dc.getSafeInsetRight();b=dc.getSafeInsetBottom();
        }
        // Main preview uses full composition; a narrower already-cropped rear viewport
        // shows the right-hand farm rather than shrinking text into the camera area.
        float scale=rear?Math.max(getWidth()/320f,getHeight()/202f):Math.min(getWidth()/320f,getHeight()/202f);
        float x=rear?getWidth()-320*scale:(getWidth()-320*scale)/2;
        float y=(getHeight()-202*scale)/2;
        ZonedDateTime now=weather==null?ZonedDateTime.now():ZonedDateTime.now(weather.zone);
        WorldState.Light light=WorldState.light(now.toLocalTime(),weather==null?LocalTime.of(6,0):weather.sunrise,weather==null?LocalTime.of(18,0):weather.sunset);
        WorldState.Weather kind=weather==null?WorldState.Weather.UNKNOWN:WorldState.weather(weather.code);
        int season=WorldState.season(now.getMonthValue(),place==null?0:place.lat);
        // Do not allow front-screen demo state to alter an actual rear scene.
        boolean demo=!rear&&(previewTime!=WorldState.PreviewTime.LIVE||
            previewWeather!=WorldState.PreviewWeather.LIVE||previewSeason!=WorldState.PreviewSeason.LIVE);
        if(demo){
            now=now.with(previewTime.resolveTime(now.toLocalTime()));
            light=previewTime.resolveLight(light);
            kind=previewWeather.resolve(kind);
            season=previewSeason.resolve(season);
        }
        int step=(int)((android.os.SystemClock.elapsedRealtime()/500)%72000);
        c.drawColor(light==WorldState.Light.NIGHT?0xff24344e:0xff95acb9);
        c.save();c.translate(x,y);c.scale(scale,scale);c.clipRect(0,0,320,202);
        theme.draw(c,new WorldTheme.Frame(now,kind,light,WorldState.period(now.toLocalTime(),light),season,step));
        c.restore();
        // Draw shared information independently, constrained by the actual safe insets.
        float fallback=WorldState.cameraMargin(getWidth(),getHeight(),rear,l+t+r+b>0);
        float safeLeft=Math.max(l,fallback);
        float left=Math.max(x+116*scale,safeLeft+8*scale);
        float right=Math.min(getWidth()-r-8*scale,x+312*scale);
        float top=Math.max(t+8*scale,y+9*scale);
        if(right-left<48*scale)left=safeLeft+4*scale;
        float size=Math.min(25*scale,(right-left)/3.3f);
        if(size<=0||top+size+17*scale>getHeight()-b)return;
        int ink=light==WorldState.Light.NIGHT?0xfff3e9d3:0xff304c4d;
        text(c,now.format(CLOCK),left,top+size,size,ink,true,right-left);
        String status;
        if(demo)status="预览 · "+(previewWeather==WorldState.PreviewWeather.LIVE?"实时天气":previewWeather.label)
                +" · "+(previewSeason==WorldState.PreviewSeason.LIVE?"实时季节":previewSeason.label);
        else if(place==null)status=rear?"未设置天气城市":"点击设置天气城市";
        else if(weather==null)status=failed?"天气获取失败 · 自动重试":busy?"正在获取天气…":"天气待同步";
        else {
            long age=System.currentTimeMillis()-weather.fetched;
            status=WorldState.label(weather.code)+" · "+Math.round(weather.temperature)+"°C"+(failed||age<0||age>35*60*1000L?" · 缓存":"");
        }
        text(c,status,left,top+size+14*scale,10*scale,ink,false,right-left);
    }
}
