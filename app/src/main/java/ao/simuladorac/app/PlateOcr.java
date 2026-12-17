package ao.simuladorac.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Rect;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.core.content.FileProvider;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

/**
 * Lee la placa del aire: abre la cámara (o la galería), pasa la foto por el lector de
 * texto de Google (ML Kit, modelo latino incluido: español, inglés, portugués, sin internet)
 * y devuelve a la página cada línea leída con su posición.
 * La página la recibe en window.__onPlate(ok, datos).
 */
public class PlateOcr {
    public static final int REQ = 21;
    private final Activity act;
    private final WebView web;
    private Uri photo;

    public PlateOcr(Activity act, WebView web) {
        this.act = act;
        this.web = web;
    }

    @JavascriptInterface
    public boolean has() {
        return true;
    }

    @JavascriptInterface
    public void scan() {
        act.runOnUiThread(() -> {
            try {
                File dir = new File(act.getCacheDir(), "placa");
                dir.mkdirs();
                File f = new File(dir, "placa.jpg");
                if (f.exists()) f.delete();
                photo = FileProvider.getUriForFile(act, act.getPackageName() + ".fotos", f);
                Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                cam.putExtra(MediaStore.EXTRA_OUTPUT, photo);
                cam.setClipData(ClipData.newRawUri("placa", photo));
                cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                Intent gal = new Intent(Intent.ACTION_GET_CONTENT);
                gal.setType("image/*");
                gal.addCategory(Intent.CATEGORY_OPENABLE);
                Intent chooser = Intent.createChooser(gal, "Foto de la placa");
                chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
                act.startActivityForResult(chooser, REQ);
            } catch (Exception e) {
                send(false, "No pude abrir la cámara.");
            }
        });
    }

    /** Llamado desde MainActivity.onActivityResult. */
    public void onResult(int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK) {
            send(false, "cancel");
            return;
        }
        Uri uri = (data != null && data.getData() != null) ? data.getData() : photo;
        if (uri == null) {
            send(false, "No llegó la foto.");
            return;
        }
        try {
            InputImage img = InputImage.fromFilePath(act, uri);
            TextRecognizer rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            rec.process(img)
                .addOnSuccessListener(text -> {
                    try {
                        JSONArray lines = new JSONArray();
                        for (Text.TextBlock b : text.getTextBlocks()) {
                            for (Text.Line l : b.getLines()) {
                                Rect r = l.getBoundingBox();
                                JSONObject o = new JSONObject();
                                o.put("t", l.getText());
                                if (r != null) {
                                    o.put("x", r.left);
                                    o.put("y", r.top);
                                    o.put("w", r.width());
                                    o.put("h", r.height());
                                }
                                lines.put(o);
                            }
                        }
                        JSONObject out = new JSONObject();
                        out.put("lines", lines);
                        out.put("w", img.getWidth());
                        out.put("h", img.getHeight());
                        send(true, out.toString());
                    } catch (Exception e) {
                        send(false, "No pude leer el texto.");
                    }
                    rec.close();
                })
                .addOnFailureListener(e -> {
                    send(false, "No pude leer el texto de la foto. La primera vez el lector de Google se descarga solo: conecta internet un momento y vuelve a probar.");
                    rec.close();
                });
        } catch (Exception e) {
            send(false, "No pude abrir la foto.");
        }
    }

    private void send(boolean ok, String s) {
        final String q = JSONObject.quote(s == null ? "" : s).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        web.post(() -> web.evaluateJavascript("window.__onPlate&&window.__onPlate(" + ok + "," + q + ")", null));
    }
}
