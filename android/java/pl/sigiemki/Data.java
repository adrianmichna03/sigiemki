package pl.sigiemki;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Kopia wydarzeń w telefonie dla widgetu i przypomnień oraz jej odświeżanie, gdy aplikacja jest zamknięta. */
final class Data {
    private static final String[] FIELDS = {"d", "dk", "h", "e", "t", "w", "k", "p", "z", "r", "ch", "a"};

    private Data() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("sigiemki", Context.MODE_PRIVATE);
    }

    /** Zapisuje to, co przekazała strona po każdej zmianie w kalendarzu. */
    static boolean save(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            prefs(c).edit().putString("key", o.getString("apiKey")).putString("project", o.getString("projectId"))
                    .putString("token", o.getString("refreshToken")).putString("events", o.getJSONArray("events").toString())
                    .putLong("at", System.currentTimeMillis()).apply();
            return true;
        } catch (JSONException e) {
            return false; // zostaje poprzednia kopia
        }
    }

    static void clear(Context c) {
        prefs(c).edit().clear().apply();
    }

    static boolean loggedIn(Context c) {
        return prefs(c).contains("token");
    }

    static List<Plan.Event> events(Context c) {
        List<Plan.Event> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("events", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                Plan.Event e = o == null ? null : Plan.event(o.optString("id"), o.optString("d"), o.optString("dk"),
                        o.optString("h"), o.optString("e"), o.optString("t"), o.optString("w"), o.optString("k"),
                        o.optString("p"), people(o.optJSONArray("z")), o.optInt("r", 60), o.optLong("ch", 0), o.optBoolean("a"));
                if (e != null) out.add(e);
            }
        } catch (JSONException e) {
            return new ArrayList<>();
        }
        return out;
    }

    private static String people(JSONArray a) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; a != null && i < a.length(); i++) s.append(i == 0 ? "" : ", ").append(a.optString(i));
        return s.toString();
    }

    /** Pobiera wydarzenia prosto z bazy. Przy błędzie zostaje stara kopia. Nie wołać z głównego wątku. */
    static boolean refresh(Context c, long olderThanMs) {
        SharedPreferences p = prefs(c);
        String key = p.getString("key", null), token = p.getString("token", null), project = p.getString("project", null);
        long started = System.currentTimeMillis();
        if (key == null || token == null || project == null || started - p.getLong("at", 0) < olderThanMs) return false;
        try {
            JSONObject auth = new JSONObject(post("https://securetoken.googleapis.com/v1/token?key=" + enc(key),
                    "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + enc(token), null));
            JSONObject since = new JSONObject().put("stringValue", LocalDate.now().minusWeeks(6).toString());
            JSONObject filter = new JSONObject().put("field", new JSONObject().put("fieldPath", "d"))
                    .put("op", "GREATER_THAN_OR_EQUAL").put("value", since);
            JSONObject query = new JSONObject().put("from", new JSONArray().put(new JSONObject().put("collectionId", "wydarzenia")))
                    .put("where", new JSONObject().put("fieldFilter", filter)).put("limit", 1000);
            JSONArray rows = new JSONArray(post("https://firestore.googleapis.com/v1/projects/" + enc(project)
                    + "/databases/(default)/documents:runQuery", "application/json",
                    new JSONObject().put("structuredQuery", query).toString(), auth.getString("id_token")));
            JSONArray out = new JSONArray();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject doc = rows.getJSONObject(i).optJSONObject("document");
                if (doc == null) continue;
                String name = doc.getString("name");
                JSONObject in = doc.getJSONObject("fields"), e = new JSONObject().put("id", name.substring(name.lastIndexOf('/') + 1));
                for (String f : FIELDS) if (in.has(f)) e.put(f, value(in.getJSONObject(f)));
                out.put(e);
            }
            // W tym czasie aplikacja mogła zapisać nowszą kopię albo ktoś mógł się wylogować.
            if (p.getLong("at", 0) > started || !p.contains("token")) return false;
            p.edit().putString("events", out.toString()).putString("token", auth.optString("refresh_token", token))
                    .putLong("at", System.currentTimeMillis()).apply();
            return true;
        } catch (IOException | JSONException | RuntimeException e) {
            return false; // brak internetu albo nieznana odpowiedź
        }
    }

    /** Wartość z odpowiedzi Firestore ({"stringValue": "…"}) jako zwykła wartość. */
    private static Object value(JSONObject v) throws JSONException {
        if (v.has("stringValue")) return v.getString("stringValue");
        if (v.has("integerValue")) return Long.parseLong(v.getString("integerValue"));
        if (v.has("doubleValue")) return v.getDouble("doubleValue");
        if (v.has("booleanValue")) return v.getBoolean("booleanValue");
        JSONArray out = new JSONArray();
        JSONObject list = v.optJSONObject("arrayValue");
        JSONArray in = list == null ? null : list.optJSONArray("values");
        if (list == null) return "";
        for (int i = 0; in != null && i < in.length(); i++) out.put(value(in.getJSONObject(i)));
        return out;
    }

    private static String enc(String s) throws IOException {
        return URLEncoder.encode(s, "UTF-8");
    }

    private static String post(String url, String type, String body, String bearer) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(4000);
            h.setReadTimeout(4000);
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", type);
            if (bearer != null) h.setRequestProperty("Authorization", "Bearer " + bearer);
            h.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            try (InputStream in = h.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            h.disconnect();
        }
    }
}
