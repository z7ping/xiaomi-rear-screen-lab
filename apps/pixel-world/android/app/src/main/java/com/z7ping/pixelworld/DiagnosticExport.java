package com.z7ping.pixelworld;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.AtomicFile;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

/** Explicit collection, private retained snapshot, then Android's document picker. */
final class DiagnosticExport {
    private static final int PERMISSION = 6041, SAVE = 6042;
    private final WorldActivity activity;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final AtomicFile report;
    private final Shizuku.UserServiceArgs args;
    private boolean busy, closed, bound, requesting, saving, collecting;
    private int generation;
    private String local="";
    private final Runnable timeout=()->finish("[PARTIAL: Shizuku connection/collection timed out]\n");
    private final Shizuku.OnRequestPermissionResultListener permissionListener=(request,result)->main.post(()->{
        if(closed||!busy||!requesting||request!=PERMISSION)return;
        requesting=false;
        main.removeCallbacks(timeout);
        if(result==PackageManager.PERMISSION_GRANTED)bind();
        else finish("[PARTIAL: Shizuku permission denied]\n");
    });
    private final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name, IBinder binder){
            if(closed||!busy||!bound||collecting)return;
            collecting=true;
            final int epoch=generation;
            main.removeCallbacks(timeout);
            main.postDelayed(timeout,90000);
            io.execute(()->{
                String system;
                try{
                    IDiagnosticService service=IDiagnosticService.Stub.asInterface(binder);
                    system=service==null?"[PARTIAL: diagnostic service unavailable]\n":service.collect();
                }catch(Exception e){system="[PARTIAL: Shizuku collection failed: "+e.getClass().getSimpleName()+"]\n";}
                final String result=system;
                main.post(()->{if(!closed&&busy&&generation==epoch)finish(result);});
            });
        }
        @Override public void onServiceDisconnected(ComponentName name){
            if(!closed&&busy&&bound)finish("[PARTIAL: Shizuku service disconnected]\n");
        }
    };

    DiagnosticExport(WorldActivity activity){
        this.activity=activity;
        report=new AtomicFile(new File(activity.getFilesDir(),"last-rear-diagnostics.txt"));
        args=new Shizuku.UserServiceArgs(new ComponentName(activity,DiagnosticService.class))
            .daemon(false).processNameSuffix("rear_diagnostics").debuggable(false).version(2);
        Shizuku.addRequestPermissionResultListener(permissionListener);
    }

    void collect(String appLog){
        if(closed)return;
        if(busy||saving){toast("正在处理诊断，请勿重复操作");return;}
        busy=true;collecting=false;generation++;local=appLog;
        toast("正在采集故障日志…");
        try{
            if(!Shizuku.pingBinder()){finish("[PARTIAL: Shizuku is not running]\n");return;}
            if(Shizuku.getVersion()<11){finish("[PARTIAL: Shizuku version does not support UserService]\n");return;}
            if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)bind();
            else if(Shizuku.shouldShowRequestPermissionRationale())finish("[PARTIAL: enable Pixel World permission in Shizuku]\n");
            else{
                requesting=true;
                main.postDelayed(timeout,60000);
                Shizuku.requestPermission(PERMISSION);
            }
        }catch(Exception e){finish("[PARTIAL: Shizuku unavailable: "+e.getClass().getSimpleName()+"]\n");}
    }
    private void bind(){
        try{
            bound=true;
            main.postDelayed(timeout,12000);
            Shizuku.bindUserService(args,connection);
        }catch(Exception e){finish("[PARTIAL: unable to connect to Shizuku]\n");}
    }
    private void unbind(){
        if(!bound)return;
        bound=false;
        try{Shizuku.unbindUserService(args,connection,true);}catch(Exception ignored){}
    }
    private void finish(String system){
        if(closed||!busy)return;
        // Invalidate any late service callback before unbinding.
        generation++;requesting=false;collecting=false;
        main.removeCallbacks(timeout);
        unbind();
        final int epoch=generation;
        final String data="Pixel World rear-screen diagnostic\nCaptured: "+Instant.now()+
            "\nDevice: "+android.os.Build.MODEL+"\nAndroid: "+android.os.Build.VERSION.RELEASE+
            "\nBuild: "+android.os.Build.DISPLAY+"\n"+
            "Read-only snapshot; logcat is limited to recent buffered records. Sections may be partial.\n"+
            "Review for unrelated private information before sharing. No automatic upload.\n"+
            "\n=== APP JOURNAL / EXIT INFO ===\n"+local+"\n=== SHIZUKU DIAGNOSTICS ===\n"+
            (system==null?"[PARTIAL: empty response]\n":system);
        final boolean partial=system==null||system.contains("[PARTIAL:")||system.contains("[FAILED:")||
            system.contains("[UNAVAILABLE:")||system.contains("[TIMEOUT:")||system.contains("[OUTPUT UNAVAILABLE]")||
            system.contains("[TRUNCATED:")||system.contains("[NO OUTPUT]");
        local="";
        // A completed report survives Activity recreation and cancelled document picker.
        io.execute(()->{
            FileOutputStream stream=null;
            boolean ok=false;
            try{
                stream=report.startWrite();
                stream.write(data.getBytes(StandardCharsets.UTF_8));
                report.finishWrite(stream);stream=null;ok=true;
            }catch(Exception e){if(stream!=null)report.failWrite(stream);}
            final boolean saved=ok;
            main.post(()->{
                if(closed||generation!=epoch)return;
                busy=false;
                if(!saved){toast("诊断采集失败，无法保存报告");return;}
                if(activity.canSaveDiagnosticNow()){
                    if(partial)toast("部分日志未取得或已截断，报告已标注");
                    saveLast();
                }else toast((partial?"部分":"完整")+"诊断报告已采集，回主屏→故障诊断→保存上次采集报告");
            });
        });
    }
    void saveLast(){
        if(closed)return;
        if(busy||saving){toast("正在处理诊断");return;}
        if(!report.getBaseFile().isFile()){toast("尚无采集报告，请先采集");return;}
        if(!activity.canSaveDiagnosticNow()){
            toast("请返回主屏，再保存上次采集报告");return;
        }
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"pixel-world-diagnostics-"+
                DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(java.time.LocalDateTime.now())+".txt");
        saving=true;
        try{activity.startActivityForResult(intent,SAVE);}
        catch(Exception e){saving=false;toast("系统文件保存器不可用，报告仍保存在应用内");}
    }
    void onActivityResult(int request,int result,Intent data){
        if(request!=SAVE||closed)return;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null){saving=false;return;}
        final Uri uri=data.getData();
        saving=true;
        io.execute(()->{
            boolean ok=false;
            try(InputStream in=report.openRead();OutputStream out=activity.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new java.io.IOException("No output stream");
                byte[] bytes=new byte[8192];int count;
                while((count=in.read(bytes))!=-1)out.write(bytes,0,count);
                out.flush();ok=true;
            }catch(Exception ignored){}
            final boolean saved=ok;
            main.post(()->{if(!closed){saving=false;toast(saved?"故障诊断文件已保存":"导出失败，可重新保存上次报告");}});
        });
    }
    private void toast(String text){if(!closed)Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
    void close(){
        closed=true;generation++;
        main.removeCallbacksAndMessages(null);
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        unbind();
        // Let any already-started private file write finish; do not keep an active service.
        io.shutdown();
    }
}
