package com.storm.atvupdater;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Native Android port of Flowseal/tg-ws-proxy (MIT, v1.12.0 protocol):
 * Local MTProto obfuscated2 proxy (127.0.0.1:1443) tunneling Telegram traffic over
 * Telegram WebSocket gateway (149.154.167.220:443 /apiws), with automatic Cloudflare
 * WebSocket proxy fallback and direct TCP fallback.
 */
public final class StormTgWsProxy {
    public static final String TAG = "StormTgWsProxy";
    public static final String LISTEN_HOST = "127.0.0.1";
    public static final int LISTEN_PORT = 1443;
    private static final String LEGACY_SECRET_SHA256 = "0e9e2643a91d4d2b6d5bb6df3fb04d0efdef591a0abbe743509e6784dc173b27";

    private static final String PREFS_NAME = "storm_tg_proxy";
    private static final String KEY_ENABLED = "tg_proxy_enabled";
    private static final String KEY_SECRET = "tg_proxy_secret";

    private static final int HANDSHAKE_LEN = 64;
    private static final int SKIP_LEN = 8;
    private static final int PREKEY_LEN = 32;
    private static final int IV_LEN = 16;
    private static final int PROTO_TAG_POS = 56;
    private static final int DC_IDX_POS = 60;

    private static final int PROTO_ABRIDGED = 0xEFEFEFEF;
    private static final int PROTO_INTERMEDIATE = 0xEEEEEEEE;
    private static final int PROTO_SECURE = 0xDDDDDDDD;

    private static final int CONNECT_TIMEOUT_MS = 8_000;
    private static final int HANDSHAKE_TIMEOUT_MS = 10_000;
    private static final int IDLE_TIMEOUT_MS = 300_000;
    private static final int MAX_WORKERS = 64;
    private static final int SOCK_BUF_SIZE = 256 * 1024;
    private static final int MAX_WS_FRAME_LEN = 16 * 1024 * 1024;
    private static final int MAX_SPLIT_PKT_LEN = 256 * 1024;
    private static final long CF_COOLDOWN_MS = 30_000L;
    private static final String WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private static final byte[] ZERO_64 = new byte[64];
    private static final SecureRandom RNG = new SecureRandom();

    // Primary DC WebSocket gateway redirects (exact 7da316dd / TgWsProxy 1.12.0 config)
    private static final Map<Integer, String> DC_WS_IPS = new HashMap<>();
    private static final Map<Integer, String> DC_DEFAULT_IPS = new HashMap<>();
    private static final List<String> CFPROXY_DOMAINS;

    private static final String[] CFPROXY_ENC = {
            "virkgj.com", "vmmzovy.com", "mkuosckvso.com", "zaewayzmplad.com",
            "twdmbzcm.com", "awzwsldi.com", "clngqrflngqin.com", "tjacxbqtj.com",
            "bxaxtxmrw.com", "dmohrsgmohcrwb.com", "vwbmtmoi.com", "khgrre.com",
            "ulihssf.com", "tmhqsdqmfpmk.com", "xwuwoqbm.com", "orgcnunpj.com",
            "zhkuldz.com", "zypoljnslxa.com", "efabnxaowuzs.com", "zaftuzsftqdq.com"
    };

    static {
        DC_WS_IPS.put(2, "149.154.167.220");
        DC_WS_IPS.put(4, "149.154.167.220");

        DC_DEFAULT_IPS.put(1, "149.154.175.50");
        DC_DEFAULT_IPS.put(2, "149.154.167.51");
        DC_DEFAULT_IPS.put(3, "149.154.175.100");
        DC_DEFAULT_IPS.put(4, "149.154.167.91");
        DC_DEFAULT_IPS.put(5, "149.154.171.5");
        DC_DEFAULT_IPS.put(203, "91.105.192.100");

        List<String> decoded = new ArrayList<>(CFPROXY_ENC.length);
        for (String enc : CFPROXY_ENC) {
            decoded.add(decodeCfDomain(enc));
        }
        CFPROXY_DOMAINS = Collections.unmodifiableList(decoded);
    }

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static final AtomicInteger ACTIVE_CONNS = new AtomicInteger(0);
    private static final AtomicLong TOTAL_CONNS = new AtomicLong(0);
    private static final AtomicLong WS_CONNS = new AtomicLong(0);
    private static final AtomicLong CF_CONNS = new AtomicLong(0);
    private static final AtomicLong TCP_CONNS = new AtomicLong(0);
    private static volatile String LAST_ROUTE = "idle";
    private static volatile String LAST_ERROR = "";

    private static final ConcurrentHashMap<String, Long> CF_COOLDOWN = new ConcurrentHashMap<>();
    private static final Set<Socket> ACTIVE_SOCKETS = Collections.newSetFromMap(new ConcurrentHashMap<Socket, Boolean>());
    private static final Object LOCK = new Object();
    private static ServerSocket serverSocket;
    private static Thread acceptThread;
    private static ExecutorService workerPool;
    private static volatile byte[] activeSecret = null;

