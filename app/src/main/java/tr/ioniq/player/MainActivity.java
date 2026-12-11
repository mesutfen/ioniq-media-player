package tr.ioniq.player;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.net.Uri;
import android.content.pm.ActivityInfo;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.util.Locale;

public class MainActivity extends Activity {
    private ExoPlayer player;
    private PlayerView video;
    private LinearLayout header;
    private EditText url;
    private TextView status;
    private Button fullscreen;
    private CheckBox forceHls;
    private boolean expanded = false;

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 20, 30));
        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(16), dp(12), dp(16), dp(8));
        TextView title = new TextView(this);
        title.setText("IONIQ Media Player");
        title.setTextSize(24);
        title.setTextColor(Color.WHITE);
        header.addView(title);
        TextView info = new TextView(this);
        info.setText("Yetkili HTTPS video veya IPTV yayın adresi girin.");
        header.addView(info);
        url = new EditText(this);
        url.setSingleLine(true);
        url.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        url.setHint("https://.../yayin.m3u8");
        header.addView(url);
        forceHls = new CheckBox(this);
        forceHls.setText("HLS yayını (adres .m3u8 ile bitmiyorsa)");
        header.addView(forceHls);
        Button play = new Button(this);
        play.setText("Yayını aç");
        play.setOnClickListener(v -> openStream());
        header.addView(play);
        status = new TextView(this);
        status.setText("Hazır");
        header.addView(status);
        root.addView(header);
        video = new PlayerView(this);
        root.addView(video, new LinearLayout.LayoutParams(-1, 0, 1));
        fullscreen = new Button(this);
        fullscreen.setText("Tam ekran");
        fullscreen.setOnClickListener(v -> setExpanded(!expanded));
        root.addView(fullscreen);
        setContentView(root);
        player = new ExoPlayer.Builder(this).build();
        video.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_BUFFERING) status.setText("Yayın yükleniyor…");
                else if (state == Player.STATE_READY) status.setText("Yayın hazır");
                else if (state == Player.STATE_ENDED) status.setText("Yayın sona erdi");
            }
            @Override public void onPlayerError(PlaybackException error) {
                status.setText("Yayın açılamadı: " + error.getErrorCodeName());
                Toast.makeText(MainActivity.this, "Yayın açılamadı. Adresi kontrol edin.", Toast.LENGTH_LONG).show();
            }
        });
    }
    private void openStream() {
        String value = url.getText().toString().trim();
        Uri uri = Uri.parse(value);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            status.setText("Geçerli bir HTTPS yayın adresi girin.");
            return;
        }
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(url.getWindowToken(), 0);
        MediaItem.Builder item = new MediaItem.Builder().setUri(uri);
        String path = uri.getPath();
        if (forceHls.isChecked() || (path != null && path.toLowerCase(Locale.ROOT).endsWith(".m3u8"))) item.setMimeType(MimeTypes.APPLICATION_M3U8);
        player.setMediaItem(item.build());
        player.prepare();
        player.play();
    }
    private void setExpanded(boolean on) {
        expanded = on;
        header.setVisibility(on ? View.GONE : View.VISIBLE);
        fullscreen.setText(on ? "Tam ekrandan çık" : "Tam ekran");
        setRequestedOrientation(on ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                if (on) { c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); }
                else c.show(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(on ? 5894 : 0);
        }
    }
    @Override protected void onPause() { if (player != null) player.pause(); super.onPause(); }
    @Override protected void onDestroy() { if (player != null) { video.setPlayer(null); player.release(); } super.onDestroy(); }
    @Override public void onBackPressed() { if (expanded) setExpanded(false); else super.onBackPressed(); }
}
