package tr.ioniq.player;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;
import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;

@UnstableApi
public class CarAudioService extends MediaLibraryService {

    private MediaLibrarySession session;
    private ExoPlayer player;
    private SharedPreferences prefs;

    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (p,k) -> {
        if (session != null && ChannelStore.KEY.equals(k)) {
            session.notifyChildrenChanged("all", channels("all").size(), null);
            session.notifyChildrenChanged("favorites", channels("favorites").size(), null);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        player = new ExoPlayer.Builder(this).build();

        player.setTrackSelectionParameters(
            player.getTrackSelectionParameters()
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                .build()
        );

        player.setAudioAttributes(
            new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(), true
        );

        player.setHandleAudioBecomingNoisy(true);

        PendingIntent activity = PendingIntent.getActivity(
            this, 0,
            new Intent(this, MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE |
            PendingIntent.FLAG_UPDATE_CURRENT
        );

        session = new MediaLibrarySession.Builder(
            this, player, new Library()
        ).setSessionActivity(activity).build();

        prefs = getSharedPreferences(ChannelStore.PREFS, 0);
        prefs.registerOnSharedPreferenceChangeListener(changes);

        android.util.Log.i("IONIQ_AUTO", "Medya servisi baslatildi");
    }

    @Override
    public MediaLibrarySession onGetSession(MediaSession.ControllerInfo c) {

        String pkg = c.getPackageName();

        android.util.Log.i("IONIQ_AUTO", "Baglanti: " + pkg);

        if ("android.media.session.MediaController".equals(pkg)
                || "android.media.browse.MediaBrowserService".equals(pkg)
                || "com.google.android.projection.gearhead".equals(pkg)
                || getPackageName().equals(pkg)
                || c.isTrusted()) {

            android.util.Log.i("IONIQ_AUTO", "Baglanti kabul edildi: " + pkg);
            return session;
        }

        android.util.Log.w("IONIQ_AUTO", "Baglanti reddedildi: " + pkg);
        return null;
    }

    private List<ChannelStore.Channel> channels(String folder) {

        List<ChannelStore.Channel> list =
            new ArrayList<>(ChannelStore.read(this));

        if ("favorites".equals(folder)) {
            list.removeIf(c -> !c.favorite);
        }

        return list;
    }

    private MediaItem folder(String id, String title) {

        return new MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                new MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            ).build();
    }

    private MediaItem item(ChannelStore.Channel c, boolean playable) {

        MediaItem.Builder b = new MediaItem.Builder()
            .setMediaId(c.id)
            .setMediaMetadata(
                new MediaMetadata.Builder()
                    .setTitle(c.name)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .build()
            );

        if (playable) {
            b.setUri(c.url);

            if (c.hls) {
                b.setMimeType(MimeTypes.APPLICATION_M3U8);
            }
        }

        return b.build();
    }

    private class Library implements MediaLibrarySession.Callback {

        @Override
        public ListenableFuture<LibraryResult<MediaItem>> onGetLibraryRoot(
            MediaLibrarySession s,
            MediaSession.ControllerInfo c,
            LibraryParams p
        ) {

            android.util.Log.i("IONIQ_AUTO", "Ana menu istendi");

            return Futures.immediateFuture(
                LibraryResult.ofItem(folder("root", "IONIQ Ses"), p)
            );
        }

        @Override
        public ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> onGetChildren(
            MediaLibrarySession s,
            MediaSession.ControllerInfo c,
            String parent,
            int page,
            int pageSize,
            LibraryParams p
        ) {

            android.util.Log.i("IONIQ_AUTO", "Liste istendi: " + parent);

            List<MediaItem> out = new ArrayList<>();

            if ("root".equals(parent)) {

                out.add(folder("favorites", "Favoriler"));
                out.add(folder("all", "Tüm kanallar"));

            } else if ("all".equals(parent) || "favorites".equals(parent)) {

                for (ChannelStore.Channel ch : channels(parent)) {
                    out.add(item(ch, false));
                }
            }

            long offset =
                (long) Math.max(0, page) * Math.max(1, pageSize);

            int from = (int) Math.min(out.size(), offset);

            int to = (int) Math.min(
                out.size(),
                offset + Math.max(1, pageSize)
            );

            android.util.Log.i("IONIQ_AUTO", "Liste gonderildi: " + (to - from));

            return Futures.immediateFuture(
                LibraryResult.ofItemList(out.subList(from, to), p)
            );
        }

        @Override
        public ListenableFuture<LibraryResult<MediaItem>> onGetItem(
            MediaLibrarySession s,
            MediaSession.ControllerInfo c,
            String id
        ) {

            if ("root".equals(id)) {
                return Futures.immediateFuture(
                    LibraryResult.ofItem(folder(id, "IONIQ Ses"), null)
                );
            }

            if ("all".equals(id) || "favorites".equals(id)) {

                return Futures.immediateFuture(
                    LibraryResult.ofItem(
                        folder(
                            id,
                            "all".equals(id) ? "Tüm kanallar" : "Favoriler"
                        ), null
                    )
                );
            }

            for (ChannelStore.Channel ch : channels("all")) {

                if (ch.id.equals(id)) {
                    return Futures.immediateFuture(
                        LibraryResult.ofItem(item(ch, false), null)
                    );
                }
            }

            return Futures.immediateFuture(
                LibraryResult.ofError(
                    androidx.media3.session.SessionError.ERROR_BAD_VALUE
                )
            );
        }

        @Override
        public ListenableFuture<List<MediaItem>> onAddMediaItems(
            MediaSession s,
            MediaSession.ControllerInfo c,
            List<MediaItem> requested
        ) {

            List<MediaItem> out = new ArrayList<>();

            for (MediaItem r : requested) {
                for (ChannelStore.Channel ch : channels("all")) {

                    if (ch.id.equals(r.mediaId)) {
                        out.add(item(ch, true));
                    }
                }
            }

            return Futures.immediateFuture(out);
        }

        @Override
        public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onSetMediaItems(
            MediaSession s,
            MediaSession.ControllerInfo c,
            List<MediaItem> requested,
            int startIndex,
            long startPositionMs
        ) {

            List<MediaItem> queue = new ArrayList<>();
            int index = -1;

            if (!requested.isEmpty()) {

                String wanted = requested.get(
                    Math.max(
                        0,
                        Math.min(startIndex, requested.size() - 1)
                    )
                ).mediaId;

                for (ChannelStore.Channel ch : channels("all")) {

                    if (ch.id.equals(wanted)) {
                        index = queue.size();
                    }

                    queue.add(item(ch, true));
                }
            }

            if (index < 0) {
                return Futures.immediateFailedFuture(
                    new IllegalArgumentException("Kanal bulunamadı")
                );
            }

            return Futures.immediateFuture(
                new MediaSession.MediaItemsWithStartPosition(
                    queue, index, startPositionMs
                )
            );
        }
    }

    @Override
    public void onDestroy() {

        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(changes);
        }

        if (session != null) {
            session.release();
            session = null;
        }

        if (player != null) {
            player.release();
            player = null;
        }

        super.onDestroy();
    }
}
