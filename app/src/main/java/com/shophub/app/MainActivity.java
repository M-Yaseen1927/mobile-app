package com.shophub.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewTreeObserver;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.ImageView;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * ShopHub: one app for the store AND the admin panel. It shows the live website, so everything done in the app
 * (products, orders, chat, AI assistant) is stored on the website's own server and shows up on the website - and the other way round.
 */
public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;
    private static final int REQ_MIC = 1002;

    private WebView web;
    private ProgressBar bar;
    private LinearLayout errorBox;
    private ValueCallback<Uri[]> filePicker;
    private PermissionRequest pendingPermission;
    private String failedUrl;
    private boolean hasError;
    private LinearLayout bottomBar;
    private FrameLayout splash;
    private boolean splashGone;
    private boolean adminMode;
    private float pullY = -1;
    private final android.os.Handler ui = new android.os.Handler();

    private static final int C_BAR = 0xFF111827, C_ON = 0xFF8B5CF6, C_OFF = 0xFF94A3B8;

    /* label, icon, url, path prefix used to mark the tab as active */
    private static final Object[][] STORE_TABS = {
            {"Home", R.drawable.ic_home, "/", "/"},
            {"Search", R.drawable.ic_search, "/search.html", "/search"},
            {"Deals", R.drawable.ic_deals, "/deal.html", "/deal"},
            {"Chat", R.drawable.ic_chat, "/messages.html", "/messages"},
            {"Admin", R.drawable.ic_admin, "/admin/dashboard", "/admin"}
    };
    private static final Object[][] ADMIN_TABS = {
            {"Dashboard", R.drawable.ic_dash, "/admin/dashboard", "/admin/dashboard"},
            {"Orders", R.drawable.ic_orders, "/admin/orders", "/admin/orders"},
            {"Products", R.drawable.ic_box, "/admin/products", "/admin/products"},
            {"Messages", R.drawable.ic_chat, "/admin/messages", "/admin/messages"},
            {"Store", R.drawable.ic_store, "/", "/"}
    };

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /* ------------------------------------------------------------------------------------------------ create */
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);

        getWindow().setStatusBarColor(0xFF0F172A);
        getWindow().setNavigationBarColor(C_BAR);

        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(0xFF0F172A);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        outer.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0F172A);
        col.addView(root, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(C_BAR);
        bottomBar.setElevation(dp(8));
        col.addView(bottomBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));

        web = new WebView(this);
        web.setBackgroundColor(0xFF0F172A);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(ColorStateList.valueOf(0xFF8B5CF6));
        bar.setVisibility(View.GONE);
        root.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3), Gravity.TOP));

        buildErrorBox();
        root.addView(errorBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildSplash();
        outer.addView(splash, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final View decor = outer;
        decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                Rect r = new Rect();
                decor.getWindowVisibleDisplayFrame(r);
                boolean keyboard = decor.getRootView().getHeight() - r.height() > dp(150);
                if (keyboard && bottomBar.getVisibility() == View.VISIBLE) {
                    bottomBar.setVisibility(View.GONE);
                } else if (!keyboard && bottomBar.getVisibility() == View.GONE && wantBar) {
                    bottomBar.setVisibility(View.VISIBLE);
                }
            }
        });

        buildTabs(false, "/");

        setContentView(outer);

        setupWebView();

        if (saved != null) {
            web.restoreState(saved);
        }
        if (saved == null || web.getUrl() == null) {
            web.loadUrl(targetFrom(getIntent()));
        }
    }

    private void buildErrorBox() {
        errorBox = new LinearLayout(this);
        errorBox.setOrientation(LinearLayout.VERTICAL);
        errorBox.setGravity(Gravity.CENTER);
        errorBox.setBackgroundColor(0xFF0F172A);
        errorBox.setPadding(dp(32), dp(32), dp(32), dp(32));
        errorBox.setVisibility(View.GONE);
        errorBox.setClickable(true);

        TextView title = new TextView(this);
        title.setText(R.string.offline_title);
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        errorBox.addView(title);

        TextView text = new TextView(this);
        text.setText(R.string.offline_text);
        text.setTextColor(0xFF94A3B8);
        text.setTextSize(15);
        text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(10);
        errorBox.addView(text, tp);

        Button retry = new Button(this);
        retry.setText(R.string.retry);
        retry.setTextColor(Color.WHITE);
        retry.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF8B5CF6);
        bg.setCornerRadius(dp(24));
        retry.setBackground(bg);
        retry.setPadding(dp(32), dp(10), dp(32), dp(10));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(24);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                retryLoad();
            }
        });
        errorBox.addView(retry, bp);
    }

    private void retryLoad() {
        errorBox.setVisibility(View.GONE);
        hasError = false;
        String u = failedUrl != null ? failedUrl : BuildConfig.SITE_URL;
        web.loadUrl(u);
    }


    private boolean wantBar = true;

    private void buildSplash() {
        splash = new FrameLayout(this);
        splash.setBackgroundColor(0xFF0F172A);
        splash.setClickable(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        box.addView(logo, new LinearLayout.LayoutParams(dp(96), dp(96)));
        TextView name = new TextView(this);
        name.setText(R.string.app_name);
        name.setTextColor(Color.WHITE);
        name.setTextSize(26);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = dp(14);
        box.addView(name, np);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(ColorStateList.valueOf(C_ON));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(28), dp(28));
        pp.topMargin = dp(26);
        box.addView(pb, pp);
        splash.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                hideSplash();
            }
        }, 9000);
    }

    private void hideSplash() {
        if (splashGone || splash == null) {
            return;
        }
        splashGone = true;
        AlphaAnimation fade = new AlphaAnimation(1f, 0f);
        fade.setDuration(260);
        fade.setAnimationListener(new Animation.AnimationListener() {
            public void onAnimationStart(Animation a) { }
            public void onAnimationRepeat(Animation a) { }
            public void onAnimationEnd(Animation a) {
                splash.setVisibility(View.GONE);
            }
        });
        splash.startAnimation(fade);
    }

    private void buildTabs(boolean admin, String path) {
        adminMode = admin;
        Object[][] tabs = admin ? ADMIN_TABS : STORE_TABS;
        bottomBar.removeAllViews();
        int active = -1;
        int best = -1;
        for (int i = 0; i < tabs.length; i++) {
            String prefix = (String) tabs[i][3];
            boolean hit = prefix.equals("/") ? (path.equals("/") || path.equals("/index.html") || path.equals("/index")) : path.startsWith(prefix);
            if (hit && prefix.length() > best) {
                best = prefix.length();
                active = i;
            }
        }
        for (int i = 0; i < tabs.length; i++) {
            final String url = BuildConfig.SITE_URL.replaceAll("/+$", "") + (String) tabs[i][2];
            int color = i == active ? C_ON : C_OFF;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            ImageView ic = new ImageView(this);
            ic.setImageResource((Integer) tabs[i][1]);
            ic.setColorFilter(color);
            item.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView tv = new TextView(this);
            tv.setText((String) tabs[i][0]);
            tv.setTextColor(color);
            tv.setTextSize(11);
            tv.setSingleLine(true);
            if (i == active) {
                tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
            }
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dp(2);
            item.addView(tv, tp);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hasError = false;
                    errorBox.setVisibility(View.GONE);
                    web.loadUrl(url);
                }
            });
            bottomBar.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
    }

    /** Switches the bar between store tabs and admin tabs, and hides it on full-screen editors. */
    private void syncBar(String url) {
        if (url == null) {
            return;
        }
        String path = Uri.parse(url).getPath();
        if (path == null || path.length() == 0) {
            path = "/";
        }
        boolean admin = path.startsWith("/admin");
        buildTabs(admin, path);
        wantBar = !(path.startsWith("/admin/ai-generator") || path.startsWith("/admin/page-builder"));
        bottomBar.setVisibility(wantBar ? View.VISIBLE : View.GONE);
    }

    /** Pull down at the top of a page to refresh, like a native app. */
    private void setupPullToRefresh() {
        web.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        pullY = web.getScrollY() == 0 ? e.getY() : -1;
                        break;
                    case MotionEvent.ACTION_UP:
                        if (pullY >= 0 && web.getScrollY() == 0 && e.getY() - pullY > dp(130)) {
                            bar.setVisibility(View.VISIBLE);
                            web.reload();
                        }
                        pullY = -1;
                        break;
                    case MotionEvent.ACTION_CANCEL:
                        pullY = -1;
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    /* ------------------------------------------------------------------------------------------------ webview */
    private void setupWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);                                  /* keep the website's design exactly, whatever the phone's font size */
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(s.getUserAgentString() + " ShopHubApp/1.0");

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);            /* stays signed in (customer and admin) between app launches */

        setupPullToRefresh();

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleLink(request.getUrl());
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                hasError = false;
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                syncBar(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                hideSplash();
                syncBar(url);
                bar.setVisibility(View.GONE);
                if (!hasError) {
                    errorBox.setVisibility(View.GONE);
                }
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    hasError = true;
                    failedUrl = request.getUrl().toString();
                    errorBox.setVisibility(View.VISIBLE);
                    hideSplash();
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int p) {
                bar.setProgress(p);
                bar.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
            }

            /* <input type="file">: product photos, chat images, ... */
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (filePicker != null) {
                    filePicker.onReceiveValue(null);
                }
                filePicker = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (Exception e) {
                    filePicker = null;
                    cb.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, R.string.no_chooser, Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }

            /* microphone for voice messages / voice to the AI assistant */
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        askMicrophone(request);
                    }
                });
            }

            /* alert / confirm / prompt - the admin panel relies on them (e.g. "Delete this product?") */
            @Override
            public boolean onJsAlert(WebView v, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this).setMessage(message)
                        .setPositiveButton(R.string.ok, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.confirm(); }
                        })
                        .setOnCancelListener(new DialogInterface.OnCancelListener() {
                            public void onCancel(DialogInterface d) { result.cancel(); }
                        }).show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView v, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this).setMessage(message)
                        .setPositiveButton(R.string.ok, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.confirm(); }
                        })
                        .setNegativeButton(R.string.cancel, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.cancel(); }
                        })
                        .setOnCancelListener(new DialogInterface.OnCancelListener() {
                            public void onCancel(DialogInterface d) { result.cancel(); }
                        }).show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView v, String url, String message, String def, final JsPromptResult result) {
                final EditText input = new EditText(MainActivity.this);
                input.setText(def);
                new AlertDialog.Builder(MainActivity.this).setMessage(message).setView(input)
                        .setPositiveButton(R.string.ok, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.confirm(input.getText().toString()); }
                        })
                        .setNegativeButton(R.string.cancel, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.cancel(); }
                        })
                        .setOnCancelListener(new DialogInterface.OnCancelListener() {
                            public void onCancel(DialogInterface d) { result.cancel(); }
                        }).show();
                return true;
            }
        });

        web.setDownloadListener(new android.webkit.DownloadListener() {
            @Override
            public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
                startDownload(url, ua, cd, mime);
            }
        });
    }

    /** Store + admin stay inside the app; everything else (Amazon, tel:, mailto:, WhatsApp, Google sign-in ...) opens the proper app. */
    private boolean handleLink(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (scheme.equals("about") || scheme.equals("blob") || scheme.equals("data") || scheme.equals("javascript")) {
            return false;
        }
        if (scheme.equals("http") || scheme.equals("https")) {
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            if (host.equals(BuildConfig.SITE_HOST) || host.endsWith("." + BuildConfig.SITE_HOST)) {
                return false;
            }
        }
        try {
            Intent i;
            if (scheme.equals("intent")) {
                i = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                i.addCategory(Intent.CATEGORY_BROWSABLE);
                i.setComponent(null);
                i.setSelector(null);
            } else {
                i = new Intent(Intent.ACTION_VIEW, uri);
            }
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private void askMicrophone(PermissionRequest request) {
        boolean wantsMic = false;
        for (String r : request.getResources()) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) {
                wantsMic = true;
            }
        }
        if (!wantsMic) {
            request.deny();
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingPermission = request;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        } else {
            request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == REQ_MIC && pendingPermission != null) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                pendingPermission.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            } else {
                pendingPermission.deny();
            }
            pendingPermission = null;
        }
    }

    private void startDownload(String url, String ua, String cd, String mime) {
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            return;                                           /* the page saves those itself */
        }
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(mime);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) {
                r.addRequestHeader("Cookie", cookie);
            }
            r.addRequestHeader("User-Agent", ua);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, cd, mime));
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            Toast.makeText(this, R.string.saved_dl, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            handleLink(Uri.parse(url));
        }
    }

    /* ------------------------------------------------------------------------------------------------ intents / lifecycle */
    private String targetFrom(Intent i) {
        if (i != null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) {
            Uri d = i.getData();
            String host = d.getHost() == null ? "" : d.getHost().toLowerCase();
            if ("https".equals(d.getScheme()) && (host.equals(BuildConfig.SITE_HOST) || host.endsWith("." + BuildConfig.SITE_HOST))) {
                return d.toString();
            }
        }
        return BuildConfig.SITE_URL;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getData() != null) {
            hasError = false;
            errorBox.setVisibility(View.GONE);
            web.loadUrl(targetFrom(intent));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE) {
            if (filePicker != null) {
                Uri[] uris = resultCode == RESULT_OK ? WebChromeClient.FileChooserParams.parseResult(resultCode, data) : null;
                filePicker.onReceiveValue(uris);
                filePicker = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            hasError = false;
            errorBox.setVisibility(View.GONE);
            web.goBack();
        } else {
            String cur = web.getUrl() == null ? "" : web.getUrl();
            String p = Uri.parse(cur).getPath();
            boolean home = p == null || p.equals("/") || p.equals("/index.html");
            if (!home) {
                web.loadUrl(BuildConfig.SITE_URL);      /* first back goes Home, second back leaves the app */
            } else {
                super.onBackPressed();
            }
        }
    }

    @Override
    protected void onPause() {
        web.onPause();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        if (hasError && isOnline()) {
            retryLoad();                                      /* the connection came back while the app was in the background */
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            web.destroy();
        }
        super.onDestroy();
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            return cm != null && cm.getActiveNetworkInfo() != null && cm.getActiveNetworkInfo().isConnected();
        } catch (Exception e) {
            return true;
        }
    }
}
