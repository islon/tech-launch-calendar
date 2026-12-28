package io.islon.aido;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** 日程数据仓库：优先读取线上 CSV 缓存，回退到打包内置的 events.json。 */
public class EventRepo {

    public static final String CSV_URL = "https://islon.github.io/tech-launch-calendar/data/events.csv";
    public static final String ICS_ALL = "https://islon.github.io/tech-launch-calendar/dist/all.ics";
    public static final String ICS_UPCOMING = "https://islon.github.io/tech-launch-calendar/dist/upcoming.ics";

    public static class Ev {
        public String id = "";
        public String title = "";
        public String category = "";
        public String start = "";
        public String end = "";
        public String status = "";
        public String location = "";
        public String sourceUrl = "";
        public boolean allDay = true;
    }

    public static File cacheFile(Context c) {
        return new File(c.getFilesDir(), "events_cache.csv");
    }

    public static long cacheAge(Context c) {
        File f = cacheFile(c);
        return f.exists() ? f.lastModified() : 0L;
    }

    /** 下载线上 CSV 并缓存；成功返回 true。 */
    public static boolean refresh(Context c) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(CSV_URL + "?t=" + System.currentTimeMillis());
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent", "AIDOApp/1.2");
            int code = conn.getResponseCode();
            if (code != 200) return false;
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            String text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            if (!text.contains("id,title,category")) return false;
            FileOutputStream fos = new FileOutputStream(cacheFile(c));
            fos.write(bos.toByteArray());
            fos.close();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static List<Ev> load(Context c) {
        List<Ev> list = new ArrayList<>();
        try {
            File f = cacheFile(c);
            if (f.exists()) {
                list = parseCsv(read(new FileInputStream(f)));
            }
        } catch (Exception ignored) {
        }
        if (list.isEmpty()) {
            try {
                list = parseJson(read(c.getAssets().open("events.json")));
            } catch (Exception ignored) {
            }
        }
        return list;
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static List<String> splitCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (q) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        sb.append('"');
                        i++;
                    } else {
                        q = false;
                    }
                } else {
                    sb.append(ch);
                }
            } else {
                if (ch == '"') {
                    q = true;
                } else if (ch == ',') {
                    out.add(sb.toString());
                    sb.setLength(0);
                } else {
                    sb.append(ch);
                }
            }
        }
        out.add(sb.toString());
        return out;
    }

    public static List<Ev> parseCsv(String text) throws Exception {
        List<Ev> list = new ArrayList<>();
        String[] lines = text.split("\r?\n");
        if (lines.length < 2) return list;
        List<String> head = splitCsvLine(lines[0]);
        int iId = head.indexOf("id"), iTitle = head.indexOf("title"), iCat = head.indexOf("category"),
                iStart = head.indexOf("start"), iEnd = head.indexOf("end"), iAll = head.indexOf("all_day"),
                iStatus = head.indexOf("status"), iLoc = head.indexOf("location"), iSrc = head.indexOf("source_url");
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            List<String> c = splitCsvLine(lines[i]);
            if (c.size() < head.size()) continue;
            Ev e = new Ev();
            e.id = c.get(iId);
            e.title = c.get(iTitle);
            e.category = c.get(iCat);
            e.start = c.get(iStart);
            e.end = c.get(iEnd);
            e.allDay = iAll < 0 || "true".equals(c.get(iAll));
            e.status = iStatus < 0 ? "" : c.get(iStatus);
            e.location = iLoc < 0 ? "" : c.get(iLoc);
            e.sourceUrl = iSrc < 0 ? "" : c.get(iSrc);
            list.add(e);
        }
        return list;
    }

    public static List<Ev> parseJson(String text) throws Exception {
        List<Ev> list = new ArrayList<>();
        JSONArray arr = new JSONArray(text);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Ev e = new Ev();
            e.id = o.optString("id");
            e.title = o.optString("title");
            e.category = o.optString("category");
            e.start = o.optString("start");
            e.end = o.optString("end");
            e.allDay = o.optBoolean("all_day", true);
            e.status = o.optString("status");
            e.location = o.optString("location");
            JSONArray srcs = o.optJSONArray("sources");
            if (srcs != null && srcs.length() > 0) {
                e.sourceUrl = srcs.getJSONObject(0).optString("url");
            }
            list.add(e);
        }
        return list;
    }

    /** 今天（北京时间）的 yyyy-MM-dd 字符串。 */
    public static String today() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return f.format(new java.util.Date());
    }

    public static String plusDays(String ymd, int days) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
            c.setTime(f.parse(ymd));
            c.add(Calendar.DAY_OF_MONTH, days);
            return f.format(c.getTime());
        } catch (Exception e) {
            return ymd;
        }
    }

    /** 未来尚未结束的日程（start >= 今天）。 */
    public static List<Ev> upcoming(List<Ev> all) {
        List<Ev> out = new ArrayList<>();
        String today = today();
        for (Ev e : all) {
            if (e.start == null || e.start.length() < 10) continue;
            if (e.start.substring(0, 10).compareTo(today) < 0) continue;
            if ("ended".equals(e.status)) continue;
            out.add(e);
        }
        return out;
    }

    /** 限定在未来 N 天内的日程。 */
    public static List<Ev> within(List<Ev> all, int days) {
        List<Ev> out = new ArrayList<>();
        String today = today();
        String limit = plusDays(today, days);
        for (Ev e : upcoming(all)) {
            if (e.start.substring(0, 10).compareTo(limit) <= 0) out.add(e);
        }
        return out;
    }

    /** 解析 start 到 UTC 毫秒（all_day 按 UTC 零点，定时按 Asia/Shanghai）。 */
    public static long startMillis(Ev e) {
        return parseMillis(e.start, e.allDay, true);
    }

    public static long endMillis(Ev e) {
        if (e.end != null && e.end.trim().length() >= 10) {
            long m = parseMillis(e.end, e.allDay, false);
            if (m >= startMillis(e)) return m;
        }
        long st = startMillis(e);
        return st + (e.allDay ? 24L * 3600 * 1000 : 2L * 3600 * 1000);
    }

    private static long parseMillis(String v, boolean allDay, boolean isStart) {
        try {
            v = v.trim();
            if (allDay) {
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("UTC"));
                return f.parse(v.substring(0, 10)).getTime();
            }
            String s = v;
            if (s.length() >= 19) s = s.substring(0, 19);
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
            return f.parse(s).getTime();
        } catch (Exception ex) {
            return 0L;
        }
    }
}