    private StormTgWsProxy() {
    }

    /** Exact Flowseal/tg-ws-proxy _dd() decoder for Cloudflare proxy domains. */
    static String decodeCfDomain(String enc) {
        if (enc == null || !enc.endsWith(".com")) return enc != null ? enc : "";
        String p = enc.substring(0, enc.length() - 4);
        int n = 0;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) n++;
        }
        StringBuilder sb = new StringBuilder(p.length() + 6);
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c >= 'a' && c <= 'z') {
                int v = ((c - 'a' - n) % 26 + 26) % 26;
                sb.append((char) ('a' + v));
            } else if (c >= 'A' && c <= 'Z') {
                int v = ((c - 'A' - n) % 26 + 26) % 26;
                sb.append((char) ('A' + v));
            } else {
                sb.append(c);
            }
        }
        sb.append(".co.uk");
        return sb.toString();
    }

    public static boolean isEnabled(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply();
    }

    private static boolean isLegacySecret(String hexLower) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(hexLower.getBytes(StandardCharsets.US_ASCII));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : dig) sb.append(String.format(Locale.US, "%02x", b & 0xFF));
            return LEGACY_SECRET_SHA256.equals(sb.toString());
        } catch (Throwable err) {
            return false;
        }
    }

    public static synchronized String getSecretHex(Context ctx) {
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String s = sp.getString(KEY_SECRET, null);
        if (s != null && s.length() == 32 && s.matches("[0-9a-fA-F]{32}")) {
            String lower = s.toLowerCase(Locale.US);
            if (!isLegacySecret(lower)) {
                return lower;
            }
        }
        byte[] raw = new byte[16];
        RNG.nextBytes(raw);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : raw) {
            sb.append(String.format(Locale.US, "%02x", b & 0xFF));
        }
        String generated = sb.toString();
        sp.edit().putString(KEY_SECRET, generated).apply();
        return generated;
    }

    public static String getTgProxyUri(Context ctx) {
        return "tg://proxy?server=" + LISTEN_HOST
                + "&port=" + LISTEN_PORT
                + "&secret=dd" + getSecretHex(ctx);
    }

    public static boolean isRunning() {
        return RUNNING.get();
    }

    public static int getActiveConnections() {
        return Math.max(0, ACTIVE_CONNS.get());
    }

    public static long getTotalConnections() {
        return TOTAL_CONNS.get();
    }

    public static String getLastRoute() {
        return LAST_ROUTE;
    }

    public static String getLastError() {
        return LAST_ERROR;
    }

    public static boolean start(Context ctx) {
        synchronized (LOCK) {
            if (RUNNING.get()) return true;
            String hex = getSecretHex(ctx);
            activeSecret = hexToBytes(hex);
            CF_COOLDOWN.clear();
            LAST_ERROR = "";
            try {
                ServerSocket ss = new ServerSocket();
                ss.setReuseAddress(true);
                ss.bind(new InetSocketAddress(InetAddress.getByName(LISTEN_HOST), LISTEN_PORT), 64);
                serverSocket = ss;
                ThreadFactory tf = r -> {
                    Thread t = new Thread(r, "StormTgWsWorker");
                    t.setDaemon(true);
                    return t;
                };
                workerPool = new ThreadPoolExecutor(
                        2, MAX_WORKERS, 60L, TimeUnit.SECONDS,
                        new SynchronousQueue<>(), tf, new ThreadPoolExecutor.AbortPolicy());
                RUNNING.set(true);
                acceptThread = new Thread(StormTgWsProxy::acceptLoop, "StormTgWsAccept");
                acceptThread.setDaemon(true);
                acceptThread.start();
                Log.i(TAG, "Listening on " + LISTEN_HOST + ":" + LISTEN_PORT);
                return true;
            } catch (Throwable err) {
                LAST_ERROR = err.getClass().getSimpleName() + ": " + err.getMessage();
                Log.e(TAG, "Failed to bind " + LISTEN_HOST + ":" + LISTEN_PORT, err);
                stopLocked();
                return false;
            }
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            stopLocked();
        }
    }

    private static void stopLocked() {
        RUNNING.set(false);
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            serverSocket = null;
        }
        for (Socket s : new ArrayList<>(ACTIVE_SOCKETS)) {
            safeClose(s);
        }
        ACTIVE_SOCKETS.clear();
        if (workerPool != null) {
            try {
                workerPool.shutdownNow();
            } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            workerPool = null;
        }
        acceptThread = null;
    }

    private static void acceptLoop() {
        while (RUNNING.get()) {
            ServerSocket ss = serverSocket;
            if (ss == null || ss.isClosed()) break;
            try {
                final Socket client = ss.accept();
                configureSocket(client);
                ExecutorService pool = workerPool;
                if (pool != null && !pool.isShutdown()) {
                    try {
                        byte[] sec = activeSecret;
                        if (sec == null) {
                            safeClose(client);
                            continue;
                        }
                        ACTIVE_SOCKETS.add(client);
                        pool.execute(() -> handleClient(client, sec));
                    } catch (RejectedExecutionException rej) {
                        ACTIVE_SOCKETS.remove(client);
                        safeClose(client);
                    }
                } else {
                    safeClose(client);
                }
            } catch (IOException err) {
                if (!RUNNING.get()) break;
                LAST_ERROR = err.getMessage() != null ? err.getMessage() : "accept error";
                try {
                    Thread.sleep(300L);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
        }
    }

    private static void configureSocket(Socket s) {
        try {
            s.setTcpNoDelay(true);
            s.setReceiveBufferSize(SOCK_BUF_SIZE);
            s.setSendBufferSize(SOCK_BUF_SIZE);
            s.setKeepAlive(true);
        } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private static void handleClient(Socket client, byte[] secret) {
        TOTAL_CONNS.incrementAndGet();
        ACTIVE_CONNS.incrementAndGet();
        try {
            client.setSoTimeout(HANDSHAKE_TIMEOUT_MS);
            InputStream cin = new BufferedInputStream(client.getInputStream(), 65536);
            OutputStream cout = client.getOutputStream();

            byte[] handshake = readFully(cin, HANDSHAKE_LEN);
            HandshakeInfo hs = parseClientHandshake(handshake, secret);
            if (hs == null) {
                return;
            }
            client.setSoTimeout(IDLE_TIMEOUT_MS);

            int dc = hs.dcId;
            boolean isTestDc = false;
            if (dc >= 10000) {
                dc -= 10000;
                isTestDc = true;
            }
            int relayDc = isTestDc ? (dc + 10000) : dc;
            int dcIdx = hs.isMedia ? -relayDc : relayDc;
            byte[] relayInit = generateRelayInit(hs.protoTag, dcIdx);
            CryptoCtx crypto = buildCryptoCtx(hs.clientDecPrekeyIv, secret, relayInit);

            // Tier 1: Direct Telegram WebSocket gateway (149.154.167.220:443 for DC2/DC4, kws{dc}.web.telegram.org)
            RawWs ws = connectDirectWs(dc, hs.isMedia, isTestDc);
            if (ws != null) {
                WS_CONNS.incrementAndGet();
                LAST_ROUTE = "ws-dc" + dc;
                LAST_ERROR = "";
                try {
                    ws.sendBinary(relayInit);
                    bridgeWs(client, cin, cout, ws, crypto, hs.protoInt);
                } finally {
                    ws.close();
                }
                return;
            }

            // Tier 2: Cloudflare WebSocket proxy fallback (TLS 443 only, 20 Flowseal/tg-ws-proxy domains)
            if (!isTestDc) {
                RawWs cfWs = connectCfWs(dc, hs.isMedia);
                if (cfWs != null) {
                    CF_CONNS.incrementAndGet();
                    LAST_ROUTE = "cf-dc" + dc;
                    LAST_ERROR = "";
                    try {
                        cfWs.sendBinary(relayInit);
                        bridgeWs(client, cin, cout, cfWs, crypto, hs.protoInt);
                    } finally {
                        cfWs.close();
                    }
                    return;
                }
            }

            // Tier 3: Direct TCP fallback to DC default IP:443
            String tcpIp = DC_DEFAULT_IPS.get(dc);
            if (tcpIp != null) {
                Socket tgSock = new Socket();
                ACTIVE_SOCKETS.add(tgSock);
                try {
                    tgSock.connect(new InetSocketAddress(tcpIp, 443), CONNECT_TIMEOUT_MS);
                    configureSocket(tgSock);
                    tgSock.setSoTimeout(IDLE_TIMEOUT_MS);
                    OutputStream tout = tgSock.getOutputStream();
                    InputStream tin = new BufferedInputStream(tgSock.getInputStream(), 65536);
                    tout.write(relayInit);
                    tout.flush();
                    TCP_CONNS.incrementAndGet();
                    LAST_ROUTE = "tcp-dc" + dc;
                    LAST_ERROR = "";
                    bridgeTcp(client, tgSock, cin, cout, tin, tout, crypto);
                } finally {
                    ACTIVE_SOCKETS.remove(tgSock);
                    safeClose(tgSock);
                }
            }
        } catch (Throwable err) {
            if (RUNNING.get()) {
                String msg = err.getMessage();
                LAST_ERROR = err.getClass().getSimpleName() + (msg != null ? (": " + msg) : "");
            }
        } finally {
            ACTIVE_CONNS.decrementAndGet();
            ACTIVE_SOCKETS.remove(client);
            safeClose(client);
        }
    }

    private static final class HandshakeInfo {
        final int dcId;
        final boolean isMedia;
        final byte[] protoTag;
        final int protoInt;
        final byte[] clientDecPrekeyIv;

        HandshakeInfo(int dcId, boolean isMedia, byte[] protoTag, int protoInt, byte[] clientDecPrekeyIv) {
            this.dcId = dcId;
            this.isMedia = isMedia;
            this.protoTag = protoTag;
            this.protoInt = protoInt;
            this.clientDecPrekeyIv = clientDecPrekeyIv;
        }
    }

    static HandshakeInfo parseClientHandshake(byte[] handshake, byte[] secret) throws Exception {
        byte[] prekeyIv = Arrays.copyOfRange(handshake, SKIP_LEN, SKIP_LEN + PREKEY_LEN + IV_LEN);
        byte[] prekey = Arrays.copyOfRange(prekeyIv, 0, PREKEY_LEN);
        byte[] iv = Arrays.copyOfRange(prekeyIv, PREKEY_LEN, PREKEY_LEN + IV_LEN);
        byte[] decKey = sha256Concat(prekey, secret);

        Cipher dec = newAesCtr(decKey, iv);
        byte[] plain = dec.update(handshake);
        if (plain == null || plain.length < HANDSHAKE_LEN) return null;

        byte[] tag = Arrays.copyOfRange(plain, PROTO_TAG_POS, PROTO_TAG_POS + 4);
        int protoInt = ((tag[0] & 0xFF) << 24) | ((tag[1] & 0xFF) << 16)
                | ((tag[2] & 0xFF) << 8) | (tag[3] & 0xFF);
        if (protoInt != PROTO_ABRIDGED && protoInt != PROTO_INTERMEDIATE && protoInt != PROTO_SECURE) {
            return null;
        }
        int lo = plain[DC_IDX_POS] & 0xFF;
        int hi = plain[DC_IDX_POS + 1]; // signed
        int dcIdx = (hi << 8) | lo;
        int dcId = Math.abs(dcIdx);
        if (dcId == 0) return null;
        return new HandshakeInfo(dcId, dcIdx < 0, tag, protoInt, prekeyIv);
    }

    static byte[] generateRelayInit(byte[] protoTag, int dcIdx) throws Exception {
        byte[] rnd = new byte[HANDSHAKE_LEN];
        while (true) {
            RNG.nextBytes(rnd);
            if ((rnd[0] & 0xFF) == 0xEF) continue;
            if (isReservedStart(rnd)) continue;
            if (rnd[4] == 0 && rnd[5] == 0 && rnd[6] == 0 && rnd[7] == 0) continue;
            break;
        }
        byte[] encKey = Arrays.copyOfRange(rnd, SKIP_LEN, SKIP_LEN + PREKEY_LEN);
        byte[] encIv = Arrays.copyOfRange(rnd, SKIP_LEN + PREKEY_LEN, SKIP_LEN + PREKEY_LEN + IV_LEN);
        Cipher enc = newAesCtr(encKey, encIv);
        byte[] encFull = enc.update(rnd);

        byte[] tailPlain = new byte[8];
        System.arraycopy(protoTag, 0, tailPlain, 0, 4);
        tailPlain[4] = (byte) (dcIdx & 0xFF);
        tailPlain[5] = (byte) ((dcIdx >> 8) & 0xFF);
        byte[] pad2 = new byte[2];
        RNG.nextBytes(pad2);
        tailPlain[6] = pad2[0];
        tailPlain[7] = pad2[1];

        byte[] out = Arrays.copyOf(rnd, HANDSHAKE_LEN);
        for (int i = 0; i < 8; i++) {
            int ks = (encFull[56 + i] ^ rnd[56 + i]) & 0xFF;
            out[56 + i] = (byte) (tailPlain[i] ^ ks);
        }
        return out;
    }

    private static boolean isReservedStart(byte[] r) {
        int b0 = r[0] & 0xFF, b1 = r[1] & 0xFF, b2 = r[2] & 0xFF, b3 = r[3] & 0xFF;
        if (b0 == 'H' && b1 == 'E' && b2 == 'A' && b3 == 'D') return true;
        if (b0 == 'P' && b1 == 'O' && b2 == 'S' && b3 == 'T') return true;
        if (b0 == 'G' && b1 == 'E' && b2 == 'T' && b3 == ' ') return true;
        if (b0 == 'O' && b1 == 'P' && b2 == 'T' && b3 == 'I') return true;
        if (b0 == 0xEE && b1 == 0xEE && b2 == 0xEE && b3 == 0xEE) return true;
        if (b0 == 0xDD && b1 == 0xDD && b2 == 0xDD && b3 == 0xDD) return true;
        return b0 == 0x16 && b1 == 0x03 && b2 == 0x01 && b3 == 0x02;
    }

    private static final class CryptoCtx {
        final Cipher cltDec;
        final Cipher cltEnc;
        final Cipher tgEnc;
        final Cipher tgDec;

        CryptoCtx(Cipher cltDec, Cipher cltEnc, Cipher tgEnc, Cipher tgDec) {
            this.cltDec = cltDec;
            this.cltEnc = cltEnc;
            this.tgEnc = tgEnc;
            this.tgDec = tgDec;
        }
    }

    private static CryptoCtx buildCryptoCtx(byte[] clientDecPrekeyIv, byte[] secret, byte[] relayInit) throws Exception {
        byte[] cltDecKey = sha256Concat(Arrays.copyOfRange(clientDecPrekeyIv, 0, PREKEY_LEN), secret);
        byte[] cltDecIv = Arrays.copyOfRange(clientDecPrekeyIv, PREKEY_LEN, PREKEY_LEN + IV_LEN);

        byte[] rev = reverseBytes(clientDecPrekeyIv);
        byte[] cltEncKey = sha256Concat(Arrays.copyOfRange(rev, 0, PREKEY_LEN), secret);
        byte[] cltEncIv = Arrays.copyOfRange(rev, PREKEY_LEN, PREKEY_LEN + IV_LEN);

        Cipher cltDec = newAesCtr(cltDecKey, cltDecIv);
        Cipher cltEnc = newAesCtr(cltEncKey, cltEncIv);
        cltDec.update(ZERO_64);

        byte[] rPrekeyIv = Arrays.copyOfRange(relayInit, SKIP_LEN, SKIP_LEN + PREKEY_LEN + IV_LEN);
        byte[] tgEncKey = Arrays.copyOfRange(rPrekeyIv, 0, PREKEY_LEN);
        byte[] tgEncIv = Arrays.copyOfRange(rPrekeyIv, PREKEY_LEN, PREKEY_LEN + IV_LEN);

        byte[] rRev = reverseBytes(rPrekeyIv);
        byte[] tgDecKey = Arrays.copyOfRange(rRev, 0, PREKEY_LEN);
        byte[] tgDecIv = Arrays.copyOfRange(rRev, PREKEY_LEN, PREKEY_LEN + IV_LEN);

        Cipher tgEnc = newAesCtr(tgEncKey, tgEncIv);
        Cipher tgDec = newAesCtr(tgDecKey, tgDecIv);
        tgEnc.update(ZERO_64);
        return new CryptoCtx(cltDec, cltEnc, tgEnc, tgDec);
    }

    private static RawWs connectDirectWs(int dc, boolean isMedia, boolean isTestDc) {
        int hostDc = (dc == 203) ? 2 : dc;
        String path = isTestDc ? "/apiws_test" : "/apiws";
        String targetIp = isTestDc ? null : DC_WS_IPS.get(hostDc);
        List<String> domains = new ArrayList<>(2);
        if (isMedia) {
            domains.add("kws" + hostDc + "-1.web.telegram.org");
        }
        domains.add("kws" + hostDc + ".web.telegram.org");

        for (String domain : domains) {
            String host = (targetIp != null) ? targetIp : domain;
            try {
                return RawWs.connect(host, domain, path, true, CONNECT_TIMEOUT_MS);
            } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        return null;
    }

    private static RawWs connectCfWs(int dc, boolean isMedia) {
        int hostDc = (dc == 203) ? 2 : dc;
        long now = System.currentTimeMillis();
        int tried = 0;
        for (String baseDomain : CFPROXY_DOMAINS) {
            if (tried >= 5) break;
            String fqdn = (isMedia ? ("kws" + hostDc + "-1.") : ("kws" + hostDc + ".")) + baseDomain;
            String ck = fqdn + ":443";
            Long until = CF_COOLDOWN.get(ck);
            if (until != null && now < until) continue;
            tried++;
            try {
                RawWs ws = RawWs.connect(fqdn, fqdn, "/apiws", true, 4500);
                CF_COOLDOWN.remove(ck);
                return ws;
            } catch (Throwable ignored) {
                CF_COOLDOWN.put(ck, System.currentTimeMillis() + CF_COOLDOWN_MS);
            }
        }
        return null;
    }

    private static void bridgeWs(
            Socket clientSock, InputStream cin, OutputStream cout, RawWs ws, CryptoCtx crypto, int protoInt) {
        final AtomicBoolean done = new AtomicBoolean(false);
        Thread down = new Thread(() -> {
            try {
                while (!done.get() && RUNNING.get()) {
                    byte[] msg = ws.recvBinary();
                    if (msg == null) break;
                    if (msg.length == 0) continue;
                    byte[] plain = crypto.tgDec.update(msg);
                    if (plain != null && plain.length > 0) {
                        byte[] outBytes = crypto.cltEnc.update(plain);
                        if (outBytes != null && outBytes.length > 0) {
                            cout.write(outBytes);
                            cout.flush();
                        }
                    }
                }
            } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); } finally {
                done.set(true);
                ws.close();
                safeClose(clientSock);
            }
        }, "StormTgWsDown");
        down.setDaemon(true);
        down.start();

        MsgSplitter splitter = new MsgSplitter(protoInt);
        try {
            byte[] buf = new byte[65536];
            int n;
            while (!done.get() && RUNNING.get() && (n = cin.read(buf)) >= 0) {
                if (n == 0) continue;
                byte[] plain = crypto.cltDec.update(buf, 0, n);
                if (plain == null || plain.length == 0) continue;
                byte[] tgCipher = crypto.tgEnc.update(plain);
                if (tgCipher == null || tgCipher.length == 0) continue;
                List<byte[]> parts = splitter.split(tgCipher, plain);
                for (byte[] p : parts) {
                    ws.sendBinary(p);
                }
            }
            byte[] tail = splitter.flush();
            if (tail != null && tail.length > 0) {
                ws.sendBinary(tail);
            }
        } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); } finally {
            done.set(true);
            ws.close();
            safeClose(clientSock);
            try {
                down.join(2000L);
            } catch (InterruptedException ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
    }

    private static void bridgeTcp(
            Socket clientSock, Socket tgSock, InputStream cin, OutputStream cout,
            InputStream tin, OutputStream tout, CryptoCtx crypto) {
        final AtomicBoolean done = new AtomicBoolean(false);
        Thread down = new Thread(() -> {
            try {
                byte[] buf = new byte[65536];
                int n;
                while (!done.get() && RUNNING.get() && (n = tin.read(buf)) >= 0) {
                    if (n == 0) continue;
                    byte[] plain = crypto.tgDec.update(buf, 0, n);
                    if (plain != null && plain.length > 0) {
                        byte[] outBytes = crypto.cltEnc.update(plain);
                        if (outBytes != null && outBytes.length > 0) {
                            cout.write(outBytes);
                            cout.flush();
                        }
                    }
                }
            } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); } finally {
                done.set(true);
                safeClose(tgSock);
                safeClose(clientSock);
            }
        }, "StormTgTcpDown");
        down.setDaemon(true);
        down.start();

        try {
            byte[] buf = new byte[65536];
            int n;
            while (!done.get() && RUNNING.get() && (n = cin.read(buf)) >= 0) {
                if (n == 0) continue;
                byte[] plain = crypto.cltDec.update(buf, 0, n);
                if (plain != null && plain.length > 0) {
                    byte[] tgCipher = crypto.tgEnc.update(plain);
                    if (tgCipher != null && tgCipher.length > 0) {
                        tout.write(tgCipher);
                        tout.flush();
                    }
                }
            }
        } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); } finally {
            done.set(true);
            safeClose(tgSock);
            safeClose(clientSock);
            try {
                down.join(2000L);
            } catch (InterruptedException ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
    }

    /** Splits MTProto abridged/intermediate TCP stream into per-packet WS frames without O(N^2) copies. */
    private static final class MsgSplitter {
        private final int proto;
        private final ByteArrayOutputStream cBuf = new ByteArrayOutputStream(8192);
        private final ByteArrayOutputStream pBuf = new ByteArrayOutputStream(8192);
        private int pendingExpected = -1;
        private boolean disabled = false;

        MsgSplitter(int proto) {
            this.proto = proto;
        }

        List<byte[]> split(byte[] cipherChunk, byte[] plainChunk) {
            if (disabled) {
                return Collections.singletonList(cipherChunk);
            }
            cBuf.write(cipherChunk, 0, cipherChunk.length);
            pBuf.write(plainChunk, 0, plainChunk.length);

            // Fast path: still accumulating a known packet length without copying buffers
            if (pendingExpected > 0 && cBuf.size() < pendingExpected) {
                return Collections.emptyList();
            }

            byte[] cArr = cBuf.toByteArray();
            byte[] pArr = pBuf.toByteArray();
            List<byte[]> out = new ArrayList<>();
            int off = 0;
            int len = cArr.length;
            pendingExpected = -1;
            while (off < len) {
                int pktLen = parsePacketLen(pArr, off, len - off);
                if (pktLen < 0) {
                    // Header parsed; need -pktLen total bytes before next full-buffer parse
                    if (pktLen < -1) {
                        int need = -pktLen;
                        if (need > MAX_SPLIT_PKT_LEN) {
                            out.add(Arrays.copyOfRange(cArr, off, len));
                            off = len;
                            disabled = true;
                            break;
                        }
                        pendingExpected = need;
                    }
                    break;
                }
                if (pktLen == 0) {
                    out.add(Arrays.copyOfRange(cArr, off, len));
                    off = len;
                    disabled = true;
                    break;
                }
                out.add(Arrays.copyOfRange(cArr, off, off + pktLen));
                off += pktLen;
            }
            if (off > 0) {
                cBuf.reset();
                pBuf.reset();
                if (off < len) {
                    cBuf.write(cArr, off, len - off);
                    pBuf.write(pArr, off, len - off);
                }
            }
            return out;
        }

        byte[] flush() {
            if (cBuf.size() == 0) return null;
            byte[] rem = cBuf.toByteArray();
            cBuf.reset();
            pBuf.reset();
            pendingExpected = -1;
            return rem;
        }

        /** Returns >0 complete packet len, 0 to disable splitter, -1 need header bytes, or -total need total bytes. */
        private int parsePacketLen(byte[] p, int off, int avail) {
            if (avail <= 0) return -1;
            if (proto == PROTO_ABRIDGED) {
                int first = p[off] & 0xFF;
                int hdrLen;
                int payloadLen;
                if (first == 0x7F || first == 0xFF) {
                    if (avail < 4) return -1;
                    payloadLen = ((p[off + 1] & 0xFF)
                            | ((p[off + 2] & 0xFF) << 8)
                            | ((p[off + 3] & 0xFF) << 16)) * 4;
                    hdrLen = 4;
                } else {
                    payloadLen = (first & 0x7F) * 4;
                    hdrLen = 1;
                }
                if (payloadLen <= 0 || payloadLen > MAX_WS_FRAME_LEN) return 0;
                int total = hdrLen + payloadLen;
                return avail < total ? -total : total;
            }
            if (proto == PROTO_INTERMEDIATE || proto == PROTO_SECURE) {
                if (avail < 4) return -1;
                int payloadLen = ((p[off] & 0xFF)
                        | ((p[off + 1] & 0xFF) << 8)
                        | ((p[off + 2] & 0xFF) << 16)
                        | ((p[off + 3] & 0xFF) << 24)) & 0x7FFFFFFF;
                if (payloadLen <= 0 || payloadLen > MAX_WS_FRAME_LEN) return 0;
                int total = 4 + payloadLen;
                return avail < total ? -total : total;
            }
            return 0;
        }
    }

    /** Minimal RFC 6455 binary WebSocket client over raw TLS/TCP with SNI support. */
    private static final class RawWs {
        private static final int OP_CONT = 0x0;
        private static final int OP_BINARY = 0x2;
        private static final int OP_CLOSE = 0x8;
        private static final int OP_PING = 0x9;
        private static final int OP_PONG = 0xA;

        private final Socket sock;
        private final InputStream in;
        private final OutputStream out;
        private final Object writeLock = new Object();
        private final ByteArrayOutputStream fragBuf = new ByteArrayOutputStream();
        private volatile boolean closed = false;

        private RawWs(Socket sock, InputStream in, OutputStream out) {
            this.sock = sock;
            this.in = in;
            this.out = out;
        }

        static RawWs connect(String connectHost, String domain, String path, boolean secure, int timeoutMs)
                throws IOException {
            Socket raw = new Socket();
            Socket finalSock = raw;
            try {
                raw.connect(new InetSocketAddress(connectHost, secure ? 443 : 80), timeoutMs);
                configureSocket(raw);
                raw.setSoTimeout(timeoutMs);
                if (secure) {
                    SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                    SSLSocket ssl = (SSLSocket) factory.createSocket(raw, domain, 443, true);
                    SSLParameters params = ssl.getSSLParameters();
                    params.setServerNames(Collections.singletonList(new SNIHostName(domain)));
                    params.setEndpointIdentificationAlgorithm("HTTPS");
                    ssl.setSSLParameters(params);
                    ssl.startHandshake();
                    finalSock = ssl;
                }

                InputStream in = new BufferedInputStream(finalSock.getInputStream(), 65536);
                OutputStream out = finalSock.getOutputStream();

                byte[] keyBytes = new byte[16];
                RNG.nextBytes(keyBytes);
                String wsKey = Base64.encodeToString(keyBytes, Base64.NO_WRAP);
                String req = "GET " + path + " HTTP/1.1\r\n"
                        + "Host: " + domain + "\r\n"
                        + "Origin: https://web.telegram.org\r\n"
                        + "Upgrade: websocket\r\n"
                        + "Connection: Upgrade\r\n"
                        + "Sec-WebSocket-Key: " + wsKey + "\r\n"
                        + "Sec-WebSocket-Version: 13\r\n"
                        + "Sec-WebSocket-Protocol: binary\r\n\r\n";
                out.write(req.getBytes(StandardCharsets.US_ASCII));
                out.flush();

                String statusLine = readAsciiLine(in);
                if (statusLine == null || !statusLine.startsWith("HTTP/1.1 101")) {
                    throw new IOException("WS upgrade rejected: " + statusLine);
                }
                String expectedAccept = computeWsAccept(wsKey);
                String gotAccept = null;
                while (true) {
                    String hdr = readAsciiLine(in);
                    if (hdr == null || hdr.isEmpty()) break;
                    int colon = hdr.indexOf(':');
                    if (colon > 0 && hdr.substring(0, colon).trim().equalsIgnoreCase("Sec-WebSocket-Accept")) {
                        gotAccept = hdr.substring(colon + 1).trim();
                    }
                }
                if (expectedAccept == null || !expectedAccept.equals(gotAccept)) {
                    throw new IOException("Invalid Sec-WebSocket-Accept header");
                }
                finalSock.setSoTimeout(IDLE_TIMEOUT_MS);
                ACTIVE_SOCKETS.add(finalSock);
                return new RawWs(finalSock, in, out);
            } catch (IOException err) {
                safeClose(finalSock);
                throw err;
            }
        }

        private static String computeWsAccept(String wsKey) {
            try {
                MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
                byte[] digest = sha1.digest((wsKey + WS_GUID).getBytes(StandardCharsets.US_ASCII));
                return Base64.encodeToString(digest, Base64.NO_WRAP);
            } catch (Throwable err) {
                return null;
            }
        }

        void sendBinary(byte[] data) throws IOException {
            sendFrame(OP_BINARY, data);
        }

        private void sendFrame(int opcode, byte[] data) throws IOException {
            if (closed) throw new IOException("WebSocket closed");
            byte[] mask = new byte[4];
            RNG.nextBytes(mask);
            int len = data.length;
            int hdrLen = (len < 126) ? 6 : (len < 65536 ? 8 : 14);
            byte[] frame = new byte[hdrLen + len];
            frame[0] = (byte) (0x80 | (opcode & 0x0F));
            int pos;
            if (len < 126) {
                frame[1] = (byte) (0x80 | len);
                pos = 2;
            } else if (len < 65536) {
                frame[1] = (byte) (0x80 | 126);
                frame[2] = (byte) ((len >> 8) & 0xFF);
                frame[3] = (byte) (len & 0xFF);
                pos = 4;
            } else {
                frame[1] = (byte) (0x80 | 127);
                long ll = len;
                for (int i = 0; i < 8; i++) {
                    frame[2 + i] = (byte) ((ll >> (56 - i * 8)) & 0xFF);
                }
                pos = 10;
            }
            System.arraycopy(mask, 0, frame, pos, 4);
            pos += 4;
            for (int i = 0; i < len; i++) {
                frame[pos + i] = (byte) (data[i] ^ mask[i & 3]);
            }
            synchronized (writeLock) {
                out.write(frame);
                out.flush();
            }
        }

        byte[] recvBinary() throws IOException {
            while (!closed) {
                int b0 = in.read();
                if (b0 < 0) return null;
                int b1 = in.read();
                if (b1 < 0) return null;
                boolean fin = (b0 & 0x80) != 0;
                int opcode = b0 & 0x0F;
                boolean masked = (b1 & 0x80) != 0;
                long plen = b1 & 0x7F;
                if (plen == 126) {
                    byte[] ext = readFully(in, 2);
                    plen = ((ext[0] & 0xFF) << 8) | (ext[1] & 0xFF);
                } else if (plen == 127) {
                    byte[] ext = readFully(in, 8);
                    plen = 0;
                    for (int i = 0; i < 8; i++) {
                        plen = (plen << 8) | (ext[i] & 0xFFL);
                    }
                }
                if (plen < 0 || plen > MAX_WS_FRAME_LEN) {
                    throw new IOException("WS frame too large: " + plen);
                }
                byte[] maskKey = masked ? readFully(in, 4) : null;
                byte[] payload = readFully(in, (int) plen);
                if (maskKey != null) {
                    for (int i = 0; i < payload.length; i++) {
                        payload[i] = (byte) (payload[i] ^ maskKey[i & 3]);
                    }
                }
                if (opcode == OP_CLOSE) {
                    try {
                        sendFrame(OP_CLOSE, payload.length >= 2 ? Arrays.copyOf(payload, 2) : new byte[0]);
                    } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                    close();
                    return null;
                }
                if (opcode == OP_PING) {
                    try {
                        sendFrame(OP_PONG, payload);
                    } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                    continue;
                }
                if (opcode == OP_PONG) {
                    continue;
                }
                if (opcode == OP_BINARY || opcode == OP_CONT) {
                    if (fin && fragBuf.size() == 0) {
                        return payload;
                    }
                    fragBuf.write(payload);
                    if (fragBuf.size() > MAX_WS_FRAME_LEN) {
                        throw new IOException("WS fragmented message exceeds 16 MiB");
                    }
                    if (!fin) continue;
                    byte[] msg = fragBuf.toByteArray();
                    fragBuf.reset();
                    return msg;
                }
            }
            return null;
        }

        void close() {
            closed = true;
            ACTIVE_SOCKETS.remove(sock);
            safeClose(sock);
        }
    }

    private static String readAsciiLine(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) >= 0) {
            if (b == '\n') break;
            if (b != '\r') bos.write(b);
            if (bos.size() > 8192) throw new IOException("HTTP line too long");
        }
        if (b < 0 && bos.size() == 0) return null;
        return new String(bos.toByteArray(), StandardCharsets.US_ASCII);
    }

    private static byte[] readFully(InputStream in, int len) throws IOException {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(buf, off, len - off);
            if (n < 0) throw new EOFException("Unexpected EOF");
            off += n;
        }
        return buf;
    }

    private static Cipher newAesCtr(byte[] key, byte[] iv) throws Exception {
        Cipher c = Cipher.getInstance("AES/CTR/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        return c;
    }

    private static byte[] sha256Concat(byte[] a, byte[] b) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(a);
        md.update(b);
        return md.digest();
    }

    private static byte[] reverseBytes(byte[] src) {
        byte[] out = new byte[src.length];
        for (int i = 0; i < src.length; i++) {
            out[i] = src[src.length - 1 - i];
        }
        return out;
    }

    private static byte[] hexToBytes(String hex) {
        int n = hex.length();
        byte[] out = new byte[n / 2];
        for (int i = 0; i < n; i += 2) {
            out[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return out;
    }

    private static void safeClose(Socket s) {
        if (s != null) {
            try {
                s.close();
            } catch (Throwable ignored) { android.util.Log.d("StormTgWs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
    }
}
