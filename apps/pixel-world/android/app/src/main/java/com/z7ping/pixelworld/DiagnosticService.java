package com.z7ping.pixelworld;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Shizuku UserService: one-shot, read-only, bounded diagnostic commands. */
public final class DiagnosticService extends IDiagnosticService.Stub {
    private static final String PIXEL = "com.z7ping.pixelworld";
    private static final String MRSS = "com.tgwgroup.MiRearScreenSwitcher";
    // Bound the full AIDL response to roughly 400 KB of UTF-16 text.
    private static final long TIMEOUT_SECONDS = 7;

    @Override public synchronized String collect() {
        StringBuilder out = new StringBuilder();
        // Separate application tags from high-volume framework tags so a burst
        // of framework events cannot crowd out MRSS's reason for stopping.
        section(out, "PIXEL WORLD / MRSS LOGCAT", true, 40000, "/system/bin/logcat", "-d",
            "-b", "main", "-b", "system", "-b", "crash", "-v", "threadtime", "-s",
            "PixelWorld", "RearScreenKeeperService", "RearWakeController", "RearPowerControl",
            "TaskServiceClient", "SwitchToRearTile", "TaskService", "AndroidRuntime",
            "ChargingService", "RearScreenChargingActivity", "RearAnimationManager", "NotificationService", "RearScreenNotificationActivity");
        // Event tags retain task IDs even when verbose system logs have rolled on.
        section(out, "TASK / ACTIVITY EVENTS", true, 36000, "/system/bin/logcat", "-d",
            "-b", "events", "-v", "threadtime", "-s", "wm_task_moved", "wm_task_to_front",
            "wm_task_created", "wm_task_removed", "wm_focused_root_task", "wm_new_intent",
            "wm_pause_activity", "wm_stop_activity", "wm_resume_activity", "wm_set_resumed_activity",
            "wm_create_activity", "wm_finish_activity", "wm_restart_activity", "am_kill", "am_crash");
        // Filter before bounding the output, not after retaining the last few seconds.
        sectionMatching(out, "TARGETED SYSTEM LOGCAT", true, 56000,
            new String[]{PIXEL, MRSS, "com.xiaomi.subscreencenter", "KeyguardViewMediator",
                "moveRootTaskToDisplay", "moveTaskToDisplay", "reparentTask", "SleepToken", "groupId=1", "displayId=1"},
            "/system/bin/logcat", "-d", "-b", "main", "-b", "system", "-b", "crash",
            "-v", "threadtime", "-s", "ActivityTaskManager", "WindowManager", "PowerManagerService",
            "DisplayManagerService", "KeyguardViewMediator");
        section(out, "ACTIVITY TASKS", false, 32000, "/system/bin/dumpsys", "activity", "activities");
        section(out, "DISPLAY STATE", false, 36000, "/system/bin/dumpsys", "display");
        section(out, "POWER STATE", false, 24000, "/system/bin/dumpsys", "power");
        section(out, "MRSS SERVICES", false, 16000, "/system/bin/dumpsys", "activity", "services", MRSS);
        section(out, "PIXEL WORLD EXIT HISTORY", false, 12000, "/system/bin/dumpsys", "activity", "exit-info", PIXEL);
        return out.toString();
    }

    private static void section(StringBuilder out, String title, boolean tail, int limit, String... args) {
        sectionMatching(out,title,tail,limit,null,args);
    }
    private static void sectionMatching(StringBuilder out,String title,boolean tail,int limit,String[] matches,String... args){
        out.append("\n=== ").append(title).append(" ===\n");
        Process process = null;
        FutureTask<String> reader = null;
        try {
            process = new ProcessBuilder(args).redirectErrorStream(true).start();
            final Process child = process;
            reader = new FutureTask<>(() -> readBounded(child, tail, limit, matches));
            Thread drain = new Thread(reader, "diagnostic-drain");
            drain.setDaemon(true);
            drain.start();
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                out.append("[TIMEOUT: command exceeded ").append(TIMEOUT_SECONDS).append("s]\n");
            } else if (process.exitValue() != 0) {
                out.append("[FAILED: exit=").append(process.exitValue()).append("]\n");
            }
            try {
                String data=reader.get(1, TimeUnit.SECONDS);
                out.append(data.isEmpty()?"[NO OUTPUT]\n":data);
            } catch (Exception e) { out.append("[OUTPUT UNAVAILABLE]\n"); }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            out.append("[INTERRUPTED]\n");
        } catch (Exception e) {
            out.append("[UNAVAILABLE: ").append(e.getClass().getSimpleName()).append("]\n");
        } finally {
            if(process!=null){process.destroyForcibly();try{process.getInputStream().close();}catch(Exception ignored){}}
            if(reader!=null)reader.cancel(true);
        }
    }

    private static String readBounded(Process process, boolean tail, int limit,String[] matches) throws Exception {
        StringBuilder data=new StringBuilder();
        boolean truncated=false;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))){
            String line;
            while((line=in.readLine())!=null){
                if(matches!=null){
                    boolean relevant=false;
                    for(String match:matches){if(line.contains(match)){relevant=true;break;}}
                    if(!relevant)continue;
                }
                if(tail){
                    data.append(line).append('\n');
                    while(data.length()>limit){
                        int first=data.indexOf("\n");
                        if(first<0||first==data.length()-1){data.delete(0,data.length()-limit);truncated=true;break;}
                        data.delete(0,first+1);truncated=true;
                    }
                }else{
                    int take=Math.min(line.length()+1,limit-data.length());
                    if(take>0)data.append(line,0,Math.min(take,line.length()));
                    if(take>line.length())data.append('\n');
                    if(take<line.length()+1)truncated=true;
                }
            }
        }
        if(data.length()==0)return "[NO OUTPUT]\n";
        return (truncated&&tail?"[TRUNCATED: showing most recent output]\n":"")+data+
            (truncated&&!tail?"\n[TRUNCATED: section exceeded limit]\n":"\n");
    }

    @Override public void destroy(){System.exit(0);}
}
