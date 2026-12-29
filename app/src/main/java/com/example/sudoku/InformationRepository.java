package com.example.sudoku;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Html;
import android.util.Xml;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class InformationRepository {
    private static final String[] CHANNELS = {
        "UCy5znSnfMsDwaLlROnZ7Qbg", "UC_j6RqDBHE-G53Qjs8riHeg",
        "UCX_dT6nVtCIHRo_GFOsWK2A", "UCtR-HCRINB-UngDhvnTgFqw"
    };
    private static final ExecutorService FETCH = Executors.newFixedThreadPool(6);
    private final SharedPreferences prefs;
    InformationRepository(Context context) {
        prefs = context.getSharedPreferences("information", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("bootstrap_loaded", false)) loadBootstrap(context.getApplicationContext());
    }
    private synchronized void loadBootstrap(Context context) {
        if (prefs.getBoolean("bootstrap_loaded", false)) return;
        try (InputStream in = context.getAssets().open("bootstrap.json")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int n;
            while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
            JSONObject seed = new JSONObject(bytes.toString("UTF-8"));
            SharedPreferences.Editor edit = prefs.edit();
            java.util.Iterator<String> keys = seed.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (key.startsWith("feed_") && !prefs.contains(key))
                    edit.putString(key, seed.getJSONArray(key).toString());
            }
            if (!prefs.contains("rates")) {
                edit.putString("rates", seed.getJSONObject("rates").toString());
                edit.putLong("rate_date", seed.optLong("rate_date"));
            }
            edit.putLong("bootstrap_date", seed.optLong("captured_at"));
            edit.putBoolean("bootstrap_loaded", true).apply();
        } catch (Exception ignored) { }
    }
    long bootstrapDate() { return prefs.getLong("bootstrap_date", 0); }
    private String get(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        try {
            c.setConnectTimeout(12000); c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "NeriInformation/2.0 Android");
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (bytes.size() + n > 3000000) throw new Exception("Respuesta demasiado grande");
                    bytes.write(buffer, 0, n);
                }
            }
            return bytes.toString("UTF-8");
        } finally { c.disconnect(); }
    }
    private String newsUrl(String query) throws Exception {
        return "https://news.google.com/rss/search?q=" + URLEncoder.encode(query, "UTF-8")
                + "&hl=es-419&gl=CO&ceid=CO%3Aes-419";
    }
    int refresh(boolean force) {
        ArrayList<Callable<Boolean>> tasks = new ArrayList<>();
        tasks.add(() -> updateFeed("ai", newsUrl("inteligencia artificial when:2d"), false, force));
        tasks.add(() -> updateFeed("cyber", newsUrl("(ciberataque OR hackers OR filtración de datos OR ciberdelincuencia) when:3d"), false, force));
        for (String channel : CHANNELS) {
            tasks.add(() -> updateFeed("video_" + channel,
                    "https://www.youtube.com/feeds/videos.xml?channel_id=" + channel, true, force));
        }
        tasks.add(() -> updateRate(force));
        int failed = 0;
        try {
            for (Future<Boolean> f : FETCH.invokeAll(tasks)) {
                try { if (!f.get()) failed++; } catch (Exception e) { failed++; }
            }
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); return tasks.size(); }
        return failed;
    }
    private boolean fresh(String key, boolean force) {
        long age = System.currentTimeMillis() - prefs.getLong("time_" + key, 0);
        return !force && age >= 0 && age < 3600000L;
    }
    private boolean updateFeed(String key, String url, boolean video, boolean force) {
        if (fresh(key, force)) return true;
        try {
            JSONArray items;
            try {
                items = parseFeed(get(url), video, key);
                if (items.length() == 0) throw new IOException("Fuente sin publicaciones");
            } catch (Exception primaryError) {
                if (video) throw primaryError;
                String query = key.equals("ai") ? "inteligencia artificial" : "ciberataques hackers filtración de datos";
                String fallback = "https://www.bing.com/news/search?format=rss&setlang=es&q="
                        + URLEncoder.encode(query, "UTF-8");
                items = parseFeed(get(fallback), false, key);
                for (int i = 0; i < items.length(); i++)
                    items.getJSONObject(i).put("source", "Bing Noticias");
            }
            if (items.length() == 0) return false;
            prefs.edit().putString("feed_" + key, items.toString())
                    .putLong("time_" + key, System.currentTimeMillis()).apply();
            return true;
        } catch (Exception e) { return false; }
    }
    private boolean updateRate(boolean force) {
        if (fresh("rate", force)) return true;
        try {
            JSONObject data = new JSONObject(get("https://open.er-api.com/v6/latest/USD"));
            if (!"success".equals(data.optString("result"))) return false;
            JSONObject rates = data.getJSONObject("rates");
            if (rates.optDouble("COP", 0) <= 0) return false;
            prefs.edit().putString("rates", rates.toString())
                    .putLong("rate_date", data.optLong("time_last_update_unix") * 1000L)
                    .putLong("time_rate", System.currentTimeMillis()).apply();
            return true;
        } catch (Exception e) { return false; }
    }
    private JSONArray parseFeed(String xml, boolean video, String kind) throws Exception {
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        p.setInput(new java.io.StringReader(xml));
        JSONArray list = new JSONArray();
        JSONObject item = null;
        int itemDepth = -1;
        for (int event = p.getEventType(); event != XmlPullParser.END_DOCUMENT; event = p.next()) {
            if (event == XmlPullParser.START_TAG) {
                String tag = p.getName();
                if (item == null && (tag.equals("item") || tag.equals("entry"))) {
                    item = new JSONObject(); itemDepth = p.getDepth();
                    item.put("kind", video ? "video" : kind);
                } else if (item != null && p.getDepth() == itemDepth + 1) {
                    if (tag.equals("link") && video) {
                        String href = p.getAttributeValue(null, "href");
                        String rel = p.getAttributeValue(null, "rel");
                        if (href != null && (rel == null || rel.equals("alternate"))) item.put("url", href);
                    } else if (tag.equals("title") || tag.equals("link") || tag.equals("pubDate")
                            || tag.equals("published") || tag.equals("source")) {
                        String value = p.nextText();
                        if (tag.equals("title")) item.put("title", plain(value));
                        else if (tag.equals("link") && !video) item.put("url", value);
                        else if (tag.equals("source")) item.put("source", plain(value));
                        else if (tag.equals("pubDate") || tag.equals("published")) item.put("date", parseDate(value));
                    }
                } else if (item != null && video && tag.equals("name") && p.getDepth() == itemDepth + 2
                        && !item.has("source")) {
                    item.put("source", p.nextText());
                }
            } else if (event == XmlPullParser.END_TAG && item != null && p.getDepth() == itemDepth
                    && (p.getName().equals("item") || p.getName().equals("entry"))) {
                if (item.optString("title").length() > 0 && item.optString("url").startsWith("https://"))
                    list.put(item);
                item = null;
                if (list.length() >= 30) break;
            }
        }
        return list;
    }
    @SuppressWarnings("deprecation")
    private static String plain(String text) { return Html.fromHtml(text).toString().trim(); }
    private static long parseDate(String text) {
        String[] patterns = {"EEE, dd MMM yyyy HH:mm:ss z", "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"};
        for (String pattern : patterns) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US);
                f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                return f.parse(text).getTime();
            } catch (Exception ignored) { }
        }
        return 0;
    }
    ArrayList<JSONObject> items(String kind) {
        ArrayList<JSONObject> result = new ArrayList<>();
        if (kind.equals("video")) {
            for (String channel : CHANNELS) addCached(result, "video_" + channel);
        } else addCached(result, kind);
        Collections.sort(result, (a, b) -> Long.compare(b.optLong("date"), a.optLong("date")));
        HashSet<String> seen = new HashSet<>();
        for (Iterator<JSONObject> it = result.iterator(); it.hasNext(); )
            if (!seen.add(it.next().optString("url"))) it.remove();
        return result;
    }
    private void addCached(ArrayList<JSONObject> out, String key) {
        try {
            JSONArray a = new JSONArray(prefs.getString("feed_" + key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i));
        } catch (Exception ignored) { }
    }
    long lastUpdated() {
        long oldest = Long.MAX_VALUE;
        for (String key : new String[]{"ai", "cyber", "rate"}) {
            long time = prefs.getLong("time_" + key, 0);
            if (time != 0) oldest = Math.min(oldest, time);
        }
        for (String channel : CHANNELS) {
            long time = prefs.getLong("time_video_" + channel, 0);
            if (time != 0) oldest = Math.min(oldest, time);
        }
        return oldest == Long.MAX_VALUE ? 0 : oldest;
    }
    String currency() { return prefs.getString("currency", "COP"); }
    void currency(String code) { prefs.edit().putString("currency", code).apply(); }
    double rate(String code) {
        try { return new JSONObject(prefs.getString("rates", "{}")).optDouble(code, 0); }
        catch (Exception e) { return 0; }
    }
    long rateDate() { return prefs.getLong("rate_date", 0); }
    ArrayList<JSONObject> saved() {
        ArrayList<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("saved", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i));
        } catch (Exception ignored) { }
        return out;
    }
    boolean isSaved(String url) {
        for (JSONObject o : saved()) if (url.equals(o.optString("url"))) return true;
        return false;
    }
    void toggleSaved(JSONObject item) {
        ArrayList<JSONObject> list = saved();
        boolean removed = false;
        for (Iterator<JSONObject> it = list.iterator(); it.hasNext(); ) {
            if (it.next().optString("url").equals(item.optString("url"))) {
                it.remove(); removed = true;
            }
        }
        if (!removed) list.add(0, item);
        JSONArray a = new JSONArray();
        for (JSONObject o : list) a.put(o);
        prefs.edit().putString("saved", a.toString()).apply();
    }
}
