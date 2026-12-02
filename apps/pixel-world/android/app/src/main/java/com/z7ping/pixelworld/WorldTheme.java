package com.z7ping.pixelworld;

import android.graphics.Canvas;
import java.time.ZonedDateTime;

/** Rendering only; themes never own networking, projection or lifecycle. */
interface WorldTheme {
    String id();
    String name();
    void draw(Canvas canvas, Frame frame);
    final class Frame {
        final ZonedDateTime time;
        final WorldState.Weather weather;
        final WorldState.Light light;
        final WorldState.Period period;
        final int season;
        final int step;
        Frame(ZonedDateTime time, WorldState.Weather weather, WorldState.Light light,
              WorldState.Period period,int season,int step) {
            this.time=time; this.weather=weather; this.light=light;
            this.period=period; this.season=season; this.step=step;
        }
    }
}
