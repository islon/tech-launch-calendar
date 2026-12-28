package io.islon.aido;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** 生成 .ics 日历文件（供导入 / 分享）。 */
public class Ics {

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\n", "\\n").replace("\r", "");
    }

    private static String utcDate(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(millis));
    }

    private static String utcTime(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(millis));
    }

    public static String build(List<EventRepo.Ev> events) {
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//islon//AIDO Tech Launch Calendar//CN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:PUBLISH\r\n");
        sb.append("X-WR-CALNAME:").append(esc("AIDO 科技日程")).append("\r\n");
        sb.append("X-WR-TIMEZONE:Asia/Shanghai\r\n");
        String stamp = utcTime(System.currentTimeMillis());
        for (EventRepo.Ev e : events) {
            long st = EventRepo.startMillis(e);
            if (st <= 0) continue;
            long en = EventRepo.endMillis(e);
            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:").append(esc(e.id)).append("-aido@islon.github.io\r\n");
            sb.append("DTSTAMP:").append(stamp).append("\r\n");
            if (e.allDay) {
                sb.append("DTSTART;VALUE=DATE:").append(utcDate(st)).append("\r\n");
                sb.append("DTEND;VALUE=DATE:").append(utcDate(en > st ? en : st + 86400000L)).append("\r\n");
            } else {
                sb.append("DTSTART:").append(utcTime(st)).append("\r\n");
                sb.append("DTEND:").append(utcTime(en > st ? en : st + 7200000L)).append("\r\n");
            }
            sb.append("SUMMARY:").append(esc(e.title)).append("\r\n");
            StringBuilder desc = new StringBuilder("AIDO 科技日程");
            if (e.sourceUrl != null && e.sourceUrl.length() > 0) desc.append(" | 来源 ").append(e.sourceUrl);
            desc.append(" | https://islon.github.io/tech-launch-calendar/");
            sb.append("DESCRIPTION:").append(esc(desc.toString())).append("\r\n");
            if (e.location != null && e.location.length() > 0) {
                sb.append("LOCATION:").append(esc(e.location)).append("\r\n");
            }
            sb.append("END:VEVENT\r\n");
        }
        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    public static File writeToCache(Context ctx, String name, String content) {
        try {
            File f = new File(ctx.getCacheDir(), name);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.close();
            return f;
        } catch (Exception e) {
            return null;
        }
    }
}
