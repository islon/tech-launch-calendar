package io.islon.aido;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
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
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 导入页（v1.1）：一屏只做一件事——把未来日程写进手机日历。
 * 其余能力（全部导入 / 订阅链接 / 导出 / 分享 / 同步）收进「其他导入方式」；
 * 即将导入的清单默认折叠，需要时才展开预览。
 */
public class ImportActivity extends Activity {

    private static final int REQ_PERM = 1001;
    private static final int SCOPE_90 = 1;
    private static final int SCOPE_ALL = 2;

    private TextView statusView;
    private Button mainBtn;
    private TextView hintView;
    private TextView previewToggle;
    private LinearLayout previewBox;
    private boolean previewOpen = false;

    private List<EventRepo.Ev> all = new ArrayList<>();
    private List<EventRepo.Ev> upcoming = new ArrayList<>();
    private List<EventRepo.Ev> batch90 = new ArrayList<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int pendingScope = 0;
    private int busy = 0; // 0 空闲 / 1 导入中 / 2 已导入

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

    // ------------------------------------------------------------ UI

    private View buildUi() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(getResources().getColor(R.color.bg));
        sc.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(24));
        sc.addView(root);

        TextView title = new TextView(this);
        title.setText("导入日程");
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(getResources().getColor(R.color.text));
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextSize(12.5f);
        statusView.setTextColor(getResources().getColor(R.color.text_dim));
        statusView.setPadding(0, dp(5), 0, dp(18));
        statusView.setText("读取中…");
        root.addView(statusView);

        // ——— 主操作：全屏唯一一个实心按钮
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setColor(getResources().getColor(R.color.card));
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), getResources().getColor(R.color.line));
        card.setBackground(g);
        root.addView(card, wrapLp(0));

        mainBtn = new Button(this);
        mainBtn.setAllCaps(false);
        mainBtn.setTextSize(16f);
        mainBtn.setTypeface(Typeface.DEFAULT_BOLD);
        mainBtn.setText("导入日程");
        GradientDrawable bgBtn = new GradientDrawable();
        bgBtn.setColor(getResources().getColor(R.color.accent));
        bgBtn.setCornerRadius(dp(12));
        mainBtn.setBackground(bgBtn);
        mainBtn.setTextColor(0xFF04222A);
        mainBtn.setMinHeight(dp(52));
        mainBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        mainBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (busy == 2) {
                    openCalendarApp();
                } else {
                    startImport(SCOPE_90);
                }
            }
        });
        card.addView(mainBtn, wrapLp(0));

        hintView = new TextView(this);
        hintView.setTextSize(12.5f);
        hintView.setTextColor(getResources().getColor(R.color.text_dim));
        hintView.setGravity(Gravity.CENTER);
        hintView.setPadding(0, dp(10), 0, 0);
        hintView.setText("写入手机自带日历，附带提醒；重复导入会自动跳过，导入后可随时删除");
        card.addView(hintView);

        // ——— 其他方式：次级文本入口
        TextView more = new TextView(this);
        more.setText("其他导入方式  ›");
        more.setTextSize(13.5f);
        more.setTextColor(getResources().getColor(R.color.accent));
        more.setGravity(Gravity.CENTER);
        more.setPadding(0, dp(16), 0, dp(16));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMoreDialog();
            }
        });
        root.addView(more);

        // ——— 折叠预览
        LinearLayout pcard = new LinearLayout(this);
        pcard.setOrientation(LinearLayout.VERTICAL);
        pcard.setPadding(dp(16), dp(4), dp(16), dp(12));
        GradientDrawable g2 = new GradientDrawable();
        g2.setColor(getResources().getColor(R.color.bg_soft));
        g2.setCornerRadius(dp(14));
        g2.setStroke(dp(1), getResources().getColor(R.color.line));
        pcard.setBackground(g2);
        root.addView(pcard, wrapLp(0));

        previewToggle = new TextView(this);
        previewToggle.setTextSize(13.5f);
        previewToggle.setTextColor(getResources().getColor(R.color.text));
        previewToggle.setPadding(0, dp(12), 0, dp(8));
        previewToggle.setText("看看会导入哪些日程  ▾");
        previewToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                previewOpen = !previewOpen;
                renderPreview();
            }
        });
        pcard.addView(previewToggle);

        previewBox = new LinearLayout(this);
        previewBox.setOrientation(LinearLayout.VERTICAL);
        previewBox.setVisibility(View.GONE);
        pcard.addView(previewBox);

        TextView foot = new TextView(this);
        foot.setText("数据来自 islon/tech-launch-calendar 开源项目，优先厂商与主办方官方发布口径。");
        foot.setTextSize(11.5f);
        foot.setTextColor(getResources().getColor(R.color.text_dim));
        foot.setPadding(dp(2), dp(22), dp(2), 0);
        root.addView(foot);

        return sc;
    }

    private LinearLayout.LayoutParams wrapLp(int bottomMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottomMargin;
        return lp;
    }

    // ------------------------------------------------------------ 数据

    private void loadData(final boolean fromNetwork) {
        if (busy == 1) return;
        statusView.setText(fromNetwork ? "正在从线上同步最新日程…" : "读取日程数据…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok = true;
                if (fromNetwork) ok = EventRepo.refresh(ImportActivity.this);
                all = EventRepo.load(ImportActivity.this);
                upcoming = EventRepo.upcoming(all);
                batch90 = EventRepo.within(all, 90);
                final boolean okf = ok;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        refreshHeader(okf);
                        renderPreview();
                    }
                });
            }
        }).start();
    }

    private void refreshHeader(boolean netOk) {
        long age = EventRepo.cacheAge(this);
        String sync;
        if (age <= 0) {
            sync = "内置快照";
        } else {
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
            sync = "同步于 " + f.format(new Date(age));
        }
        if (!netOk) sync += " · 离线";
        String near = "";
        if (!upcoming.isEmpty()) {
            EventRepo.Ev e0 = upcoming.get(0);
            near = " · 下一场 " + shortDate(e0) + " " + clip(e0.title, 14);
        }
        statusView.setText(sync + " · 未来 " + upcoming.size() + " 场" + near);

        if (busy != 2) {
            mainBtn.setText("导入未来 90 天的 " + batch90.size() + " 场日程");
            mainBtn.setEnabled(true);
            hintView.setVisibility(View.VISIBLE);
            hintView.setText("写入手机自带日历，附带提醒；重复导入会自动跳过，导入后可随时删除");
        }
        previewToggle.setText(previewOpen
                ? "收起清单  ▴"
                : "看看会导入哪些日程（未来 90 天 " + batch90.size() + " 场）  ▾");
    }

    private String shortDate(EventRepo.Ev e) {
        String s = e.start;
        if (s.length() < 10) return s;
        return s.substring(5, 10).replace("-", "/");
    }

    private String clip(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n) + "…";
    }

    private void renderPreview() {
        previewBox.removeAllViews();
        previewBox.setVisibility(previewOpen ? View.VISIBLE : View.GONE);
        if (!previewOpen) return;
        if (batch90.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("未来 90 天内暂无日程，可在「其他导入方式」里同步线上数据。");
            t.setTextSize(13f);
            t.setTextColor(getResources().getColor(R.color.text_dim));
            t.setPadding(0, dp(6), 0, dp(6));
            previewBox.addView(t);
            return;
        }
        for (int i = 0; i < batch90.size(); i++) {
            final EventRepo.Ev e = batch90.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(9), 0, dp(9));

            TextView dot = new TextView(this);
            dot.setText("·");
            dot.setTextSize(13f);
            dot.setTextColor(getResources().getColor(R.color.accent_dim));
            dot.setPadding(0, 0, dp(8), 0);
            row.addView(dot);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView nm = new TextView(this);
            nm.setText(e.title);
            nm.setTextSize(13.5f);
            nm.setTextColor(getResources().getColor(R.color.text));
            nm.setMaxLines(2);
            nm.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(nm);
            TextView meta = new TextView(this);
            meta.setText(shortDate(e) + " · " + catLabel(e.category)
                    + (TextUtils.isEmpty(e.location) ? "" : " · " + clip(e.location, 16)));
            meta.setTextSize(11.5f);
            meta.setTextColor(getResources().getColor(R.color.text_dim));
            col.addView(meta);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    importOne(e);
                }
            });
            previewBox.addView(row);

            if (i < batch90.size() - 1) {
                View div = new View(this);
                div.setBackgroundColor(getResources().getColor(R.color.line));
                previewBox.addView(div, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            }
        }
        TextView tip = new TextView(this);
        tip.setText("点任意一条可只导入这一场");
        tip.setTextSize(11.5f);
        tip.setTextColor(getResources().getColor(R.color.text_dim));
        tip.setPadding(0, dp(10), 0, 0);
        previewBox.addView(tip);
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

    // ------------------------------------------------------------ 其他方式

    private void showMoreDialog() {
        final String[] items = new String[]{
                "导入全部未来日程（" + upcoming.size() + " 场）",
                "复制 ICS 订阅链接（长期自动同步）",
                "保存 .ics 到「下载」目录",
                "分享 .ics 文件（微信 / 钉钉 / 邮件）",
                "从线上同步最新日程数据"
        };
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("其他导入方式");
        b.setItems(items, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                switch (which) {
                    case 0:
                        startImport(SCOPE_ALL);
                        break;
                    case 1:
                        copyLink();
                        break;
                    case 2:
                        saveIcs();
                        break;
                    case 3:
                        shareIcs();
                        break;
                    default:
                        loadData(true);
                        break;
                }
            }
        });
        b.setNegativeButton("取消", null);
        b.show();
    }

    private void copyLink() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("AIDO 订阅链接", EventRepo.ICS_ALL));
            statusView.setText("已复制订阅链接 · 手机日历「添加订阅日历」里粘贴即可长期同步");
            Toast.makeText(this, "订阅链接已复制", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "复制失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------ 导入

    private void startImport(int scope) {
        pendingScope = scope;
        if (Build.VERSION.SDK_INT >= 23
                && (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED)) {
            requestPermissions(new String[]{Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR}, REQ_PERM);
            statusView.setText("需要日历权限才能写入，请在弹窗中允许");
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
                statusView.setText("未获得日历权限。可到「设置 → 应用 → AIDO 科技日程 → 权限」开启后重试");
            }
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private void doImport(final int scope) {
        final List<EventRepo.Ev> batch = scope == SCOPE_90 ? new ArrayList<>(batch90) : new ArrayList<>(upcoming);
        if (batch.isEmpty()) {
            statusView.setText("没有可导入的日程，试试在「其他导入方式」里同步线上数据");
            return;
        }
        busy = 1;
        mainBtn.setEnabled(false);
        mainBtn.setText("正在写入… " + batch.size() + " 场");
        hintView.setVisibility(View.GONE);
        statusView.setText("正在写入手机日历…");

        new Thread(new Runnable() {
            @Override
            public void run() {
                final long calId = CalendarWriter.pickCalendar(getContentResolver());
                if (calId < 0) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            busy = 0;
                            mainBtn.setEnabled(true);
                            mainBtn.setText("导入日程");
                            hintView.setVisibility(View.VISIBLE);
                            statusView.setText("没有可写入的日历账户：请先在手机日历里新建一个本地日历");
                        }
                    });
                    return;
                }
                final int inserted = CalendarWriter.importEvents(ImportActivity.this, calId, batch,
                        new CalendarWriter.Progress() {
                            @Override
                            public void onTick(int done, int total, int ins, boolean last) {
                                if (last || done % 10 == 0) {
                                    final int d = done, t = total;
                                    ui.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            mainBtn.setText("正在写入… " + d + "/" + t);
                                        }
                                    });
                                }
                            }
                        });
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        busy = 2;
                        mainBtn.setEnabled(true);
                        mainBtn.setText(inserted > 0
                                ? "已导入 " + inserted + " 场 · 打开日历查看"
                                : "已是最新 · 打开日历查看");
                        hintView.setVisibility(View.VISIBLE);
                        hintView.setText("点上方按钮打开日历；重复导入不会产生重复日程");
                        statusView.setText("完成 · 新增 " + inserted + " 场（共检查 " + batch.size() + " 场，重复已跳过）");
                        Toast.makeText(ImportActivity.this, "已写入 " + inserted + " 场日程", Toast.LENGTH_SHORT).show();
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
            statusView.setText("需要日历权限；授权后再点一次该日程即可");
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
                            statusView.setText("没有可写入的日历账户");
                        }
                    });
                    return;
                }
                final int ins = CalendarWriter.importEvents(ImportActivity.this, calId, one, null);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ImportActivity.this,
                                ins > 0 ? "已加入：" + clip(e.title, 18) : "这场已在日历里了",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    private void openCalendarApp() {
        try {
            Uri.Builder b = CalendarContract.CONTENT_URI.buildUpon().appendPath("time");
            startActivity(new Intent(Intent.ACTION_VIEW).setData(b.build()));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR));
            } catch (Exception e2) {
                Toast.makeText(this, "未找到系统日历应用", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ------------------------------------------------------------ 导出

    private void saveIcs() {
        if (Build.VERSION.SDK_INT < 29) {
            statusView.setText("该机型改为分享 .ics，用日历 App 打开即可导入");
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
                } catch (Exception ignored) {
                }
                final boolean okf = ok;
                final String wf = where;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        statusView.setText(okf ? "已保存 " + batch.size() + " 场到「" + wf + "」，用日历 App 打开即可导入"
                                : "保存失败，可改用分享方式");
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
