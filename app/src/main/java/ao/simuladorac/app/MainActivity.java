package ao.simuladorac.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MainActivity extends Activity {
    private static final String BK_DIR = "SimuladorAC";
    private static final String BK_NAME = "mis-autos-simulador-ac.json";
    private static final String HOST = "appassets.androidplatform.net";
    private static final int REQ_EXPORT = 11;
    private static final int REQ_IMPORT = 12;
    private static final int REQ_LOC = 7;
    private static final String START = "https://appassets.androidplatform.net/assets/www/index.html";
    private PlateOcr plate;
    private volatile float baro = -1.0f;
    private final SensorEventListener baroL = new SensorEventListener() { // from class: ao.simuladorac.app.MainActivity.3
        @Override // android.hardware.SensorEventListener
        public void onAccuracyChanged(Sensor sensor, int i) {
        }

        @Override // android.hardware.SensorEventListener
        public void onSensorChanged(SensorEvent sensorEvent) {
            if (sensorEvent.values.length > 0) {
                MainActivity.this.baro = sensorEvent.values[0];
            }
        }
    };
    private GeolocationPermissions.Callback geoCallback;
    private String geoOrigin;
    private String pendingExport;
    private SensorManager sm;
    private WebView web;
    private static final byte[] KA = {-75, 33, -64, 21, 29, -74, 17, 83, -30, 103, 100, -56, 89, -36, -124, 111};
    private static final byte[] KB = {-104, -26, 117, 2, 38, -126, -68, 107, 30, -68, -30, 96, 89, -41, -22, -8};
    private static final byte[] VA = {102, 100, -127, 34, -118, -27, 105, 106, 44, -30, -125, -22, -118, -87, -2, -103};
    private static final byte[] VB = {70, 65, -87, -50, 79, -64, -22, -127, -101, 31, -29, 52, 3, 81, -82, -104};

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        getWindow().addFlags(128);
        WebView webView = new WebView(this);
        this.web = webView;
        webView.setBackgroundColor(-1446416);
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackgroundColor(-1446416);
        frameLayout.addView(this.web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(frameLayout);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setStatusBarColor(0);
            getWindow().setNavigationBarColor(0);
            WindowInsetsController insetsController = getWindow().getInsetsController();
            if (insetsController != null) {
                insetsController.setSystemBarsAppearance(24, 24);
            }
            frameLayout.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { // from class: ao.simuladorac.app.MainActivity$$ExternalSyntheticLambda1
                @Override // android.view.View.OnApplyWindowInsetsListener
                public final WindowInsets onApplyWindowInsets(View view, WindowInsets windowInsets) {
                    return MainActivity.lambda$onCreate$0(view, windowInsets);
                }
            });
            frameLayout.requestApplyInsets();
        }
        WebSettings settings = this.web.getSettings();
        WebView.setWebContentsDebuggingEnabled(false);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setGeolocationEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        this.web.addJavascriptInterface(new Clip(), "AndroidClip");
        this.web.addJavascriptInterface(new FileBridge(), "AndroidFile");
        this.web.addJavascriptInterface(new Baro(), "AndroidBaro");
        this.plate = new PlateOcr(this, this.web);
        this.web.addJavascriptInterface(this.plate, "AndroidPlate");
        this.web.setWebViewClient(new WebViewClient() { // from class: ao.simuladorac.app.MainActivity.1
            @Override // android.webkit.WebViewClient
            public WebResourceResponse shouldInterceptRequest(WebView webView2, WebResourceRequest webResourceRequest) {
                return MainActivity.this.loadAsset(webResourceRequest.getUrl());
            }

            @Override // android.webkit.WebViewClient
            public boolean shouldOverrideUrlLoading(WebView webView2, WebResourceRequest webResourceRequest) {
                Uri url = webResourceRequest.getUrl();
                if (MainActivity.HOST.equals(url.getHost())) {
                    return false;
                }
                try {
                    MainActivity.this.startActivity(new Intent("android.intent.action.VIEW", url));
                    return true;
                } catch (Exception unused) {
                    return true;
                }
            }
        });
        this.web.setWebChromeClient(new WebChromeClient() { // from class: ao.simuladorac.app.MainActivity.2
            @Override // android.webkit.WebChromeClient
            public void onGeolocationPermissionsShowPrompt(String str, GeolocationPermissions.Callback callback) {
                if (MainActivity.this.hasLocation()) {
                    callback.invoke(str, true, false);
                    return;
                }
                MainActivity.this.geoCallback = callback;
                MainActivity.this.geoOrigin = str;
                MainActivity.this.requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION"}, MainActivity.REQ_LOC);
            }
        });
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, new OnBackInvokedCallback() { // from class: ao.simuladorac.app.MainActivity$$ExternalSyntheticLambda2
                @Override // android.window.OnBackInvokedCallback
                public final void onBackInvoked() {
                    MainActivity.this.goBackOrFinish();
                }
            });
        }
        if (bundle != null) {
            this.web.restoreState(bundle);
        } else {
            this.web.loadUrl(START);
        }
    }

    static /* synthetic */ WindowInsets lambda$onCreate$0(View view, WindowInsets windowInsets) {
        Insets insets = windowInsets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
        view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
        return WindowInsets.CONSUMED;
    }

    private InputStream openSealed(String str) throws Exception {
        byte[] bArr = new byte[16];
        byte[] bArr2 = new byte[16];
        for (int i = 0; i < 16; i++) {
            bArr[i] = (byte) (KA[i] ^ KB[i]);
            bArr2[i] = (byte) (VA[i] ^ VB[i]);
        }
        Cipher cipher = Cipher.getInstance("AES/CTR/NoPadding");
        cipher.init(2, new SecretKeySpec(bArr, "AES"), new IvParameterSpec(bArr2));
        return new CipherInputStream(getAssets().open(str), cipher);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public WebResourceResponse loadAsset(Uri uri) {
        String path;
        InputStream openSealed;
        if (!HOST.equals(uri.getHost()) || (path = uri.getPath()) == null || !path.startsWith("/assets/")) {
            return null;
        }
        String substring = path.substring(8);
        try {
            try {
                openSealed = getAssets().open(substring);
            } catch (Exception unused) {
                openSealed = openSealed(substring + ".x");
            }
            return new WebResourceResponse(mime(substring), (mime(substring).startsWith("text") || mime(substring).endsWith("javascript")) ? "utf-8" : null, openSealed);
        } catch (Exception unused2) {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null);
        }
    }

    private static String mime(String str) {
        return str.endsWith(".html") ? "text/html" : str.endsWith(".js") ? "application/javascript" : str.endsWith(".css") ? "text/css" : str.endsWith(".woff2") ? "font/woff2" : str.endsWith(".png") ? "image/png" : str.endsWith(".json") ? "application/json" : "application/octet-stream";
    }

    /* JADX INFO: Access modifiers changed from: private */
    class Clip {
        private Clip() {
        }

        @JavascriptInterface
        public void copy(final String str) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: ao.simuladorac.app.MainActivity$Clip$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Clip.this.lambda$copy$0(str);
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$copy$0(String str) {
            ClipboardManager clipboardManager = (ClipboardManager) MainActivity.this.getSystemService("clipboard");
            if (clipboardManager != null) {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("AC Diagnostic 3D", str));
            }
            if (Build.VERSION.SDK_INT < 33) {
                Toast.makeText(MainActivity.this, "Copiado", 0).show();
            }
        }

        @JavascriptInterface
        public String paste() {
            CharSequence coerceToText;
            try {
                ClipboardManager clipboardManager = (ClipboardManager) MainActivity.this.getSystemService("clipboard");
                if (clipboardManager == null || !clipboardManager.hasPrimaryClip() || clipboardManager.getPrimaryClip().getItemCount() == 0 || (coerceToText = clipboardManager.getPrimaryClip().getItemAt(0).coerceToText(MainActivity.this)) == null) {
                    return "";
                }
                return coerceToText.toString();
            } catch (Exception unused) {
                return "";
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    class FileBridge {
        private FileBridge() {
        }

        @JavascriptInterface
        public String autoBackup(String str) {
            return MainActivity.this.writeDownload(str) == null ? "" : "Download/SimuladorAC";
        }

        @JavascriptInterface
        public void exportFile(final String str, final String str2) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: ao.simuladorac.app.MainActivity$FileBridge$$ExternalSyntheticLambda4
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.FileBridge.this.lambda$exportFile$0(str2, str);
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$exportFile$0(String str, String str2) {
            MainActivity.this.pendingExport = str;
            Intent intent = new Intent("android.intent.action.CREATE_DOCUMENT");
            intent.addCategory("android.intent.category.OPENABLE");
            intent.setType("application/json");
            intent.putExtra("android.intent.extra.TITLE", str2);
            try {
                MainActivity.this.startActivityForResult(intent, MainActivity.REQ_EXPORT);
            } catch (Exception unused) {
                MainActivity.this.js("export", false, "Este teléfono no tiene selector de archivos.");
            }
        }

        @JavascriptInterface
        public void openFile() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: ao.simuladorac.app.MainActivity$FileBridge$$ExternalSyntheticLambda3
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.FileBridge.this.lambda$openFile$1();
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$openFile$1() {
            Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
            intent.addCategory("android.intent.category.OPENABLE");
            intent.setType("*/*");
            try {
                MainActivity.this.startActivityForResult(intent, MainActivity.REQ_IMPORT);
            } catch (Exception unused) {
                MainActivity.this.js("import", false, "Este teléfono no tiene selector de archivos.");
            }
        }

        @JavascriptInterface
        public void share(String str, final String str2) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: ao.simuladorac.app.MainActivity$FileBridge$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.FileBridge.this.lambda$share$2(str2);
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$share$2(String str) {
            Intent intent = new Intent("android.intent.action.SEND");
            Uri writeDownload = MainActivity.this.writeDownload(str);
            if (writeDownload != null) {
                intent.setType("application/json");
                intent.putExtra("android.intent.extra.STREAM", writeDownload);
                intent.addFlags(1);
            } else {
                intent.setType("text/plain");
                intent.putExtra("android.intent.extra.TEXT", str);
            }
            intent.putExtra("android.intent.extra.SUBJECT", "Mis autos – AC Diagnostic 3D");
            try {
                MainActivity.this.startActivity(Intent.createChooser(intent, "Enviar copia de mis autos"));
            } catch (Exception unused) {
                MainActivity.this.js("export", false, "No hay ninguna app para enviar el archivo.");
            }
        }

        @JavascriptInterface
        public void shareApp(final String str) {
            new Thread(new Runnable() { // from class: ao.simuladorac.app.MainActivity$FileBridge$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.FileBridge.this.lambda$shareApp$4(str);
                }
            }).start();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$shareApp$4(final String str) {
            final Uri copyApk = MainActivity.this.copyApk();
            MainActivity.this.runOnUiThread(new Runnable() { // from class: ao.simuladorac.app.MainActivity$FileBridge$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.FileBridge.this.lambda$shareApp$3(copyApk, str);
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$shareApp$3(Uri uri, String str) {
            Intent intent = new Intent("android.intent.action.SEND");
            if (uri != null) {
                intent.setType("application/vnd.android.package-archive");
                intent.putExtra("android.intent.extra.STREAM", uri);
                intent.addFlags(1);
            } else {
                intent.setType("text/plain");
            }
            intent.putExtra("android.intent.extra.TEXT", str);
            intent.putExtra("android.intent.extra.SUBJECT", "AC Diagnostic 3D");
            try {
                MainActivity.this.startActivity(Intent.createChooser(intent, "Compartir AC Diagnostic 3D"));
            } catch (Exception unused) {
                MainActivity.this.js("export", false, "No hay ninguna app para compartir.");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Uri writeDownload(String str) {
        if (Build.VERSION.SDK_INT < 29) {
            return null;
        }
        SharedPreferences sharedPreferences = getSharedPreferences("backup", 0);
        byte[] bytes = str.getBytes(StandardCharsets.UTF_8);
        String string = sharedPreferences.getString("uri", null);
        if (string != null) {
            Uri parse = Uri.parse(string);
            if (writeTo(parse, bytes)) {
                return parse;
            }
        }
        try {
            ContentValues contentValues = new ContentValues();
            contentValues.put("_display_name", BK_NAME);
            contentValues.put("mime_type", "application/json");
            contentValues.put("relative_path", Environment.DIRECTORY_DOWNLOADS + "/SimuladorAC");
            Uri insert = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues);
            if (insert != null && writeTo(insert, bytes)) {
                sharedPreferences.edit().putString("uri", insert.toString()).apply();
                return insert;
            }
        } catch (Exception unused) {
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Uri copyApk() {
        if (Build.VERSION.SDK_INT < 29) {
            return null;
        }
        try {
            SharedPreferences sharedPreferences = getSharedPreferences("backup", 0);
            String string = sharedPreferences.getString("apkuri", null);
            if (string != null) {
                try {
                    getContentResolver().delete(Uri.parse(string), null, null);
                } catch (Exception unused) {
                }
            }
            ContentValues contentValues = new ContentValues();
            contentValues.put("_display_name", "SimuladorAC.apk");
            contentValues.put("mime_type", "application/vnd.android.package-archive");
            contentValues.put("relative_path", Environment.DIRECTORY_DOWNLOADS + "/SimuladorAC");
            Uri insert = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues);
            if (insert == null) {
                return null;
            }
            FileInputStream fileInputStream = new FileInputStream(getApplicationInfo().sourceDir);
            try {
                OutputStream openOutputStream = getContentResolver().openOutputStream(insert, "wt");
                if (openOutputStream == null) {
                    if (openOutputStream != null) {
                        openOutputStream.close();
                    }
                    fileInputStream.close();
                    return null;
                }
                try {
                    byte[] bArr = new byte[65536];
                    while (true) {
                        int read = fileInputStream.read(bArr);
                        if (read <= 0) {
                            break;
                        }
                        openOutputStream.write(bArr, 0, read);
                    }
                    if (openOutputStream != null) {
                        openOutputStream.close();
                    }
                    fileInputStream.close();
                    sharedPreferences.edit().putString("apkuri", insert.toString()).apply();
                    return insert;
                } finally {
                }
            } finally {
            }
        } catch (Exception unused2) {
            return null;
        }
    }

    private boolean writeTo(Uri uri, byte[] bArr) {
        try {
            OutputStream openOutputStream = getContentResolver().openOutputStream(uri, "wt");
            if (openOutputStream == null) {
                if (openOutputStream != null) {
                    openOutputStream.close();
                }
                return false;
            }
            try {
                openOutputStream.write(bArr);
                if (openOutputStream != null) {
                    openOutputStream.close();
                }
                return true;
            } finally {
            }
        } catch (Exception unused) {
            return false;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void js(final String str, final boolean z, String str2) {
        if (str2 == null) {
            str2 = "";
        }
        final String replace = JSONObject.quote(str2).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        this.web.post(new Runnable() { // from class: ao.simuladorac.app.MainActivity$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$js$1(str, z, replace);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$js$1(String str, boolean z, String str2) {
        this.web.evaluateJavascript("window.__acFile&&window.__acFile('" + str + "'," + z + "," + str2 + ")", null);
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        String str;
        super.onActivityResult(i, i2, intent);
        if (i == PlateOcr.REQ) {
            if (this.plate != null) {
                this.plate.onResult(i2, intent);
            }
            return;
        }
        Uri data = (i2 != -1 || intent == null) ? null : intent.getData();
        if (i == REQ_EXPORT) {
            String str2 = this.pendingExport;
            this.pendingExport = null;
            if (data == null || str2 == null) {
                js("export", false, "No se exportó (cancelado).");
                return;
            }
            boolean writeTo = writeTo(data, str2.getBytes(StandardCharsets.UTF_8));
            String lastPathSegment = data.getLastPathSegment();
            if (writeTo) {
                str = "";
                if (lastPathSegment != null) {
                    str = Uri.decode(lastPathSegment).replaceFirst("^.*:", "");
                }
            } else {
                str = "No pude escribir el archivo.";
            }
            js("export", writeTo, str);
            return;
        }
        if (i != REQ_IMPORT || data == null) {
            return;
        }
        try {
            InputStream openInputStream = getContentResolver().openInputStream(data);
            try {
                if (openInputStream == null) {
                    throw new Exception();
                }
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bArr = new byte[8192];
                do {
                    int read = openInputStream.read(bArr);
                    if (read <= 0) {
                        js("import", true, byteArrayOutputStream.toString("UTF-8"));
                        if (openInputStream != null) {
                            openInputStream.close();
                            return;
                        }
                        return;
                    }
                    byteArrayOutputStream.write(bArr, 0, read);
                } while (byteArrayOutputStream.size() <= 2000000);
                throw new Exception();
            } finally {
            }
        } catch (Exception unused) {
            js("import", false, "No pude leer ese archivo.");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean hasLocation() {
        return checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") == 0;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void goBackOrFinish() {
        WebView webView = this.web;
        if (webView == null) {
            finish();
        } else {
            webView.evaluateJavascript("(window.__appBack&&window.__appBack())?'1':'0'", new ValueCallback() { // from class: ao.simuladorac.app.MainActivity$$ExternalSyntheticLambda3
                @Override // android.webkit.ValueCallback
                public final void onReceiveValue(Object obj) {
                    MainActivity.this.lambda$goBackOrFinish$2((String) obj);
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$goBackOrFinish$2(String str) {
        if (str == null || !str.contains("1")) {
            if (this.web.canGoBack()) {
                this.web.goBack();
            } else {
                finish();
            }
        }
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        goBackOrFinish();
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (i != REQ_LOC || this.geoCallback == null) {
            return;
        }
        boolean z = false;
        for (int i2 : iArr) {
            if (i2 == 0) {
                z = true;
            }
        }
        this.geoCallback.invoke(this.geoOrigin, z, false);
        this.geoCallback = null;
    }

    @Override // android.app.Activity
    protected void onSaveInstanceState(Bundle bundle) {
        super.onSaveInstanceState(bundle);
        this.web.saveState(bundle);
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        this.web.onPause();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.web.onResume();
    }

    class Baro {
        Baro() {
        }

        @JavascriptInterface
        public boolean has() {
            if (MainActivity.this.sm == null) {
                MainActivity mainActivity = MainActivity.this;
                mainActivity.sm = (SensorManager) mainActivity.getSystemService("sensor");
            }
            return (MainActivity.this.sm == null || MainActivity.this.sm.getDefaultSensor(6) == null) ? false : true;
        }

        @JavascriptInterface
        public float hPa() {
            if (!has()) {
                return -1.0f;
            }
            if (MainActivity.this.baro < 0.0f) {
                MainActivity.this.sm.registerListener(MainActivity.this.baroL, MainActivity.this.sm.getDefaultSensor(6), 3);
                MainActivity.this.web.postDelayed(new Runnable() { // from class: ao.simuladorac.app.MainActivity$Baro$$ExternalSyntheticLambda0
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.Baro.this.lambda$hPa$0();
                    }
                }, 4000L);
            }
            return MainActivity.this.baro;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$hPa$0() {
            try {
                MainActivity.this.sm.unregisterListener(MainActivity.this.baroL);
            } catch (Exception unused) {
            }
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        try {
            SensorManager sensorManager = this.sm;
            if (sensorManager != null) {
                sensorManager.unregisterListener(this.baroL);
            }
        } catch (Exception unused) {
        }
        WebView webView = this.web;
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
