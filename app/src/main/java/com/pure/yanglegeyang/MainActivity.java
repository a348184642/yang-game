package com.pure.yanglegeyang;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int PASTURE_BG_COLOR = Color.parseColor("#C3FE8B");
    private FrameLayout rootContainer;
    private WebView webView;
    private long lastBackPressTime = 0L;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configure pre-attach window flags safely (NEVER call getInsetsController() before setContentView!)
        try {
            Window window = getWindow();
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                            | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
                    window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                    window.setStatusBarColor(Color.TRANSPARENT);
                    window.setNavigationBarColor(Color.TRANSPARENT);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    WindowManager.LayoutParams lp = window.getAttributes();
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                    window.setAttributes(lp);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.setNavigationBarContrastEnforced(false);
                    window.setStatusBarContrastEnforced(false);
                }
            }
        } catch (Throwable ignored) {}

        // Native pasture-green container handles status bar, center punch-hole cutout & gesture bar padding
        // so there are ZERO black bars AND ZERO overlap on any Android OEM ROM (ColorOS, HyperOS, OneUI, etc.)
        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(PASTURE_BG_COLOR);
        rootContainer.setFitsSystemWindows(false);

        int initialTopPad = Math.max(getStatusBarHeightPx(), dpToPx(32)) + dpToPx(6);
        int initialBottomPad = dpToPx(8);
        rootContainer.setPadding(0, initialTopPad, 0, initialBottomPad);

        webView = new WebView(this);
        webView.setBackgroundColor(PASTURE_BG_COLOR);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                resetWebSafeAreaCss();
            }
        });

        rootContainer.addView(webView);
        setContentView(rootContainer);

        // Apply Edge-to-Edge & light system bars AFTER setContentView() when DecorView is ready!
        rootContainer.post(this::applyPostAttachEdgeToEdge);

        // Listen for exact runtime status bar, center punch-hole cutout, and gesture navigation bar insets
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
                try {
                    int top = 0;
                    int bottom = 0;
                    int left = 0;
                    int right = 0;

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Insets sys = insets.getInsets(
                                WindowInsets.Type.statusBars()
                                        | WindowInsets.Type.displayCutout()
                                        | WindowInsets.Type.navigationBars()
                        );
                        top = sys.top;
                        bottom = sys.bottom;
                        left = sys.left;
                        right = sys.right;
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        int cutoutTop = 0;
                        DisplayCutout cutout = insets.getDisplayCutout();
                        if (cutout != null) {
                            cutoutTop = cutout.getSafeInsetTop();
                        }
                        top = Math.max(insets.getSystemWindowInsetTop(), cutoutTop);
                        bottom = insets.getSystemWindowInsetBottom();
                        left = insets.getSystemWindowInsetLeft();
                        right = insets.getSystemWindowInsetRight();
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        top = insets.getSystemWindowInsetTop();
                        bottom = insets.getSystemWindowInsetBottom();
                        left = insets.getSystemWindowInsetLeft();
                        right = insets.getSystemWindowInsetRight();
                    }

                    // Always guarantee at least system status_bar_height + small breathing room below punch-hole
                    int minStatus = getStatusBarHeightPx();
                    int finalTop = Math.max(top, minStatus) + dpToPx(6);
                    int finalBottom = Math.max(bottom, dpToPx(4));

                    v.setPadding(left, finalTop, right, finalBottom);
                    resetWebSafeAreaCss();

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        return WindowInsets.CONSUMED;
                    }
                    return insets.consumeSystemWindowInsets();
                } catch (Throwable ignored) {
                    return insets;
                }
            });
        }

        webView.loadUrl("file:///android_asset/index.html");
    }

    private int getStatusBarHeightPx() {
        try {
            int resId = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                return getResources().getDimensionPixelSize(resId);
            }
        } catch (Throwable ignored) {}
        return dpToPx(32);
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        if (density <= 0f) density = 1f;
        return Math.round(dp * density);
    }

    private void applyPostAttachEdgeToEdge() {
        try {
            Window window = getWindow();
            if (window == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false);
                WindowInsetsController controller = window.getInsetsController();
                if (controller != null) {
                    controller.setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    );
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                View decor = window.getDecorView();
                if (decor != null) {
                    int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                    decor.setSystemUiVisibility(flags);
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH && rootContainer != null) {
                rootContainer.requestApplyInsets();
            }
        } catch (Throwable ignored) {}
    }

    private void resetWebSafeAreaCss() {
        if (webView == null) return;
        try {
            // Native rootContainer already handles safe-area padding with pasture-green background;
            // zero out CSS safe-area variables inside APK to prevent double padding and trigger layout resize.
            String js = "document.documentElement.style.setProperty('--safe-top','0px');"
                    + "document.documentElement.style.setProperty('--safe-bottom','0px');"
                    + "document.documentElement.style.setProperty('--safe-left','0px');"
                    + "document.documentElement.style.setProperty('--safe-right','0px');"
                    + "window.dispatchEvent(new Event('resize'));";
            webView.evaluateJavascript(js, null);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        long now = System.currentTimeMillis();
        if (now - lastBackPressTime < 2000) {
            super.onBackPressed();
        } else {
            lastBackPressTime = now;
            Toast.makeText(this, "再按一次退出游戏", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            try { webView.destroy(); } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }
}
