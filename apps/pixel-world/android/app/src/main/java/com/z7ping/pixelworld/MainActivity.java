package com.z7ping.pixelworld;

/** Launcher/settings task. Rear-only flags belong to RearActivity. */
public final class MainActivity extends WorldActivity {
    @Override boolean dedicatedRear(){return false;}
}
