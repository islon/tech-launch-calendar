package io.islon.aido;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 导入页：一键写入手机日历 / 导出 .ics / 复制订阅链接。 */
public class ImportActivity extends Activity {

    private static final int REQ_PERM = 1001;

    private LinearLayout listBox;
    private TextView statusView, dataView;
    private List<EventRepo.Ev> all = new ArrayList<>();
    private List<EventRepo.Ev> upcoming = new ArrayList<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int pendingScope = 0; // 1 = 90 天，2 = 全部

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(buildUi());
        loadData(false);
        if (System.currentTimeMillis() - EventRepo.cacheAge(this) > 6L * 3600 * 1000) {
            loadData(true);
        }
    }

    private View buildUi() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(getResources().getColor(R.color.bg));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(28));
        sc.addView(root);

        TextView title = new TextView(this);
        title.setText("导入日程");
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(getResources().getColor(R.color.text));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("把「科技发布会日历」里的发布会、展会、开发者大会一次性写进手机自带日历，带提醒、可离线查看。");
        sub.setTextSize(13f);
        sub.setTextColor(getResources().getColor(R.color.text_dim));
        sub.setPadding(0, dp(6), 0, dp(14));
        root.addView(sub);

        statusView = new TextView(this);
        statusView.setTextSize(13f);
        statusView.setTextColor(getResources().getColor(R.color.accent));
        statusView.setPadding(0, 0, 0, dp(12));
        statusView.setText("准备就绪");
        root.addView(statusView);

        // 卡片一：一键导入
        LinearLayout c1 = card("一键写入手机日历");
        final Button b90 = makeButton("导入未来 90 天的日程", true);
        b90.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startImport(1);
            }
        });
        c1.addView(b90, lp());

        Button ball = makeButton("导入全部未来日程（含 2027 全年）", false);
        ball.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startImport(2);
            }
        });
        LinearLayout.LayoutParams lp2 = lp();
        lp2.topMargin = dp(8);
        c1.addView(ball, lp2);
        root.addView(c1);

        // 卡片二：订阅与导出
        LinearLayout c2 = card("订阅 / 导出");
        Button bcopy = makeButton("复制 ICS 订阅链接", false);
        bcopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyLink();
            }
        });
        c2.addView(bcopy, lp());

        Button bsav = makeButton("保存 .ics 到「下载」目录", false);
        bsav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveIcs();
            }
        });
        LinearLayout.LayoutParams lp3 = lp();
        lp3.topMargin = dp(8);
        c2.addView(bsav, lp3);

        Button bshare = makeButton("分享 .ics 文件（微信 / 钉钉 / 邮件）", false);
        bshare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareIcs();
            }
        });
        LinearLayout.LayoutParams lp4 = lp();
        lp4.topMargin = dp(8);
        c2.addView(bshare, lp4);
        root.addView(c2);

        // 卡片三：数据
        LinearLayout c3 = card("数据");
        dataView = new TextView(this);
        dataView.setTextSize(13f);
        dataView.setTextColor(getResources().getColor(R.color.text_dim));
        dataView.setText("正在读取…");
        c3.addView(dataView);

        Button bref = makeButton("从线上刷新日程数据", false);
        bref.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadData(true);
            }
        });
        LinearLayout.LayoutParams lp5 = lp();
        lp5.topMargin = dp(8);
        c3.addView(bref, lp5);
        root.addView(c3);

        // 卡片四：列表
        LinearLayout c4 = card("未来日程（点「加入」可单独导入）");
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        c4.addView(listBox);
        root.addView(c4);

        TextView foot = new TextView(this);
        foot.setText("数据来源：islon/tech-launch-calendar 开源项目，优先厂商与主办方官方发布口径。\n"
                + "订阅链接可直接在手机日历「添加订阅日历」中粘贴使用；.ics 文件可用任何日历 App 打开导入。");
        foot.setTextSize(12f);
        foot.setTextColor(getResources().getColor(R.color.text_dim));
        foot.setPadding(0, dp(16), 0, 0);
        root.addView(foot);

        return sc;
    }

    private LinearLayout card(String heading) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(getResources().getColor(R.color.card));
        g.setCornerRadius(dp(14));
        g.setStroke(dp(1), getResources().getColor(R.color.line));
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextSize(14f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(getResources().getColor(R.color.accent));
        h.setPadding(0, 0, 0, dp(8));
        c.addView(h);
        return c;
    }

    private LinearLayout.LayoutParams lp() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private Button makeButton(String text, boolean filled) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        if (filled) {
            g.setColor(getResources().getColor(R.color.accent));
            b.setTextColor(0xFF04222A);
        } else {
            g.setColor(getResources().getColor(R.color.bg_soft));
            g.setStroke(dp(1), getResources().getColor(R.color.line));
            b.setTextColor(getResources().getColor(R.color.text));
        }
        b.setBackground(g);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setMinHeight(dp(46));
        return b;
    }

    // ------------------------------------------------ 数据

    private void loadData(final boolean fromNetwork) {
        statusView.setText(fromNetwork ? "正在从线上刷新日程数据…" : "正在读取本地日程数据…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok = true;
                if (fromNetwork) ok = EventRepo.refresh(ImportActivity.this);
                all = EventRepo.load(ImportActivity.this);
                upcoming = EventRepo.upcoming(all);
                final boolean okf = ok;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        dataView.setText(describeData() + (okf ? "" : "\n线上刷新失败，已使用本地内置数据（检查网络后重试）"));
                        statusView.setText(okf ? "准备就绪 · 共 " + upcoming.size() + " 场未来日程" : "使用内置数据 · " + upcoming.size() + " 场");
                        renderList();
                    }
                });
            }
        }).start();
    }

    private String describeData() {
        long age = EventRepo.cacheAge(this);
        if (age <= 0) return "当前使用 APK 内置快照（可联网刷新到最新）";
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        return "上次同步：" + f.format(new Date(age)) + " · 共 " + all.size() + " 条日程记录";
    }

    private String fmt(EventRepo.Ev e) {
        String s = e.start;
        if (e.allDay) return s.length() >= 10 ? s.substring(0, 10) + " 全天" : s;
        return s.length() >= 16 ? s.substring(0, 10) + " " + s.substring(11, 16) : s;
    }

    private String catLabel(String c) {
        if ("phone".equals(c)) return "手机";
        if ("gadget".equals(c)) return "数码";
        if ("ai".equals(c)) return "AI";
        if ("auto".equals(c)) return "汽车";
        if ("internet".equals(c)) return "互联网";
        if ("chip".equals(c)) return "芯片";
        return "活动";
    }

    private void renderList() {
        listBox.removeAllViews();
        int limit = Math.min(upcoming.size(), 80);
        for (int i = 0; i < limit; i++) {
            final EventRepo.Ev e = upcoming.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(8), 0, dp(8));
            row.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            TextView t = new TextView(this);
            t.setText(e.title);
            t.setTextSize(14f);
            t.setTextColor(getResources().getColor(R.color.text));
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            txt.addView(t);

            TextView meta = new TextView(this);
            meta.setText(fmt(e) + " · " + catLabel(e.category) + (TextUtils.isEmpty(e.location) ? "" : " · " + e.location));
            meta.setTextSize(12f);
            meta.setTextColor(getResources().getColor(R.color.text_dim));
            meta.setMaxLines(2);
            meta.setEllipsize(TextUtils.TruncateAt.END);
            txt.addView(meta);

            row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button add = makeButton("加入", false);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(64), dp(38));
            blp.leftMargin = dp(8);
            add.setMinHeight(dp(38));
            add.setTextSize(13f);
            add.setPadding(dp(4), 0, dp(4), 0);
            add.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    importOne(e);
                }
            });
            row.addView(add, blp);
            listBox.addView(row);

            if (i < limit - 1) {
                View div = new View(this);
                div.setBackgroundColor(getResources().getColor(R.color.line));
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 1);
                listBox.addView(div, dlp);
            }
        }
        if (upcoming.size() > limit) {
            TextView more = new TextView(this);
            more.setText("仅显示前 " + limit + " 条，其余可用上方「一键导入」批量写入。");
            more.setTextSize(12f);
            more.setTextColor(getResources().getColor(R.color.text_dim));
            more.setPadding(0, dp(10), 0, 0);
            listBox.addView(more);
        }
        if (upcoming.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("暂无未来日程，试试从线上刷新数据。");
            none.setTextSize(13f);
            none.setTextColor(getResources().getColor(R.color.text_dim));
            listBox.addView(none);
        }
    }

    // ------------------------------------------------ 导入

    private void startImport(int scope) {
        pendingScope = scope;
        if (Build.VERSION.SDK_INT >= 23
                && (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED)) {
            requestPermissions(new String[]{Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR}, REQ_PERM);
            statusView.setText("等待日历权限…");
            return;
        }
        doImport(scope);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_PERM) {
            boolean ok = grantResults.length > 0;
            for (int r : grantResults) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
            if (ok) {
                doImport(pendingScope);
            } else {
                statusView.setText("未获得日历权限，无法写入。请到「设置 → 应用 → AIDO 科技日程 → 权限」手动开启日历权限。");
            }
        } else {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }

    private void doImport(final int scope) {
        final List<EventRepo.Ev> batch = scope == 1 ? EventRepo.within(all, 90) : new ArrayList<>(upcoming);
        if (batch.isEmpty()) {
            statusView.setText("没有可导入的日程");
            return;
        }
        statusView.setText("正在写入手机日历（0/" + batch.size() + "）…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final long calId = CalendarWriter.pickCalendar(getContentResolver());
                if (calId < 0) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("没有找到可写入的日历账户，请先在手机日历里添加一个本地或账号日历。");
                        }
                    });
                    return;
                }
                final int inserted = CalendarWriter.importEvents(ImportActivity.this, calId, batch,
                        new CalendarWriter.Progress() {
                            @Override
                            public void onTick(int done, int total, int ins, boolean last) {
                                if (done % 5 == 0 || last) {
                                    final String s = "正在写入手机日历（" + done + "/" + total + "）…";
                                    ui.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            statusView.setText(s);
                                        }
                                    });
                                }
                            }
                        });
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText("完成：新增 " + inserted + " 场（共检查 " + batch.size() + " 场，重复的已跳过）。打开手机日历即可看到。");
                        Toast.makeText(ImportActivity.this, "已导入 " + inserted + " 场日程", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    private void importOne(final EventRepo.Ev e) {
        pendingScope = 0;
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR}, REQ_PERM);
            statusView.setText("等待日历权限…（授权后可再点一次「加入」）");
            return;
        }
        final List<EventRepo.Ev> one = new ArrayList<>();
        one.add(e);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final long calId = CalendarWriter.pickCalendar(getContentResolver());
                if (calId < 0) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("没有找到可写入的日历账户。");
                        }
                    });
                    return;
                }
                final int ins = CalendarWriter.importEvents(ImportActivity.this, calId, one, null);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText(ins > 0 ? "已加入：「" + e.title + "」" : "该日程已在日历里，无需重复导入");
                    }
                });
            }
        }).start();
    }

    // ------------------------------------------------ 订阅 / 导出

    private void copyLink() {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("AIDO 订阅链接", EventRepo.ICS_ALL));
            statusView.setText("已复制订阅链接：手机日历「添加日历订阅」→ 粘贴即可长期自动同步。\n" + EventRepo.ICS_ALL);
        } catch (Exception e) {
            statusView.setText("复制失败：" + e.getMessage());
        }
    }

    private void saveIcs() {
        if (Build.VERSION.SDK_INT < 29) {
            // Android 9 及以下写公共下载目录需额外存储权限，直接走分享更稳
            statusView.setText("该机型请使用下方「分享 .ics 文件」，用日历 App 打开即可导入。");
            shareIcs();
            return;
        }
        final List<EventRepo.Ev> batch = new ArrayList<>(upcoming);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String ics = Ics.build(batch);
                boolean ok = false;
                String where = "";
                try {
                    String name = "AIDO-tech-calendar-" + EventRepo.today() + ".ics";
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                        v.put(MediaStore.MediaColumns.MIME_TYPE, "text/calendar");
                        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                        Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        if (u != null) {
                            OutputStream os = getContentResolver().openOutputStream(u);
                            os.write(ics.getBytes("UTF-8"));
                            os.close();
                            ok = true;
                            where = "下载/" + name;
                        }
                    }
                    if (!ok) {
                        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        File f = new File(dir, name);
                        FileOutputStream fos = new FileOutputStream(f);
                        fos.write(ics.getBytes("UTF-8"));
                        fos.close();
                        ok = true;
                        where = f.getAbsolutePath();
                    }
                } catch (Exception ignored) {
                }
                final boolean okf = ok;
                final String wheref = where;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText(okf
                                ? "已保存 " + batch.size() + " 场日程到「" + wheref + "」，用任意日历 App 打开即可导入。"
                                : "保存失败，可改用「分享 .ics 文件」。");
                    }
                });
            }
        }).start();
    }

    private void shareIcs() {
        final List<EventRepo.Ev> batch = new ArrayList<>(upcoming);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String ics = Ics.build(batch);
                File f = Ics.writeToCache(ImportActivity.this, "aido-calendar.ics", ics);
                if (f == null) return;
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/calendar");
                i.putExtra(Intent.EXTRA_STREAM, ShareProvider.uriFor("aido-calendar.ics"));
                i.putExtra(Intent.EXTRA_SUBJECT, "AIDO 科技日程");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(Intent.createChooser(i, "分享日历文件"));
                } catch (Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("分享失败：" + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }
}
