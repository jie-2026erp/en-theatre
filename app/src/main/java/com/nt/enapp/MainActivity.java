package com.nt.enapp;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.Locale;

public class MainActivity extends Activity {

    private WebView web;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tts = new TextToSpeech(this, status -> ttsReady = (status == TextToSpeech.SUCCESS));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        web.addJavascriptInterface(new Bridge(), "AndroidTTS");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }
        });

        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);

        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 1);
        }
    }

    public class Bridge {

        @JavascriptInterface
        public void speak(final String id, final String text, final String lang,
                          final float rate, final float pitch) {
            runOnUiThread(() -> {
                if (!ttsReady || tts == null) {
                    fail(id);
                    return;
                }
                Locale loc;
                if (lang != null && lang.startsWith("zh")) {
                    loc = Locale.SIMPLIFIED_CHINESE;
                    if (tts.isLanguageAvailable(loc) < 0) loc = Locale.CHINESE;
                    if (tts.isLanguageAvailable(loc) < 0) loc = Locale.getDefault();
                } else {
                    loc = Locale.US;
                    if (tts.isLanguageAvailable(loc) < 0) loc = Locale.UK;
                    if (tts.isLanguageAvailable(loc) < 0) loc = Locale.ENGLISH;
                }
                if (tts.isLanguageAvailable(loc) < 0) {
                    fail(id);
                    return;
                }
                tts.setLanguage(loc);
                tts.setSpeechRate(rate <= 0f ? 0.9f : rate);
                tts.setPitch(pitch <= 0f ? 1f : pitch);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String uid) { }
                    @Override public void onDone(String uid) { done(uid); }
                    @Override public void onError(String uid) { done(uid); }
                });
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id);
            });
        }

        @JavascriptInterface
        public boolean isReady() {
            return ttsReady;
        }

        @JavascriptInterface
        public void stop() {
            runOnUiThread(() -> { if (tts != null) tts.stop(); });
        }
    }

    private void fail(final String id) {
        runOnUiThread(() -> {
            try { web.evaluateJavascript("window.__ttsFail && window.__ttsFail()", null); }
            catch (Exception ignored) { }
        });
        done(id);
    }

    private void done(final String id) {
        runOnUiThread(() -> {
            String js = "window.__nttsDone && window.__nttsDone('" + id + "')";
            try { web.evaluateJavascript(js, null); } catch (Exception ignored) { }
        });
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
