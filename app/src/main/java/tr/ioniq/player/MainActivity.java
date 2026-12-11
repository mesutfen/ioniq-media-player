package tr.ioniq.player;

import android.app.Activity;
import android.app.AlertDialog;
import java.util.List;
import java.util.Collections;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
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
        title.setText("IONIQ Media Player v0.2");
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
        LinearLayout actions = new LinearLayout(this);
        Button save = new Button(this); save.setText("Kanal ekle");
        save.setOnClickListener(v -> saveChannel());
        actions.addView(save, new LinearLayout.LayoutParams(0,-2,1));
        Button list = new Button(this); list.setText("Kanallar");
        list.setOnClickListener(v -> showChannels(false));
        actions.addView(list, new LinearLayout.LayoutParams(0,-2,1));
        header.addView(actions);
        LinearLayout extra = new LinearLayout(this);
        Button importList = new Button(this); importList.setText("M3U aktar");
        importList.setOnClickListener(v -> importM3u());
        extra.addView(importList, new LinearLayout.LayoutParams(0,-2,1));
        Button fav = new Button(this); fav.setText("Favoriler");
        fav.setOnClickListener(v -> showChannels(true));
        extra.addView(fav,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(extra);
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
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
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
    private void saveChannel() {
        String address=url.getText().toString().trim();
        if(!ChannelStore.valid(address)) { status.setText("Geçerli HTTPS adresi girin."); return; }
        EditText name=new EditText(this); name.setSingleLine(true); name.setHint("Kanal adı");
        new AlertDialog.Builder(this).setTitle("Kanal ekle").setView(name).setNegativeButton("Vazgeç",null)
            .setPositiveButton("Kaydet",(d,w)->{
                String n=name.getText().toString().trim(); if(n.isEmpty()) n="Yeni kanal";
                int count=ChannelStore.merge(this,Collections.singletonList(new ChannelStore.Channel(n,address,forceHls.isChecked()||ChannelStore.hls(address),true)));
                status.setText(count==1?"Kanal favorilere eklendi.":"Kanal zaten var veya liste dolu.");
            }).show();
    }
    private void showChannels(boolean onlyFav) {
        List<ChannelStore.Channel> list=ChannelStore.read(this);
        if(onlyFav) list.removeIf(c->!c.favorite);
        if(list.isEmpty()) { Toast.makeText(this,"Liste boş.",Toast.LENGTH_SHORT).show(); return; }
        String[] labels=new String[list.size()];
        for(int i=0;i<list.size();i++) labels[i]=(list.get(i).favorite?"★ ":"")+list.get(i).name;
        new AlertDialog.Builder(this).setTitle(onlyFav?"Favoriler":"Tüm kanallar").setItems(labels,(d,i)->{
            ChannelStore.Channel selected=list.get(i);
            String[] options={"Telefonda oynat",selected.favorite?"Favoriden çıkar":"Favoriye ekle","Sil"};
            new AlertDialog.Builder(this).setTitle(selected.name).setItems(options,(d2,j)->{
                if(j==0) { url.setText(selected.url); forceHls.setChecked(selected.hls); openStream(); }
                else {
                    List<ChannelStore.Channel> all=ChannelStore.read(this);
                    if(j==1) for(ChannelStore.Channel c:all) { if(c.id.equals(selected.id)) c.favorite=!c.favorite; }
                    if(j==2) all.removeIf(c->c.id.equals(selected.id));
                    ChannelStore.save(this,all); showChannels(onlyFav);
                }
            }).show();
        }).setNegativeButton("Kapat",null).show();
    }
    private void importM3u() {
        EditText address=new EditText(this); address.setSingleLine(true); address.setHint("https://.../liste.m3u");
        new AlertDialog.Builder(this).setTitle("HTTPS M3U kanal listesi").setView(address).setNegativeButton("Vazgeç",null)
            .setPositiveButton("Aktar",(d,w)->{
                String a=address.getText().toString().trim();
                if(!ChannelStore.valid(a)) { status.setText("Geçerli HTTPS liste adresi girin."); return; }
                status.setText("Kanal listesi alınıyor…");
                new Thread(()->{
                    HttpsURLConnection conn=null;
                    try {
                        conn=(HttpsURLConnection)new URL(a).openConnection();
                        conn.setConnectTimeout(10000); conn.setReadTimeout(15000); conn.setInstanceFollowRedirects(false);
                        if(conn.getResponseCode()!=200) throw new java.io.IOException("HTTP "+conn.getResponseCode());
                        ByteArrayOutputStream b=new ByteArrayOutputStream();
                        try(InputStream in=conn.getInputStream()) {
                            byte[] buf=new byte[8192]; int n;
                            while((n=in.read(buf))!=-1) { if(b.size()+n>2*1024*1024) throw new java.io.IOException("Liste 2 MB sınırını aşıyor."); b.write(buf,0,n); }
                        }
                        List<ChannelStore.Channel> parsed=ChannelStore.parse(new String(b.toByteArray(),StandardCharsets.UTF_8));
                        runOnUiThread(()->{ if(!isFinishing()&&!isDestroyed()) { int count=ChannelStore.merge(this,parsed); status.setText(count+" kanal eklendi (yalnızca HTTPS)."); }});
                    } catch(Exception e) { runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()) status.setText("Liste aktarılamadı. Adresi ve M3U biçimini kontrol edin.");}); }
                    finally { if(conn!=null) conn.disconnect(); }
                }).start();
            }).show();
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
