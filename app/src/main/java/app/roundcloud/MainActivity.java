package app.roundcloud;

import android.app.Activity;
import android.graphics.Rect;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;

import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.ScreenLength;

import java.util.ArrayDeque;

public final class MainActivity extends Activity {
    private static final String HOME_URL = "https://web.cloudmoonapp.com/";
    private static final long WIFI_WAIT_MS = 10_000;

    private static GeckoRuntime runtime; // only one is allowed per process

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** Main page at the bottom, sign-in pop-ups on top. */
    private final ArrayDeque<GeckoSession> sessions = new ArrayDeque<>();
    private GeckoView geckoView;
    private RoundLayout layout;
    private ConnectivityManager network;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private boolean canGoBack;
    private boolean started;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (runtime == null) {
            Rect screen = getWindowManager().getCurrentWindowMetrics().getBounds();
            runtime = GeckoRuntime.create(
                    getApplicationContext(),
                    new GeckoRuntimeSettings.Builder()
                            .displayDensityOverride(Geometry.density(screen.width(), screen.height()))
                            .forceUserScalableEnabled(true)
                            .build());
        }

        geckoView = new GeckoView(this);
        layout = new RoundLayout(this, geckoView);
        layout.onButton(Geometry.MODE, () -> layout.setMode((layout.mode() + 1) % 3));
        layout.onButton(Geometry.HOME, this::goHome);
        layout.onButton(Geometry.BACK, this::goBack);
        layout.onButton(Geometry.RELOAD, () -> current().reload());
        layout.setMode(Geometry.BROWSE);
        setContentView(layout);

        GeckoSession main = newSession();
        main.open(runtime);
        sessions.push(main);
        geckoView.setSession(main);

        connectWifi();
    }

    // ---- Network: watches default to a slow Bluetooth link, so ask for Wi-Fi first ----

    private void connectWifi() {
        layout.showMessage(R.string.wifi_wait);
        network = getSystemService(ConnectivityManager.class);
        wifiCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network wifi) {
                network.bindProcessToNetwork(wifi);
                handler.post(MainActivity.this::start);
            }

            @Override
            public void onLost(Network wifi) {
                network.bindProcessToNetwork(null);
            }
        };
        network.requestNetwork(
                new NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build(),
                wifiCallback);
        handler.postDelayed(() -> {
            if (started) return;
            layout.showMessage(R.string.wifi_none);
            handler.postDelayed(this::start, 2_000);
        }, WIFI_WAIT_MS);
    }

    private void start() {
        if (started || isDestroyed()) return;
        started = true;
        layout.hideMessage();
        current().loadUri(HOME_URL);
    }

    // ---- Pages ----

    private GeckoSession current() {
        return sessions.peek();
    }

    private void goHome() {
        while (sessions.size() > 1) closeTop();
        current().loadUri(HOME_URL);
        layout.setMode(Geometry.BROWSE);
    }

    private void goBack() {
        if (canGoBack) current().goBack();
        else if (sessions.size() > 1) closeTop();
    }

    private void closeTop() {
        GeckoSession top = sessions.pop();
        geckoView.releaseSession();
        top.close();
        canGoBack = false;
        geckoView.setSession(current());
    }

    /** The engine opens pop-ups itself a moment after we hand them over; show each once it's ready. */
    private void showWhenOpen(GeckoSession popup, int triesLeft) {
        if (isDestroyed()) return;
        if (popup.isOpen()) {
            geckoView.releaseSession();
            sessions.push(popup);
            canGoBack = false;
            geckoView.setSession(popup);
        } else if (triesLeft > 0) {
            handler.postDelayed(() -> showWhenOpen(popup, triesLeft - 1), 50);
        }
    }

    private GeckoSession newSession() {
        GeckoSession session = new GeckoSession();

        session.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override
            public void onFullScreen(GeckoSession s, boolean fullScreen) {
                layout.setMode(fullScreen ? Geometry.FIT : Geometry.BROWSE);
            }

            @Override
            public void onCloseRequest(GeckoSession s) {
                if (sessions.size() > 1 && s == current()) closeTop();
            }

            @Override
            public void onCrash(GeckoSession s) {
                recover(s);
            }

            @Override
            public void onKill(GeckoSession s) {
                recover(s);
            }
        });

        session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public void onCanGoBack(GeckoSession s, boolean value) {
                if (s == current()) canGoBack = value;
            }

            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest request) {
                // App-store and "open in app" links go nowhere on a watch.
                boolean web = request.uri.startsWith("https:") || request.uri.startsWith("http:")
                        || request.uri.startsWith("about:") || request.uri.startsWith("blob:");
                return GeckoResult.fromValue(web ? AllowOrDeny.ALLOW : AllowOrDeny.DENY);
            }

            @Override
            public GeckoResult<GeckoSession> onNewSession(GeckoSession s, String uri) {
                GeckoSession popup = newSession();
                handler.post(() -> showWhenOpen(popup, 60));
                return GeckoResult.fromValue(popup);
            }
        });

        session.setPermissionDelegate(new GeckoSession.PermissionDelegate() {
            @Override
            public GeckoResult<Integer> onContentPermissionRequest(GeckoSession s, ContentPermission p) {
                // Game video has to start by itself. Everything else (location, notifications) is refused.
                boolean autoplay = p.permission == PERMISSION_AUTOPLAY_AUDIBLE
                        || p.permission == PERMISSION_AUTOPLAY_INAUDIBLE;
                return GeckoResult.fromValue(
                        autoplay ? ContentPermission.VALUE_ALLOW : ContentPermission.VALUE_DENY);
            }
        });
        return session;
    }

    /** Watches are short on memory, and the system may stop a page. Reopen it. */
    private void recover(GeckoSession s) {
        handler.post(() -> {
            if (isDestroyed() || !sessions.contains(s)) return;
            if (sessions.size() > 1) {
                if (s == current()) {
                    closeTop();
                    return;
                }
            }
            if (!s.isOpen()) s.open(runtime);
            s.loadUri(HOME_URL);
            layout.setMode(Geometry.BROWSE);
        });
    }

    // ---- Watch controls ----

    /** Turning the crown or bezel scrolls the page, or pans the picture in fill view. */
    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_SCROLL
                && e.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            float turn = -e.getAxisValue(MotionEvent.AXIS_SCROLL);
            if (layout.mode() == Geometry.FILL) {
                layout.panBy(turn * 0.2f);
            } else {
                float px = turn * ViewConfiguration.get(this).getScaledVerticalScrollFactor();
                current().getPanZoomController()
                        .scrollBy(ScreenLength.zero(), ScreenLength.fromPixels(px));
            }
            return true;
        }
        return super.dispatchGenericMotionEvent(e);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (layout.mode() != Geometry.BROWSE) layout.setMode(Geometry.BROWSE);
        else if (canGoBack || sessions.size() > 1) goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onStart() {
        super.onStart();
        current().setActive(true);
    }

    @Override
    protected void onStop() {
        current().setActive(false);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        network.unregisterNetworkCallback(wifiCallback);
        network.bindProcessToNetwork(null);
        geckoView.releaseSession();
        for (GeckoSession s : sessions) s.close();
    }
}