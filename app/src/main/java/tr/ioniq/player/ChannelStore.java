package tr.ioniq.player;

import android.content.Context;
import android.net.Uri;
import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class ChannelStore {
    static final String PREFS = "channels";
    static final String KEY = "items";
    static final int LIMIT = 500;
    static class Channel {
        final String id, name, url;
        final boolean hls;
        boolean favorite;
        Channel(String name, String url, boolean hls, boolean favorite) {
            this.id = UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)).toString();
            this.name = name; this.url = url; this.hls = hls; this.favorite = favorite;
        }
    }
    static boolean valid(String url) {
        try { Uri u = Uri.parse(url); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null; }
        catch (Exception e) { return false; }
    }
    static boolean hls(String url) {
        String p = Uri.parse(url).getPath(); return p != null && p.toLowerCase(Locale.ROOT).endsWith(".m3u8");
    }
    static List<Channel> read(Context c) {
        ArrayList<Channel> out = new ArrayList<>();
        String raw = c.getSharedPreferences(PREFS,0).getString(KEY,null);
        if (raw == null) {
            out.add(new Channel("Test yayını (ses)", "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8", true, true));
            return out;
        }
        try {
            JSONArray a = new JSONArray(raw);
            for (int i=0;i<a.length();i++) {
                JSONObject o=a.getJSONObject(i); String u=o.getString("url");
                if (valid(u)) out.add(new Channel(o.getString("name"),u,o.optBoolean("hls"),o.optBoolean("favorite")));
            }
        } catch (JSONException ignored) {}
        return out;
    }
    static void save(Context c,List<Channel> list) {
        JSONArray a=new JSONArray();
        for(Channel ch:list) try {
            a.put(new JSONObject().put("name",ch.name).put("url",ch.url).put("hls",ch.hls).put("favorite",ch.favorite));
        } catch(JSONException ignored) {}
        c.getSharedPreferences(PREFS,0).edit().putString(KEY,a.toString()).apply();
    }
    static int merge(Context c,List<Channel> incoming) {
        List<Channel> list=read(c); Set<String> ids=new HashSet<>();
        for(Channel ch:list) ids.add(ch.id);
        int n=0;
        for(Channel ch:incoming) if(list.size()<LIMIT && ids.add(ch.id)) { list.add(ch); n++; }
        save(c,list); return n;
    }
    static List<Channel> parse(String text) {
        ArrayList<Channel> out=new ArrayList<>(); String name=null;
        for(String raw:text.split("\\r?\\n")) {
            String line=raw.trim();
            if(line.startsWith("#EXT-X-")) throw new IllegalArgumentException("Bu bir HLS yayını; Yayını aç ile oynatın.");
            if(line.startsWith("#EXTINF:")) { int i=line.lastIndexOf(','); name=i>=0?line.substring(i+1).trim():null; }
            else if(!line.isEmpty() && !line.startsWith("#")) {
                if(valid(line)) out.add(new Channel(name==null||name.isEmpty()?"Kanal "+(out.size()+1):name,line,hls(line),false));
                name=null; if(out.size()>=LIMIT) break;
            }
        }
        return out;
    }
}
