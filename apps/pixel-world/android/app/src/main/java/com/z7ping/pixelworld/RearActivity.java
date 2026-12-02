package com.z7ping.pixelworld;

/** Independent rear scene task, moved explicitly by MRSS. */
public final class RearActivity extends WorldActivity {
    private static RearActivity instance;
    @Override boolean dedicatedRear(){return true;}
    @Override public void onCreate(android.os.Bundle state){
        super.onCreate(state);instance=this;
    }
    @Override protected void onDestroy(){
        if(instance==this)instance=null;
        super.onDestroy();
    }
    static boolean alreadyDisplaying(){
        return instance!=null&&instance.isRearDisplaying();
    }
}
