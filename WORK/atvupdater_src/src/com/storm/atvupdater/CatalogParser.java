package com.storm.atvupdater;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.text.Html;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

public class CatalogParser {
    public static final String BASE_URL = "https://androidtvbox.ru";
    public static final String UA_CHROME =
            "Mozilla/5.0 (Linux; Android 14; AM9 PRO) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36";
    public static final String UA_FALLBACK =
            "Mozilla/5.0 (X11; Linux aarch64; rv:128.0) Gecko/20100101 Firefox/128.0";

    private static final String TIER1_PREFIX =
            BASE_URL + "/wp-json/wp/v2/posts?per_page=100&_fields=id,slug,title,modified,categories,link,content&page=";
    private static final String TIER2_PREFIX =
            BASE_URL + "/?rest_route=/wp/v2/posts&per_page=100&_fields=id,slug,title,modified,categories,link,content&page=";
    private static final String TIER3_PREFIX =
            BASE_URL + "/wp-json/wp/v2/posts?per_page=25&_fields=id,slug,title,modified,categories,link,content&page=";
    private static final String TIER4_PREFIX =
            BASE_URL + "/wp-json/wp/v2/posts?per_page=100&_fields=id,slug,title,modified,categories,link&page=";

    private static final String CACHE_FILE = "catalog_cache.json";
    public static final String PREFS_NAME = "atvupdater_prefs";
    private static final String KEY_POST_TO_PKG = "map_post_to_pkg";
    private static final String KEY_PKG_TO_MOD = "map_pkg_to_mod";
    private static final String KEY_PKG_TO_VER = "map_pkg_to_ver";
    private static final String KEY_PKG_TO_URL = "map_pkg_to_url";

    private static final Pattern LINK_PATTERN = Pattern.compile(
            "<a[^>]+href=[\"']([^\"']+\\.apk[^\"']*)[\"'][^>]*>(.*?)</a>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern GPLAY_PATTERN = Pattern.compile(
            "play\\.google\\.com/store/apps/details\\?id=([a-zA-Z0-9_.]+)");
    private static final Pattern VER_PATTERN = Pattern.compile(
            "(?:^|[\\s\\-_])(?!v[78]a(?![a-z0-9]))v\\.?(\\d+(?:\\.\\d+){0,3}(?:[\\-_]build[\\-_]?\\d+)?)(?![0-9])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VER_FALLBACK_PATTERN = Pattern.compile(
            "(?:версия|ver\\.?)[\\s:]*(\\d+(?:\\.\\d+){0,3})(?![0-9])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern STRIP_V_PREFIX_PATTERN = Pattern.compile(
            "(?i)(?<![a-z0-9а-яё])(?<!arm64-)(?<!armeabi-)(?!v[78]a(?![a-z0-9]))v\\.?(?=\\d)");
    private static final Pattern TV_TOKEN_PATTERN = Pattern.compile(
            "(?:^|[\\s\\-_(\\[/.])(?:atv|_?tv)(?:[\\s\\-_.)\\]/]|$)");
    private static final Pattern NIGHTLY_TOKEN_PATTERN = Pattern.compile(
            "(?:^|[\\s\\-_(\\[.])nightly(?:[\\s\\-_.)\\]0-9]|$)");
    private static final Pattern PRE_BEFORE_VER_PATTERN = Pattern.compile(
            "(?:^|[\\s\\-_(\\[.])(rc\\d*|dev|test\\d*|beta\\d*|alpha\\d*)[\\s\\-_.)\\]]+(?:v\\.?\\d+|ver\\.?\\s*\\d+|\\d+\\.\\d+)");
    private static final Pattern VER_ANCHOR_PATTERN = Pattern.compile(
            "(?:(?:^|[\\s\\-_(\\[])v\\.?\\d+(?:\\.\\d+)*|(?:^|[\\s\\-_(\\[])\\d+\\.\\d+(?:\\.\\d+)*)");
    private static final Pattern PRE_AFTER_VER_PATTERN = Pattern.compile(
            "(?:^|[\\s\\-_(\\[.+])(rc|dev|test|beta|alpha)(?:[\\s\\-_.)\\]0-9]|$)");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("\\d+");
    private static final Pattern SIZE_PATTERN = Pattern.compile(
            "\\((\\d+(?:[.,]\\d+)?\\s*(?:Mb|MB|МБ|Kb|KB))\\)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_POST_LINK_PATTERN = Pattern.compile(
            "<h[123][^>]*class=[\"'][^\"']*entry-title[^\"']*[\"'][^>]*>\\s*<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern HTML_POST_ALT_PATTERN = Pattern.compile(
            "<a[^>]+href=[\"'](https?://androidtvbox\\.ru/[a-z0-9\\-]+/)[\"'][^>]*>([^<]{3,140})</a>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    public static final class HttpResult {
        public final int code;
        public final String body;
        public final int totalPages;

        public HttpResult(int code, String body, int totalPages) {
            this.code = code;
            this.body = body;
            this.totalPages = totalPages;
        }
    }

