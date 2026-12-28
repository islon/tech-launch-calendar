package io.islon.aido;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    public static final String SITE = "https://islon.github.io/tech-launch-calendar/";

    private WebView web;
    private TextView tabSchedule, tabNews, tabImport;
    private int currentTab = 0;
    private boolean firstLoad = true;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getResources().getColor(R.color.bg));

        web = new WebView(this);
        web.setBackgroundColor(getResources().getColor(R.color.bg));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(s.getUserAgentString() + " AIDOApp/1.2");
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String host = u == null ? null : u.getHost();
                if (host == null || !(host.equals("islon.github.io") || host.endsWith(".islon.github.io"))) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                return false;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (req != null && req.isForMainFrame()) {
                    view.loadUrl("file:///android_asset/offline.html");
                }
            }
        });

        FrameLayout.LayoutParams webLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        webLp.bottomMargin = dp(58);
        root.addView(web, webLp);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(getResources().getColor(R.color.bg_soft));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));

        tabSchedule = makeTab("日程", 0);
        tabNews = makeTab("新闻", 1);
        tabImport = makeTab("导入", 2);

        bar.addView(tabSchedule, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        bar.addView(tabNews, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        bar.addView(tabImport, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58), Gravity.BOTTOM);
        root.addView(bar, barLp);

        setContentView(root);
        selectTab(0);
    }

    private TextView makeTab(String label, final int idx) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(15f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(getResources().getColor(R.color.text_dim));
        t.setBackgroundColor(0x00000000);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (idx == 2) {
                    startActivity(new Intent(MainActivity.this, ImportActivity.class));
                    Toast.makeText(MainActivity.this, "导入日程：一键写入手机日历 / 导出 .ics", Toast.LENGTH_SHORT).show();
                } else {
                    selectTab(idx);
                }
            }
        });
        // 长按「日程」刷新页面
        if (idx == 0) {
            t.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    web.reload();
                    Toast.makeText(MainActivity.this, "已刷新", Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
        }
        return t;
    }

    private void selectTab(int idx) {
        currentTab = idx;
        tabSchedule.setTextColor(getResources().getColor(idx == 0 ? R.color.accent : R.color.text_dim));
        tabNews.setTextColor(getResources().getColor(idx == 1 ? R.color.accent : R.color.text_dim));
        if (idx == 0) {
            if (firstLoad) {
                web.loadUrl(SITE);
                firstLoad = false;
            } else {
                String cur = web.getUrl();
                if (cur != null && cur.startsWith(SITE)) {
                    web.evaluateJavascript("try{window.scrollTo({top:0,behavior:'instant'});}catch(e){}", null);
                } else {
                    web.loadUrl(SITE);
                }
            }
        } else {
            String cur = web.getUrl();
            if (cur != null && cur.startsWith(SITE)) {
                web.evaluateJavascript(
                        "try{if(typeof openFeed==='function'){openFeed(0);}}catch(e){}", null);
            } else {
                web.loadUrl(SITE + "#news");
                firstLoad = false;
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
