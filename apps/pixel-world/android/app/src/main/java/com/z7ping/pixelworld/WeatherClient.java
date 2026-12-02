package com.z7ping.pixelworld;

import java.net.URL;
import java.net.URLEncoder;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

final class WeatherClient {
    static final class Place {
        final String name;
        final double lat, lon;
        Place(String name, double lat, double lon) { this.name=name; this.lat=lat; this.lon=lon; }
    }
    static final class Snapshot {
        final int code;
        final double temperature;
        final ZoneId zone;
        final LocalTime sunrise, sunset;
        final long fetched;
        Snapshot(String json, long fetched) throws Exception {
            JSONObject root = new JSONObject(json), current = root.getJSONObject("current"), daily = root.getJSONObject("daily");
            code = current.getInt("weather_code");
            temperature = current.getDouble("temperature_2m");
            if (!Double.isFinite(temperature)) throw new IllegalArgumentException("Invalid temperature");
            zone = ZoneId.of(root.getString("timezone"));
            sunrise = LocalTime.parse(daily.getJSONArray("sunrise").getString(0).substring(11));
            sunset = LocalTime.parse(daily.getJSONArray("sunset").getString(0).substring(11));
            this.fetched=fetched;
        }
    }
    static List<Place> search(String name) throws Exception {
        JSONObject data = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=8&language=zh&format=json&name="+URLEncoder.encode(name, "UTF-8")));
        JSONArray arr = data.optJSONArray("results");
        List<Place> out = new ArrayList<>();
        if (arr != null) for (int i=0; i<arr.length(); i++) {
            JSONObject p = arr.getJSONObject(i);
            String display = p.getString("name");
            String area = p.optString("admin1");
            String country = p.optString("country");
            if (!area.isEmpty() && !area.equals(display)) display += " · " + area;
            if (!country.isEmpty()) display += " · " + country;
            out.add(new Place(display,p.getDouble("latitude"),p.getDouble("longitude")));
        }
        return out;
    }
    static String forecast(Place p) throws Exception {
        return get("https://api.open-meteo.com/v1/forecast?latitude="+p.lat+"&longitude="+p.lon+"&current=temperature_2m,weather_code&daily=sunrise,sunset&timezone=auto&forecast_days=1");
    }
    private static String get(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(10000);
        c.setRequestProperty("Accept","application/json");
        try {
            if (c.getResponseCode() != 200) throw new java.io.IOException("HTTP "+c.getResponseCode());
            try (InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buf=new byte[4096]; int n;
                while ((n=in.read(buf))!=-1) {
                    if(out.size()+n>1_000_000) throw new java.io.IOException("Response too large");
                    out.write(buf,0,n);
                }
                return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        } finally { c.disconnect(); }
    }
}
