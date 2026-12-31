package com.storm.tvkeyboard;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioRecordingConfiguration;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONObject;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure on-demand offline Vosk RU voice-to-text dictation engine for STORM TV Keyboard.
 * Runs only when explicitly triggered by the user via the mic key or remote mic button.
 */
public class StormOfflineVoice {
    private static final String TAG = "StormVoice";

    private static final int SAMPLE_RATE = 16000;
    private static final int CHUNK_SHORTS = 2048; // ~128 ms per read
    private static final long DICTATION_MAX_MS = 10000L;
    private static final long DICTATION_ZERO_RETRY_MS = 1400L;
    private static final long TEARDOWN_SETTLE_MS = 350L;
    private static final long REMOTE_MIC_OPEN_DELAY_MS = 80L;
    private static final int TYPE_BLUETOOTH_BLE_HIDDEN = 27;

    private static final String[] MODEL_PATHS = {
            "/system_ext/etc/storm_vosk_ru",
            "/product/etc/storm_vosk_ru"
    };

    public interface Listener {
        void onDictationStarting(boolean loadingModel);
        void onDictationListening();
        void onAudioActivity(boolean active);
        void onDictationPartial(String partial);
        void onDictationFinal(String text, boolean hadAudio, boolean silenced);
        void onVoiceUnavailable(String reason);
    }

