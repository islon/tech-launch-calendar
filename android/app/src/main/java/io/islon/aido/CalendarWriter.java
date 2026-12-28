package io.islon.aido;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 把日程写入系统日历（CalendarContract）。 */
public class CalendarWriter {

    public static final String TZ = "Asia/Shanghai";

    /** 挑选一个可写入的日历（优先主日历 / 可见 / 可修改）。 */
    public static long pickCalendar(ContentResolver cr) {
        long bestId = -1;
        int bestScore = -1;
        Cursor cur = null;
        try {
            cur = cr.query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars._ID,
                            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
                            CalendarContract.Calendars.VISIBLE,
                            CalendarContract.Calendars.IS_PRIMARY},
                    null, null, null);
            if (cur != null) {
                while (cur.moveToNext()) {
                    long id = cur.getLong(0);
                    int access = cur.getInt(1);
                    int visible = cur.getInt(2);
                    int primary = cur.getInt(3);
                    if (access < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) continue;
                    int score = access * 10 + (visible != 0 ? 5 : 0) + (primary != 0 ? 20 : 0);
                    if (score > bestScore) {
                        bestScore = score;
                        bestId = id;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        return bestId;
    }

    public interface Progress {
        void onTick(int done, int total, int inserted, boolean last);
    }

    /** 批量写入，返回新增条数；已有的（同标题同起始时间）会跳过。 */
    public static int importEvents(Context ctx, long calId, List<EventRepo.Ev> events, Progress cb) {
        ContentResolver cr = ctx.getContentResolver();
        SharedPreferences sp = ctx.getSharedPreferences("aido", Context.MODE_PRIVATE);
        Set<String> done = new HashSet<>(sp.getStringSet("imported", new HashSet<String>()));

        long minStart = Long.MAX_VALUE, maxEnd = 0;
        for (EventRepo.Ev e : events) {
            long s = EventRepo.startMillis(e);
            long en = EventRepo.endMillis(e);
            if (s > 0) {
                minStart = Math.min(minStart, s);
                maxEnd = Math.max(maxEnd, en);
            }
        }
        Set<String> existing = new HashSet<>();
        if (minStart != Long.MAX_VALUE) {
            Cursor cur = null;
            try {
                cur = cr.query(CalendarContract.Events.CONTENT_URI,
                        new String[]{CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART, CalendarContract.Events.CALENDAR_ID},
                        CalendarContract.Events.DTSTART + " between ? and ?",
                        new String[]{String.valueOf(minStart - 86400000L), String.valueOf(maxEnd + 86400000L)},
                        null);
                if (cur != null) {
                    while (cur.moveToNext()) {
                        existing.add(cur.getString(0) + "@" + cur.getLong(1) + "@" + cur.getLong(2));
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (cur != null) cur.close();
            }
        }

        int inserted = 0, i = 0;
        int total = events.size();
        for (EventRepo.Ev e : events) {
            i++;
            long st = EventRepo.startMillis(e);
            if (st <= 0) {
                if (cb != null) cb.onTick(i, total, inserted, i == total);
                continue;
            }
            long en = EventRepo.endMillis(e);
            String key = e.id + "@" + st;
            String fullKey = e.title + "@" + st + "@" + calId;
            if (!done.contains(key) && !existing.contains(fullKey)) {
                ContentValues v = new ContentValues();
                v.put(CalendarContract.Events.CALENDAR_ID, calId);
                v.put(CalendarContract.Events.TITLE, e.title);
                String desc = "来自 AIDO 科技日程";
                if (e.location != null && e.location.length() > 0) desc += "\n地点：" + e.location;
                if (e.sourceUrl != null && e.sourceUrl.length() > 0) desc += "\n来源：" + e.sourceUrl;
                desc += "\nhttps://islon.github.io/tech-launch-calendar/";
                v.put(CalendarContract.Events.DESCRIPTION, desc);
                v.put(CalendarContract.Events.EVENT_LOCATION, e.location == null ? "" : e.location);
                v.put(CalendarContract.Events.DTSTART, st);
                v.put(CalendarContract.Events.DTEND, en);
                v.put(CalendarContract.Events.ALL_DAY, e.allDay ? 1 : 0);
                v.put(CalendarContract.Events.EVENT_TIMEZONE, TZ);
                v.put(CalendarContract.Events.HAS_ALARM, 1);
                try {
                    Uri u = cr.insert(CalendarContract.Events.CONTENT_URI, v);
                    if (u != null) {
                        long id = ContentUris.parseId(u);
                        ContentValues r = new ContentValues();
                        r.put(CalendarContract.Reminders.EVENT_ID, id);
                        r.put(CalendarContract.Reminders.MINUTES, e.allDay ? 480 : 60);
                        r.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
                        try {
                            cr.insert(CalendarContract.Reminders.CONTENT_URI, r);
                        } catch (Exception ignored) {
                        }
                        inserted++;
                        done.add(key);
                        existing.add(fullKey);
                    }
                } catch (Exception ignored) {
                }
            }
            if (cb != null) cb.onTick(i, total, inserted, i == total);
        }
        sp.edit().putStringSet("imported", done).apply();
        return inserted;
    }

    public static List<EventRepo.Ev> filter(List<EventRepo.Ev> src, int limit) {
        if (src.size() <= limit) return src;
        return new ArrayList<>(src.subList(0, limit));
    }
}