    public static Map<Integer, String> loadSeedMap(Context ctx) {
        Map<Integer, String> map = new HashMap<>();
        map.put(1680, "com.spocky.projengmenu");
        map.put(1930, "com.adguard.android");
        map.put(2367, "io.lift.app");
        map.put(307, "ru.yourok.torrserve");
        map.put(1307, "org.videolan.vlc");
        map.put(282, "net.gtvbox.videoplayer");
        map.put(667, "top.rootu.lampa");
        map.put(805, "ru.yourok.num");
        map.put(1548, "com.lonelycatgames.Xplore");
        map.put(427, "org.liskovsoft.androidtv.rukeyboard");
        map.put(2323, "com.tvvoicesearch.app");
        map.put(2550, "com.github.dimzon.owntv");
        try {
            int resId = ctx.getResources().getIdentifier("seed_map", "raw", ctx.getPackageName());
            if (resId != 0) {
                try (InputStream in = ctx.getResources().openRawResource(resId)) {
                    String raw = readAllText(in);
                    JSONObject obj = new JSONObject(raw);
                    Iterator<String> keys = obj.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        int pid = Integer.parseInt(k);
                        String pkg = obj.optString(k, "").trim();
                        if (!pkg.isEmpty()) map.put(pid, pkg);
                    }
                }
            }
        } catch (Exception ignored) { android.util.Log.d("StormCatalog", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            JSONObject obj = new JSONObject(sp.getString(KEY_POST_TO_PKG, "{}"));
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                int pid = Integer.parseInt(k);
                String pkg = obj.optString(k, "").trim();
                if (!pkg.isEmpty()) map.put(pid, pkg);
            }
        } catch (Exception ignored) { android.util.Log.d("StormCatalog", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return map;
    }

    private static final Object MAPPING_LOCK = new Object();

    public static void recordInstalledMapping(Context ctx, int postId, String pkg, String modified, String verLabel, String variantUrl) {
        if (pkg == null || pkg.isEmpty()) return;
        synchronized (MAPPING_LOCK) {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            try {
                JSONObject p2p = new JSONObject(sp.getString(KEY_POST_TO_PKG, "{}"));
                if (postId > 0) p2p.put(String.valueOf(postId), pkg);
                JSONObject p2m = new JSONObject(sp.getString(KEY_PKG_TO_MOD, "{}"));
                if (modified != null && !modified.isEmpty()) p2m.put(pkg, modified);
                JSONObject p2v = new JSONObject(sp.getString(KEY_PKG_TO_VER, "{}"));
                if (verLabel != null && !verLabel.isEmpty()) p2v.put(pkg, verLabel);
                JSONObject p2u = new JSONObject(sp.getString(KEY_PKG_TO_URL, "{}"));
                if (variantUrl != null && !variantUrl.isEmpty()) p2u.put(pkg, variantUrl);
                sp.edit()
                        .putString(KEY_POST_TO_PKG, p2p.toString())
                        .putString(KEY_PKG_TO_MOD, p2m.toString())
                        .putString(KEY_PKG_TO_VER, p2v.toString())
                        .putString(KEY_PKG_TO_URL, p2u.toString())
                        .apply();
            } catch (Exception ignored) { android.util.Log.d("StormCatalog", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
    }

    public static void recordInstalledMapping(Context ctx, int postId, String pkg, String modified, String verLabel) {
        recordInstalledMapping(ctx, postId, pkg, modified, verLabel, "");
    }

    private static boolean isStormManagedPackage(String pkg) {
        return "com.storm.atvupdater".equals(pkg)
                || "com.storm.tvkeyboard".equals(pkg);
    }

    /**
     * O(N) balanced JSON array extractor immune to prepended/appended <style>, <script>, or HTML/PHP output.
     */
    public static String extractJsonArray(String raw) throws Exception {
        if (raw == null) {
            throw new Exception("Empty server response");
        }
        int start = 0;
        int n = raw.length();
        if (n > 0 && raw.charAt(0) == '\uFEFF') {
            start = 1;
        }
        int emptyArrayStart = -1;
        for (int i = start; i < n; i++) {
            if (raw.charAt(i) != '[') continue;
            int j = i + 1;
            while (j < n && Character.isWhitespace(raw.charAt(j))) j++;
            if (j >= n) break;
            char next = raw.charAt(j);
            if (next == ']') {
                if (emptyArrayStart < 0) emptyArrayStart = i;
                continue;
            }
            if (next != '{') continue;

            int end = findBalancedEnd(raw, i, '[', ']');
            if (end > i) {
                return raw.substring(i, end + 1);
            }
        }
        if (emptyArrayStart >= 0) {
            int j = emptyArrayStart + 1;
            while (j < n && raw.charAt(j) != ']') j++;
            if (j < n) return "[]";
        }
        String preview = raw.substring(start, Math.min(n, start + 80))
                .replace('\n', ' ').replace('\r', ' ');
        throw new Exception("Server did not return JSON: " + preview);
    }

    public static String extractJsonObject(String raw) throws Exception {
        if (raw == null) throw new Exception("Empty server response");
        int n = raw.length();
        for (int i = 0; i < n; i++) {
            if (raw.charAt(i) != '{') continue;
            int j = i + 1;
            while (j < n && Character.isWhitespace(raw.charAt(j))) j++;
            if (j < n && raw.charAt(j) == '"') {
                int end = findBalancedEnd(raw, i, '{', '}');
                if (end > i) return raw.substring(i, end + 1);
            }
        }
        throw new Exception("JSON object not found in response");
    }

    private static int findBalancedEnd(String s, int openIdx, char openCh, char closeCh) {
        int n = s.length();
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = openIdx; i < n; i++) {
            char c = s.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == openCh) {
                depth++;
            } else if (c == closeCh) {
                depth--;
                if (depth == 0) return i;
                if (depth < 0) return -1;
            }
        }
        return -1;
    }

    private static String upgradeSiteHttp(String urlStr) {
        if (urlStr == null) return "";
        if (urlStr.regionMatches(true, 0, "http://androidtvbox.ru/", 0, 23)) {
            return "https://" + urlStr.substring(7);
        }
        return urlStr;
    }

    public static HttpResult httpGet(String urlStr, int connectMs, int readMs) throws IOException {
        String ua = UA_CHROME;
        String curr = upgradeSiteHttp(urlStr);
        for (int hop = 0; hop < 6; hop++) {
            URL u = new URL(curr);
            if (!"https".equalsIgnoreCase(u.getProtocol())) {
                throw new IOException("HTTPS required: " + curr);
            }
            HttpURLConnection conn = (HttpURLConnection) u.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setRequestProperty("Accept", "application/json, text/html, */*;q=0.8");
            conn.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setRequestProperty("User-Agent", ua);
            try {
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty()) {
                        throw new IOException("Empty redirect Location");
                    }
                    String next = upgradeSiteHttp(new URL(u, loc.trim().replace(" ", "%20")).toString());
                    if (!"https".equalsIgnoreCase(new URL(next).getProtocol())) {
                        throw new IOException("Blocked insecure redirect: " + next);
                    }
                    curr = next;
                    continue;
                }
                if ((code == 403 || code == 406) && ua.equals(UA_CHROME)) {
                    ua = UA_FALLBACK;
                    continue;
                }
                int totalPages = 1;
                String tpHdr = getHeaderIgnoreCase(conn, "X-WP-TotalPages");
                if (tpHdr != null) {
                    try {
                        totalPages = Math.max(1, Integer.parseInt(tpHdr.trim()));
                    } catch (NumberFormatException ignored) { android.util.Log.d("StormCatalog", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
                String body = "";
                InputStream stream = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
                if (stream != null) {
                    try (InputStream in = stream) {
                        body = readStreamAutoGunzip(in);
                    }
                }
                return new HttpResult(code, body, totalPages);
            } finally {
                conn.disconnect();
            }
        }
        throw new IOException("Too many redirects: " + urlStr);
    }

    private static String getHeaderIgnoreCase(HttpURLConnection conn, String target) {
        Map<String, List<String>> hdrs = conn.getHeaderFields();
        if (hdrs == null) return null;
        for (Map.Entry<String, List<String>> e : hdrs.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(target)
                    && e.getValue() != null && !e.getValue().isEmpty()) {
                return e.getValue().get(0);
            }
        }
        return null;
    }

    private static String readStreamAutoGunzip(InputStream in) throws IOException {
        PushbackInputStream pb = new PushbackInputStream(in, 2);
        byte[] sig = new byte[2];
        int n = pb.read(sig, 0, 2);
        if (n > 0) pb.unread(sig, 0, n);
        InputStream src = (n == 2 && (sig[0] & 0xFF) == 0x1F && (sig[1] & 0xFF) == 0x8B)
                ? new GZIPInputStream(pb)
                : pb;
        try (InputStream wrapped = src) {
            return readAllTextIo(wrapped);
        }
    }

    private static final int MAX_HTTP_TEXT_BYTES = 8 * 1024 * 1024;

    private static String readAllTextIo(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int total = 0;
        int r;
        while ((r = in.read(buf)) != -1) {
            total += r;
            if (total > MAX_HTTP_TEXT_BYTES) {
                throw new IOException("HTTP response exceeds 8 MiB safety limit");
            }
            bos.write(buf, 0, r);
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String readAllText(InputStream in) throws Exception {
        return readAllTextIo(in);
    }

    /**
     * 5-tier resilient catalog fetch with automatic WAF/rewrite/truncation/CDN bypasses.
     */
    public static String fetchAndCacheRawJson(Context ctx) throws Exception {
        StringBuilder errs = new StringBuilder();
        JSONArray resultArr = null;

        // Tier 1 & Tier 2: Full WP REST API (wp-json then ?rest_route=)
        String[] fullPrefixes = { TIER1_PREFIX, TIER2_PREFIX };
        for (int t = 0; t < fullPrefixes.length; t++) {
            try {
                resultArr = fetchWpPaged(fullPrefixes[t], 20, false);
                if (resultArr.length() > 0) break;
            } catch (Exception e) {
                errs.append("T").append(t + 1).append(": ").append(e.getMessage()).append("; ");
                resultArr = null;
            }
        }

        // Tier 3: Small chunks per_page=25
        if (resultArr == null) {
            try {
                resultArr = fetchWpPaged(TIER3_PREFIX, 30, true);
                if (resultArr.length() == 0) resultArr = null;
            } catch (Exception e) {
                errs.append("T3: ").append(e.getMessage()).append("; ");
                resultArr = null;
            }
        }

        // Tier 4: Lightweight metadata-only API merged with existing cache/bundled variants
        if (resultArr == null) {
            try {
                JSONArray metaOnly = fetchWpPaged(TIER4_PREFIX, 20, false);
                if (metaOnly.length() > 0) {
                    resultArr = mergeWithSeedOrCache(ctx, metaOnly);
                }
            } catch (Exception e) {
                errs.append("T4: ").append(e.getMessage()).append("; ");
            }
        }

        // Tier 5: Direct HTML page archive scrape merged with existing cache/bundled seed
        if (resultArr == null) {
            try {
                JSONArray scraped = scrapeArchivePages();
                if (scraped.length() > 0) {
                    resultArr = mergeWithSeedOrCache(ctx, scraped);
                }
            } catch (Exception e) {
                errs.append("T5: ").append(e.getMessage()).append("; ");
            }
        }

        if (resultArr == null || resultArr.length() == 0) {
            throw new Exception(errs.length() > 0 ? errs.toString() : ctx.getString(R.string.cat_site_unavailable));
        }

        String out = resultArr.toString();
        File cf = new File(ctx.getFilesDir(), CACHE_FILE);
        File tmp = new File(ctx.getFilesDir(), CACHE_FILE + ".tmp");
        synchronized (MAPPING_LOCK) {
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(out.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            if (!tmp.renameTo(cf)) {
                try (FileOutputStream fos = new FileOutputStream(cf)) {
                    fos.write(out.getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }
                tmp.delete();
            }
        }
        return out;
    }

    private static JSONArray fetchWpPaged(String urlPrefix, int maxPages, boolean allowEnd400) throws Exception {
        JSONArray merged = new JSONArray();
        int totalPages = 1;
        for (int page = 1; page <= totalPages && page <= maxPages; page++) {
            Exception lastErr = null;
            HttpResult okRes = null;
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    HttpResult res = httpGet(urlPrefix + page, 12000, 22000);
                    if (allowEnd400 && page > 1 && res.code == 400) {
                        return merged;
                    }
                    if (res.code != 200) {
                        throw new IOException("HTTP " + res.code + " p." + page);
                    }
                    extractJsonArray(res.body);
                    okRes = res;
                    lastErr = null;
                    break;
                } catch (Exception e) {
                    lastErr = e;
                    if (attempt < 2) {
                        try {
                            Thread.sleep(900);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Interrupted during catalog fetch", ie);
                        }
                    }
                }
            }
            if (lastErr != null) throw lastErr;
            totalPages = Math.max(totalPages, okRes.totalPages);
            JSONArray pageArr = new JSONArray(extractJsonArray(okRes.body));
            if (pageArr.length() == 0) break;
            for (int i = 0; i < pageArr.length(); i++) {
                merged.put(pageArr.get(i));
            }
        }
        return merged;
    }

    private static JSONArray scrapeArchivePages() throws Exception {
        JSONArray arr = new JSONArray();
        Set<String> seenLinks = new HashSet<>();
        for (int page = 1; page <= 12; page++) {
            String url = (page == 1) ? (BASE_URL + "/") : (BASE_URL + "/page/" + page + "/");
            HttpResult res = httpGet(url, 12000, 20000);
            if (res.code == 404) break;
            if (res.code != 200) {
                if (page == 1) throw new IOException("HTML HTTP " + res.code);
                break;
            }
            int added = 0;
            Matcher m = HTML_POST_LINK_PATTERN.matcher(res.body);
            while (m.find()) {
                added += addScrapedPost(arr, seenLinks, m.group(1), m.group(2));
            }
            if (added == 0) {
                Matcher m2 = HTML_POST_ALT_PATTERN.matcher(res.body);
                while (m2.find()) {
                    added += addScrapedPost(arr, seenLinks, m2.group(1), m2.group(2));
                }
            }
            if (added == 0) break;
        }
        return arr;
    }

    private static int addScrapedPost(JSONArray arr, Set<String> seenLinks, String link, String rawTitle) {
        if (link == null) return 0;
        if (link.contains("/category/") || link.contains("/tag/") || link.contains("/page/")
                || link.contains("/wp-") || link.endsWith("androidtvbox.ru/")) {
            return 0;
        }
        if (!seenLinks.add(link)) return 0;
        String cleanTitle = sanitizeText(Html.fromHtml(rawTitle, Html.FROM_HTML_MODE_LEGACY).toString());
        if (cleanTitle.length() < 2) return 0;
        String slug = link.replaceAll("^https?://[^/]+/", "").replaceAll("/$", "");
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", 0);
            obj.put("_syntheticId", true);
            obj.put("slug", slug);
            obj.put("title", cleanTitle);
            obj.put("modified", "");
            obj.put("link", link);
            obj.put("categories", new JSONArray());
            obj.put("variants", new JSONArray());
            arr.put(obj);
            return 1;
        } catch (Exception e) {
            return 0;
        }
    }

    private static JSONArray mergeWithSeedOrCache(Context ctx, JSONArray liveMeta) throws Exception {
        String seedRaw = readBundledSeedJson(ctx);
        String cacheRaw = readCachedJson(ctx);
        Map<Integer, JSONObject> byId = new HashMap<>();
        Map<String, JSONObject> bySlug = new HashMap<>();
        List<JSONObject> baseList = new ArrayList<>();
        if (seedRaw != null) {
            JSONArray seedArr = new JSONArray(seedRaw);
            for (int i = 0; i < seedArr.length(); i++) {
                JSONObject o = seedArr.getJSONObject(i);
                int id = o.optInt("id", 0);
                String slug = o.optString("slug", "");
                if (id > 0) byId.put(id, o);
                if (!slug.isEmpty()) bySlug.put(slug, o);
                baseList.add(o);
            }
        }
        if (cacheRaw != null) {
            JSONArray cacheArr = new JSONArray(cacheRaw);
            for (int i = 0; i < cacheArr.length(); i++) {
                JSONObject o = cacheArr.getJSONObject(i);
                int id = o.optInt("id", 0);
                String slug = o.optString("slug", "");
                boolean hasData = hasContentOrVariants(o);
                if (id > 0 && (hasData || !byId.containsKey(id))) {
                    byId.put(id, o);
                }
                if (!slug.isEmpty() && (hasData || !bySlug.containsKey(slug))) {
                    bySlug.put(slug, o);
                }
                baseList.add(o);
            }
        }
        JSONArray out = new JSONArray();
        Set<String> addedSlugs = new HashSet<>();
        for (int i = 0; i < liveMeta.length(); i++) {
            JSONObject cur = liveMeta.getJSONObject(i);
            int id = cur.optInt("id", 0);
            boolean syntheticId = cur.optBoolean("_syntheticId", false);
            String slug = cur.optString("slug", "");
            JSONObject old = (!syntheticId && id > 0) ? byId.get(id) : null;
            if (old == null && !slug.isEmpty()) old = bySlug.get(slug);
            if (old != null) {
                if ((id <= 0 || syntheticId) && old.optInt("id", 0) > 0) {
                    cur.put("id", old.optInt("id", 0));
                }
                JSONArray curCats = cur.optJSONArray("categories");
                if (curCats == null || curCats.length() == 0) {
                    JSONArray oldCats = old.optJSONArray("categories");
                    if (oldCats != null && oldCats.length() > 0) {
                        cur.put("categories", oldCats);
                    }
                }
                if (!hasContentOrVariants(cur)) {
                    JSONArray oldVars = old.optJSONArray("variants");
                    if (oldVars != null && oldVars.length() > 0) {
                        cur.put("variants", oldVars);
                    }
                    if (old.has("content")) {
                        cur.put("content", old.get("content"));
                    }
                }
                if (cur.optString("hintPackage", "").isEmpty() && !old.optString("hintPackage", "").isEmpty()) {
                    cur.put("hintPackage", old.optString("hintPackage", ""));
                }
                if (cur.optString("modified", "").isEmpty() && !old.optString("modified", "").isEmpty()) {
                    cur.put("modified", old.optString("modified", ""));
                }
            }
            cur.remove("_syntheticId");
            if (!slug.isEmpty()) addedSlugs.add(slug);
            out.put(cur);
        }
        // Keep any remaining cached/bundled entries that didn't appear on scraped pages
        for (int i = baseList.size() - 1; i >= 0; i--) {
            JSONObject o = baseList.get(i);
            String slug = o.optString("slug", "");
            if (!slug.isEmpty() && !addedSlugs.contains(slug)) {
                JSONObject best = bySlug.get(slug);
                out.put(best != null ? best : o);
                addedSlugs.add(slug);
            }
        }
        return out;
    }

    private static boolean hasContentOrVariants(JSONObject obj) {
        JSONObject content = obj.optJSONObject("content");
        if (content != null && !content.optString("rendered", "").isEmpty()) {
            return true;
        }
        JSONArray vars = obj.optJSONArray("variants");
        return vars != null && vars.length() > 0;
    }

    /**
     * On-demand single-post fetch when an item currently has no APK links (e.g., metadata/HTML fallback or site update).
     */
    public static List<Model.ApkVariant> fetchVariantsForEntry(Model.AppEntry entry) throws Exception {
        if (entry.postId > 0) {
            String[] urls = {
                    BASE_URL + "/wp-json/wp/v2/posts/" + entry.postId + "?_fields=id,content,link,modified",
                    BASE_URL + "/?rest_route=/wp/v2/posts/" + entry.postId + "&_fields=id,content,link,modified"
            };
            for (String u : urls) {
                try {
                    HttpResult res = httpGet(u, 12000, 18000);
                    if (res.code == 200) {
                        JSONObject obj = new JSONObject(extractJsonObject(res.body));
                        JSONObject cObj = obj.optJSONObject("content");
                        if (cObj != null) {
                            List<Model.ApkVariant> vs = extractVariants(cObj.optString("rendered", ""), entry.slug);
                            if (!vs.isEmpty()) return vs;
                        }
                    }
                } catch (Exception ignored) { android.util.Log.d("StormCatalog", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
        }
        if (entry.postUrl != null && !entry.postUrl.isEmpty()) {
            HttpResult res = httpGet(entry.postUrl, 12000, 20000);
            if (res.code == 200) {
                return extractVariants(res.body, entry.slug);
            }
        }
        return new ArrayList<>();
    }

    public static String readCachedJson(Context ctx) {
        File cf = new File(ctx.getFilesDir(), CACHE_FILE);
        if (!cf.exists()) return null;
        try (FileInputStream fis = new FileInputStream(cf)) {
            String raw = readAllText(fis);
            return extractJsonArray(raw);
        } catch (Exception e) {
            return null;
        }
    }

    public static String readBundledSeedJson(Context ctx) {
        try {
            int resId = ctx.getResources().getIdentifier("catalog_seed", "raw", ctx.getPackageName());
            if (resId == 0) return null;
            try (InputStream in = ctx.getResources().openRawResource(resId)) {
                return extractJsonArray(readAllText(in));
            }
        } catch (Exception e) {
            return null;
        }
    }

    public static List<Model.AppEntry> parseCatalog(Context ctx, String rawJson) throws Exception {
        JSONArray arr = new JSONArray(extractJsonArray(rawJson));
        Map<Integer, String> seedMap = loadSeedMap(ctx);
        PackageManager pm = ctx.getPackageManager();
        List<PackageInfo> installedList = pm.getInstalledPackages(0);
        Map<String, PackageInfo> byPkg = new HashMap<>();
        Map<String, PackageInfo> byNameNorm = new HashMap<>();
        for (PackageInfo pi : installedList) {
            byPkg.put(pi.packageName, pi);
            if (pi.applicationInfo != null) {
                CharSequence lbl = pi.applicationInfo.loadLabel(pm);
                if (lbl != null) {
                    String norm = normalizeName(lbl.toString());
                    if (norm.length() >= 4 && !byNameNorm.containsKey(norm)) {
                        byNameNorm.put(norm, pi);
                    }
                }
            }
        }

        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONObject savedMod;
        JSONObject savedUrl;
        try {
            savedMod = new JSONObject(sp.getString(KEY_PKG_TO_MOD, "{}"));
        } catch (Exception e) {
            savedMod = new JSONObject();
        }
        try {
            savedUrl = new JSONObject(sp.getString(KEY_PKG_TO_URL, "{}"));
        } catch (Exception e) {
            savedUrl = new JSONObject();
        }

        Map<String, Model.AppEntry> uniqueMap = new LinkedHashMap<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            String contentHtml = "";
            JSONObject cObj = obj.optJSONObject("content");
            if (cObj != null) contentHtml = cObj.optString("rendered", "");

            Model.AppEntry entry = new Model.AppEntry();
            entry.postId = obj.optInt("id", 0);
            entry.slug = obj.optString("slug", "");

            List<Model.ApkVariant> variants;
            JSONArray varArr = obj.optJSONArray("variants");
            if (varArr != null && varArr.length() > 0) {
                variants = parsePreparsedVariants(varArr);
            } else {
                variants = extractVariants(contentHtml, entry.slug);
            }

            JSONObject tObj = obj.optJSONObject("title");
            String rawTitle = (tObj != null)
                    ? tObj.optString("rendered", entry.slug)
                    : obj.optString("title", entry.slug);
            entry.title = sanitizeText(Html.fromHtml(rawTitle, Html.FROM_HTML_MODE_LEGACY).toString());
            if (entry.title.isEmpty()) entry.title = entry.slug;

            entry.modified = obj.optString("modified", "");
            entry.postUrl = obj.optString("link", "");
            if (variants.isEmpty() && entry.postUrl.isEmpty() && contentHtml.isEmpty()) continue;

            JSONArray cats = obj.optJSONArray("categories");
            if (cats != null) {
                for (int c = 0; c < cats.length(); c++) entry.categories.add(cats.optInt(c));
            }
            entry.variants = variants;
            entry.bestVariant = variants.isEmpty() ? null : pickBestVariant(variants);

            String pkg = seedMap.get(entry.postId);
            if ((pkg == null || pkg.isEmpty()) && obj.has("hintPackage")) {
                pkg = obj.optString("hintPackage", "");
            }
            if ((pkg == null || pkg.isEmpty()) && !contentHtml.isEmpty()) {
                Matcher gm = GPLAY_PATTERN.matcher(contentHtml);
                if (gm.find()) pkg = gm.group(1);
            }
            entry.hintPackage = pkg != null ? pkg.trim() : "";

            PackageInfo match = (!entry.hintPackage.isEmpty()) ? byPkg.get(entry.hintPackage) : null;
            if (match == null) {
                String tNorm = normalizeName(entry.title.split(" - ")[0]);
                if (tNorm.length() >= 6) match = byNameNorm.get(tNorm);
            }
            if (match == null && !entry.slug.isEmpty()) {
                String slugNorm = normalizeName(entry.slug.replace('-', ' '));
                if (slugNorm.length() >= 6) match = byNameNorm.get(slugNorm);
            }

            if (match != null) {
                entry.isInstalled = true;
                entry.resolvedPackage = match.packageName;
                entry.installedVersionName = match.versionName != null ? match.versionName : "";
                entry.installedVersionCode = match.getLongVersionCode();
                if (match.applicationInfo != null) {
                    entry.isSystemApp = (match.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                }
                entry.isStormManaged = isStormManagedPackage(match.packageName);
                entry.installedDate = savedMod.optString(match.packageName, "");
                entry.installedVariantUrl = savedUrl.optString(match.packageName, "");
                entry.hasUpdate = checkHasUpdate(entry);
            }

            // Deduplicate unique apps by resolvedPackage > postId > slug
            String dedupKey = !entry.resolvedPackage.isEmpty()
                    ? ("pkg:" + entry.resolvedPackage)
                    : (entry.postId > 0 ? ("id:" + entry.postId) : ("slug:" + entry.slug));
            Model.AppEntry existing = uniqueMap.get(dedupKey);
            if (existing == null) {
                uniqueMap.put(dedupKey, entry);
            } else {
                mergeDuplicateEntries(existing, entry);
            }
        }
        return new ArrayList<>(uniqueMap.values());
    }

    private static void mergeDuplicateEntries(Model.AppEntry dst, Model.AppEntry src) {
        if (src.modified.compareTo(dst.modified) > 0) {
            if (!src.title.isEmpty()) dst.title = src.title;
            dst.modified = src.modified;
            if (!src.postUrl.isEmpty()) dst.postUrl = src.postUrl;
        }
        for (Integer c : src.categories) {
            if (!dst.categories.contains(c)) dst.categories.add(c);
        }
        Set<String> urls = new HashSet<>();
        for (Model.ApkVariant v : dst.variants) urls.add(v.url);
        for (Model.ApkVariant v : src.variants) {
            if (urls.add(v.url)) dst.variants.add(v);
        }
        if (!dst.variants.isEmpty()) {
            dst.bestVariant = pickBestVariant(dst.variants);
            dst.hasUpdate = checkHasUpdate(dst);
        }
    }

    private static List<Model.ApkVariant> parsePreparsedVariants(JSONArray varArr) {
        List<Model.ApkVariant> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < varArr.length(); i++) {
            JSONObject vo = varArr.optJSONObject(i);
            if (vo == null) continue;
            String url = vo.optString("url", "").trim();
            if (url.isEmpty() || !seen.add(url)) continue;
            Model.ApkVariant v = new Model.ApkVariant();
            v.url = url;
            int slash = url.lastIndexOf('/');
            String fileName = slash >= 0 ? url.substring(slash + 1) : url;
            String rawLabel = sanitizeText(vo.optString("label", ""));
            if (rawLabel.isEmpty()) {
                rawLabel = fileName;
            }
            v.label = stripVersionPrefix(rawLabel);
            v.version = trimTrailingDots(vo.optString("version", ""));
            v.sizeLabel = vo.optString("sizeLabel", "");
            v.isTv = vo.optBoolean("isTv", false);
            v.isArm64 = vo.optBoolean("isArm64", false);
            v.isArmV7 = vo.optBoolean("isArmV7", false);
            v.isPreRelease = vo.optBoolean("isPreRelease",
                    isPreReleaseText(rawLabel) || isPreReleaseText(fileName));
            v.score = vo.optInt("score", 0);
            list.add(v);
        }
        return list;
    }

    private static boolean isPreReleaseText(String raw) {
        if (raw == null || raw.isEmpty()) return false;
        String s = raw.toLowerCase(Locale.ROOT);
        if (NIGHTLY_TOKEN_PATTERN.matcher(s).find()) {
            return true;
        }
        if (PRE_BEFORE_VER_PATTERN.matcher(s).find()) {
            return true;
        }
        Matcher vm = VER_ANCHOR_PATTERN.matcher(s);
        while (vm.find()) {
            String after = s.substring(vm.end());
            if (PRE_AFTER_VER_PATTERN.matcher(after).find()) {
                return true;
            }
        }
        return false;
    }

    private static String extractUrlPath(String href, String fallbackFileName) {
        if (href == null || href.isEmpty()) return fallbackFileName;
        int schemeEnd = href.indexOf("://");
        int pathStart = schemeEnd >= 0 ? href.indexOf('/', schemeEnd + 3) : -1;
        return pathStart >= 0 ? href.substring(pathStart) : fallbackFileName;
    }

    private static String trimTrailingDots(String s) {
        if (s == null || s.isEmpty()) return "";
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '.') {
            end--;
        }
        return s.substring(0, end);
    }

    public static String stripVersionPrefix(String s) {
        if (s == null || s.isEmpty()) return "";
        return STRIP_V_PREFIX_PATTERN.matcher(s).replaceAll("").trim();
    }

    private static List<Model.ApkVariant> extractVariants(String html, String postSlug) {
        List<Model.ApkVariant> list = new ArrayList<>();
        if (html == null || html.isEmpty()) return list;
        String slugLower = postSlug != null ? postSlug.toLowerCase(Locale.ROOT) : "";
        Set<String> seenUrls = new HashSet<>();
        Matcher m = LINK_PATTERN.matcher(html);
        while (m.find()) {
            String href = m.group(1).trim();
            if (href.startsWith("//")) {
                href = "https:" + href;
            } else if (href.startsWith("/")) {
                href = BASE_URL + href;
            } else {
                href = upgradeSiteHttp(href);
            }
            if (!href.startsWith("https://") || !seenUrls.add(href)) continue;
            String rawText = sanitizeText(Html.fromHtml(m.group(2), Html.FROM_HTML_MODE_LEGACY).toString());
            Model.ApkVariant v = new Model.ApkVariant();
            v.url = href;
            int slash = href.lastIndexOf('/');
            String fileName = slash >= 0 ? href.substring(slash + 1) : href;
            String urlPath = extractUrlPath(href, fileName);
            String baseLabel = rawText.isEmpty() ? fileName : rawText;
            v.label = stripVersionPrefix(baseLabel);
            String labelLower = v.label.toLowerCase(Locale.ROOT);
            String fileLower = fileName.toLowerCase(Locale.ROOT);
            String hay = (v.label + " " + urlPath).toLowerCase(Locale.ROOT);
            v.isTv = hay.contains("для android tv")
                    || hay.contains("for android tv")
                    || hay.contains("android tv")
                    || hay.contains("androidtv")
                    || hay.contains("для тв")
                    || hay.contains("-tv")
                    || hay.contains("_tv")
                    || hay.contains("(tv)")
                    || TV_TOKEN_PATTERN.matcher(fileLower).find()
                    || TV_TOKEN_PATTERN.matcher(labelLower).find();
            v.isArm64 = hay.contains("arm64") || hay.contains("v8a") || hay.contains("64-bit");
            v.isArmV7 = hay.contains("armv7") || hay.contains("armeabi");
            v.isPreRelease = isPreReleaseText(rawText) || isPreReleaseText(fileName);

            // Prefer actual APK filename version so site link-text typos never cause phantom updates
            String ver = "";
            Matcher vmFile = VER_PATTERN.matcher(fileName);
            if (vmFile.find()) {
                ver = vmFile.group(1);
            } else {
                Matcher vmfFile = VER_FALLBACK_PATTERN.matcher(fileName);
                if (vmfFile.find()) {
                    ver = vmfFile.group(1);
                } else {
                    String verHay = rawText + " " + urlPath;
                    Matcher vm = VER_PATTERN.matcher(verHay);
                    if (vm.find()) {
                        ver = vm.group(1);
                    } else {
                        Matcher vmf = VER_FALLBACK_PATTERN.matcher(verHay);
                        ver = vmf.find() ? vmf.group(1) : "";
                    }
                }
            }
            v.version = trimTrailingDots(ver);

            Matcher sm = SIZE_PATTERN.matcher(v.label);
            v.sizeLabel = sm.find() ? sm.group(1) : "";

            int sc = 0;
            if (v.isTv) sc += 30;
            if (v.isArm64) sc += 20;
            if (hay.contains("universal")) sc += 10;
            if (v.isArmV7 && !v.isArm64) sc -= 15;
            if (hay.contains("для android ") && !v.isTv) sc -= 5;
            // Penalize third-party forks when the post slug is the upstream app (e.g. lampa vs lampas/bylampa)
            if (slugLower.contains("lampa") && !slugLower.contains("lampas") && !slugLower.contains("bylampa")) {
                if (fileLower.contains("lampas") || fileLower.contains("bylampa")
                        || hay.contains("lampas") || hay.contains("bylampa")) {
                    sc -= 5;
                }
            }
            v.score = sc;
            list.add(v);
        }
        return list;
    }

    public static Model.ApkVariant pickBestVariant(List<Model.ApkVariant> variants) {
        Model.ApkVariant best = variants.get(0);
        for (int i = 1; i < variants.size(); i++) {
            Model.ApkVariant cand = variants.get(i);
            if (cand.isPreRelease != best.isPreRelease) {
                if (!cand.isPreRelease) best = cand;
                continue;
            }
            String cv = cleanVer(cand.version);
            String bv = cleanVer(best.version);
            if (!cv.isEmpty() && !bv.isEmpty()) {
                int verCmp = compareVersions(cv, bv);
                if (verCmp != 0) {
                    if (verCmp > 0) best = cand;
                    continue;
                }
            } else if (!cv.isEmpty() && bv.isEmpty()) {
                best = cand;
                continue;
            } else if (cv.isEmpty() && !bv.isEmpty()) {
                continue;
            }
            if (cand.score > best.score) {
                best = cand;
            }
        }
        return best;
    }

    public static boolean checkHasUpdate(Model.AppEntry entry) {
        if (!entry.isInstalled || entry.isStormManaged || entry.bestVariant == null) return false;
        if (!entry.installedVariantUrl.isEmpty() && entry.installedVariantUrl.equals(entry.bestVariant.url)) {
            return false;
        }
        String remoteVer = cleanVer(entry.bestVariant.version);
        String localVer = cleanVer(entry.installedVersionName);
        if (!remoteVer.isEmpty() && !localVer.isEmpty()) {
            return compareVersions(remoteVer, localVer) > 0;
        }
        if (!entry.installedDate.isEmpty() && !entry.modified.isEmpty()) {
            return entry.modified.compareTo(entry.installedDate) > 0;
        }
        return false;
    }

    public static String cleanVer(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("v.")) s = s.substring(2);
        else if (s.startsWith("v")) s = s.substring(1);
        s = s.replaceAll("[\\-_\\s]+(?:beta|alpha|rc|nightly|dev|mod|build|release).*$", "");
        int idx = s.indexOf('-');
        if (idx > 0) s = s.substring(0, idx);
        int sp = s.indexOf(' ');
        if (sp > 0) s = s.substring(0, sp);
        return trimTrailingDots(s);
    }

    public static int compareVersions(String a, String b) {
        List<Integer> pa = extractInts(a);
        List<Integer> pb = extractInts(b);
        int n = Math.max(pa.size(), pb.size());
        for (int i = 0; i < n; i++) {
            int va = i < pa.size() ? pa.get(i) : 0;
            int vb = i < pb.size() ? pb.get(i) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static List<Integer> extractInts(String s) {
        List<Integer> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        Matcher m = DIGITS_PATTERN.matcher(s);
        while (m.find()) {
            out.add(safeInt(m.group()));
        }
        return out;
    }

    private static int safeInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String normalizeName(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9а-яё]+", "");
    }

    private static String sanitizeText(String s) {
        return s.replace('\u2014', '-')
                .replace('\u2013', '-')
                .replace('\u2015', '-')
                .replace('\u2012', '-')
                .replace('\u00a0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }
}
