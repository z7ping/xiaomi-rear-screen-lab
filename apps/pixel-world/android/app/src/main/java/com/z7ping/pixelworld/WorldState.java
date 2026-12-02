package com.z7ping.pixelworld;

import java.time.LocalTime;

final class WorldState {
    enum Weather { CLEAR, CLOUD, RAIN, SNOW, FOG, UNKNOWN }
    enum Light { DAY, DUSK, NIGHT }
    enum Period { MORNING, AFTERNOON, DUSK, NIGHT }
    enum Activity { WATER, FISH, WALK, HOME, SLEEP }
    // Preview state is transient and never written to the shared weather/preferences.
    enum PreviewTime {
        LIVE("自动",null,null), DAY("白天",LocalTime.NOON,Light.DAY),
        DUSK("黄昏",LocalTime.of(17,45),Light.DUSK), NIGHT("夜晚",LocalTime.of(22,0),Light.NIGHT);
        final String label; final LocalTime time; final Light light;
        PreviewTime(String label,LocalTime time,Light light){this.label=label;this.time=time;this.light=light;}
        LocalTime resolveTime(LocalTime actual){return time==null?actual:time;}
        Light resolveLight(Light actual){return light==null?actual:light;}
    }
    enum PreviewWeather {
        LIVE("自动",null), CLEAR("晴",Weather.CLEAR), CLOUD("阴",Weather.CLOUD),
        RAIN("雨",Weather.RAIN), SNOW("雪",Weather.SNOW), FOG("雾",Weather.FOG);
        final String label; final Weather kind;
        PreviewWeather(String label,Weather kind){this.label=label;this.kind=kind;}
        Weather resolve(Weather actual){return kind==null?actual:kind;}
    }
    enum PreviewSeason {
        LIVE("自动",-1), SPRING("春",0), SUMMER("夏",1), AUTUMN("秋",2), WINTER("冬",3);
        final String label; final int season;
        PreviewSeason(String label,int season){this.label=label;this.season=season;}
        int resolve(int actual){return season<0?actual:season;}
    }
    static Period period(LocalTime now,Light light){
        if(light==Light.NIGHT)return Period.NIGHT;
        if(light==Light.DUSK)return Period.DUSK;
        return now.isBefore(LocalTime.NOON)?Period.MORNING:Period.AFTERNOON;
    }
    static Activity activity(Period period,Weather weather,boolean icy){
        if(period==Period.NIGHT)return Activity.SLEEP;
        if(period==Period.DUSK)return Activity.HOME;
        if(weather==Weather.RAIN||weather==Weather.SNOW||icy)return Activity.WALK;
        return period==Period.MORNING?Activity.WATER:Activity.FISH;
    }

    static Weather weather(int code) {
        switch (code) {
            case 0: return Weather.CLEAR;
            case 1: case 2: case 3: return Weather.CLOUD;
            case 45: case 48: return Weather.FOG;
            case 51: case 53: case 55: case 56: case 57:
            case 61: case 63: case 65: case 66: case 67:
            case 80: case 81: case 82: case 95: case 96: case 99: return Weather.RAIN;
            case 71: case 73: case 75: case 77: case 85: case 86: return Weather.SNOW;
            default: return Weather.UNKNOWN;
        }
    }
    static String label(int code) {
        switch (code) {
            case 95: case 96: case 99: return "雷雨";
            case 1: return "少云";
            case 2: return "多云";
            case 3: return "阴";
            default:
                switch (weather(code)) {
                    case CLEAR: return "晴";
                    case CLOUD: return "多云";
                    case RAIN: return "雨";
                    case SNOW: return "雪";
                    case FOG: return "雾";
                    default: return "天气未知";
                }
        }
    }
    static Light light(LocalTime now, LocalTime sunrise, LocalTime sunset) {
        int minute=now.getHour()*60+now.getMinute();
        int rise=sunrise.getHour()*60+sunrise.getMinute(), set=sunset.getHour()*60+sunset.getMinute();
        if (minute<rise || minute>=Math.min(1440,set+30)) return Light.NIGHT;
        return minute>=Math.max(rise,set-30)?Light.DUSK:Light.DAY;
    }
    static int season(int month, double latitude) {
        int m = latitude < 0 ? (month + 5) % 12 + 1 : month;
        return m >= 3 && m <= 5 ? 0 : m >= 6 && m <= 8 ? 1 : m >= 9 && m <= 11 ? 2 : 3;
    }
    // Only MRSS's supported primary/rear displays are recognized. Unknown or
    // disagreeing IDs are a migration state, not permission to change flags.
    static int confirmedDisplayId(int windowId,int activityId){
        return windowId==activityId&&(windowId==0||windowId==1)?windowId:-1;
    }
    static boolean useRearWindow(boolean dedicatedRear,int displayId){return dedicatedRear&&displayId==1;}
    static boolean shouldShowWhenLocked(int displayId,boolean rearScene,boolean destroyed,boolean finishing){
        return displayId==1 && rearScene && !destroyed && !finishing;
    }
    static boolean shouldRender(boolean started, boolean visible, boolean screenOn) {
        return started && visible && screenOn;
    }
    static boolean shouldKeepScreenOn(boolean started, boolean visible, boolean rear, boolean enabled) {
        return started && visible && rear && enabled;
    }
    static long remainingFreshMillis(long age,long freshness) {
        // Future wall-clock timestamps are not evidence of fresh data.
        return age<0 || age>=freshness ? 0 : freshness-age;
    }
    static float cameraMargin(int width, int height, boolean rear, boolean hasCutout) {
        if (!rear || hasCutout || height <= 0 || width <= height) return 0f;
        float ratio = (float) width / height;
        if (Math.abs(ratio - 904f/572f) < .07f) return width * 279f/904f;
        if (Math.abs(ratio - 976f/596f) < .07f) return width * 280f/976f;
        return 0f;
    }
}
