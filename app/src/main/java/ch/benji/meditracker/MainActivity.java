package ch.benji.meditracker;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * MediTracker laeuft als Vollbild-WebView. Die App selbst ist eine einzige
 * HTML-Datei. Sie steckt im App-Paket, kann sich aber im Hintergrund durch eine
 * neuere Fassung aus dem GitHub-Repository ersetzen. Dafuer ist keine neue APK
 * noetig; die heruntergeladene Fassung wird beim naechsten Start benutzt.
 */
public class MainActivity extends AppCompatActivity {

  /** Die immer aktuelle App-Datei im Repository. */
  private static final String CONTENT_URL =
      "https://raw.githubusercontent.com/BoomStarYT/MediTracker/main/docs/index.html";

  /** Hoechstens alle sechs Stunden nachschauen. */
  private static final long CHECK_EVERY_MS = 6L * 60 * 60 * 1000;

  private static final String BUNDLED = "https://appassets.androidplatform.net/assets/index.html";
  private static final String UPDATED = "https://appassets.androidplatform.net/app/index.html";

  private WebView web;
  private SharedPreferences sp;

  /** Wartet auf die Datei, die der Nutzer im Dateimanager antippt. */
  private ValueCallback<Uri[]> filePick;

  private final ActivityResultLauncher<String[]> picker =
      registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
        if (filePick == null) return;
        filePick.onReceiveValue(uri == null ? null : new Uri[]{uri});
        filePick = null;
      });

  // ---------------------------------------------------------------- Start

  @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    sp = getSharedPreferences("meditracker", MODE_PRIVATE);

    // Randlos: die Seite zeichnet hinter Status- und Navigationsleiste weiter.
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    getWindow().setStatusBarColor(Color.TRANSPARENT);
    getWindow().setNavigationBarColor(Color.TRANSPARENT);

    // Nach einem APK-Update ist die mitgelieferte Fassung die neuere.
    int version = appVersion();
    if (sp.getInt("apkVersion", 0) != version) {
      deleteDownload();
      sp.edit().putInt("apkVersion", version).remove("etag").remove("updatedAt").apply();
    }

    final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
        .addPathHandler("/app/", new WebViewAssetLoader.InternalStoragePathHandler(this, webDir()))
        .build();

    web = new WebView(this);
    setContentView(web);

    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setSupportZoom(false);
    s.setBuiltInZoomControls(false);

    web.setOverScrollMode(View.OVER_SCROLL_NEVER);
    web.setWebViewClient(new WebViewClient() {
      @Override
      public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        return loader.shouldInterceptRequest(r.getUrl());
      }

      /** Fremde Links gehen in den Browser, nie in diese Ansicht. */
      @Override
      public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if ("appassets.androidplatform.net".equals(u.getHost())) return false;
        try {
          startActivity(new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
        return true;
      }
    });

    // Ohne das passiert beim Dateiauswahl-Feld der App schlicht nichts.
    web.setWebChromeClient(new WebChromeClient() {
      @Override
      public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
        if (filePick != null) filePick.onReceiveValue(null);
        filePick = cb;
        try {
          // Alle Dateitypen zeigen: manche Dateimanager kennen .json nicht und
          // wuerden die Sicherung sonst ausgrauen. Die App prueft den Inhalt selbst.
          picker.launch(new String[]{"*/*"});
          return true;
        } catch (Exception e) {
          filePick = null;
          cb.onReceiveValue(null);
          return false;
        }
      }
    });

    // Gibt der Seite die echten Hoehen von Status- und Navigationsleiste, damit sie
    // ihren Inhalt darunter haelt. Verlaesslicher als env(safe-area-inset-*) allein.
    ViewCompat.setOnApplyWindowInsetsListener(web, (v, insets) -> {
      Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
      float d = getResources().getDisplayMetrics().density;
      String js = "document.documentElement.style.setProperty('--sat','" + (bars.top / d)
          + "px');document.documentElement.style.setProperty('--sab','" + (bars.bottom / d) + "px')";
      try { web.evaluateJavascript(js, null); } catch (Exception ignored) { }
      return insets;
    });

    web.addJavascriptInterface(new Bridge(), "MediTracker");

    if (state != null) web.restoreState(state);
    else web.loadUrl(hasDownload() ? UPDATED : BUNDLED);

    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override
      public void handleOnBackPressed() {
        if (web.canGoBack()) {
          web.goBack();
        } else {
          setEnabled(false);
          getOnBackPressedDispatcher().onBackPressed();
        }
      }
    });

    maybeCheck();
  }

  @Override
  protected void onResume() {
    super.onResume();
    maybeCheck();
  }

  @Override
  protected void onDestroy() {
    if (filePick != null) {
      filePick.onReceiveValue(null);
      filePick = null;
    }
    super.onDestroy();
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    web.saveState(out);
  }

  // -------------------------------------------------------------- Update

  private File webDir() {
    File d = new File(getFilesDir(), "web");
    if (!d.exists()) d.mkdirs();
    return d;
  }

  private File downloaded() {
    return new File(webDir(), "index.html");
  }

  private boolean hasDownload() {
    File f = downloaded();
    return f.exists() && f.length() > 50000;
  }

  private void deleteDownload() {
    File f = downloaded();
    if (f.exists() && !f.delete()) f.deleteOnExit();
  }

  private int appVersion() {
    try {
      return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
    } catch (Exception e) {
      return 0;
    }
  }

  /** Automatisch nachschauen, aber hoechstens alle sechs Stunden. */
  private void maybeCheck() {
    if (!sp.getBoolean("auto", true)) return;
    if (System.currentTimeMillis() - sp.getLong("checkedAt", 0) < CHECK_EVERY_MS) return;
    check(false);
  }

  private void check(final boolean manual) {
    new Thread(() -> {
      String result;
      HttpURLConnection c = null;
      try {
        c = (HttpURLConnection) new URL(CONTENT_URL).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Accept-Encoding", "gzip");
        String etag = sp.getString("etag", null);
        if (etag != null && hasDownload()) c.setRequestProperty("If-None-Match", etag);

        int code = c.getResponseCode();
        if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
          result = "aktuell";
        } else if (code != HttpURLConnection.HTTP_OK) {
          result = "Serverfehler " + code;
        } else {
          byte[] data = readAll(c);
          String text = new String(data, "UTF-8");
          if (data.length < 50000 || !text.startsWith("<!DOCTYPE html>") || !text.contains("MediTracker")) {
            result = "Die geladene Datei sieht nicht nach MediTracker aus";
          } else {
            File tmp = new File(webDir(), "index.part");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
              o.write(data);
            }
            File dst = downloaded();
            if (dst.exists() && !dst.delete()) throw new IOException("alte Fassung laesst sich nicht ersetzen");
            if (!tmp.renameTo(dst)) {
              if (!tmp.delete()) tmp.deleteOnExit();
              throw new IOException("Speichern fehlgeschlagen");
            }
            sp.edit()
                .putString("etag", c.getHeaderField("ETag"))
                .putLong("updatedAt", System.currentTimeMillis())
                .apply();
            result = "neu";
          }
        }
      } catch (Exception e) {
        String m = e.getMessage();
        result = "Kein Zugriff" + (m == null ? "" : ": " + m);
      } finally {
        if (c != null) c.disconnect();
      }
      sp.edit().putLong("checkedAt", System.currentTimeMillis()).apply();
      report(manual, result);
    }).start();
  }

  private byte[] readAll(HttpURLConnection c) throws IOException {
    InputStream in = c.getInputStream();
    if ("gzip".equalsIgnoreCase(c.getContentEncoding())) in = new GZIPInputStream(in);
    ByteArrayOutputStream out = new ByteArrayOutputStream(512 * 1024);
    byte[] buf = new byte[16384];
    int n;
    try {
      while ((n = in.read(buf)) > 0) {
        out.write(buf, 0, n);
        if (out.size() > 8 * 1024 * 1024) throw new IOException("Datei unerwartet gross");
      }
    } finally {
      in.close();
    }
    return out.toByteArray();
  }

  /** Meldet das Ergebnis an die Weboberflaeche. */
  private void report(final boolean manual, final String result) {
    runOnUiThread(() -> {
      if (web == null) return;
      String js = "window.dispatchEvent(new CustomEvent('mt-update',{detail:{result:"
          + JSONObject.quote(result) + ",manual:" + manual + "}}))";
      try {
        web.evaluateJavascript(js, null);
      } catch (Exception ignored) { }
    });
  }

  // -------------------------------------------------------------- Bruecke

  /** Was die Weboberflaeche von der Huelle wissen und ausloesen darf. */
  private class Bridge {

    @JavascriptInterface
    public String info() {
      JSONObject o = new JSONObject();
      try {
        o.put("app", appVersion());
        o.put("auto", sp.getBoolean("auto", true));
        o.put("updated", sp.getLong("updatedAt", 0));
        o.put("checked", sp.getLong("checkedAt", 0));
        o.put("running", hasDownload() ? "geladen" : "mitgeliefert");
      } catch (Exception ignored) { }
      return o.toString();
    }

    /** Die Seite meldet, ob ihre Flaeche hell ist; dann braucht es dunkle Symbole. */
    @JavascriptInterface
    public void barIcons(final boolean darkIcons) {
      runOnUiThread(() -> {
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), web);
        c.setAppearanceLightStatusBars(darkIcons);
        c.setAppearanceLightNavigationBars(darkIcons);
      });
    }

    @JavascriptInterface
    public void checkNow() {
      check(true);
    }

    @JavascriptInterface
    public void setAuto(boolean on) {
      sp.edit().putBoolean("auto", on).apply();
    }

    /** Laedt die App neu, damit eine frisch geholte Fassung sofort gilt. */
    @JavascriptInterface
    public void reloadApp() {
      runOnUiThread(() -> web.loadUrl(hasDownload() ? UPDATED : BUNDLED));
    }
  }
}