    private final Context appContext;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AudioManager audioManager;
    private final Object stateLock = new Object();
    private final Object sleeperLock = new Object();
    private final AtomicInteger generation = new AtomicInteger(0);
    private final AtomicInteger wakeSeq = new AtomicInteger(0);
    private final ExecutorService asrExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormVoskAsr");
        t.setDaemon(true);
        return t;
    });

    private Model model;
    private boolean modelLoading = false;
    private boolean released = false;
    private boolean dictating = false;
    private boolean stopAndCommitRequested = false;
    private boolean workerRunning = false;
    private long pendingOpenDelayMs = 0L;
    private AudioRecord activeRecorder;
    private volatile boolean commDeviceSet = false;
    private volatile boolean lastPermissionDenied = false;

    public StormOfflineVoice(Context context, Listener listener) {
        this.appContext = context.getApplicationContext();
        this.listener = listener;
        this.audioManager = (AudioManager) this.appContext.getSystemService(Context.AUDIO_SERVICE);
    }

    public boolean isDictating() {
        synchronized (stateLock) {
            return dictating && !released;
        }
    }

    public void startDictation() {
        startDictationInternal(0L);
    }

    public void triggerRemoteMicCapture() {
        startDictationInternal(REMOTE_MIC_OPEN_DELAY_MS);
    }

    /**
     * Gracefully finishes the active dictation, committing whatever speech was recognized so far.
     * If still loading the model (not recording yet), cancels cleanly and reports unavailable(null).
     */
    public void stopAndCommitDictation() {
        AudioRecord recToStop;
        boolean cancelLoaderOnly = false;
        synchronized (stateLock) {
            if (!dictating || released) return;
            if (!workerRunning) {
                dictating = false;
                stopAndCommitRequested = false;
                generation.incrementAndGet();
                cancelLoaderOnly = true;
                recToStop = null;
            } else {
                stopAndCommitRequested = true;
                recToStop = activeRecorder;
            }
        }
        wakeSleeper();
        stopQuietly(recToStop);
        clearCommunicationDevice();
        clearCommunicationDevice();
        if (cancelLoaderOnly) {
            mainHandler.post(() -> listener.onVoiceUnavailable(null));
        }
    }

    private void startDictationInternal(long openDelayMs) {
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "RECORD_AUDIO not granted");
            postUnavailableDirect(appContext.getString(R.string.kbd_err_no_mic_perm));
            return;
        }
        final int runGen;
        final boolean needLoad;
        AudioRecord recToStop;
        synchronized (stateLock) {
            if (released) return;
            runGen = generation.incrementAndGet();
            dictating = true;
            stopAndCommitRequested = false;
            pendingOpenDelayMs = openDelayMs;
            recToStop = activeRecorder;
            needLoad = (model == null);
        }
        wakeSleeper();
        stopQuietly(recToStop);
        mainHandler.post(() -> {
            if (isRunActive(runGen)) {
                listener.onDictationStarting(needLoad);
            }
        });

        if (needLoad) {
            loadModelAndRun(runGen);
        } else {
            enqueueDictationWorker(runGen);
        }
    }

    public void cancelDictation() {
        AudioRecord recToStop;
        synchronized (stateLock) {
            dictating = false;
            stopAndCommitRequested = false;
            generation.incrementAndGet();
            recToStop = activeRecorder;
        }
        wakeSleeper();
        stopQuietly(recToStop);
        clearCommunicationDevice();
    }

    public void stopListening() {
        cancelDictation();
    }

    /**
     * Cancels active capture and frees native Vosk model memory asynchronously inside the ASR executor.
     */
    public void unloadModel() {
        cancelDictation();
        try {
            asrExecutor.execute(() -> {
                Model toClose = null;
                synchronized (stateLock) {
                    if (!dictating && model != null) {
                        toClose = model;
                        model = null;
                    }
                }
                if (toClose != null) {
                    try {
                        toClose.close();
                        Log.i(TAG, "Unloaded idle Vosk model to free RAM");
                    } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
            });
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    public void release() {
        AudioRecord recToStop;
        synchronized (stateLock) {
            released = true;
            dictating = false;
            stopAndCommitRequested = false;
            generation.incrementAndGet();
            recToStop = activeRecorder;
        }
        wakeSleeper();
        stopQuietly(recToStop);
        clearCommunicationDevice();
        try {
            asrExecutor.execute(() -> {
                clearCommunicationDevice();
                Model toClose;
                synchronized (stateLock) {
                    toClose = model;
                    model = null;
                }
                if (toClose != null) {
                    try {
                        toClose.close();
                    } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
            });
            asrExecutor.shutdown();
        } catch (Throwable ignored) {
            clearCommunicationDevice();
        }
    }

    private void loadModelAndRun(final int targetGen) {
        synchronized (stateLock) {
            if (released || modelLoading) {
                return;
            }
            modelLoading = true;
        }
        asrExecutor.execute(() -> {
            try {
                String nativeDir = appContext.getApplicationInfo().nativeLibraryDir;
                if (!TextUtils.isEmpty(nativeDir)) {
                    System.setProperty("jna.library.path", nativeDir);
                    System.setProperty("jna.boot.library.path", nativeDir);
                }
                // With extractNativeLibs=false, preload APK-mapped .so libraries via ClassLoader.
                try {
                    System.loadLibrary("jnidispatch");
                } catch (Throwable err) {
                    Log.w(TAG, "preload jnidispatch skipped: " + err.getMessage());
                }
                try {
                    System.loadLibrary("vosk");
                } catch (Throwable err) {
                    Log.w(TAG, "preload vosk skipped: " + err.getMessage());
                }
                LibVosk.setLogLevel(LogLevel.WARNINGS);
                String foundPath = findModelDir();
                if (foundPath == null) {
                    Log.w(TAG, "Offline Vosk model not found");
                    final int failGen;
                    synchronized (stateLock) {
                        modelLoading = false;
                        dictating = false;
                        failGen = generation.get();
                    }
                    postUnavailableForGen(failGen, appContext.getString(R.string.kbd_err_no_model));
                    return;
                }
                long t0 = SystemClock.uptimeMillis();
                Model loaded = new Model(foundPath);
                Log.i(TAG, "Loaded Vosk RU model from " + foundPath + " in " + (SystemClock.uptimeMillis() - t0) + "ms");
                int activeGen = 0;
                boolean shouldStart = false;
                synchronized (stateLock) {
                    modelLoading = false;
                    if (released) {
                        loaded.close();
                        return;
                    }
                    model = loaded;
                    if (dictating) {
                        activeGen = generation.get();
                        shouldStart = true;
                    }
                }
                if (shouldStart) {
                    enqueueDictationWorker(activeGen);
                }
            } catch (Throwable t) {
                Log.e(TAG, "Failed to load Vosk model", t);
                final int failGen;
                synchronized (stateLock) {
                    modelLoading = false;
                    dictating = false;
                    failGen = generation.get();
                }
                postUnavailableForGen(failGen, appContext.getString(R.string.kbd_err_engine_unavail));
            }
        });
    }

    private void enqueueDictationWorker(final int myGen) {
        final long delayMs;
        synchronized (stateLock) {
            if (released || !dictating || model == null || workerRunning || generation.get() != myGen) {
                return;
            }
            workerRunning = true;
            delayMs = pendingOpenDelayMs;
            pendingOpenDelayMs = 0L;
        }
        try {
            asrExecutor.execute(() -> runDictation(myGen, delayMs));
        } catch (Throwable t) {
            synchronized (stateLock) {
                workerRunning = false;
                if (generation.get() == myGen) {
                    dictating = false;
                }
            }
            Log.e(TAG, "Failed to enqueue dictation worker", t);
            postUnavailableDirect(appContext.getString(R.string.kbd_err_engine_unavail));
        }
    }

    private boolean isRunActive(int myGen) {
        synchronized (stateLock) {
            return !released && dictating && generation.get() == myGen;
        }
    }

    private boolean isSameGen(int myGen) {
        synchronized (stateLock) {
            return !released && generation.get() == myGen;
        }
    }

    private boolean isStopAndCommitRequested(int myGen) {
        synchronized (stateLock) {
            return !released && dictating && generation.get() == myGen && stopAndCommitRequested;
        }
    }

    private void wakeSleeper() {
        synchronized (sleeperLock) {
            wakeSeq.incrementAndGet();
            sleeperLock.notifyAll();
        }
    }

    private void runDictation(final int myGen, final long openDelayMs) {
        Recognizer dictRec = null;
        AudioRecord rec = null;
        boolean lastActivityState = false;
        long lastActivityNotifyMs = 0L;
        boolean terminalPosted = false;
        boolean hadAudio = false;
        boolean anySilenced = false;
        String lastPartial = "";

        try {
            Model localModel;
            synchronized (stateLock) {
                localModel = model;
            }
            if (localModel == null || !isRunActive(myGen)) {
                return;
            }
            if (openDelayMs > 0L && !sleepInterruptibly(myGen, openDelayMs)) {
                return;
            }
            if (isStopAndCommitRequested(myGen)) {
                synchronized (stateLock) {
                    if (generation.get() == myGen) {
                        dictating = false;
                        stopAndCommitRequested = false;
                    }
                }
                terminalPosted = true;
                postFinal(myGen, "", false, false);
                return;
            }

            dictRec = new Recognizer(localModel, (float) SAMPLE_RATE);
            configureEndpointer(dictRec, 0.8f, 15.0f);

            AudioDeviceInfo extMic = findExternalMic();
            if (extMic != null) {
                setupCommunicationDeviceIfNeeded(extMic);
            }
            rec = openCaptureRecorder(extMic, myGen);
            if (rec == null || !isRunActive(myGen)) {
                final boolean permDenied = lastPermissionDenied;
                lastPermissionDenied = false;
                if (isRunActive(myGen)) {
                    synchronized (stateLock) {
                        if (generation.get() == myGen) {
                            dictating = false;
                            stopAndCommitRequested = false;
                        }
                    }
                    terminalPosted = true;
                    postUnavailableForGen(myGen, appContext.getString(
                            permDenied ? R.string.kbd_err_no_mic_perm : R.string.kbd_err_no_mic));
                }
                return;
            }
            synchronized (stateLock) {
                if (!isRunActive(myGen)) {
                    releaseRecorder(rec);
                    rec = null;
                    return;
                }
                activeRecorder = rec;
            }
            mainHandler.post(() -> {
                if (isRunActive(myGen)) {
                    listener.onDictationListening();
                }
            });

            short[] buf = new short[CHUNK_SHORTS];
            long startMs = SystemClock.uptimeMillis();
            long zeroStreamMs = 0L;
            boolean retried = false;
            int recChunkIdx = 0;
            int liveSignalChunks = 0;

            while (isRunActive(myGen)) {
                if (isStopAndCommitRequested(myGen)) {
                    break;
                }
                int read = rec.read(buf, 0, buf.length);
                if (!isRunActive(myGen)) break;
                if (isStopAndCommitRequested(myGen)) {
                    if (read > 0) {
                        dictRec.acceptWaveForm(buf, read);
                    }
                    break;
                }
                if (read <= 0) {
                    Log.w(TAG, "AudioRecord.read returned " + read);
                    break;
                }

                AudioDeviceInfo routed = null;
                try {
                    routed = rec.getRoutedDevice();
                } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                int routedType = (routed != null) ? routed.getType() : AudioDeviceInfo.TYPE_UNKNOWN;

                long chunkMs = (read * 1000L) / SAMPLE_RATE;
                int maxAbs = 0;
                for (int i = 0; i < read; i++) {
                    int a = Math.abs((int) buf[i]);
                    if (a > maxAbs) maxAbs = a;
                }
                boolean realNonZero = maxAbs > 16
                        && (routedType != AudioDeviceInfo.TYPE_BUILTIN_MIC || recChunkIdx > 0);
                recChunkIdx++;
                if (realNonZero) {
                    liveSignalChunks++;
                    if (routedType != AudioDeviceInfo.TYPE_BUILTIN_MIC || liveSignalChunks >= 2) {
                        hadAudio = true;
                    }
                    zeroStreamMs = 0L;
                } else {
                    zeroStreamMs += chunkMs;
                }

                AudioRecordingConfiguration cfg = null;
                try {
                    cfg = rec.getActiveRecordingConfiguration();
                } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                if (cfg != null && cfg.isClientSilenced()) {
                    anySilenced = true;
                }

                long now = SystemClock.uptimeMillis();
                // Retry on default VOICE_RECOGNITION route even if extMic was initially selected
                // (e.g. muted USB webcam or unrouted BT headset blocking UR02 remote mic)
                if (!hadAudio && !retried && zeroStreamMs >= DICTATION_ZERO_RETRY_MS) {
                    retried = true;
                    boolean fallingBackFromExt = (extMic != null);
                    Log.i(TAG, "Retrying fresh VOICE_RECOGNITION capture after zero signal"
                            + (fallingBackFromExt ? " (dropping extMic fallback)" : ""));
                    releaseRecorder(rec);
                    rec = null;
                    synchronized (stateLock) {
                        if (generation.get() == myGen) activeRecorder = null;
                    }
                    clearCommunicationDevice();
                    if (!sleepInterruptibly(myGen, TEARDOWN_SETTLE_MS)) break;
                    if (fallingBackFromExt) {
                        extMic = null;
                        rec = openAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, null);
                    } else {
                        extMic = findExternalMic();
                        if (extMic != null) {
                            setupCommunicationDeviceIfNeeded(extMic);
                        }
                        rec = openCaptureRecorder(extMic, myGen);
                    }
                    if (rec == null || !isRunActive(myGen)) {
                        break;
                    }
                    synchronized (stateLock) {
                        if (isRunActive(myGen)) {
                            activeRecorder = rec;
                        }
                    }
                    recChunkIdx = 0;
                    liveSignalChunks = 0;
                    zeroStreamMs = 0L;
                    startMs = SystemClock.uptimeMillis();
                    continue;
                }

                boolean activeNow = realNonZero && maxAbs > 140;
                if (activeNow != lastActivityState && (now - lastActivityNotifyMs) >= 250L) {
                    lastActivityState = activeNow;
                    lastActivityNotifyMs = now;
                    final boolean reportActive = activeNow;
                    mainHandler.post(() -> {
                        if (isRunActive(myGen)) {
                            listener.onAudioActivity(reportActive);
                        }
                    });
                }

                boolean finalized = dictRec.acceptWaveForm(buf, read);
                if (!isRunActive(myGen)) break;
                if (finalized || (now - startMs) >= DICTATION_MAX_MS) {
                    String rawJson = finalized ? dictRec.getResult() : dictRec.getFinalResult();
                    String text = extractField(rawJson, "text");
                    Log.i(TAG, "Dictation final=\"" + text + "\" hadAudio=" + hadAudio + " silenced=" + anySilenced);
                    synchronized (stateLock) {
                        if (generation.get() == myGen) {
                            dictating = false;
                            stopAndCommitRequested = false;
                        }
                    }
                    terminalPosted = true;
                    postFinal(myGen, text, hadAudio, anySilenced);
                    return;
                }

                String partial = extractField(dictRec.getPartialResult(), "partial");
                if (!TextUtils.isEmpty(partial) && !partial.equals(lastPartial)) {
                    lastPartial = partial;
                    final String p = partial;
                    mainHandler.post(() -> {
                        if (isRunActive(myGen)) {
                            listener.onDictationPartial(p);
                        }
                    });
                }
            }

            // Graceful stop-and-commit requested (second remote Mic press)
            if (isStopAndCommitRequested(myGen) && dictRec != null) {
                String text = extractField(dictRec.getFinalResult(), "text");
                Log.i(TAG, "Dictation stopped by user, final=\"" + text + "\" hadAudio=" + hadAudio);
                synchronized (stateLock) {
                    if (generation.get() == myGen) {
                        dictating = false;
                        stopAndCommitRequested = false;
                    }
                }
                terminalPosted = true;
                postFinal(myGen, text, hadAudio, anySilenced);
            } else if (!terminalPosted && isRunActive(myGen)) {
                // Early exit (AudioRecord.read <= 0 or failed retry): guarantee terminal callback so FGS/UI never strand
                String text = (dictRec != null) ? extractField(dictRec.getFinalResult(), "text") : "";
                Log.w(TAG, "Dictation exited early, final=\"" + text + "\" hadAudio=" + hadAudio);
                synchronized (stateLock) {
                    if (generation.get() == myGen) {
                        dictating = false;
                        stopAndCommitRequested = false;
                    }
                }
                terminalPosted = true;
                postFinal(myGen, text, hadAudio, anySilenced);
            }
        } catch (Throwable t) {
            Log.e(TAG, "Dictation failure", t);
            if (isRunActive(myGen)) {
                synchronized (stateLock) {
                    if (generation.get() == myGen) {
                        dictating = false;
                        stopAndCommitRequested = false;
                    }
                }
                terminalPosted = true;
                postUnavailableForGen(myGen, appContext.getString(R.string.kbd_err_voice_failed));
            }
        } finally {
            boolean restartPending = false;
            int pendingGen = 0;
            long pendingDelay = 0L;
            boolean needSafetyCallback = false;
            synchronized (stateLock) {
                if (generation.get() == myGen) {
                    activeRecorder = null;
                    dictating = false;
                    stopAndCommitRequested = false;
                    if (!terminalPosted && !released) {
                        needSafetyCallback = true;
                    }
                } else if (!released && dictating && model != null && !modelLoading) {
                    restartPending = true;
                    pendingGen = generation.get();
                    pendingDelay = pendingOpenDelayMs;
                }
                workerRunning = false;
            }
            if (lastActivityState) {
                mainHandler.post(() -> {
                    if (isSameGen(myGen)) {
                        listener.onAudioActivity(false);
                    }
                });
            }
            releaseRecorder(rec);
            clearCommunicationDevice();
            closeQuietly(dictRec);
            if (needSafetyCallback) {
                postUnavailableForGen(myGen, null);
            }
            if (restartPending) {
                final int nextGen = pendingGen;
                final long nextDelay = pendingDelay;
                synchronized (stateLock) {
                    if (!released && dictating && model != null && generation.get() == nextGen && !workerRunning) {
                        pendingOpenDelayMs = nextDelay;
                        enqueueDictationWorker(nextGen);
                    }
                }
            }
        }
    }

    private void postFinal(final int myGen, final String out, final boolean outAudio, final boolean outSilenced) {
        mainHandler.post(() -> {
            if (isSameGen(myGen)) {
                listener.onDictationFinal(out, outAudio, outSilenced);
            }
        });
    }

    private void postUnavailableForGen(final int myGen, final String reason) {
        mainHandler.post(() -> {
            if (isSameGen(myGen)) {
                listener.onVoiceUnavailable(reason);
            }
        });
    }

    private void postUnavailableDirect(final String reason) {
        mainHandler.post(() -> listener.onVoiceUnavailable(reason));
    }

    private void setupCommunicationDeviceIfNeeded(AudioDeviceInfo extMic) {
        if (audioManager == null || extMic == null) return;
        int type = extMic.getType();
        boolean isBtComm = (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                || type == AudioDeviceInfo.TYPE_BLE_HEADSET
                || type == TYPE_BLUETOOTH_BLE_HIDDEN);
        if (!isBtComm) return;
        synchronized (stateLock) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    List<AudioDeviceInfo> commDevs = audioManager.getAvailableCommunicationDevices();
                    for (AudioDeviceInfo dev : commDevs) {
                        if (dev != null && (dev.getId() == extMic.getId() || dev.getType() == type)) {
                            if (audioManager.setCommunicationDevice(dev)) {
                                commDeviceSet = true;
                                Log.i(TAG, "setCommunicationDevice ok type=" + dev.getType());
                            }
                            break;
                        }
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "setCommunicationDevice failed", t);
                }
            }
        }
    }

    private void clearCommunicationDevice() {
        synchronized (stateLock) {
            if (!commDeviceSet || audioManager == null) return;
            commDeviceSet = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    audioManager.clearCommunicationDevice();
                } catch (Throwable t) {
                    Log.w(TAG, "clearCommunicationDevice failed", t);
                }
            }
        }
    }

    private AudioRecord openCaptureRecorder(AudioDeviceInfo extMic, int myGen) {
        if (!isRunActive(myGen)) return null;
        if (extMic != null) {
            AudioRecord r = openAudioRecord(MediaRecorder.AudioSource.MIC, extMic);
            if (r != null) {
                if (!isRunActive(myGen)) { releaseRecorder(r); return null; }
                return r;
            }
            if (!isRunActive(myGen)) return null;
            r = openAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, extMic);
            if (r != null) {
                if (!isRunActive(myGen)) { releaseRecorder(r); return null; }
                return r;
            }
        }
        if (!isRunActive(myGen)) return null;
        AudioRecord r = openAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, null);
        if (r != null && !isRunActive(myGen)) {
            releaseRecorder(r);
            return null;
        }
        return r;
    }

    private AudioDeviceInfo findExternalMic() {
        if (audioManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return null;
        }
        try {
            AudioDeviceInfo[] devs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS);
            if (devs == null) return null;
            // Prioritize UR02 Bluetooth remote mic profiles ahead of generic USB audio devices.
            int[] priority = {
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    TYPE_BLUETOOTH_BLE_HIDDEN,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_USB_DEVICE
            };
            for (int targetType : priority) {
                for (AudioDeviceInfo dev : devs) {
                    if (dev != null && dev.getType() == targetType) {
                        return dev;
                    }
                }
            }
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return null;
    }

    private AudioRecord openAudioRecord(int audioSource, AudioDeviceInfo preferredDevice) {
        try {
            int minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int bufSize = Math.max(minBuf * 2, 16384);
            AudioRecord rec = new AudioRecord(
                    audioSource,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize);
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                Log.w(TAG, "AudioRecord STATE_UNINITIALIZED source=" + audioSource);
                rec.release();
                return null;
            }
            if (preferredDevice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    rec.setPreferredDevice(preferredDevice);
                } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
            rec.startRecording();
            if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                Log.w(TAG, "AudioRecord failed to enter RECORDSTATE_RECORDING");
                rec.release();
                return null;
            }
            AudioDeviceInfo routed = rec.getRoutedDevice();
            Log.i(TAG, "Opened AudioRecord src=" + audioSource
                    + " session=" + rec.getAudioSessionId()
                    + " routed=" + (routed != null ? (routed.getType() + "/" + routed.getProductName()) : "null"));
            return rec;
        } catch (SecurityException se) {
            Log.e(TAG, "Missing RECORD_AUDIO", se);
            lastPermissionDenied = true;
            return null;
        } catch (Throwable t) {
            Log.e(TAG, "Failed opening AudioRecord", t);
            return null;
        }
    }

    private static void configureEndpointer(Recognizer rec, float endPauseSec, float maxPhraseSec) {
        if (rec == null) return;
        try {
            rec.setEndpointerDelays(5.0f, endPauseSec, maxPhraseSec);
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private String findModelDir() {
        for (String path : MODEL_PATHS) {
            File dir = new File(path);
            File mdl = new File(dir, "am/final.mdl");
            if (dir.isDirectory() && mdl.isFile() && mdl.length() > 0) {
                return path;
            }
        }
        return null;
    }

    private String extractField(String json, String field) {
        if (TextUtils.isEmpty(json)) return "";
        try {
            JSONObject obj = new JSONObject(json);
            return obj.optString(field, "").trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private void stopQuietly(AudioRecord rec) {
        if (rec == null) return;
        try {
            rec.stop();
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private void releaseRecorder(AudioRecord rec) {
        if (rec == null) return;
        try {
            if (rec.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                rec.stop();
            }
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        try {
            rec.release();
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private boolean sleepInterruptibly(int myGen, long ms) {
        int expectedWake = wakeSeq.get();
        long deadline = SystemClock.uptimeMillis() + ms;
        synchronized (sleeperLock) {
            while (isRunActive(myGen) && !stopAndCommitRequested && wakeSeq.get() == expectedWake) {
                long rem = deadline - SystemClock.uptimeMillis();
                if (rem <= 0L) break;
                try {
                    sleeperLock.wait(Math.min(rem, 100L));
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return isRunActive(myGen);
    }

    private void closeQuietly(AutoCloseable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Throwable ignored) { android.util.Log.d("StormVoice", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }
}
