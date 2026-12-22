package pl.sigiemki;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.time.LocalDate;

/** Pokazuje stronę Sigiemek, a widgetowi i przypomnieniom przekazuje kopię wydarzeń. */
public class MainActivity extends Activity {
    static final String DAY = "day";
    private String address, pendingDay;
    private WebView web;

    /** Otwarcie aplikacji, a gdy podano dzień, od razu jego planu. */
    static PendingIntent open(Context c, int code, LocalDate day) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (day != null) i.putExtra(DAY, day.toString());
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Szablon dla przewijanej listy w widgecie: dzień dopisuje dopiero dotknięty wiersz. */
    static PendingIntent openAny(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 98, i, PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        address = getString(R.string.adres);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(Math.min(s.getTextZoom(), 115));
        web.addJavascriptInterface(new Bridge(), "SigiemkiAndroid");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new Client());
        pendingDay = takeDay(getIntent());
        web.loadUrl(address);
    }

    private static String takeDay(Intent i) {
        String d = i == null || (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0 ? null : i.getStringExtra(DAY);
        if (d != null) i.removeExtra(DAY); // po obróceniu motywu nie otwieramy tego dnia drugi raz
        return d != null && d.matches("\\d{4}-\\d{2}-\\d{2}") ? d : null;
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String d = takeDay(i);
        if (d != null) web.evaluateJavascript("window.openDay&&openDay('" + d + "')", null);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        web.evaluateJavascript("(function(){try{return Sigiemki.back()}catch(e){return false}})()", done -> {
            if (!"true".equals(done)) moveTaskToBack(true);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private void bars(boolean dark) {
        getWindow().setStatusBarColor(dark ? 0xFF161A38 : 0xFFEEF1FA);
        getWindow().setNavigationBarColor(dark ? 0xFF232852 : 0xFFFFFFFF);
        web.setBackgroundColor(dark ? 0xFF161A38 : 0xFFEEF1FA);
        View v = getWindow().getDecorView();
        int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        v.setSystemUiVisibility(dark ? v.getSystemUiVisibility() & ~light : v.getSystemUiVisibility() | light);
    }

    private void askForNotifications() {
        if (Build.VERSION.SDK_INT < 33 || Data.prefs(this).getBoolean("asked", false)) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        Data.prefs(this).edit().putBoolean("asked", true).apply();
        requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private final class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            if (r.getUrl().toString().startsWith(address)) return false;
            if ("https".equals(r.getUrl().getScheme())) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                } catch (ActivityNotFoundException ignored) { // brak przeglądarki
                }
            }
            return true; // obce strony nigdy nie otwierają się w aplikacji
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            if (pendingDay == null) return;
            v.evaluateJavascript("window.openDay&&openDay('" + pendingDay + "')", null);
            pendingDay = null;
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
            if (!r.isForMainFrame()) return;
            v.loadDataWithBaseURL(address, "<!DOCTYPE html><meta name=viewport content='width=device-width'><body style='font:18px/1.5 sans-serif;"
                    + "background:#EEF1FA;color:#1D2145;display:grid;place-content:center;gap:16px;min-height:90vh;text-align:center'>"
                    + "<b>Brak internetu</b><a href='" + address + "' style='background:#FFC23D;color:#1D2145;border-radius:18px;"
                    + "padding:14px 24px;font-weight:700;text-decoration:none'>Spróbuj ponownie</a>", "text/html", "utf-8", null);
        }

        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            recreate(); // system zabił proces strony, np. z braku pamięci
            return true;
        }
    }

    /** To, co strona może zrobić w telefonie (window.SigiemkiAndroid w web/store.js i web/app.js). */
    private final class Bridge {
        @JavascriptInterface
        public void save(String json) {
            if (!Data.save(getApplicationContext(), json)) return;
            DaysWidget.renderAll(getApplicationContext());
            Reminders.schedule(getApplicationContext());
            runOnUiThread(MainActivity.this::askForNotifications);
        }

        @JavascriptInterface
        public void clear() {
            Data.clear(getApplicationContext());
            DaysWidget.renderAll(getApplicationContext());
            Reminders.schedule(getApplicationContext());
        }

        @JavascriptInterface
        public void theme(boolean dark) {
            runOnUiThread(() -> bars(dark));
        }

        @JavascriptInterface
        public int version() {
            try {
                return (int) getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode();
            } catch (PackageManager.NameNotFoundException e) {
                return 0;
            }
        }
    }
}
