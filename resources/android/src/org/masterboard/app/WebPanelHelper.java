package org.masterboard.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Native Android WebView side panel used by Master Board for AI assistants and GIF search
 * without shipping QtWebEngine.
 */
public final class WebPanelHelper {
    private static LinearLayout sPanel;
    private static WebView sWebView;
    private static TextView sTitleView;
    private static LinearLayout sTabsRow;
    private static String sCurrentKey = "";

    private WebPanelHelper() {}

    public static void toggle(final Activity activity, final String key, final String title, final String entriesSpec) {
        if (activity == null) {
            return;
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (sPanel != null && sPanel.getVisibility() == View.VISIBLE && key.equals(sCurrentKey)) {
                    sPanel.setVisibility(View.GONE);
                    return;
                }
                ensurePanel(activity);
                sCurrentKey = key;
                sTitleView.setText(title);
                rebuildTabs(activity, entriesSpec);
                sPanel.setVisibility(View.VISIBLE);
                sPanel.bringToFront();
            }
        });
    }

    public static void hide(final Activity activity) {
        if (activity == null) {
            return;
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (sPanel != null) {
                    sPanel.setVisibility(View.GONE);
                }
            }
        });
    }

    public static boolean isVisible() {
        return sPanel != null && sPanel.getVisibility() == View.VISIBLE;
    }

    private static void ensurePanel(final Activity activity) {
        if (sPanel != null) {
            return;
        }

        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int panelWidth = Math.max((int) (dm.widthPixels * 0.44f), (int) (360 * dm.density));
        if (panelWidth > dm.widthPixels - (int) (40 * dm.density)) {
            panelWidth = dm.widthPixels;
        }

        sPanel = new LinearLayout(activity);
        sPanel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#20242b"));
        bg.setStroke((int) dm.density, Color.parseColor("#3a4250"));
        sPanel.setBackground(bg);
        sPanel.setElevation(16 * dm.density);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int pad = (int) (8 * dm.density);
        header.setPadding(pad, pad, pad, pad);
        header.setBackgroundColor(Color.parseColor("#282e38"));

        sTitleView = new TextView(activity);
        sTitleView.setTextColor(Color.WHITE);
        sTitleView.setTextSize(15f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(sTitleView, titleLp);

        Button backBtn = makeHeaderButton(activity, "←");
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (sWebView != null && sWebView.canGoBack()) {
                    sWebView.goBack();
                }
            }
        });
        header.addView(backBtn);

        Button reloadBtn = makeHeaderButton(activity, "↻");
        reloadBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (sWebView != null) {
                    sWebView.reload();
                }
            }
        });
        header.addView(reloadBtn);

        Button closeBtn = makeHeaderButton(activity, "\u00D7");
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CookieManager.getInstance().flush();
                sPanel.setVisibility(View.GONE);
            }
        });
        header.addView(closeBtn);

        sPanel.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        sTabsRow = new LinearLayout(activity);
        sTabsRow.setOrientation(LinearLayout.HORIZONTAL);
        sTabsRow.setPadding(pad, 0, pad, pad / 2);
        sTabsRow.setBackgroundColor(Color.parseColor("#282e38"));
        sPanel.addView(sTabsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        sWebView = new WebView(activity);
        WebSettings ws = sWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(sWebView, true);
        sWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
            }
        });
        sWebView.setWebChromeClient(new WebChromeClient());

        sPanel.addView(sWebView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout root = activity.findViewById(android.R.id.content);
        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                panelWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        root.addView(sPanel, panelLp);
    }

    private static void rebuildTabs(final Activity activity, final String entriesSpec) {
        sTabsRow.removeAllViews();
        String[] entries = entriesSpec.split("\n");
        String firstUrl = null;
        int count = 0;

        for (String entry : entries) {
            int sep = entry.indexOf('|');
            if (sep <= 0) {
                continue;
            }
            final String name = entry.substring(0, sep).trim();
            final String url = entry.substring(sep + 1).trim();
            if (url.isEmpty()) {
                continue;
            }
            if (firstUrl == null) {
                firstUrl = url;
            }
            count++;
            Button tab = makeHeaderButton(activity, name);
            tab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (sWebView != null) {
                        sWebView.loadUrl(url);
                    }
                }
            });
            sTabsRow.addView(tab);
        }

        sTabsRow.setVisibility(count > 1 ? View.VISIBLE : View.GONE);
        if (firstUrl != null && sWebView != null) {
            String current = sWebView.getUrl();
            if (current == null || !current.startsWith(firstUrl)) {
                sWebView.loadUrl(firstUrl);
            }
        }
    }

    private static Button makeHeaderButton(Activity activity, String text) {
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        Button btn = new Button(activity);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(13f);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#3a4352"));
        bg.setCornerRadius(6 * dm.density);
        btn.setBackground(bg);
        int hPad = (int) (10 * dm.density);
        int vPad = (int) (4 * dm.density);
        btn.setPadding(hPad, vPad, hPad, vPad);
        btn.setMinimumWidth(0);
        btn.setMinWidth(0);
        btn.setMinimumHeight(0);
        btn.setMinHeight((int) (32 * dm.density));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) (6 * dm.density);
        btn.setLayoutParams(lp);
        return btn;
    }
}
