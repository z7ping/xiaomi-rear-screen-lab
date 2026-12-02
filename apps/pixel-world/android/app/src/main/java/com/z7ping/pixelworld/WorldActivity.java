package com.z7ping.pixelworld;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.ApplicationExitInfo;
import android.content.ClipData;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.ClipboardManager;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.os.SystemClock;
import android.os.Build;
import android.util.Log;
import android.view.Display;
import android.view.WindowManager;
import java.time.Instant;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.Toast;
import android.text.InputType;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

abstract class WorldActivity extends Activity {
    abstract boolean dedicatedRear();
    private View root;
    private android.widget.TextView staging;
    // Same-process tasks share persisted settings and one weather request.
    private static WorldActivity fetchOwner;
    private static long sharedRetryAt;
    private final Runnable syncPreferences=this::syncPreferences;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener=(p,k)->schedulePrefSync();
    private void schedulePrefSync(){handler.removeCallbacks(syncPreferences);handler.post(syncPreferences);}
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final long FRESH = 30*60*1000L, RETRY = 2*60*1000L;
    private SharedPreferences prefs;
    private VillageView village;
    private final ThemeRegistry themes=new ThemeRegistry();
    private WorldTheme selectedTheme;
    private MainScreen screen;
    private WorldState.PreviewTime previewTime=WorldState.PreviewTime.LIVE;
    private WorldState.PreviewWeather previewWeather=WorldState.PreviewWeather.LIVE;
    private WorldState.PreviewSeason previewSeason=WorldState.PreviewSeason.LIVE;
    private Boolean rearMode;
    private int appliedWindowDisplay=-1;
    private WeatherClient.Place place;
    private WeatherClient.Snapshot weather;
    private boolean running, busy, failed, destroyed, searching;
    private boolean keepRearOn, keepFlag, resumed, lockVisibilityEnabled;
    private DisplayManager displays;
    private boolean listening, lockReceiverRegistered, rearLockVisible;
    private KeyguardManager keyguard;
    private final BroadcastReceiver lockReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(destroyed)return;
            record("powerEvent="+intent.getAction());
            // Observation only: no wake, unlock, task launch or restart.
            if(isKeyguardLocked())dismissDialog();
            updateRearLockVisibility();
            reconcileDisplay();
        }
    };
    private AlertDialog activeDialog;
    private int searchEpoch;
    private String lastDisplayState = "";
    private SharedPreferences diagnostics;
    private DiagnosticExport diagnosticExport;
    private static final String TAG = "PixelWorld";
    private long nextFetch;
    private int revision;
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { displayEvent("added", id); }
        @Override public void onDisplayRemoved(int id) { displayEvent("removed", id); }
        @Override public void onDisplayChanged(int id) { displayEvent("changed", id); }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            updateDisplayPolicy();
            Display display = windowDisplay();
            boolean render=WorldState.shouldRender(running,isVisible()&&(!dedicatedRear()||Boolean.TRUE.equals(rearMode)),confirmedDisplayId()>=0 && display!=null && display.getState()==Display.STATE_ON);
            if (render) {
                VillageView scene=activeScene();
                scene.update(place,weather,failed,busy);
                updateSettings();
                if(place!=null && !busy && SystemClock.elapsedRealtime()>=Math.max(nextFetch,sharedRetryAt)) refresh();
                scene.invalidate();
            }
            // Visibility changes during this tick can enqueue another tick.
            // Keep one pending callback, including on display transitions.
            handler.removeCallbacks(this);
            if(running&&!destroyed)handler.postDelayed(this,render?500:2000);
        }
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("weather",MODE_PRIVATE);
        diagnostics=getSharedPreferences("diagnostics",MODE_PRIVATE);
        // MRSS already owns rear-only wake locks. Do not inherit old default-on
        // window flags across this stabilization upgrade; auxiliary mode is opt-in.
        keepRearOn=prefs.getBoolean("auxiliary_keep_rear_on",false);
        lockVisibilityEnabled=prefs.getBoolean("rear_lock_visibility",true);
        place=readPlace();readWeatherCache();
        displays=getSystemService(DisplayManager.class);
        keyguard=getSystemService(KeyguardManager.class);
        village=new VillageView(this);
        selectedTheme=themes.resolve(prefs.getString("theme","village-cottage"));
        village.setTheme(selectedTheme);
        village.setDisplayStateListener(this::reconcileDisplay);
        if(dedicatedRear()){
            buildRearScreen();
        }else{
            village.setOnClickListener(v->{ if(place==null) chooseCity(); });
            village.setOnLongClickListener(v->{ showOptions(); return true; });
            diagnosticExport=new DiagnosticExport(this);
            buildScreen();
        }
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        IntentFilter lockEvents=new IntentFilter();
        lockEvents.addAction(Intent.ACTION_SCREEN_OFF);
        lockEvents.addAction(Intent.ACTION_SCREEN_ON);
        lockEvents.addAction(Intent.ACTION_USER_PRESENT);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(lockReceiver,lockEvents,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(lockReceiver,lockEvents);
        lockReceiverRegistered=true;
        record("onCreate");
    }
    private void buildScreen(){
        screen=new MainScreen(this,village,this::chooseCity,this::chooseTheme,
            this::choosePreview,this::showRearSettings,this::showProjectionHelp,this::showDiagnosticOptions);
        root=screen.root();setContentView(root);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            screen.root().setOnApplyWindowInsetsListener((view,insets)->{
                android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                screen.setSafeInsets(safe.left,safe.top,safe.right,safe.bottom);
                return insets;
            });
        }
        updateSettings();
    }
    private void choosePreview(int dimension){
        if(dedicatedRear()||!canShowDialog()||confirmedDisplayId()!=0)return;
        String title;String[] labels;int checked;
        if(dimension==0){
            title="预览昼夜";WorldState.PreviewTime[] values=WorldState.PreviewTime.values();
            labels=new String[values.length];for(int i=0;i<values.length;i++)labels[i]=values[i].label;
            checked=previewTime.ordinal();
        }else if(dimension==1){
            title="预览天气";WorldState.PreviewWeather[] values=WorldState.PreviewWeather.values();
            labels=new String[values.length];for(int i=0;i<values.length;i++)labels[i]=values[i].label;
            checked=previewWeather.ordinal();
        }else{
            title="预览季节";WorldState.PreviewSeason[] values=WorldState.PreviewSeason.values();
            labels=new String[values.length];for(int i=0;i<values.length;i++)labels[i]=values[i].label;
            checked=previewSeason.ordinal();
        }
        showDialog(new AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(labels,checked,(dialog,which)->{
                if(dimension==0)previewTime=WorldState.PreviewTime.values()[which];
                else if(dimension==1)previewWeather=WorldState.PreviewWeather.values()[which];
                else previewSeason=WorldState.PreviewSeason.values()[which];
                applyPreview();dialog.dismiss();
            }).setNeutralButton("恢复实时",(dialog,which)->{
                previewTime=WorldState.PreviewTime.LIVE;previewWeather=WorldState.PreviewWeather.LIVE;
                previewSeason=WorldState.PreviewSeason.LIVE;applyPreview();
            }).setNegativeButton("取消",null).create());
    }
    private void applyPreview(){
        village.setPreview(previewTime,previewWeather,previewSeason);
        screen.setPreviewLabels(previewTime.label,previewWeather.label,previewSeason.label);
    }
    private void showRearSettings(){
        if(dedicatedRear()||!canShowDialog()||confirmedDisplayId()!=0)return;
        String[] items={"应用辅助常亮","锁屏时允许背屏显示"};
        boolean[] checked={keepRearOn,lockVisibilityEnabled};
        showDialog(new AlertDialog.Builder(this).setTitle("背屏设置")
            .setMultiChoiceItems(items,checked,(dialog,which,enabled)->{
                if(which==0)setKeepRearOn(enabled);else setLockVisibility(enabled);
            }).setPositiveButton("完成",null).create());
    }
    private void buildRearScreen(){
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        frame.setBackgroundColor(0xfffafbf8);
        frame.addView(village,new android.widget.FrameLayout.LayoutParams(-1,-1));
        village.setVisibility(View.INVISIBLE);
        staging=new android.widget.TextView(this);
        staging.setText("场景已准备好\n下拉控制中心，点击 MRSS「切换至背屏」\n返回键可退出场景");
        staging.setTextSize(18);staging.setTextColor(0xff263c33);
        staging.setGravity(android.view.Gravity.CENTER);staging.setPadding(24,24,24,24);
        frame.addView(staging,new android.widget.FrameLayout.LayoutParams(-1,-1));
        root=frame;setContentView(root);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
    }
    private WeatherClient.Place readPlace(){
        if(!prefs.contains("city"))return null;
        return new WeatherClient.Place(prefs.getString("city",""),Double.longBitsToDouble(prefs.getLong("lat",0)),Double.longBitsToDouble(prefs.getLong("lon",0)));
    }
    private static boolean samePlace(WeatherClient.Place a,WeatherClient.Place b){
        return a==b||(a!=null&&b!=null&&a.name.equals(b.name)&&a.lat==b.lat&&a.lon==b.lon);
    }
    private void readWeatherCache(){
        try{
            weather=new WeatherClient.Snapshot(prefs.getString("json",""),prefs.getLong("fetched",0));
            nextFetch=SystemClock.elapsedRealtime()+WorldState.remainingFreshMillis(System.currentTimeMillis()-weather.fetched,FRESH);
        }catch(Exception e){weather=null;nextFetch=0;}
    }
    private void syncPreferences(){
        if(destroyed)return;
        WeatherClient.Place current=readPlace();
        if(!samePlace(place,current)){
            place=current;revision++;busy=false;failed=false;weather=null;nextFetch=0;
        }
        long fetched=prefs.getLong("fetched",0);
        if((weather==null&&fetched>0)||(weather!=null&&weather.fetched!=fetched)){
            readWeatherCache();if(weather!=null)failed=false;
        }
        WorldTheme theme=themes.resolve(prefs.getString("theme","village-cottage"));
        if(!theme.id().equals(selectedTheme.id())){selectedTheme=theme;village.setTheme(theme);}
        keepRearOn=prefs.getBoolean("auxiliary_keep_rear_on",false);
        lockVisibilityEnabled=prefs.getBoolean("rear_lock_visibility",true);
        updateSettings();reconcileDisplay();
    }
    boolean isRearDisplaying(){return dedicatedRear()&&running&&!destroyed&&confirmedDisplayId()==1&&isVisible();}
    private void updateSettings(){
        if(screen==null||Boolean.TRUE.equals(rearMode))return;
        String status=weather==null?(failed?"天气获取失败 · 自动重试":busy?"天气同步中…":"天气待同步"):
            WorldState.label(weather.code)+" · "+Math.round(weather.temperature)+"°C";
        if(weather!=null){long age=System.currentTimeMillis()-weather.fetched;if(failed||age<0||age>35*60*1000L)status+=" · 缓存";}
        screen.update(selectedTheme.name(),place==null?null:place.name,status,keepRearOn,lockVisibilityEnabled);
    }
    private void showProjectionHelp(){
        if(dedicatedRear()||!canShowDialog()||confirmedDisplayId()!=0)return;
        if(RearActivity.alreadyDisplaying()){
            Toast.makeText(this,"像素世界已在背屏显示",Toast.LENGTH_SHORT).show();return;
        }
        // Explicitly prepare the exact scene task; MRSS tile moves that foreground task.
        startActivity(new Intent(this,RearActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    private void setKeepRearOn(boolean enabled){
        if(keepRearOn==enabled)return;
        keepRearOn=enabled;
        prefs.edit().putBoolean("auxiliary_keep_rear_on",enabled).apply();
        updateDisplayPolicy();updateSettings();record("keepRearOn="+enabled);
    }
    private void setLockVisibility(boolean enabled){
        if(lockVisibilityEnabled==enabled)return;
        lockVisibilityEnabled=enabled;
        prefs.edit().putBoolean("rear_lock_visibility",enabled).apply();
        updateRearLockVisibility();
        updateSettings();
        record("lockVisibilityEnabled="+enabled);
    }
    private boolean applyWindowMode(int displayId){
        if(!isVisible() || confirmedDisplayId()!=displayId)return false;
        boolean rear=WorldState.useRearWindow(dedicatedRear(),displayId);
        // The window can be attached before its controller is available during a move.
        WindowInsetsController controller=null;
        if(Build.VERSION.SDK_INT>=30){
            controller=getWindow().getInsetsController();
            if(controller==null || root.getRootWindowInsets()==null)return false;
        }
        if(Build.VERSION.SDK_INT>=28){
            WindowManager.LayoutParams params=getWindow().getAttributes();
            int mode=rear?(Build.VERSION.SDK_INT>=30?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES):WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            if(params.layoutInDisplayCutoutMode!=mode){params.layoutInDisplayCutoutMode=mode;getWindow().setAttributes(params);}
        }
        if(Build.VERSION.SDK_INT>=30){
            if(rear){
                // Do not issue a hide request when this display has no visible system bars.
                WindowInsets insets=root.getRootWindowInsets();
                if(insets.isVisible(WindowInsets.Type.statusBars()) || insets.isVisible(WindowInsets.Type.navigationBars())){
                    controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    controller.hide(WindowInsets.Type.systemBars());
                }
            }else controller.show(WindowInsets.Type.systemBars());
        } else getWindow().getDecorView().setSystemUiVisibility(rear?5894:0);
        return true;
    }
    private void updateScreenMode(boolean rear){
        if(rearMode!=null&&rearMode==rear)return;
        // Clear the old window's optional keep flag before changing display policy.
        clearKeepFlag();
        rearMode=rear;
        searchEpoch++;searching=false;dismissDialog();
        if(dedicatedRear()){
            village.setVisibility(rear?View.VISIBLE:View.INVISIBLE);
            staging.setVisibility(rear?View.GONE:View.VISIBLE);
        }
        activeScene().update(place,weather,failed,busy);
        activeScene().invalidate();
        appliedWindowDisplay=-1;
        root.requestApplyInsets();updateSettings();
        record("mode="+(rear?"rear":"main"));
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        // A focus callback can arrive before display migration completes.
        // Never reapply immersive flags using a cached display mode here.
        record("focus="+focus);
        reconcileDisplay();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        record("onNewIntent");
        reconcileDisplay();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        record("onSaveInstanceState");
        super.onSaveInstanceState(state);
    }
    @Override public void onTopResumedActivityChanged(boolean topResumed){
        super.onTopResumedActivityChanged(topResumed);
        record("topResumed="+topResumed);
        reconcileDisplay();
    }
    @Override protected void onStart() {
        super.onStart();
        running=true;
        syncPreferences();
        if (displays!=null && !listening) {
            displays.registerDisplayListener(displayListener,handler);
            listening=true;
        }
        record("onStart");
        reconcileDisplay();
    }
    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        updateRearLockVisibility();
        record("onResume");
        reconcileDisplay();
    }
    @Override protected void onPause() {
        // A rear activity can remain visible while the main display owns focus.
        resumed=false;
        if(isKeyguardLocked())dismissDialog();
        updateRearLockVisibility();
        record("onPause");
        super.onPause();
    }
    @Override protected void onStop() {
        running=false;
        appliedWindowDisplay=-1;
        handler.removeCallbacks(tick);
        unregisterDisplayListener();
        searchEpoch++;
        searching=false;
        dismissDialog();
        updateDisplayPolicy();
        record("onStop");
        super.onStop();
    }
    @Override public void onUserLeaveHint(){
        super.onUserLeaveHint();record("onUserLeaveHint");
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);record("onTrimMemory="+level);
    }
    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        record("configurationChanged");
        reconcileDisplay();
    }
    @Override protected void onDestroy() {
        record("onDestroy");
        destroyed=true;
        running=false;
        handler.removeCallbacks(tick);
        unregisterDisplayListener();
        dismissDialog();
        if (village!=null) village.setDisplayStateListener(null);
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        handler.removeCallbacks(syncPreferences);
        if(fetchOwner==this)fetchOwner=null;
        if(lockReceiverRegistered){unregisterReceiver(lockReceiver);lockReceiverRegistered=false;}
        updateDisplayPolicy();
        if(diagnosticExport!=null)diagnosticExport.close();
        worker.shutdownNow();
        super.onDestroy();
    }

    private VillageView activeScene(){return village;}
    private Display windowDisplay(){return root==null?null:root.getDisplay();}
    private int validDisplayId(Display display){return display!=null&&display.isValid()?display.getDisplayId():-1;}
    private int activityDisplayId(){
        if(Build.VERSION.SDK_INT<30)return validDisplayId(windowDisplay());
        return validDisplayId(getDisplay());
    }
    private int confirmedDisplayId(){
        return WorldState.confirmedDisplayId(validDisplayId(windowDisplay()),activityDisplayId());
    }
    private boolean isVisible() {
        return root!=null && root.isAttachedToWindow() && root.isShown()
                && root.getWindowVisibility()==View.VISIBLE;
    }
    private boolean isKeyguardLocked(){return keyguard!=null&&keyguard.isKeyguardLocked();}
    private void updateRearLockVisibility(){
        // Only the confirmed rear scene may stay visible during keyguard. Never
        // request dismissal of keyguard or turn the screen on from this Activity.
        boolean want=dedicatedRear()&&lockVisibilityEnabled&&WorldState.shouldShowWhenLocked(confirmedDisplayId(),Boolean.TRUE.equals(rearMode),destroyed,isFinishing());
        if(want==rearLockVisible)return;
        rearLockVisible=want;
        if(Build.VERSION.SDK_INT>=27)setShowWhenLocked(want);
        else if(want)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        record("rearLockVisible="+want);
    }
    private void clearKeepFlag(){
        if(keepFlag){keepFlag=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    }
    private String displayPower(int id){
        Display d=displays==null?null:displays.getDisplay(id);
        if(d==null)return "absent";
        switch(d.getState()){
            case Display.STATE_ON:return "ON";
            case Display.STATE_OFF:return "OFF";
            case Display.STATE_DOZE:return "DOZE";
            case Display.STATE_DOZE_SUSPEND:return "DOZE_SUSPEND";
            case Display.STATE_ON_SUSPEND:return "ON_SUSPEND";
            default:return String.valueOf(d.getState());
        }
    }

    private void unregisterDisplayListener() {
        if (listening) { displays.unregisterDisplayListener(displayListener); listening=false; }
    }

    private void displayEvent(String kind, int id) {
        if (!running || destroyed) return;
        if ((id==Display.DEFAULT_DISPLAY||id==1) && !displayState().equals(lastDisplayState))
            record("display event "+kind+" id="+id);
        reconcileDisplay();
    }

    private void reconcileDisplay() {
        // Run after the framework completes visibility / attachment callbacks.
        if (!running || destroyed || village==null) return;
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private void updateDisplayPolicy() {
        if (root==null) return;
        boolean visible=isVisible();
        int displayId=confirmedDisplayId();
        // A migrating window must never issue immersive/power requests against a stale display.
        boolean rear=WorldState.useRearWindow(dedicatedRear(),displayId);
        // Revoke before switching to the settings view or when migration is uncertain.
        updateRearLockVisibility();
        if(displayId>=0 && visible && running && !destroyed){
            updateScreenMode(rear);
            updateRearLockVisibility();
            if(appliedWindowDisplay!=displayId && applyWindowMode(displayId)){
                appliedWindowDisplay=displayId;
                record("windowModeApplied="+displayId);
            }
        }else if(displayId<0){
            appliedWindowDisplay=-1;
        }
        boolean want=WorldState.shouldKeepScreenOn(running,visible,rear,keepRearOn);
        if (want!=keepFlag) {
            keepFlag=want;
            if (want) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        String state=displayState();
        if (!state.equals(lastDisplayState)) {
            lastDisplayState=state;
            record("display changed");
        }
    }

    private String displayState() {
        Display display=windowDisplay();
        VillageView scene=activeScene();
        return "display="+(display==null?"none":display.getDisplayId())
                +" power="+(display==null?"unknown":display.getState())
                +" activityDisplay="+activityDisplayId()+" confirmed="+confirmedDisplayId()
                +" mainPower="+displayPower(0)+" rearPower="+displayPower(1)
                +" activity="+getClass().getSimpleName()+" mode="+rearMode+" applied="+appliedWindowDisplay
                +" scene="+(scene==null?"none":scene.getWidth()+"x"+scene.getHeight())
                +" locked="+isKeyguardLocked()+" lockVisibilityEnabled="+lockVisibilityEnabled+" rearLockVisible="+rearLockVisible
                +" visible="+isVisible()+" resumed="+resumed
                +" focused="+(root!=null && root.hasWindowFocus())
                +" started="+running+" keep="+keepFlag+" task="+getTaskId()
                +" instance="+Integer.toHexString(System.identityHashCode(this))+" root="+isTaskRoot()
                +" finishing="+isFinishing()+" changingConfig="+isChangingConfigurations();
    }

    private void record(String event) {
        if (diagnostics==null) return;
        String entry=Instant.now()+" pid="+android.os.Process.myPid()+" "+event+" "+displayState();
        Log.i(TAG,entry);
        // Small, local-only rolling journal; never records city, weather query or device ID.
        String history=diagnostics.getString("history","")+entry+"\n";
        if (history.length()>32000) {
            int first=history.indexOf('\n',history.length()-32000);
            history=first>=0?history.substring(first+1):history.substring(history.length()-32000);
        }
        diagnostics.edit().putString("history",history).apply();
    }

    private boolean canShowDialog() {
        return !destroyed && !isFinishing() && resumed && isVisible() && !isKeyguardLocked() && confirmedDisplayId()>=0;
    }

    private void dismissDialog() {
        AlertDialog dialog=activeDialog;
        activeDialog=null;
        if (dialog!=null) dialog.dismiss();
    }

    private void showDialog(AlertDialog dialog) {
        if (!canShowDialog()) return;
        dismissDialog();
        activeDialog=dialog;
        dialog.setOnDismissListener(d->{ if (activeDialog==dialog) activeDialog=null; });
        dialog.show();
    }

    private void showOptions() {
        if (!canShowDialog()) return;
        String[] options={"场景主题："+selectedTheme.name(),"更换天气城市","应用辅助常亮："+(keepRearOn?"开启（点击关闭）":"关闭（点击开启）"),"故障诊断"};
        showDialog(new AlertDialog.Builder(this).setTitle("像素世界").setItems(options,(d,which)->{
            if (which==0) chooseTheme();
            else if (which==1) chooseCity();
            else if (which==2) {
                setKeepRearOn(!keepRearOn);
                Toast.makeText(this,keepRearOn?"应用辅助常亮已开启":"应用辅助常亮已关闭",Toast.LENGTH_SHORT).show();
            } else showDiagnosticOptions();
        }).setNegativeButton("取消",null).create());
    }

    private void chooseTheme() {
        List<WorldTheme> all=themes.all();
        String[] names=new String[all.size()];int checked=0;
        for(int i=0;i<all.size();i++){
            names[i]=all.get(i).name();if(all.get(i).id().equals(selectedTheme.id()))checked=i;
        }
        showDialog(new AlertDialog.Builder(this).setTitle("场景主题").setSingleChoiceItems(names,checked,(dialog,which)->{
            selectedTheme=all.get(which);
            prefs.edit().putString("theme",selectedTheme.id()).apply();
            village.setTheme(selectedTheme);updateSettings();dialog.dismiss();
        }).setNegativeButton("取消",null).create());
    }

    private String localDiagnostics() {
        String version="unknown";
        try { version=getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        StringBuilder out=new StringBuilder("Pixel World "+version+"\n");
        out.append(diagnostics.getString("history",""));
        if (Build.VERSION.SDK_INT>=30) {
            try {
                ActivityManager manager=getSystemService(ActivityManager.class);
                if (manager!=null) for (ApplicationExitInfo exit:manager.getHistoricalProcessExitReasons(getPackageName(),0,3)) {
                    out.append("exit ").append(Instant.ofEpochMilli(exit.getTimestamp())).append(" pid=").append(exit.getPid())
                        .append(" reason=").append(exit.getReason()).append(" status=").append(exit.getStatus()).append('\n');
                }
            } catch (RuntimeException e) { out.append("exit history unavailable\n"); }
        }
        return out.toString();
    }

    private void copyDiagnostics(){
        ClipboardManager clipboard=getSystemService(ClipboardManager.class);
        if (clipboard!=null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Pixel World diagnostics",localDiagnostics()));
            Toast.makeText(this,"诊断日志已复制",Toast.LENGTH_SHORT).show();
        }
    }

    private void showDiagnosticOptions(){
        if(diagnosticExport==null||!canShowDialog())return;
        String[] options={"采集并导出完整诊断","保存上次采集报告","复制应用日志"};
        showDialog(new AlertDialog.Builder(this).setTitle("故障诊断")
            .setItems(options,(d,which)->{
                if(which==0)confirmDiagnosticExport();
                else if(which==1)diagnosticExport.saveLast();
                else copyDiagnostics();
            }).setNegativeButton("取消",null).create());
    }
    private void confirmDiagnosticExport(){
        if(!canShowDialog())return;
        showDialog(new AlertDialog.Builder(this).setTitle("采集完整诊断")
            .setMessage("通过 Shizuku 读取近期相关系统日志、MRSS 日志、任务及双屏电源状态，并附上应用日志。可能包含其他应用名称和系统信息；文件只保存在本机，不自动上传。建议故障发生后先采集，再重新投屏。")
            .setPositiveButton("采集",(d,w)->diagnosticExport.collect(localDiagnostics()))
            .setNegativeButton("取消",null).create());
    }
    boolean canSaveDiagnosticNow(){return canShowDialog()&&confirmedDisplayId()==0;}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(diagnosticExport!=null)diagnosticExport.onActivityResult(requestCode,resultCode,data);
    }

    private void chooseCity() {
        if(searching || !canShowDialog()) return;
        EditText input=new EditText(this);
        input.setSingleLine(true); input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("城市名，例如 西安 / Xi'an");
        showDialog(new AlertDialog.Builder(this).setTitle("设置天气城市").setMessage("天气来自 Open-Meteo；仅发送你选择的城市和坐标，不读取手机定位。长按场景可重新设置。")
            .setView(input).setNegativeButton("取消",null).setPositiveButton("搜索",(d,w)->search(input.getText().toString().trim())).create());
    }
    private void search(String query) {
        if(query.length()<2){ Toast.makeText(this,"请输入至少两个字符",Toast.LENGTH_SHORT).show(); return; }
        if (!canShowDialog() || searching) return;
        searching=true;
        final int epoch=++searchEpoch;
        Toast.makeText(this,"正在搜索城市",Toast.LENGTH_SHORT).show();
        worker.execute(()->{
            try {
                List<WeatherClient.Place> results=WeatherClient.search(query);
                handler.post(()->{
                    if(destroyed || epoch!=searchEpoch)return;
                    searching=false;
                    if(!canShowDialog())return;
                    if(results.isEmpty()){ Toast.makeText(this,"未找到城市，请尝试拼音",Toast.LENGTH_LONG).show(); return; }
                    String[] names=new String[results.size()];
                    for(int i=0;i<names.length;i++) names[i]=results.get(i).name;
                    showDialog(new AlertDialog.Builder(this).setTitle("选择城市").setItems(names,(d,i)->select(results.get(i))).setNegativeButton("取消",null).create());
                });
            }catch(Exception e){ handler.post(()->{ if(!destroyed && epoch==searchEpoch){ searching=false; if(canShowDialog()) Toast.makeText(this,"城市搜索失败，请检查网络后重试",Toast.LENGTH_LONG).show(); } }); }
        });
    }
    private void select(WeatherClient.Place p) {
        revision++; place=p; weather=null; failed=false; busy=false; nextFetch=0;sharedRetryAt=0;
        prefs.edit().putString("city",p.name).putLong("lat",Double.doubleToLongBits(p.lat)).putLong("lon",Double.doubleToLongBits(p.lon)).remove("json").remove("fetched").apply();
        refresh();
    }
    private void refresh() {
        if(busy || place==null || destroyed || fetchOwner!=null || SystemClock.elapsedRealtime()<sharedRetryAt)return;
        fetchOwner=this;busy=true; final int rev=revision; final WeatherClient.Place requested=place;
        worker.execute(()->{
            try {
                String raw=WeatherClient.forecast(requested);
                long now=System.currentTimeMillis();
                WeatherClient.Snapshot received=new WeatherClient.Snapshot(raw,now);
                handler.post(()->{
                    if(fetchOwner==this)fetchOwner=null;
                    if(destroyed || rev!=revision || !samePlace(requested,readPlace())){busy=false;return;}
                    sharedRetryAt=0;weather=received; busy=false; failed=false; nextFetch=SystemClock.elapsedRealtime()+FRESH;
                    prefs.edit().putString("json",raw).putLong("fetched",now).apply();
                });
            }catch(Exception e){ handler.post(()->{
                if(fetchOwner==this)fetchOwner=null;
                if(destroyed || rev!=revision || !samePlace(requested,readPlace())){busy=false;return;}
                busy=false; failed=true; nextFetch=SystemClock.elapsedRealtime()+RETRY;sharedRetryAt=nextFetch;
            }); }
        });
    }
}
