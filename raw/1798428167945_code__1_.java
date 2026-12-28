package com.aaa;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.text.TextUtils;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class ZeroxFloatingService extends Service {

    private static final String PREFS_PASTED = "zerox_kingmods_pasted_files";
    private static final String PREFS_BACKUP = "zerox_kingmods_file_backups";
    private static final String PREFS_SECURITY = "zerox_kingmods_security";
    private static final String PREFS_BRANDING = "zerox_mode_cache";
    private static final String ZEROX_BACKUP_ROOT = "/storage/emulated/0/ZEROX_BACKUP";
    private static final String ZEROX_CACHE_DIR = "/storage/emulated/0/data/user/0/com.anlowjosjis/cache/";
    private static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";
    private static final int SHIZUKU_REQ_CODE = 1001;

    private static final String MSG_OPEN_GAME_TWICE = "Pehle Free Fire Max ko do bar login karo fir button ko on karo";

    private static final long ANTI_CHEAT_INTERVAL_MS = 250L;
    private static final long POST_PASTE_GUARD_WARMUP_MS = 400L;

    private static final int PANEL_WIDTH_DP = 292;
    private static final int PANEL_MAX_HEIGHT_DP = 236;

    // Demo HTML v6 default fallback palette
    private static final int DEFAULT_PRIMARY_COLOR = Color.parseColor("#1F8BFF");
    private static final int DEFAULT_SECONDARY_COLOR = Color.parseColor("#68D0FF");
    private static final int DEFAULT_BG_COLOR = Color.parseColor("#050505");
    private static final int DEFAULT_CARD_COLOR = Color.parseColor("#090C12");
    private static final int DEFAULT_TEXT_COLOR = Color.parseColor("#EEF6FF");
    private static final int DEFAULT_MUTED_COLOR = Color.parseColor("#8FA6C2");

    private static final class ShizukuResult {
        final boolean ok;
        final int exitCode;
        final String text;

        ShizukuResult(boolean ok, int exitCode, String text) {
            this.ok = ok;
            this.exitCode = exitCode;
            this.text = text == null ? "" : text.trim();
        }
    }

    private static final class LocalShizukuRunner {
        private long lastPromptMs = 0L;

        boolean isInstalled(Context context) {
            try {
                context.getPackageManager().getPackageInfo(SHIZUKU_PACKAGE, 0);
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        boolean isBinderReady() {
            try {
                if (!Shizuku.pingBinder()) return false;
                return !Shizuku.isPreV11() && Shizuku.getVersion() >= 11;
            } catch (Throwable ignored) {
                return false;
            }
        }

        boolean hasPermission() {
            try {
                return isBinderReady() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
            } catch (Throwable ignored) {
                return false;
            }
        }

        void requestPermissionIfNeeded() {
            try {
                if (!isBinderReady()) return;
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return;
                long now = System.currentTimeMillis();
                if (now - lastPromptMs >= 1500L) {
                    lastPromptMs = now;
                    Shizuku.requestPermission(SHIZUKU_REQ_CODE);
                }
            } catch (Throwable ignored) {
            }
        }

        ShizukuResult runDetailed(String command) {
            return exec(command, 300, false);
        }

        ShizukuResult runStdout(String command) {
            return exec(command, 262144, true);
        }

        private ShizukuResult exec(String command, int maxChars, boolean preferStdout) {
            try {
                if (!Shizuku.pingBinder()) {
                    return new ShizukuResult(false, -1, "Shizuku not running");
                }
                if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                    return new ShizukuResult(false, -1, "Shizuku permission denied");
                }
                String[] cmd = new String[]{"sh", "-c", command};
                Method newProcess = Shizuku.class.getDeclaredMethod(
                        "newProcess",
                        String[].class, String[].class, String.class);
                newProcess.setAccessible(true);
                Process process = (Process) newProcess.invoke(null, cmd, null, null);
                if (process == null) {
                    return new ShizukuResult(false, -1, "Failed to start Shizuku shell");
                }

                String out = readStream(process.getInputStream(), maxChars, preferStdout);
                String err = readStream(process.getErrorStream(), 300, false);
                int code = process.waitFor();
                String msg = preferStdout
                        ? (code == 0 ? out : (!err.isEmpty() ? err : out))
                        : (!err.isEmpty() ? err : out);
                return new ShizukuResult(code == 0, code, msg);
            } catch (Throwable t) {
                return new ShizukuResult(false, -1, t.getMessage());
            }
        }

        private static String readStream(InputStream is, int maxChars, boolean preserveNewlines) {
            StringBuilder sb = new StringBuilder();
            BufferedReader reader = null;
            try {
                reader = new BufferedReader(new InputStreamReader(is));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (sb.length() < maxChars) {
                        if (sb.length() > 0) sb.append(preserveNewlines ? '\n' : ' ');
                        sb.append(preserveNewlines ? line : line.trim());
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (reader != null) {
                    try { reader.close(); } catch (Throwable ignored) {}
                }
            }
            return sb.toString().trim();
        }
    }

    private static final class NetworkMeshShiftView extends View {
        private static final class MeshNode {
            float x;
            float y;
            float vx;
            float vy;
            float orbitR;
            float phase;
            float radius;
        }

        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glitchPaint = new Paint();
        private final List<MeshNode> nodes = new ArrayList<MeshNode>();
        private final Random random = new Random();

        private float angleShift = 0f;
        private boolean activeBoost = false;
        private boolean glitchBurst = false;
        private boolean initialized = false;
        private int primaryColor = DEFAULT_PRIMARY_COLOR;
        private int secondaryColor = DEFAULT_SECONDARY_COLOR;
        private int nodeCount;

        NetworkMeshShiftView(Context context) {
            this(context, 18);
        }

        NetworkMeshShiftView(Context context, int nodeCount) {
            super(context);
            this.nodeCount = Math.max(8, nodeCount);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(0.95f);
            nodePaint.setStyle(Paint.Style.FILL);
            glitchPaint.setStyle(Paint.Style.FILL);
        }

        void setColors(int primary, int secondary) {
            this.primaryColor = primary;
            this.secondaryColor = secondary;
            invalidate();
        }

        void setActiveBoost(boolean active) {
            this.activeBoost = active;
            invalidate();
        }

        void setGlitchBurst(boolean glitch) {
            this.glitchBurst = false;
            invalidate();
        }

        private void ensureNodes(int w, int h) {
            if (w <= 0 || h <= 0) return;
            if (!initialized || nodes.isEmpty()) {
                nodes.clear();
                for (int i = 0; i < nodeCount; i++) {
                    MeshNode n = new MeshNode();
                    n.x = random.nextFloat() * w;
                    n.y = random.nextFloat() * h;
                    n.vx = (random.nextFloat() - 0.5f) * 0.75f;
                    n.vy = (random.nextFloat() - 0.5f) * 0.75f;
                    n.orbitR = 4f + (i % 4) * 2.8f;
                    n.phase = random.nextFloat() * (float) (Math.PI * 2);
                    n.radius = 1.4f + (i % 3) * 0.65f;
                    nodes.add(n);
                }
                initialized = true;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            ensureNodes(w, h);

            float speed = glitchBurst ? 3.8f : (activeBoost ? 1.85f : 1.0f);
            angleShift += 0.014f * speed;

            int sr = Color.red(secondaryColor);
            int sg = Color.green(secondaryColor);
            int sb = Color.blue(secondaryColor);
            int pr = Color.red(primaryColor);
            int pg = Color.green(primaryColor);
            int pb = Color.blue(primaryColor);

            float[] px = new float[nodes.size()];
            float[] py = new float[nodes.size()];

            for (int i = 0; i < nodes.size(); i++) {
                MeshNode n = nodes.get(i);
                n.x += n.vx * speed;
                n.y += n.vy * speed;
                if (n.x < 0f) { n.x = 0f; n.vx = Math.abs(n.vx); }
                if (n.x > w) { n.x = w; n.vx = -Math.abs(n.vx); }
                if (n.y < 0f) { n.y = 0f; n.vy = Math.abs(n.vy); }
                if (n.y > h) { n.y = h; n.vy = -Math.abs(n.vy); }

                px[i] = n.x + (float) Math.cos(angleShift + n.phase) * n.orbitR;
                py[i] = n.y + (float) Math.sin(angleShift + n.phase) * n.orbitR;
            }

            float maxDist = Math.min(96f, Math.max(58f, Math.min(w, h) * 0.56f));
            float baseAlpha = activeBoost ? 0.42f : 0.28f;

            for (int i = 0; i < nodes.size(); i++) {
                for (int j = i + 1; j < nodes.size(); j++) {
                    float dx = px[i] - px[j];
                    float dy = py[i] - py[j];
                    float dist = (float) Math.hypot(dx, dy);
                    if (dist < maxDist) {
                        int a = (int) ((1f - dist / maxDist) * baseAlpha * 255f);
                        linePaint.setColor(Color.argb(Math.max(0, Math.min(255, a)), sr, sg, sb));
                        canvas.drawLine(px[i], py[i], px[j], py[j], linePaint);
                    }
                }
            }

            int dotAlpha = activeBoost ? 195 : 140;
            for (int i = 0; i < nodes.size(); i++) {
                int rCol = (i % 3 == 0) ? Color.rgb(pr, pg, pb) : Color.rgb(sr, sg, sb);
                nodePaint.setColor(Color.argb(dotAlpha, Color.red(rCol), Color.green(rCol), Color.blue(rCol)));
                canvas.drawCircle(px[i], py[i], nodes.get(i).radius, nodePaint);
            }

            if (isShown() && getWindowVisibility() == View.VISIBLE) {
                postInvalidateOnAnimation();
            }
        }
    }

    private static class SwitchConfig {
        String id;
        String name;
        String type;
        String rawUrl;
        String safeRawUrl;
        String fileName;
        String targetPath;
        String searchValue;
        String replaceValue;
        String offSearchValue;
        String offReplaceValue;
        boolean isChecked;

        boolean guardEnabledForThisSwitch = false;
        long guardArmedAtMs = 0L;
        String pastedSha256 = "";
        long pastedSizeBytes = -1L;
        final Set<String> preExistingCopyPaths = new HashSet<String>();
    }

    private WindowManager windowManager;
    private View floatingRootView;
    private WindowManager.LayoutParams layoutParams;

    private LinearLayout floatingMainPanel, floatTopBar, floatCategoryColumn, floatRightContainer;
    private ScrollView rightScrollView, categoryScrollView;
    private ViewGroup minimizedLogoBox;
    private View floatBrandDot;
    private TextView txtFloatTitle, btnFloatMinimize, btnFloatClose, txtMiniLogo, txtFloatFooterMode, txtFloatFooterStatus;
    private ImageView imgCircularMiniLogo;

    private NetworkMeshShiftView panelFullAnimView;
    private NetworkMeshShiftView categoryColumnAnimView;
    private final List<NetworkMeshShiftView> activeRowAnimViews = new ArrayList<NetworkMeshShiftView>();
    private final List<ValueAnimator> textAnimators = new ArrayList<ValueAnimator>();

    private int primaryColor = DEFAULT_PRIMARY_COLOR;
    private int secondaryColor = DEFAULT_SECONDARY_COLOR;
    private int bgColor = DEFAULT_BG_COLOR;
    private int cardColor = DEFAULT_CARD_COLOR;
    private int textColor = DEFAULT_TEXT_COLOR;
    private int mutedColor = DEFAULT_MUTED_COLOR;

    private String currentMode = "SHIZUKU";
    private final LocalShizukuRunner shizukuRunner = new LocalShizukuRunner();
    private String adminTitle = "ZEROX";
    private String adminExpiryText = "ACTIVE";
    private String adminTelegramName = "TELEGRAM";
    private String adminTelegramUrl = "https://t.me";
    private String adminAboutNote = "Center-focused soft white glow with shifting connected network lines.";

    private Map<String, List<SwitchConfig>> categorySwitchesMap = new LinkedHashMap<String, List<SwitchConfig>>();
    private List<String> categoryOrder = new ArrayList<String>();
    private String activeCategory = "AIMBOT";

    private int screenWidth = 1080;
    private int screenHeight = 1920;
    private int touchSlop = 10;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExecutor = Executors.newFixedThreadPool(2);
    private Runnable hideToastRunnable;
    private LinearLayout toastBox;
    private TextView txtToastMsg, txtToastIcon;
    private volatile boolean toastAttachedToWindow = false;

    private TextToSpeech ttsEngine;
    private volatile boolean ttsReady = false;
    private String lastSpokenText = "";
    private long lastSpokenAtMs = 0L;

    private LinearLayout blockedNoticeView;
    private WindowManager.LayoutParams blockedNoticeParams;
    private volatile boolean blockedNoticeAttached = false;

    private volatile boolean isClosingOrBlocked = false;
    private volatile boolean isPerformingAuthorizedFileOp = false;
    private volatile boolean isCleaningUpState = false;
    private volatile boolean viewAttachedToWindow = false;
    private volatile boolean isAnimatingPanelTransition = false;
    private String deviceId = "";
    private String deviceIp = "0.0.0.0";
    private volatile String publicIp = "";
    private String lastLogoUrl = "";

    private final Shizuku.OnRequestPermissionResultListener shizukuPermissionListener =
            new Shizuku.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(int requestCode, int grantResult) {
                    if (requestCode == SHIZUKU_REQ_CODE) {
                        boolean granted = grantResult == PackageManager.PERMISSION_GRANTED;
                        updateFooterStatus(granted ? "SHIZUKU READY" : "SHIZUKU DENIED");
                        showServiceToast(granted, granted ? "Shizuku Permission Granted" : "Shizuku Permission Denied");
                    }
                }
            };

    private final Runnable antiCheatWatcherRunnable = new Runnable() {
        @Override
        public void run() {
            if (isClosingOrBlocked) return;
            runPerSwitchGuardCheckOnce();
            mainHandler.postDelayed(this, ANTI_CHEAT_INTERVAL_MS);
        }
    };

    public static void startZeroxFloating(Context context) {
        if (context == null) return;
        clearLocalBlockFlag(context);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + context.getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return;
        }
        Intent svc = new Intent(context, ZeroxFloatingService.class);
        svc.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startService(svc);
    }

    public static boolean isDeviceBlockedLocally(Context context) {
        return false;
    }

    private static void clearLocalBlockFlag(Context context) {
        try {
            context.getSharedPreferences(PREFS_SECURITY, MODE_PRIVATE)
                    .edit()
                    .putBoolean("device_blocked", false)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private File resolveCacheDirectory() {
        File dir = new File(ZEROX_CACHE_DIR);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    private String resolveCacheDirPath() {
        String p = resolveCacheDirectory().getAbsolutePath();
        return p.endsWith("/") ? p : (p + "/");
    }

    private void makeCircleView(View v) {
        if (v == null) return;
        v.setClipToOutline(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            v.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int w = view.getWidth();
                    int h = view.getHeight();
                    if (w > 0 && h > 0) {
                        outline.setOval(0, 0, w, h);
                    }
                }
            });
            v.invalidateOutline();
        }
    }

    private void clearTextAnimations() {
        for (ValueAnimator anim : textAnimators) {
            if (anim != null) {
                anim.cancel();
            }
        }
        textAnimators.clear();
    }

    private void startCenterCoreGlowAnimation(final TextView tv, final int baseColor, final long durationMs) {
        if (tv == null) return;
        tv.setTextColor(baseColor);
        tv.post(new Runnable() {
            @Override
            public void run() {
                final int width = tv.getWidth();
                if (width <= 0) {
                    tv.setTextColor(baseColor);
                    return;
                }
                final LinearGradient shader = new LinearGradient(
                        0f, 0f, width, 0f,
                        new int[]{
                                baseColor,
                                argbWithAlpha(baseColor, 220),
                                Color.WHITE,
                                argbWithAlpha(baseColor, 220),
                                baseColor
                        },
                        new float[]{0f, 0.30f, 0.50f, 0.70f, 1f},
                        Shader.TileMode.CLAMP
                );
                tv.getPaint().setShader(shader);
                tv.invalidate();

                final Matrix matrix = new Matrix();
                ValueAnimator anim = ValueAnimator.ofFloat(-0.18f, 0.18f);
                anim.setDuration(durationMs);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setRepeatMode(ValueAnimator.REVERSE);
                anim.setInterpolator(new AccelerateDecelerateInterpolator());
                anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator animation) {
                        float shift = (Float) animation.getAnimatedValue();
                        matrix.setTranslate(shift * width, 0f);
                        shader.setLocalMatrix(matrix);
                        tv.invalidate();
                    }
                });
                anim.start();
                textAnimators.add(anim);
            }
        });
    }

    private void startPulseGlowAnimation(final TextView tv, final int colorA, final int colorB, final long durationMs) {
        if (tv == null) return;
        ValueAnimator colorAnim = ValueAnimator.ofObject(new ArgbEvaluator(), colorA, colorB);
        colorAnim.setDuration(durationMs);
        colorAnim.setRepeatCount(ValueAnimator.INFINITE);
        colorAnim.setRepeatMode(ValueAnimator.REVERSE);
        colorAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        colorAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                tv.setTextColor((Integer) animation.getAnimatedValue());
            }
        });
        colorAnim.start();
        textAnimators.add(colorAnim);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        clearLocalBlockFlag(this);
        isClosingOrBlocked = false;
        dismissBlockedFloatingCardIfAny();
        if (windowManager == null) {
            windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        }
        if (toastBox == null && windowManager != null) {
            createServiceToastView();
        }
        if (floatingRootView != null) {
            floatingRootView.setVisibility(View.VISIBLE);
        }
        return super.onStartCommand(intent, flags, startId);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        resolveCacheDirectory();
        deviceId = computeDeviceId();
        deviceIp = getLocalDeviceIp();
        fetchPublicIpAsync();
        initTextToSpeech();
        registerShizukuListenerSafe();
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        currentMode = resolveExecutionModeSafe();

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;
        float d = metrics.density;

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createServiceToastView();

        clearLocalBlockFlag(this);
        isClosingOrBlocked = false;

        floatingRootView = LayoutInflater.from(this).inflate(R.layout.zerox_floating, null);

        int typeFlag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                typeFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
        int estW = (int) (PANEL_WIDTH_DP * d);
        int estH = (int) (PANEL_MAX_HEIGHT_DP * d);
        layoutParams.x = Math.max(0, (screenWidth - estW) / 2);
        layoutParams.y = Math.max(0, (screenHeight - estH) / 2);

        initFloatingViews();
        upgradeMinimizedLogoToCircular();
        attachFullPanelAndCategoryAnimations();
        enforceCompactPanelBounds();
        applyFloatingStyles();
        applyCachedMiniLogo();
        setupDragAndButtons();
        buildDefaultCategories();
        renderCategories();
        renderActiveCategoryContent();

        try {
            windowManager.addView(floatingRootView, layoutParams);
            viewAttachedToWindow = true;
            reclampAfterResize();
        } catch (Throwable ignored) {
            viewAttachedToWindow = false;
        }

        listenToFirebaseFloatingConfigAndBlocks();
        mainHandler.postDelayed(antiCheatWatcherRunnable, ANTI_CHEAT_INTERVAL_MS);
    }

    private String resolveExecutionModeSafe() {
        try {
            String mode = ZeroxEnvManager.getExecutionMode(this);
            if (!TextUtils.isEmpty(mode)) {
                return mode.trim().toUpperCase(Locale.ROOT);
            }
        } catch (Throwable ignored) {
        }
        return "SHIZUKU";
    }

    private void registerShizukuListenerSafe() {
        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener);
        } catch (Throwable ignored) {
        }
    }

    private void unregisterShizukuListenerSafe() {
        try {
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener);
        } catch (Throwable ignored) {
        }
    }

    private void initTextToSpeech() {
        try {
            ttsEngine = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    if (status == TextToSpeech.SUCCESS && ttsEngine != null) {
                        int res = ttsEngine.setLanguage(new Locale("hi", "IN"));
                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                            res = ttsEngine.setLanguage(Locale.US);
                        }
                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                            res = ttsEngine.setLanguage(Locale.getDefault());
                        }
                        ttsEngine.setSpeechRate(1.02f);
                        ttsEngine.setPitch(1.0f);
                        ttsReady = true;
                    }
                }
            });
        } catch (Throwable ignored) {
            ttsReady = false;
        }
    }

    private void speakStatusVoice(final String rawText) {
        if (TextUtils.isEmpty(rawText)) return;
        final String clean = rawText.replace("\n", " ").replace("•", " ").replaceAll("\\s+", " ").trim();
        if (TextUtils.isEmpty(clean)) return;

        long now = System.currentTimeMillis();
        if (clean.equalsIgnoreCase(lastSpokenText) && (now - lastSpokenAtMs) < 1600L) {
            return;
        }
        lastSpokenText = clean;
        lastSpokenAtMs = now;

        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (!ttsReady || ttsEngine == null) return;
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        ttsEngine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "zx_tts_" + System.currentTimeMillis());
                    } else {
                        HashMap<String, String> params = new HashMap<String, String>();
                        params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "zx_tts");
                        //noinspection deprecation
                        ttsEngine.speak(clean, TextToSpeech.QUEUE_FLUSH, params);
                    }
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void updateFooterStatus(final String statusText) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (txtFloatFooterStatus != null && statusText != null) {
                    txtFloatFooterStatus.setText(statusText);
                    startCenterCoreGlowAnimation(txtFloatFooterStatus, secondaryColor, 2600L);
                }
            }
        });
    }

    private void fetchPublicIpAsync() {
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                String[] endpoints = {
                        "https://api.ipify.org",
                        "https://icanhazip.com",
                        "https://checkip.amazonaws.com"
                };
                for (String ep : endpoints) {
                    HttpURLConnection conn = null;
                    BufferedReader br = null;
                    try {
                        conn = (HttpURLConnection) new URL(ep).openConnection();
                        conn.setConnectTimeout(3000);
                        conn.setReadTimeout(3500);
                        conn.setInstanceFollowRedirects(true);
                        if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                            br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                            String line = br.readLine();
                            if (line != null) {
                                String clean = line.trim();
                                if (!TextUtils.isEmpty(clean) && clean.length() <= 64) {
                                    publicIp = clean;
                                    break;
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        try { if (br != null) br.close(); } catch (Throwable ignored) {}
                        if (conn != null) conn.disconnect();
                    }
                }
            }
        });
    }

    private void enforceCompactPanelBounds() {
        if (floatingMainPanel == null || floatingRootView == null) return;
        float d = getResources().getDisplayMetrics().density;
        int maxW = Math.min((int) (PANEL_WIDTH_DP * d), (int) (screenWidth * 0.88f));
        int maxH = Math.min((int) (PANEL_MAX_HEIGHT_DP * d), (int) (screenHeight * 0.45f));

        ViewGroup.LayoutParams lp = floatingMainPanel.getLayoutParams();
        if (lp != null) {
            lp.width = maxW;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            floatingMainPanel.setLayoutParams(lp);
        }
        floatingMainPanel.setMinimumHeight(0);

        int scrollH = Math.max((int) (132 * d), maxH - (int) (66 * d));

        if (categoryScrollView != null) {
            ViewGroup.LayoutParams csLp = categoryScrollView.getLayoutParams();
            if (csLp != null) {
                csLp.height = scrollH;
                categoryScrollView.setLayoutParams(csLp);
            }
            categoryScrollView.setVerticalScrollBarEnabled(false);
            categoryScrollView.setNestedScrollingEnabled(true);
        } else if (floatCategoryColumn != null && floatCategoryColumn.getParent() instanceof ViewGroup) {
            ViewGroup catParent = (ViewGroup) floatCategoryColumn.getParent();
            ViewGroup.LayoutParams cpLp = catParent.getLayoutParams();
            if (cpLp != null) {
                cpLp.height = scrollH;
                catParent.setLayoutParams(cpLp);
            }
        }

        if (rightScrollView != null) {
            ViewGroup.LayoutParams rsLp = rightScrollView.getLayoutParams();
            if (rsLp != null) {
                rsLp.height = scrollH;
                rightScrollView.setLayoutParams(rsLp);
            }
            rightScrollView.setVerticalScrollBarEnabled(true);
            rightScrollView.setNestedScrollingEnabled(true);
            rightScrollView.setFillViewport(false);
            rightScrollView.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return false;
                }
            });
        }
    }

    private boolean isShizukuMode() {
        return "SHIZUKU".equalsIgnoreCase(currentMode);
    }

    private void initFloatingViews() {
        if (floatingRootView == null) return;
        floatingMainPanel = (LinearLayout) floatingRootView.findViewById(R.id.floating_main_panel);
        minimizedLogoBox = floatingRootView.findViewById(R.id.minimized_logo_box);
        floatTopBar = (LinearLayout) floatingRootView.findViewById(R.id.float_top_bar);
        floatBrandDot = floatingRootView.findViewById(R.id.float_brand_dot);
        floatCategoryColumn = (LinearLayout) floatingRootView.findViewById(R.id.float_category_column);
        floatRightContainer = (LinearLayout) floatingRootView.findViewById(R.id.float_right_container);

        View rightScrollViewRaw = floatingRootView.findViewById(R.id.float_right_scroll);
        if (rightScrollViewRaw instanceof ScrollView) {
            rightScrollView = (ScrollView) rightScrollViewRaw;
        }
        View catScrollViewRaw = floatingRootView.findViewById(R.id.float_category_scroll);
        if (catScrollViewRaw instanceof ScrollView) {
            categoryScrollView = (ScrollView) catScrollViewRaw;
        } else if (floatCategoryColumn != null && floatCategoryColumn.getParent() instanceof ScrollView) {
            categoryScrollView = (ScrollView) floatCategoryColumn.getParent();
        }

        txtFloatTitle = (TextView) floatingRootView.findViewById(R.id.txt_float_title);
        btnFloatMinimize = (TextView) floatingRootView.findViewById(R.id.btn_float_minimize);
        btnFloatClose = (TextView) floatingRootView.findViewById(R.id.btn_float_close);
        txtMiniLogo = (TextView) floatingRootView.findViewById(R.id.txt_mini_logo);
        txtFloatFooterMode = (TextView) floatingRootView.findViewById(R.id.txt_float_footer_mode);
        txtFloatFooterStatus = (TextView) floatingRootView.findViewById(R.id.txt_float_footer_status);

        if (txtFloatTitle != null) txtFloatTitle.setText(adminTitle);
        if (txtFloatFooterMode != null) txtFloatFooterMode.setText("MODE: " + currentMode);
        if (txtFloatFooterStatus != null && TextUtils.isEmpty(txtFloatFooterStatus.getText())) {
            txtFloatFooterStatus.setText("READY");
        }
    }

    private void upgradeMinimizedLogoToCircular() {
        if (minimizedLogoBox == null) return;
        float d = getResources().getDisplayMetrics().density;
        int circlePx = (int) (62 * d);

        if (minimizedLogoBox instanceof LinearLayout) {
            ((LinearLayout) minimizedLogoBox).setGravity(Gravity.CENTER);
        }
        minimizedLogoBox.setPadding((int) (4 * d), (int) (4 * d), (int) (4 * d), (int) (4 * d));
        ViewGroup.LayoutParams lp = minimizedLogoBox.getLayoutParams();
        if (lp != null) {
            lp.width = circlePx;
            lp.height = circlePx;
            minimizedLogoBox.setLayoutParams(lp);
        }
        makeCircleView(minimizedLogoBox);

        if (txtMiniLogo != null) {
            txtMiniLogo.setVisibility(View.GONE);
        }

        if (imgCircularMiniLogo == null) {
            imgCircularMiniLogo = new ImageView(this);
            imgCircularMiniLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imgCircularMiniLogo.setImageResource(R.mipmap.ic_launcher);
            int imgPx = (int) (50 * d);
            ViewGroup.LayoutParams imgLp;
            if (minimizedLogoBox instanceof FrameLayout) {
                FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(imgPx, imgPx);
                flp.gravity = Gravity.CENTER;
                imgLp = flp;
            } else {
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(imgPx, imgPx);
                llp.gravity = Gravity.CENTER;
                imgLp = llp;
            }
            minimizedLogoBox.addView(imgCircularMiniLogo, imgLp);
            makeCircleView(imgCircularMiniLogo);
        }
    }

    private void saveCachedMiniLogo(String logoStr) {
        if (TextUtils.isEmpty(logoStr)) return;
        try {
            getSharedPreferences(PREFS_BRANDING, MODE_PRIVATE)
                    .edit()
                    .putString("cached_logo_url", logoStr)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private void applyCachedMiniLogo() {
        try {
            SharedPreferences sp = getSharedPreferences(PREFS_BRANDING, MODE_PRIVATE);
            String cachedLogo = sp.getString("cached_logo_url", "");
            if (!TextUtils.isEmpty(cachedLogo)) {
                loadCircularMiniLogo(cachedLogo);
            }
        } catch (Throwable ignored) {
        }
    }

    private void loadCircularMiniLogo(final String logoStr) {
        if (TextUtils.isEmpty(logoStr)) return;
        if (logoStr.equals(lastLogoUrl) && imgCircularMiniLogo != null && imgCircularMiniLogo.getDrawable() != null) {
            return;
        }
        lastLogoUrl = logoStr;

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap raw = null;

                if (logoStr.startsWith("data:image")) {
                    try {
                        int commaIdx = logoStr.indexOf(',');
                        if (commaIdx > 0) {
                            String base64Part = logoStr.substring(commaIdx + 1).trim();
                            byte[] decoded = Base64.decode(base64Part, Base64.DEFAULT);
                            if (decoded != null && decoded.length > 0) {
                                raw = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                } else {
                    HttpURLConnection conn = null;
                    InputStream is = null;
                    try {
                        URL u = new URL(logoStr);
                        conn = (HttpURLConnection) u.openConnection();
                        conn.setConnectTimeout(4500);
                        conn.setReadTimeout(6000);
                        conn.setDoInput(true);
                        conn.connect();
                        is = conn.getInputStream();
                        raw = BitmapFactory.decodeStream(is);
                    } catch (Throwable ignored) {
                    } finally {
                        try { if (is != null) is.close(); } catch (Throwable ignored) {}
                        if (conn != null) conn.disconnect();
                    }
                }

                if (raw != null) {
                    final Bitmap circ = toCircleBitmap(raw);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (imgCircularMiniLogo != null) {
                                imgCircularMiniLogo.setImageBitmap(circ);
                                imgCircularMiniLogo.setVisibility(View.VISIBLE);
                                makeCircleView(imgCircularMiniLogo);
                                imgCircularMiniLogo.invalidate();
                            }
                            if (minimizedLogoBox != null) {
                                makeCircleView(minimizedLogoBox);
                                minimizedLogoBox.invalidate();
                            }
                        }
                    });
                }
            }
        });
    }

    private static Bitmap toCircleBitmap(Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        Bitmap sq = Bitmap.createBitmap(src, (src.getWidth() - size) / 2, (src.getHeight() - size) / 2, size, size);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(sq, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        c.drawCircle(size / 2f, size / 2f, size / 2f, p);
        return out;
    }

    private void attachFullPanelAndCategoryAnimations() {
        if (floatCategoryColumn != null && floatCategoryColumn.getParent() instanceof ViewGroup) {
            ViewGroup catParent = (ViewGroup) floatCategoryColumn.getParent();
            int idx = catParent.indexOfChild(floatCategoryColumn);
            if (idx >= 0) {
                ViewGroup.LayoutParams oldLp = floatCategoryColumn.getLayoutParams();
                catParent.removeViewAt(idx);

                FrameLayout catWrapper = new FrameLayout(this);
                catWrapper.setLayoutParams(new ViewGroup.LayoutParams(
                        oldLp != null ? oldLp.width : ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ));

                categoryColumnAnimView = new NetworkMeshShiftView(this, 10);
                categoryColumnAnimView.setColors(primaryColor, secondaryColor);
                catWrapper.addView(categoryColumnAnimView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));

                floatCategoryColumn.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ));
                catWrapper.addView(floatCategoryColumn);

                catParent.addView(catWrapper, idx);
            }
        }

        if (floatRightContainer != null && floatRightContainer.getParent() instanceof ViewGroup) {
            ViewGroup rightParent = (ViewGroup) floatRightContainer.getParent();
            int idx = rightParent.indexOfChild(floatRightContainer);
            if (idx >= 0) {
                ViewGroup.LayoutParams oldLp = floatRightContainer.getLayoutParams();
                rightParent.removeViewAt(idx);

                FrameLayout rightWrapper = new FrameLayout(this);
                rightWrapper.setLayoutParams(new ViewGroup.LayoutParams(
                        oldLp != null ? oldLp.width : ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ));

                panelFullAnimView = new NetworkMeshShiftView(this, 16);
                panelFullAnimView.setColors(primaryColor, secondaryColor);
                rightWrapper.addView(panelFullAnimView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));

                floatRightContainer.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ));
                rightWrapper.addView(floatRightContainer);

                rightParent.addView(rightWrapper, idx);
            }
        }
    }

    private void applyFloatingStyles() {
        float d = getResources().getDisplayMetrics().density;

        if (panelFullAnimView != null) {
            panelFullAnimView.setColors(primaryColor, secondaryColor);
        }
        if (categoryColumnAnimView != null) {
            categoryColumnAnimView.setColors(primaryColor, secondaryColor);
        }
        for (NetworkMeshShiftView rv : activeRowAnimViews) {
            if (rv != null) {
                rv.setColors(primaryColor, secondaryColor);
            }
        }

        if (floatBrandDot != null) {
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(secondaryColor);
            floatBrandDot.setBackground(dotBg);
        }

        if (floatingMainPanel != null) {
            GradientDrawable panelBg = new GradientDrawable();
            panelBg.setShape(GradientDrawable.RECTANGLE);
            panelBg.setColor(argbWithAlpha(bgColor, 248));
            panelBg.setStroke((int) (1.8f * d), argbWithAlpha(secondaryColor, 185));
            panelBg.setCornerRadius(20 * d);
            floatingMainPanel.setBackground(panelBg);
        }

        if (floatTopBar != null) {
            GradientDrawable topBg = new GradientDrawable();
            topBg.setShape(GradientDrawable.RECTANGLE);
            topBg.setColor(argbWithAlpha(cardColor, 225));
            floatTopBar.setBackground(topBg);
        }

        if (minimizedLogoBox != null) {
            GradientDrawable miniCircleBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{argbWithAlpha(secondaryColor, 240), argbWithAlpha(primaryColor, 245)}
            );
            miniCircleBg.setShape(GradientDrawable.OVAL);
            miniCircleBg.setStroke((int) (2.2f * d), secondaryColor);
            minimizedLogoBox.setBackground(miniCircleBg);
            makeCircleView(minimizedLogoBox);
        }

        if (btnFloatMinimize != null && btnFloatClose != null) {
            GradientDrawable minBtn = new GradientDrawable();
            minBtn.setShape(GradientDrawable.RECTANGLE);
            minBtn.setColor(Color.parseColor("#E60E1218"));
            minBtn.setStroke((int) (1.2f * d), argbWithAlpha(secondaryColor, 140));
            minBtn.setCornerRadius(8 * d);
            btnFloatMinimize.setBackground(minBtn);
            btnFloatMinimize.setTextColor(secondaryColor);

            GradientDrawable closeBtn = new GradientDrawable();
            closeBtn.setShape(GradientDrawable.RECTANGLE);
            closeBtn.setColor(Color.parseColor("#CC2A1214"));
            closeBtn.setStroke((int) (1.2f * d), Color.parseColor("#FF7A7A"));
            closeBtn.setCornerRadius(8 * d);
            btnFloatClose.setBackground(closeBtn);
            btnFloatClose.setTextColor(Color.parseColor("#FF9B9B"));
        }

        if (txtFloatTitle != null) {
            startCenterCoreGlowAnimation(txtFloatTitle, secondaryColor, 3200L);
        }
        if (txtFloatFooterMode != null) {
            txtFloatFooterMode.setTextColor(mutedColor);
        }
        if (txtFloatFooterStatus != null) {
            startCenterCoreGlowAnimation(txtFloatFooterStatus, secondaryColor, 2800L);
        }

        if (toastBox != null) {
            GradientDrawable tBg = new GradientDrawable();
            tBg.setShape(GradientDrawable.RECTANGLE);
            tBg.setColor(Color.parseColor("#F4080C12"));
            tBg.setStroke((int) (1.6f * d), secondaryColor);
            tBg.setCornerRadius(12 * d);
            toastBox.setBackground(tBg);
        }
    }

    private static int argbWithAlpha(int color, int alpha) {
        return Color.argb(
                Math.max(0, Math.min(255, alpha)),
                Color.red(color),
                Color.green(color),
                Color.blue(color)
        );
    }

    private void animateMinimizeToLogo() {
        if (floatingMainPanel == null || minimizedLogoBox == null || isAnimatingPanelTransition) return;
        isAnimatingPanelTransition = true;

        clearTextAnimations();
        floatingMainPanel.animate()
                .scaleX(0.18f)
                .scaleY(0.18f)
                .alpha(0f)
                .setDuration(250L)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        floatingMainPanel.setVisibility(View.GONE);
                        floatingMainPanel.setScaleX(1f);
                        floatingMainPanel.setScaleY(1f);
                        floatingMainPanel.setAlpha(1f);

                        minimizedLogoBox.setScaleX(0.32f);
                        minimizedLogoBox.setScaleY(0.32f);
                        minimizedLogoBox.setAlpha(0f);
                        minimizedLogoBox.setVisibility(View.VISIBLE);
                        if (imgCircularMiniLogo != null) {
                            imgCircularMiniLogo.setVisibility(View.VISIBLE);
                            makeCircleView(imgCircularMiniLogo);
                        }
                        makeCircleView(minimizedLogoBox);
                        reclampAfterResize();

                        minimizedLogoBox.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .alpha(1f)
                                .setDuration(260L)
                                .setInterpolator(new OvershootInterpolator(1.25f))
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        isAnimatingPanelTransition = false;
                                    }
                                })
                                .start();
                    }
                })
                .start();
    }

    private void animateExpandFromLogo() {
        if (floatingMainPanel == null || minimizedLogoBox == null || isAnimatingPanelTransition) return;
        isAnimatingPanelTransition = true;

        minimizedLogoBox.animate()
                .scaleX(0.45f)
                .scaleY(0.45f)
                .alpha(0f)
                .setDuration(150L)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        minimizedLogoBox.setVisibility(View.GONE);
                        minimizedLogoBox.setScaleX(1f);
                        minimizedLogoBox.setScaleY(1f);
                        minimizedLogoBox.setAlpha(1f);

                        enforceCompactPanelBounds();
                        applyFloatingStyles();
                        renderCategories();
                        renderActiveCategoryContent();

                        floatingMainPanel.setScaleX(0.24f);
                        floatingMainPanel.setScaleY(0.24f);
                        floatingMainPanel.setAlpha(0f);
                        floatingMainPanel.setVisibility(View.VISIBLE);
                        reclampAfterResize();

                        floatingMainPanel.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .alpha(1f)
                                .setDuration(280L)
                                .setInterpolator(new OvershootInterpolator(1.12f))
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        isAnimatingPanelTransition = false;
                                    }
                                })
                                .start();
                    }
                })
                .start();
    }

    private void setupDragAndButtons() {
        View.OnTouchListener dragListener = new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            private boolean moved = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (layoutParams == null || floatingRootView == null) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = layoutParams.x;
                        initialY = layoutParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - initialTouchX);
                        int dy = (int) (event.getRawY() - initialTouchY);
                        if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                            moved = true;
                        }

                        int viewW = floatingRootView.getWidth() > 0 ? floatingRootView.getWidth() : 260;
                        int viewH = floatingRootView.getHeight() > 0 ? floatingRootView.getHeight() : 200;

                        int clampedX = Math.max(0, Math.min(screenWidth - viewW, initialX + dx));
                        int clampedY = Math.max(0, Math.min(screenHeight - viewH, initialY + dy));

                        layoutParams.x = clampedX;
                        layoutParams.y = clampedY;
                        safeUpdateViewLayout(floatingRootView, layoutParams);
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!moved && v == minimizedLogoBox) {
                            animateExpandFromLogo();
                        }
                        return true;
                }
                return false;
            }
        };

        if (floatTopBar != null) floatTopBar.setOnTouchListener(dragListener);
        if (minimizedLogoBox != null) minimizedLogoBox.setOnTouchListener(dragListener);

        if (btnFloatMinimize != null) {
            btnFloatMinimize.setOnTouchListener(null);
            btnFloatMinimize.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    animateMinimizeToLogo();
                }
            });
        }

        if (btnFloatClose != null) {
            btnFloatClose.setOnTouchListener(null);
            btnFloatClose.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    turnOffAllSwitchesAndClose();
                }
            });
        }
    }

    private void safeUpdateViewLayout(View v, ViewGroup.LayoutParams lp) {
        if (v == null || lp == null || !viewAttachedToWindow || windowManager == null) return;
        try {
            windowManager.updateViewLayout(v, lp);
        } catch (Throwable ignored) {
        }
    }

    private void turnOffAllSwitchesAndClose() {
        if (isClosingOrBlocked) {
            try {
                if (floatingRootView != null) floatingRootView.setVisibility(View.GONE);
                stopSelf();
            } catch (Throwable ignored) {
            }
            return;
        }
        isClosingOrBlocked = true;
        mainHandler.removeCallbacks(antiCheatWatcherRunnable);
        clearTextAnimations();

        if (floatingRootView != null) {
            floatingRootView.setVisibility(View.GONE);
        }

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    cleanupAllActiveFilesAndFirebaseNow(false, "CLOSED BY USER");
                } catch (Throwable ignored) {
                } finally {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            stopSelf();
                        }
                    });
                }
            }
        });

        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                stopSelf();
            }
        }, 1800L);
    }

    private void reclampAfterResize() {
        if (floatingRootView == null || !viewAttachedToWindow || isClosingOrBlocked || layoutParams == null) return;
        floatingRootView.post(new Runnable() {
            @Override
            public void run() {
                if (!viewAttachedToWindow || isClosingOrBlocked || layoutParams == null) return;
                int w = floatingRootView.getWidth();
                int h = floatingRootView.getHeight();
                if (w > 0) {
                    layoutParams.x = Math.max(0, Math.min(screenWidth - w, layoutParams.x));
                }
                if (h > 0) {
                    layoutParams.y = Math.max(0, Math.min(screenHeight - h, layoutParams.y));
                }
                safeUpdateViewLayout(floatingRootView, layoutParams);
            }
        });
    }

    private void buildDefaultCategories() {
        categoryOrder.clear();
        categorySwitchesMap.clear();

        categoryOrder.add("AIMBOT");
        categoryOrder.add("LOCATION");
        categoryOrder.add("ABOUT");

        categorySwitchesMap.put("AIMBOT", new ArrayList<SwitchConfig>());
        categorySwitchesMap.put("LOCATION", new ArrayList<SwitchConfig>());
        categorySwitchesMap.put("ABOUT", new ArrayList<SwitchConfig>());
    }

    private void listenToFirebaseFloatingConfigAndBlocks() {
        DatabaseReference rootRef = FirebaseDatabase.getInstance().getReference("Zerox_KingMods");
        rootRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot rootSnap) {
                if (rootSnap == null || !rootSnap.exists() || isClosingOrBlocked) return;

                clearLocalBlockFlag(ZeroxFloatingService.this);
                dismissBlockedFloatingCardIfAny();
                if (txtFloatFooterStatus != null && "BLOCKED".equalsIgnoreCase(txtFloatFooterStatus.getText().toString())) {
                    txtFloatFooterStatus.setText("READY");
                }

                DataSnapshot snap = rootSnap.child("floating_config");
                DataSnapshot themeSnap = rootSnap.child("user_app_theme");
                if (!themeSnap.exists()) {
                    themeSnap = rootSnap.child("theme_config");
                }
                if (!themeSnap.exists()) {
                    themeSnap = snap;
                }
                DataSnapshot appCfg = rootSnap.child("app_config");

                DataSnapshot floatLogoSnap = snap.child("logo_url");
                String logoUrl = firstNonEmpty(
                        getStr(snap, "logo_url"),
                        floatLogoSnap.exists() && floatLogoSnap.getValue() != null ? String.valueOf(floatLogoSnap.getValue()).trim() : "",
                        getStr(appCfg, "logo_url"),
                        getStr(themeSnap, "logo_url"),
                        getStr(rootSnap, "logo_url")
                );
                if (!TextUtils.isEmpty(logoUrl)) {
                    saveCachedMiniLogo(logoUrl);
                    loadCircularMiniLogo(logoUrl);
                }

                String pHex = firstNonEmpty(
                        getStr(themeSnap, "primary_color"),
                        getStr(themeSnap, "accent_color"),
                        getStr(appCfg, "primary_color"),
                        getStr(rootSnap, "primary_color")
                );
                String sHex = firstNonEmpty(
                        getStr(themeSnap, "secondary_color"),
                        getStr(themeSnap, "glow_color"),
                        getStr(appCfg, "secondary_color"),
                        getStr(rootSnap, "secondary_color")
                );
                String bHex = firstNonEmpty(
                        getStr(themeSnap, "bg_color"),
                        getStr(themeSnap, "background_color"),
                        getStr(appCfg, "bg_color"),
                        getStr(rootSnap, "bg_color")
                );
                String cHex = firstNonEmpty(
                        getStr(themeSnap, "card_color"),
                        getStr(themeSnap, "panel_color"),
                        getStr(appCfg, "card_color"),
                        getStr(rootSnap, "card_color")
                );

                primaryColor = parseColorSafe(pHex, DEFAULT_PRIMARY_COLOR);
                secondaryColor = parseColorSafe(sHex, DEFAULT_SECONDARY_COLOR);
                bgColor = parseColorSafe(bHex, DEFAULT_BG_COLOR);
                cardColor = parseColorSafe(cHex, DEFAULT_CARD_COLOR);

                if (snap.exists()) {
                    String titleVal = getStr(snap, "title");
                    String expVal = getStr(snap, "expiry_text");
                    String tgName = getStr(snap, "telegram_name");
                    String tgUrl = getStr(snap, "telegram_url");
                    String aboutVal = getStr(snap, "about_note");

                    if (!titleVal.isEmpty()) {
                        adminTitle = titleVal;
                        if (txtFloatTitle != null) txtFloatTitle.setText(adminTitle);
                    }
                    if (!expVal.isEmpty()) adminExpiryText = expVal;
                    if (!tgName.isEmpty()) adminTelegramName = tgName;
                    if (!tgUrl.isEmpty()) adminTelegramUrl = tgUrl;
                    if (!aboutVal.isEmpty()) adminAboutNote = aboutVal;

                    DataSnapshot modeSnap = snap.child("switches").child(currentMode);
                    Map<String, List<SwitchConfig>> loadedMap = new LinkedHashMap<String, List<SwitchConfig>>();
                    List<String> loadedOrder = new ArrayList<String>();

                    if (modeSnap.exists()) {
                        for (DataSnapshot catSnap : modeSnap.getChildren()) {
                            String catName = catSnap.getKey();
                            if (catName == null || "ABOUT".equalsIgnoreCase(catName)) continue;

                            String upperCat = catName.trim().toUpperCase(Locale.ROOT);
                            loadedOrder.add(upperCat);
                            List<SwitchConfig> list = new ArrayList<SwitchConfig>();

                            for (DataSnapshot swSnap : catSnap.getChildren()) {
                                SwitchConfig sc = new SwitchConfig();
                                sc.id = swSnap.getKey() != null
                                        ? swSnap.getKey().replaceAll("[^a-zA-Z0-9_-]", "_")
                                        : ("sw_" + list.size());
                                sc.name = getFirstNonEmpty(swSnap, "name", "title", "switchName");
                                if (sc.name.isEmpty()) sc.name = sc.id;

                                sc.rawUrl = getFirstNonEmpty(swSnap, "raw_url", "rawUrl", "on_url", "mod_url");
                                sc.safeRawUrl = getFirstNonEmpty(swSnap, "safe_raw_url", "safeRawUrl", "off_url", "save_url");
                                sc.targetPath = getFirstNonEmpty(swSnap, "target_path", "targetPath", "root_path", "rootPath", "file_path", "filePath", "path");
                                sc.fileName = getFirstNonEmpty(swSnap, "file_name", "fileName");
                                if (sc.fileName.isEmpty()) {
                                    sc.fileName = extractFileName(sc.rawUrl, sc.targetPath);
                                }

                                sc.searchValue = getFirstNonEmpty(swSnap, "search_value", "searchValue", "search", "find", "on_search", "onSearch", "hex_search");
                                sc.replaceValue = getFirstNonEmpty(swSnap, "replace_value", "replaceValue", "replace", "on_replace", "onReplace", "hex_replace");
                                sc.offSearchValue = getFirstNonEmpty(swSnap, "off_search_value", "offSearchValue", "off_search", "offSearch");
                                sc.offReplaceValue = getFirstNonEmpty(swSnap, "off_replace_value", "offReplaceValue", "off_replace", "offReplace");

                                String rawType = getFirstNonEmpty(swSnap, "type", "modeType", "switchType", "action_type", "actionType").toUpperCase(Locale.ROOT);
                                if (rawType.contains("HEX")
                                        || rawType.contains("REPLACE")
                                        || rawType.contains("SEARCH")
                                        || rawType.contains("PATCH")
                                        || rawType.contains("MOD")
                                        || rawType.contains("EDIT")
                                        || rawType.contains("BYTE")
                                        || (!sc.searchValue.isEmpty() && sc.rawUrl.isEmpty())) {
                                    sc.type = "HEX_REPLACE";
                                } else {
                                    sc.type = "PASTE_FILE";
                                }

                                SwitchConfig prev = findExistingSwitchAnyCategory(sc.id);
                                if (prev != null) {
                                    sc.isChecked = prev.isChecked;
                                    sc.guardEnabledForThisSwitch = prev.guardEnabledForThisSwitch;
                                    sc.guardArmedAtMs = prev.guardArmedAtMs;
                                    sc.pastedSha256 = prev.pastedSha256;
                                    sc.pastedSizeBytes = prev.pastedSizeBytes;
                                    sc.preExistingCopyPaths.addAll(prev.preExistingCopyPaths);
                                } else if ("HEX_REPLACE".equals(sc.type)) {
                                    sc.isChecked = hasHexBackup(sc.id);
                                    sc.guardEnabledForThisSwitch = sc.isChecked;
                                    sc.guardArmedAtMs = sc.isChecked ? System.currentTimeMillis() : 0L;
                                } else {
                                    sc.isChecked = hasActivePasteState(sc.id);
                                    sc.guardEnabledForThisSwitch = sc.isChecked;
                                    sc.guardArmedAtMs = sc.isChecked ? System.currentTimeMillis() : 0L;
                                    SharedPreferences sp = getSharedPreferences(PREFS_PASTED, MODE_PRIVATE);
                                    sc.pastedSha256 = sp.getString("sha_" + sc.id, "");
                                    sc.pastedSizeBytes = sp.getLong("size_" + sc.id, -1L);
                                }

                                list.add(sc);
                            }
                            loadedMap.put(upperCat, list);
                        }
                    }

                    if (!loadedOrder.isEmpty()) {
                        categoryOrder.clear();
                        categorySwitchesMap.clear();
                        categoryOrder.addAll(loadedOrder);
                        categoryOrder.add("ABOUT");
                        categorySwitchesMap.putAll(loadedMap);
                        categorySwitchesMap.put("ABOUT", new ArrayList<SwitchConfig>());

                        if (!categoryOrder.contains(activeCategory)) {
                            activeCategory = categoryOrder.get(0);
                        }
                    }
                }

                clearTextAnimations();
                applyFloatingStyles();
                enforceCompactPanelBounds();
                renderCategories();
                renderActiveCategoryContent();
                reclampAfterResize();
            }

            @Override
            public void onCancelled(DatabaseError error) {
            }
        });
    }

    private void runPerSwitchGuardCheckOnce() {
    }

    private Set<String> scanExistingCopyPathsFast(List<String> allowedTargets, List<String> fileNames, List<Long> sizes) {
        Set<String> found = new HashSet<String>();
        if (fileNames == null || fileNames.isEmpty()) return found;

        StringBuilder nameExpr = new StringBuilder();
        for (int i = 0; i < fileNames.size(); i++) {
            String fn = fileNames.get(i);
            if (TextUtils.isEmpty(fn)) continue;
            if (nameExpr.length() > 0) nameExpr.append(" -o ");
            nameExpr.append(" -name ").append(quote(fn)).append(" -o -iname ").append(quote(fn)).append(" ");
        }
        if (nameExpr.length() == 0) return found;

        String dirs = "/storage/emulated/0 /sdcard /data/local/tmp";
        String scanCmd = "for d in " + dirs + "; do "
                + "[ -d \"$d\" ] && find \"$d\" -maxdepth 5 \\( " + nameExpr + "\\) 2>/dev/null; "
                + "done";

        String out = execStdoutCommand(scanCmd);
        if (!TextUtils.isEmpty(out)) {
            for (String line : out.split("\\r?\\n")) {
                String p = line.trim();
                if (TextUtils.isEmpty(p)) continue;
                if (p.startsWith(ZEROX_BACKUP_ROOT)) continue;
                if (!isAllowedTargetPath(p, allowedTargets)) {
                    found.add(p);
                }
            }
        }
        return found;
    }

    private void deleteSinglePathNow(String path) {
        if (TextUtils.isEmpty(path)) return;
        try {
            execPrivilegedCommand("rm -rf " + quote(path));
        } catch (Throwable ignored) {
        }
        try {
            File f = new File(path);
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean isAllowedTargetPath(String candidate, List<String> allowedTargets) {
        if (allowedTargets == null || candidate == null) return false;
        String normCand = normalizePathForCompare(candidate);
        for (String t : allowedTargets) {
            if (t != null) {
                if (t.equals(candidate) || normalizePathForCompare(t).equals(normCand)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String normalizePathForCompare(String p) {
        if (p == null) return "";
        String out = p.trim();
        if (out.startsWith("/sdcard/")) {
            out = "/storage/emulated/0/" + out.substring("/sdcard/".length());
        }
        while (out.endsWith("/") && out.length() > 1) {
            out = out.substring(0, out.length() - 1);
        }
        return out;
    }

    private String execStdoutCommand(String cmd) {
        if (isShizukuMode()) {
            try {
                ShizukuResult res = shizukuRunner.runStdout(cmd);
                if (res != null && !TextUtils.isEmpty(res.text)) return res.text;
            } catch (Throwable ignored) {
            }
            return "";
        }

        String[] suBins = {
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/data/adb/magisk/su",
                "/debug_ramdisk/su",
                "su"
        };
        for (String bin : suBins) {
            java.lang.Process p = null;
            try {
                p = Runtime.getRuntime().exec(new String[]{bin, "-c", cmd});
                BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line.trim());
                }
                p.waitFor();
                if (sb.length() > 0) return sb.toString();
            } catch (Exception ignored) {
            } finally {
                if (p != null) p.destroy();
            }
        }
        return "";
    }

    private void deleteCopiedFilesFirstThenTargetBeforeBlock() {
        List<String> targetPaths = new ArrayList<String>();
        List<String> backupPaths = new ArrayList<String>();
        List<String> trackedNames = new ArrayList<String>();
        List<Long> trackedSizes = new ArrayList<Long>();
        Set<String> ignoredPreExisting = new HashSet<String>();

        for (Map.Entry<String, List<SwitchConfig>> entry : categorySwitchesMap.entrySet()) {
            List<SwitchConfig> list = entry.getValue();
            if (list == null) continue;
            for (SwitchConfig sc : list) {
                sc.isChecked = false;
                sc.guardEnabledForThisSwitch = false;
                sc.guardArmedAtMs = 0L;
                ignoredPreExisting.addAll(sc.preExistingCopyPaths);
                String fullTarget = resolveTargetFilePath(sc, sc.rawUrl != null ? sc.rawUrl.trim() : "");
                String fName = (sc.fileName != null && !sc.fileName.trim().isEmpty())
                        ? sc.fileName.trim()
                        : extractFileName(sc.rawUrl, fullTarget);
                if (!TextUtils.isEmpty(fullTarget) && !targetPaths.contains(fullTarget)) {
                    targetPaths.add(fullTarget);
                }
                if (!TextUtils.isEmpty(fName) && !trackedNames.contains(fName)) {
                    trackedNames.add(fName);
                }
                if (sc.pastedSizeBytes > 0 && !trackedSizes.contains(sc.pastedSizeBytes)) {
                    trackedSizes.add(sc.pastedSizeBytes);
                }
                String bFile = resolveSwitchBackupDir(sc) + "/" + fName;
                if (!backupPaths.contains(bFile)) {
                    backupPaths.add(bFile);
                }
            }
        }

        SharedPreferences sp = getSharedPreferences(PREFS_PASTED, MODE_PRIVATE);
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getKey() != null && e.getKey().startsWith("target_") && e.getValue() instanceof String) {
                String t = ((String) e.getValue()).trim();
                if (!TextUtils.isEmpty(t) && !targetPaths.contains(t)) {
                    targetPaths.add(t);
                }
            }
        }

        Set<String> currentCopies = scanExistingCopyPathsFast(targetPaths, trackedNames, trackedSizes);
        for (String copyPath : currentCopies) {
            if (!ignoredPreExisting.contains(copyPath)) {
                deleteSinglePathNow(copyPath);
            }
        }

        StringBuilder rmTargetAndBackupCmd = new StringBuilder();
        for (String p : targetPaths) {
            rmTargetAndBackupCmd.append("rm -f ").append(quote(p)).append("; rm -rf ").append(quote(p)).append("; ");
        }
        for (String b : backupPaths) {
            rmTargetAndBackupCmd.append("rm -f ").append(quote(b)).append("; rm -rf ").append(quote(b)).append("; ");
        }
        rmTargetAndBackupCmd.append("rm -rf ").append(quote(ZEROX_BACKUP_ROOT));

        try {
            execPrivilegedCommand(rmTargetAndBackupCmd.toString());
        } catch (Throwable ignored) {
        }

        for (String p : targetPaths) {
            try {
                File f = new File(p);
                if (f.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            } catch (Throwable ignored) {
            }
        }

        try {
            getSharedPreferences(PREFS_PASTED, MODE_PRIVATE).edit().clear().apply();
            getSharedPreferences(PREFS_BACKUP, MODE_PRIVATE).edit().clear().apply();
        } catch (Throwable ignored) {
        }
    }

    private void cleanupAllActiveFilesAndFirebaseNow(boolean removeFirebaseBlockedToo, String reason) {
        if (isCleaningUpState) return;
        isCleaningUpState = true;
        try {
            deleteCopiedFilesFirstThenTargetBeforeBlock();

            try {
                DatabaseReference baseRef = FirebaseDatabase.getInstance().getReference("Zerox_KingMods");
                baseRef.child("pasted_files").child(deviceId).removeValue();
                baseRef.child("active_pastes").child(deviceId).removeValue();
                for (String key : buildIpKeys()) {
                    baseRef.child("pasted_files").child(key).removeValue();
                    baseRef.child("active_pastes").child(key).removeValue();
                }
                if (removeFirebaseBlockedToo) {
                    baseRef.child("blocked_devices").child(deviceId).removeValue();
                    for (String key : buildIpKeys()) {
                        baseRef.child("blocked_devices").child(key).removeValue();
                    }
                }
            } catch (Throwable ignored) {
            }
        } finally {
            isCleaningUpState = false;
        }
    }

    private void dismissBlockedFloatingCardIfAny() {
        if (blockedNoticeView != null) {
            blockedNoticeView.setVisibility(View.GONE);
            if (blockedNoticeAttached && windowManager != null) {
                try {
                    windowManager.removeView(blockedNoticeView);
                } catch (Throwable ignored) {
                }
                blockedNoticeAttached = false;
            }
        }
    }

    private List<String> buildIpKeys() {
        List<String> keys = new ArrayList<String>();
        String[] candidates = {publicIp, deviceIp};
        for (String ip : candidates) {
            if (TextUtils.isEmpty(ip) || "0.0.0.0".equals(ip.trim())) continue;
            String clean = ip.trim();
            String safe = clean.replace(".", "_").replace(":", "_");
            addUnique(keys, "ip_" + safe);
            addUnique(keys, safe);
            addUnique(keys, clean);
        }
        return keys;
    }

    private static void addUnique(List<String> list, String item) {
        if (TextUtils.isEmpty(item)) return;
        for (String s : list) {
            if (s.equalsIgnoreCase(item)) return;
        }
        list.add(item);
    }

    private long getRemoteFileSizeBytes(String path) {
        String cmd = "wc -c < " + quote(path) + " 2>/dev/null";
        String out = execStdoutCommand(cmd).trim();
        try {
            if (out.matches("\\d+")) {
                return Long.parseLong(out);
            }
        } catch (Throwable ignored) {
        }
        return -1L;
    }

    private String computeDeviceId() {
        String androidId = "";
        try {
            androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Throwable ignored) {
        }
        String raw = (androidId != null ? androidId : "") + "|"
                + (Build.MANUFACTURER != null ? Build.MANUFACTURER : "") + "|"
                + (Build.MODEL != null ? Build.MODEL : "") + "|"
                + (Build.BOARD != null ? Build.BOARD : "");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("dev_");
            for (int i = 0; i < Math.min(10, digest.length); i++) {
                sb.append(String.format(Locale.ROOT, "%02x", digest[i]));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "dev_" + Math.abs(raw.hashCode());
        }
    }

    private static String getLocalDeviceIp() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            if (ifaces == null) return "0.0.0.0";
            for (NetworkInterface ni : Collections.list(ifaces)) {
                if (ni.isLoopback() || !ni.isUp()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        String host = addr.getHostAddress();
                        if (!TextUtils.isEmpty(host)) return host;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "0.0.0.0";
    }

    private SwitchConfig findExistingSwitchAnyCategory(String id) {
        if (id == null) return null;
        for (List<SwitchConfig> existing : categorySwitchesMap.values()) {
            if (existing == null) continue;
            for (SwitchConfig c : existing) {
                if (id.equals(c.id)) return c;
            }
        }
        return null;
    }

    private void renderCategories() {
        if (floatCategoryColumn == null) return;
        floatCategoryColumn.removeAllViews();
        float d = getResources().getDisplayMetrics().density;

        for (final String cat : categoryOrder) {
            TextView tv = new TextView(this);
            tv.setText(cat);
            tv.setTextSize(10.5f);
            tv.setMaxLines(1);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
            tv.setPadding((int) (8 * d), (int) (7 * d), (int) (8 * d), (int) (7 * d));

            boolean isSelected = cat.equals(activeCategory);
            tv.setTextColor(isSelected ? secondaryColor : mutedColor);

            GradientDrawable itemBg = new GradientDrawable();
            itemBg.setShape(GradientDrawable.RECTANGLE);
            itemBg.setCornerRadius(10 * d);
            if (isSelected) {
                itemBg.setColor(argbWithAlpha(primaryColor, 44));
                itemBg.setStroke((int) (1.6f * d), argbWithAlpha(secondaryColor, 200));
            } else {
                itemBg.setColor(Color.parseColor("#B8080B10"));
                itemBg.setStroke((int) (1.1f * d), Color.parseColor("#24FFFFFF"));
            }
            tv.setBackground(itemBg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (5 * d);
            tv.setLayoutParams(lp);

            if (isSelected) {
                startCenterCoreGlowAnimation(tv, secondaryColor, 3000L);
            }

            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activeCategory = cat;
                    clearTextAnimations();
                    applyFloatingStyles();
                    renderCategories();
                    renderActiveCategoryContent();
                    if (rightScrollView != null) {
                        rightScrollView.scrollTo(0, 0);
                    }
                    reclampAfterResize();
                }
            });

            floatCategoryColumn.addView(tv);
        }
    }

    private void renderActiveCategoryContent() {
        if (floatRightContainer == null) return;
        floatRightContainer.removeAllViews();
        activeRowAnimViews.clear();
        final float density = getResources().getDisplayMetrics().density;

        if ("ABOUT".equalsIgnoreCase(activeCategory)) {
            LinearLayout aboutBox = new LinearLayout(this);
            aboutBox.setOrientation(LinearLayout.VERTICAL);
            aboutBox.setPadding((int) (10 * density), (int) (10 * density), (int) (10 * density), (int) (10 * density));
            GradientDrawable aboutBg = new GradientDrawable();
            aboutBg.setShape(GradientDrawable.RECTANGLE);
            aboutBg.setColor(Color.parseColor("#C8090C12"));
            aboutBg.setStroke((int) (1.4f * density), argbWithAlpha(secondaryColor, 130));
            aboutBg.setCornerRadius(12 * density);
            aboutBox.setBackground(aboutBg);

            TextView expTv = new TextView(this);
            expTv.setText("STATUS : " + adminExpiryText);
            expTv.setTextColor(secondaryColor);
            expTv.setTextSize(11f);
            expTv.setTypeface(expTv.getTypeface(), android.graphics.Typeface.BOLD);
            aboutBox.addView(expTv);
            startCenterCoreGlowAnimation(expTv, secondaryColor, 3100L);

            TextView noteTv = new TextView(this);
            noteTv.setText(adminAboutNote);
            noteTv.setTextColor(textColor);
            noteTv.setTextSize(10.5f);
            LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            noteLp.topMargin = (int) (5 * density);
            noteTv.setLayoutParams(noteLp);
            aboutBox.addView(noteTv);

            Button tgBtn = new Button(this);
            tgBtn.setText(adminTelegramName);
            tgBtn.setTextColor(Color.parseColor("#040912"));
            tgBtn.setTextSize(10.5f);
            tgBtn.setTypeface(tgBtn.getTypeface(), android.graphics.Typeface.BOLD);

            GradientDrawable btnBg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{primaryColor, secondaryColor}
            );
            btnBg.setShape(GradientDrawable.RECTANGLE);
            btnBg.setStroke((int) (1.2f * density), Color.WHITE);
            btnBg.setCornerRadius(10 * density);
            tgBtn.setBackground(btnBg);

            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (32 * density));
            btnLp.topMargin = (int) (8 * density);
            tgBtn.setLayoutParams(btnLp);

            tgBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        String clean = adminTelegramUrl.trim();
                        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                            clean = "https://" + clean;
                        }
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(clean));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception ignored) {
                    }
                }
            });
            aboutBox.addView(tgBtn);
            floatRightContainer.addView(aboutBox);
            return;
        }

        List<SwitchConfig> switches = categorySwitchesMap.get(activeCategory);
        if (switches == null || switches.isEmpty()) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText("NO SWITCHES ADDED");
            emptyTv.setTextColor(mutedColor);
            emptyTv.setTextSize(10.5f);
            emptyTv.setTypeface(emptyTv.getTypeface(), android.graphics.Typeface.BOLD);
            emptyTv.setPadding(0, (int) (6 * density), 0, (int) (6 * density));
            floatRightContainer.addView(emptyTv);
            startPulseGlowAnimation(emptyTv, mutedColor, secondaryColor, 1400L);
            return;
        }

        for (int i = 0; i < switches.size(); i++) {
            final SwitchConfig sc = switches.get(i);
            FrameLayout rowContainer = new FrameLayout(this);
            LinearLayout.LayoutParams containerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            containerLp.bottomMargin = (i < switches.size() - 1) ? (int) (6 * density) : 0;
            rowContainer.setLayoutParams(containerLp);

            final GradientDrawable rowCardBg = new GradientDrawable();
            rowCardBg.setShape(GradientDrawable.RECTANGLE);
            rowCardBg.setColor(sc.isChecked ? Color.parseColor("#D810223A") : Color.parseColor("#B8090C12"));
            rowCardBg.setStroke((int) (1.5f * density), sc.isChecked ? secondaryColor : Color.parseColor("#24FFFFFF"));
            rowCardBg.setCornerRadius(12 * density);
            rowContainer.setBackground(rowCardBg);

            final NetworkMeshShiftView animView = new NetworkMeshShiftView(this, 10);
            animView.setColors(primaryColor, secondaryColor);
            animView.setActiveBoost(sc.isChecked);
            activeRowAnimViews.add(animView);

            FrameLayout.LayoutParams animLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            animView.setLayoutParams(animLp);
            rowContainer.addView(animView);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding((int) (10 * density), (int) (7 * density), (int) (9 * density), (int) (7 * density));
            FrameLayout.LayoutParams rowLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            row.setLayoutParams(rowLp);

            final TextView nameTv = new TextView(this);
            nameTv.setText(sc.name);
            nameTv.setTextColor(sc.isChecked ? secondaryColor : textColor);
            nameTv.setTextSize(11.2f);
            nameTv.setMaxLines(1);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setTypeface(nameTv.getTypeface(), android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nameTv.setLayoutParams(nameLp);

            if (sc.isChecked) {
                startCenterCoreGlowAnimation(nameTv, secondaryColor, 2800L);
            }

            final Switch sw = new Switch(this);
            sw.setChecked(sc.isChecked);
            styleSwitch(sw, sc.isChecked);

            sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    sc.isChecked = isChecked;
                    styleSwitch(sw, isChecked);
                    animView.setActiveBoost(isChecked);
                    rowCardBg.setColor(isChecked ? Color.parseColor("#D810223A") : Color.parseColor("#B8090C12"));
                    rowCardBg.setStroke((int) (1.5f * density), isChecked ? secondaryColor : Color.parseColor("#24FFFFFF"));
                    if (isChecked) {
                        startCenterCoreGlowAnimation(nameTv, secondaryColor, 2800L);
                    } else {
                        nameTv.getPaint().setShader(null);
                        nameTv.setTextColor(textColor);
                        nameTv.invalidate();
                    }
                    executeSwitchAction(sc, sw, animView, isChecked);
                }
            });

            row.addView(nameTv);
            row.addView(sw);
            rowContainer.addView(row);
            floatRightContainer.addView(rowContainer);
        }
    }

    private void styleSwitch(Switch sw, boolean checked) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int thumbColor = checked ? Color.parseColor("#050505") : textColor;
            int trackColor = checked ? secondaryColor : Color.parseColor("#662A323E");
            if (sw.getThumbDrawable() != null) {
                sw.getThumbDrawable().setTint(thumbColor);
            }
            if (sw.getTrackDrawable() != null) {
                sw.getTrackDrawable().setTint(trackColor);
            }
        }
    }

    private void revertSwitchUiOnError(final SwitchConfig sc, final Switch sw, final NetworkMeshShiftView animView, final boolean revertChecked) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                sc.isChecked = revertChecked;
                if (!revertChecked) {
                    sc.guardEnabledForThisSwitch = false;
                    sc.guardArmedAtMs = 0L;
                    sc.preExistingCopyPaths.clear();
                }
                if (animView != null) {
                    animView.setActiveBoost(revertChecked);
                }
                sw.setOnCheckedChangeListener(null);
                sw.setChecked(revertChecked);
                styleSwitch(sw, revertChecked);
                sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        sc.isChecked = isChecked;
                        styleSwitch(sw, isChecked);
                        if (animView != null) {
                            animView.setActiveBoost(isChecked);
                        }
                        executeSwitchAction(sc, sw, animView, isChecked);
                    }
                });
            }
        });
    }

    private void executeSwitchAction(final SwitchConfig sc, final Switch sw, final NetworkMeshShiftView animView, final boolean turnOn) {
        if (!turnOn) {
            sc.guardEnabledForThisSwitch = false;
            sc.guardArmedAtMs = 0L;
            sc.preExistingCopyPaths.clear();
        }
        isPerformingAuthorizedFileOp = true;
        speakStatusVoice(sc.name + (turnOn ? " ON" : " OFF"));

        if ("HEX_REPLACE".equalsIgnoreCase(sc.type)) {
            if (turnOn) {
                applyHexSearchReplaceWithBackup(sc, sw, animView);
            } else {
                revertHexSearchReplace(sc, sw, animView);
            }
        } else {
            if (turnOn) {
                applyPasteFileAction(sc, sw, animView);
            } else {
                revertPasteFileAction(sc, sw, animView);
            }
        }
    }

    private String resolveTargetFilePath(SwitchConfig sc, String fallbackUrl) {
        String dir = sc.targetPath != null ? sc.targetPath.trim() : "";
        String fName = (sc.fileName != null && !sc.fileName.trim().isEmpty())
                ? sc.fileName.trim()
                : extractFileName(fallbackUrl, dir);
        if (dir.endsWith("/" + fName)) {
            return dir;
        }
        return dir.endsWith("/") ? (dir + fName) : (dir + "/" + fName);
    }

    private String resolveSwitchBackupDir(SwitchConfig sc) {
        String safeId = (sc.id != null && !sc.id.trim().isEmpty()) ? sc.id.trim() : "default_sw";
        return ZEROX_BACKUP_ROOT + "/" + safeId;
    }

    private String shortWorkTag(SwitchConfig sc, String prefix) {
        String rawId = (sc != null && sc.id != null) ? sc.id : "sw";
        String cleanId = rawId.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (cleanId.length() > 14) cleanId = cleanId.substring(0, 14);
        String h = Integer.toHexString((rawId + "|" + (sc != null ? sc.fileName : "")).hashCode());
        return prefix + cleanId + "_" + h;
    }

    private void applyHexSearchReplaceWithBackup(final SwitchConfig sc, final Switch sw, final NetworkMeshShiftView animView) {
        if (sc.targetPath == null || sc.targetPath.trim().isEmpty()
                || sc.searchValue == null || sc.searchValue.isEmpty()) {
            isPerformingAuthorizedFileOp = false;
            revertSwitchUiOnError(sc, sw, animView, false);
            updateFooterStatus("ERROR");
            String err = "Target Path or Search Value Missing";
            showServiceToast(false, sc.name + " : " + err);
            speakStatusVoice("Error: " + err);
            return;
        }

        updateFooterStatus("BACKUP...");

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                File cacheDir = resolveCacheDirectory();
                File workFile = new File(cacheDir, shortWorkTag(sc, "zx_h_"));
                int appUid = android.os.Process.myUid();
                try {
                    if (workFile.exists() && !workFile.delete()) {
                        try { execPrivilegedCommand("rm -f " + quote(workFile.getAbsolutePath())); } catch (Throwable ignored) {}
                    }

                    String fName = (sc.fileName != null && !sc.fileName.trim().isEmpty())
                            ? sc.fileName.trim()
                            : extractFileName("", sc.targetPath);
                    String fullTarget = resolveTargetFilePath(sc, "");
                    String backupDir = resolveSwitchBackupDir(sc);
                    String backupFile = backupDir + "/" + fName;
                    String parentDir = fullTarget.substring(0, Math.max(1, fullTarget.lastIndexOf('/')));
                    String ownerUid = !isShizukuMode() ? getOwnerUidForPath(parentDir) : "";

                    String chownWork = !isShizukuMode()
                            ? ("(chown " + appUid + ":" + appUid + " " + quote(workFile.getAbsolutePath()) + " 2>/dev/null || true); ")
                            : "";

                    String fastBackupAndPullCmd = "mkdir -p " + quote(backupDir) + " " + quote(resolveCacheDirPath()) + "; "
                            + "if [ ! -s " + quote(fullTarget) + " ]; then echo NO_TARGET; exit 2; fi; "
                            + "rm -f " + quote(backupFile) + " " + quote(workFile.getAbsolutePath()) + "; "
                            + "(cp -f " + quote(fullTarget) + " " + quote(backupFile) + " 2>/dev/null || cat " + quote(fullTarget) + " > " + quote(backupFile) + "); "
                            + "(cp -f " + quote(fullTarget) + " " + quote(workFile.getAbsolutePath()) + " 2>/dev/null || cat " + quote(fullTarget) + " > " + quote(workFile.getAbsolutePath()) + "); "
                            + "chmod 0666 " + quote(workFile.getAbsolutePath()) + " 2>/dev/null || true; "
                            + chownWork
                            + "if [ -s " + quote(backupFile) + " ] && [ -s " + quote(workFile.getAbsolutePath()) + " ]; then echo OK; else echo NO_TARGET; exit 2; fi";

                    boolean cmdOk = false;
                    String cmdOut = "";
                    if (isShizukuMode()) {
                        if (!shizukuRunner.isInstalled(ZeroxFloatingService.this)) {
                            throw new Exception("Shizuku Not Installed");
                        }
                        if (!shizukuRunner.isBinderReady()) {
                            throw new Exception("Shizuku Not Running");
                        }
                        if (!shizukuRunner.hasPermission()) {
                            shizukuRunner.requestPermissionIfNeeded();
                            throw new Exception("Allow Shizuku Permission");
                        }
                        ShizukuResult sr = shizukuRunner.runDetailed(fastBackupAndPullCmd);
                        cmdOk = sr.ok;
                        cmdOut = sr.text;
                        if (!cmdOk && TextUtils.isEmpty(cmdOut)) {
                            cmdOut = "Exit " + sr.exitCode;
                        }
                    } else {
                        cmdOk = execPrivilegedCommand(fastBackupAndPullCmd);
                    }

                    if (!cmdOk || !workFile.exists() || workFile.length() <= 0) {
                        try { execPrivilegedCommand("rm -f " + quote(backupFile) + " " + quote(workFile.getAbsolutePath())); } catch (Throwable ignored) {}
                        throw new Exception(MSG_OPEN_GAME_TWICE);
                    }

                    byte[] originalBytes = readAllBytes(workFile);
                    byte[] searchBytes = parseSearchOrReplaceBytes(sc.searchValue);
                    byte[] replaceBytes = parseSearchOrReplaceBytes(sc.replaceValue != null ? sc.replaceValue : "");

                    if (searchBytes == null || searchBytes.length == 0) {
                        throw new Exception("Invalid Search Value");
                    }

                    byte[] modifiedBytes = replaceAllByteSequence(originalBytes, searchBytes, replaceBytes);
                    if (modifiedBytes == null) {
                        throw new Exception("Search Value Not Found");
                    }

                    writeAllBytes(workFile, modifiedBytes);

                    String chownTarget = (!isShizukuMode() && ownerUid != null && !ownerUid.isEmpty())
                            ? " && (chown " + ownerUid + ":" + ownerUid + " " + quote(fullTarget) + " 2>/dev/null || true)"
                            : "";

                    String pushCmd = "chmod 0666 " + quote(workFile.getAbsolutePath()) + " 2>/dev/null || true; "
                            + "(cp -f " + quote(workFile.getAbsolutePath()) + " " + quote(fullTarget) + " 2>/dev/null || cat " + quote(workFile.getAbsolutePath()) + " > " + quote(fullTarget) + ")"
                            + " && (chmod 0666 " + quote(fullTarget) + " 2>/dev/null || true)"
                            + chownTarget
                            + " && [ -s " + quote(fullTarget) + " ]";

                    if (!execPrivilegedCommand(pushCmd)) {
                        throw new Exception("Write Failed");
                    }

                    saveHexBackupInfo(sc.id, fullTarget, backupFile);
                    sc.pastedSizeBytes = modifiedBytes.length;
                    sc.guardEnabledForThisSwitch = true;
                    sc.guardArmedAtMs = System.currentTimeMillis();

                    updateFooterStatus("ACTIVE");
                    showServiceToast(true, sc.name + " : ACTIVE");
                    speakStatusVoice(sc.name + " active");
                } catch (final Exception e) {
                    sc.guardEnabledForThisSwitch = false;
                    sc.guardArmedAtMs = 0L;
                    revertSwitchUiOnError(sc, sw, animView, false);
                    updateFooterStatus("ERROR");
                    String msg = e.getMessage() != null ? e.getMessage() : MSG_OPEN_GAME_TWICE;
                    showServiceToast(false, msg);
                    speakStatusVoice(msg);
                } finally {
                    isPerformingAuthorizedFileOp = false;
                    if (workFile.exists() && !workFile.delete()) {
                        try { execPrivilegedCommand("rm -f " + quote(workFile.getAbsolutePath())); } catch (Throwable ignored) {}
                    }
                }
            }
        });
    }

    private void revertHexSearchReplace(final SwitchConfig sc, final Switch sw, final NetworkMeshShiftView animView) {
        sc.guardEnabledForThisSwitch = false;
        sc.guardArmedAtMs = 0L;
        sc.preExistingCopyPaths.clear();

        updateFooterStatus("RESTORING...");

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                File cacheDir = resolveCacheDirectory();
                File workFile = new File(cacheDir, shortWorkTag(sc, "zx_o_"));
                int appUid = android.os.Process.myUid();
                try {
                    if (workFile.exists() && !workFile.delete()) {
                        try { execPrivilegedCommand("rm -f " + quote(workFile.getAbsolutePath())); } catch (Throwable ignored) {}
                    }

                    SharedPreferences sp = getSharedPreferences(PREFS_BACKUP, MODE_PRIVATE);
                    String savedTarget = sp.getString("target_" + sc.id, "");
                    String savedBackup = sp.getString("backup_" + sc.id, "");

                    String fullTarget = !savedTarget.isEmpty() ? savedTarget : resolveTargetFilePath(sc, "");
                    String fName = (sc.fileName != null && !sc.fileName.trim().isEmpty())
                            ? sc.fileName.trim()
                            : extractFileName("", fullTarget);
                    String backupFile = !savedBackup.isEmpty()
                            ? savedBackup
                            : (resolveSwitchBackupDir(sc) + "/" + fName);

                    if (fullTarget.isEmpty()) {
                        throw new Exception("Target Path Missing");
                    }

                    String parentDir = fullTarget.substring(0, Math.max(1, fullTarget.lastIndexOf('/')));
                    String ownerUid = !isShizukuMode() ? getOwnerUidForPath(parentDir) : "";

                    String chownTarget = (!isShizukuMode() && ownerUid != null && !ownerUid.isEmpty())
                            ? " && (chown " + ownerUid + ":" + ownerUid + " " + quote(fullTarget) + " 2>/dev/null || true)"
                            : "";

                    if (checkPathExists(backupFile) && getRemoteFileSizeBytes(backupFile) > 0) {
                        String restoreCmd = "mkdir -p " + quote(parentDir)
                                + " && rm -f " + quote(fullTarget)
                                + " && (cp -f " + quote(backupFile) + " " + quote(fullTarget) + " 2>/dev/null || cat " + quote(backupFile) + " > " + quote(fullTarget) + ")"
                                + " && [ -s " + quote(fullTarget) + " ]"
                                + " && rm -f " + quote(backupFile)
                                + chownTarget;
                        if (!execPrivilegedCommand(restoreCmd)) {
                            throw new Exception("Restore Failed");
                        }
                    } else if (sc.offSearchValue != null && !sc.offSearchValue.isEmpty()) {
                        String chownWork = !isShizukuMode()
                                ? " && (chown " + appUid + ":" + appUid + " " + quote(workFile.getAbsolutePath()) + " 2>/dev/null || true)"
                                : "";
                        String pullCmd = "mkdir -p " + quote(resolveCacheDirPath()) + "; "
                                + "rm -f " + quote(workFile.getAbsolutePath())
                                + " && (cp -f " + quote(fullTarget) + " " + quote(workFile.getAbsolutePath()) + " 2>/dev/null || cat " + quote(fullTarget) + " > " + quote(workFile.getAbsolutePath()) + ")"
                                + " && chmod 0666 " + quote(workFile.getAbsolutePath())
                                + chownWork;
                        if (!execPrivilegedCommand(pullCmd) || !workFile.exists() || workFile.length() <= 0) {
                            throw new Exception(MSG_OPEN_GAME_TWICE);
                        }
                        byte[] curBytes = readAllBytes(workFile);
                        byte[] offS = parseSearchOrReplaceBytes(sc.offSearchValue);
                        byte[] offR = parseSearchOrReplaceBytes(sc.offReplaceValue != null ? sc.offReplaceValue : "");
                        byte[] nextBytes = replaceAllByteSequence(curBytes, offS, offR);
                        if (nextBytes == null) {
                            throw new Exception("OFF Search Not Found");
                        }
                        writeAllBytes(workFile, nextBytes);
                        String pushCmd = "chmod 0666 " + quote(workFile.getAbsolutePath())
                                + " && (cp -f " + quote(workFile.getAbsolutePath()) + " " + quote(fullTarget) + " 2>/dev/null || cat " + quote(workFile.getAbsolutePath()) + " > " + quote(fullTarget) + ")"
                                + " && (chmod 0666 " + quote(fullTarget) + " 2>/dev/null || true)"
                                + chownTarget;
                        if (!execPrivilegedCommand(pushCmd)) {
                            throw new Exception("OFF Write Failed");
                        }
                    } else {
                        throw new Exception("Backup File Missing or Empty");
                    }

                    clearHexBackupInfo(sc.id);
                    sc.pastedSizeBytes = -1L;
                    updateFooterStatus("RESTORED");
                    showServiceToast(true, sc.name + " : OFF");
                    speakStatusVoice(sc.name + " off");
                } catch (final Exception e) {
                    revertSwitchUiOnError(sc, sw, animView, true);
                    updateFooterStatus("ERROR");
                    String msg = e.getMessage() != null ? e.getMessage() : "Restore Failed";
                    showServiceToast(false, msg);
                    speakStatusVoice("Error: " + msg);
                } finally {
                    isPerformingAuthorizedFileOp = false;
                    if (workFile.exists() && !workFile.delete()) {
                        try { execPrivilegedCommand("rm -f " + quote(workFile.getAbsolutePath())); } catch (Throwable ignored) {}
                    }
                }
            }
        });
    }

    private void applyPasteFileAction(final SwitchConfig sc, final Switch sw, final NetworkMeshShiftView animView) {
        sc.guardEnabledForThisSwitch = false;
        sc.guardArmedAtMs = 0L;
        sc.preExistingCopyPaths.clear();

        if (sc.targetPath == null || sc.targetPath.trim().isEmpty()
                || sc.rawUrl == null || sc.rawUrl.trim().isEmpty()) {
            isPerformingAuthorizedFileOp = false;
            revertSwitchUiOnError(sc, sw, animView, false);
            updateFooterStatus("ERROR");
            String err = "Missing URL or Path";
            showServiceToast(false, sc.name + " : " + err);
            speakStatusVoice("Error: " + err);
            return;
        }

        updateFooterStatus("BACKUP...");

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String dest = resolveTargetFilePath(sc, sc.rawUrl.trim());
                    String fName = (sc.fileName != null && !sc.fileName.trim().isEmpty())
                            ? sc.fileName.trim()
                            : extractFileName(sc.rawUrl.trim(), dest);
                    String backupDir = resolveSwitchBackupDir(sc);
                    String backupFile = backupDir + "/" + fName;

                    String copyBackupCmd = "mkdir -p " + quote(backupDir) + " " + quote(resolveCacheDirPath()) + "; rm -f " + quote(backupFile) + "; "
                            + "if [ -s " + quote(dest) + " ]; then "
                            + "(cp -f " + quote(dest) + " " + quote(backupFile) + " 2>/dev/null || cat " + quote(dest) + " > " + quote(backupFile) + ") && [ -s " + quote(backupFile) + " ] && echo BACKED_UP || echo BACKUP_ERR; "
                            + "else echo NO_ORIG; fi";

                    boolean hadBackup = false;
                    try {
                        execPrivilegedCommand(copyBackupCmd);
                        String backupOut = execStdoutCommand("if [ -s " + quote(backupFile) + " ]; then echo OK; else echo NO; fi").trim();
                        hadBackup = "OK".equals(backupOut);
                    } catch (Exception bErr) {
                        if (checkPathExists(dest)) {
                            throw new Exception("Backup Copy Failed");
                        }
                    }

                    updateFooterStatus("PASTING...");

                    try {
                        downloadUrlToTargetPath(sc.rawUrl.trim(), dest, shortWorkTag(sc, "p_"));
                    } catch (Exception pasteErr) {
                        if (hadBackup) {
                            String rollbackCmd = "cp -f " + quote(backupFile) + " " + quote(dest) + " 2>/dev/null || cat " + quote(backupFile) + " > " + quote(dest);
                            try { execPrivilegedCommand(rollbackCmd); } catch (Throwable ignored) {}
                        }
                        throw pasteErr;
                    }

                    sc.pastedSizeBytes = getRemoteFileSizeBytes(dest);
                    sc.guardEnabledForThisSwitch = true;
                    sc.guardArmedAtMs = System.currentTimeMillis();
                    savePasteState(sc.id, dest, hadBackup ? backupFile : "", hadBackup, !hadBackup, "", sc.pastedSizeBytes);

                    updateFooterStatus("ACTIVE");
                    showServiceToast(true, sc.name + " : ACTIVE");
                    speakStatusVoice(sc.name + " active");
                } catch (final Exception e) {
                    sc.guardEnabledForThisSwitch = false;
                    sc.guardArmedAtMs = 0L;
                    sc.preExistingCopyPaths.clear();
                    revertSwitchUiOnError(sc, sw, animView, false);
                    updateFooterStatus("ERROR");
                    String msg = e.getMessage() != null ? e.getMessage() : "Paste Failed";
                    showServiceToast(false, msg);
                    speakStatusVoice("Error: " + msg);
                } finally {
                    isPerformingAuthorizedFileOp = false;
                }
            }
        });
    }

    private void revertPasteSync(SwitchConfig sc) throws Exception {
        SharedPreferences sp = getSharedPreferences(PREFS_PASTED, MODE_PRIVATE);
        String savedTarget = sp.getString("target_" + sc.id, sp.getString("f_" + sc.id, ""));
        String savedBackup = sp.getString("backup_" + sc.id, "");
        boolean hadBackup = sp.getBoolean("had_backup_" + sc.id, false);
        boolean createdBySwitch = sp.getBoolean("created_by_switch_" + sc.id, false);

        String target = !savedTarget.isEmpty() ? savedTarget : resolveTargetFilePath(sc, sc.rawUrl != null ? sc.rawUrl.trim() : "");
        String fName = (sc.fileName != null && !sc.fileName.trim().isEmpty())
                ? sc.fileName.trim()
                : extractFileName(sc.rawUrl, target);
        String backupFile = !savedBackup.isEmpty() ? savedBackup : (resolveSwitchBackupDir(sc) + "/" + fName);
        if (target.isEmpty()) return;

        String parentDir = target.substring(0, Math.max(1, target.lastIndexOf('/')));
        String ownerUid = !isShizukuMode() ? getOwnerUidForPath(parentDir) : "";
        String chownTarget = (!isShizukuMode() && ownerUid != null && !ownerUid.isEmpty())
                ? " && (chown " + ownerUid + ":" + ownerUid + " " + quote(target) + " 2>/dev/null || true)"
                : "";

        if (checkPathExists(backupFile) && getRemoteFileSizeBytes(backupFile) > 0) {
            String restoreCmd = "mkdir -p " + quote(parentDir)
                    + " && rm -f " + quote(target)
                    + " && (cp -f " + quote(backupFile) + " " + quote(target) + " 2>/dev/null || cat " + quote(backupFile) + " > " + quote(target) + ")"
                    + " && [ -s " + quote(target) + " ]"
                    + " && rm -f " + quote(backupFile)
                    + chownTarget;
            execPrivilegedCommand(restoreCmd);
            clearPasteState(sc.id);
            return;
        }

        if (hadBackup) {
            throw new Exception("Backup Missing or Empty");
        }

        String safeUrl = sc.safeRawUrl != null ? sc.safeRawUrl.trim() : "";
        if (!safeUrl.isEmpty() && !createdBySwitch) {
            downloadUrlToTargetPath(safeUrl, target, shortWorkTag(sc, "off_"));
            clearPasteState(sc.id);
            return;
        }

        execPrivilegedCommand("rm -rf " + quote(target) + " " + quote(backupFile));
        clearPasteState(sc.id);
    }

    private void revertPasteFileAction(final SwitchConfig sc, final Switch sw, final NetworkMeshShiftView animView) {
        sc.guardEnabledForThisSwitch = false;
        sc.guardArmedAtMs = 0L;
        sc.preExistingCopyPaths.clear();

        updateFooterStatus("RESTORING...");

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    revertPasteSync(sc);
                    sc.pastedSha256 = "";
                    sc.pastedSizeBytes = -1L;
                    updateFooterStatus("RESTORED");
                    showServiceToast(true, sc.name + " : OFF");
                    speakStatusVoice(sc.name + " off");
                } catch (final Exception e) {
                    revertSwitchUiOnError(sc, sw, animView, true);
                    updateFooterStatus("ERROR");
                    String msg = e.getMessage() != null ? e.getMessage() : "Revert Failed";
                    showServiceToast(false, msg);
                    speakStatusVoice("Error: " + msg);
                } finally {
                    isPerformingAuthorizedFileOp = false;
                }
            }
        });
    }

    private boolean checkPathExists(String path) {
        if (path == null || path.trim().isEmpty()) return false;
        String testCmd = "if [ -e " + quote(path.trim()) + " ]; then echo 1; else echo 0; fi";
        if (isShizukuMode()) {
            try {
                ShizukuResult res = shizukuRunner.runStdout(testCmd);
                if (res != null && res.ok) {
                    return "1".equals(res.text.trim());
                }
            } catch (Throwable ignored) {
            }
            return new File(path.trim()).exists();
        }

        String[] suBins = {
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/data/adb/magisk/su",
                "/debug_ramdisk/su",
                "su"
        };
        for (String bin : suBins) {
            java.lang.Process p = null;
            try {
                p = Runtime.getRuntime().exec(new String[]{bin, "-c", testCmd});
                BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                String line = br.readLine();
                p.waitFor();
                if (line != null && "1".equals(line.trim())) {
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                if (p != null) p.destroy();
            }
        }
        return new File(path.trim()).exists();
    }

    private void downloadUrlToTargetPath(String urlStr, String fullDest, String tempTag) throws Exception {
        File tmp = new File(resolveCacheDirectory(), shortWorkTag(null, tempTag) + ".bin");
        try {
            if (tmp.exists() && !tmp.delete()) {
                try { execPrivilegedCommand("rm -f " + quote(tmp.getAbsolutePath())); } catch (Throwable ignored) {}
            }

            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            conn.connect();

            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP " + conn.getResponseCode());
            }

            InputStream in = conn.getInputStream();
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
            out.close();
            in.close();
            conn.disconnect();

            if (!tmp.exists() || tmp.length() <= 0) {
                throw new Exception("Empty Download");
            }

            String parentDir = fullDest.substring(0, Math.max(1, fullDest.lastIndexOf('/')));

            String cmd = "chmod 0666 " + quote(tmp.getAbsolutePath()) + " 2>/dev/null || true; "
                    + "mkdir -p " + quote(parentDir)
                    + " && rm -f " + quote(fullDest)
                    + " && (cp -f " + quote(tmp.getAbsolutePath()) + " " + quote(fullDest) + " 2>/dev/null || cat " + quote(tmp.getAbsolutePath()) + " > " + quote(fullDest) + ")"
                    + " && (chmod 0666 " + quote(fullDest) + " 2>/dev/null || true)"
                    + " && [ -s " + quote(fullDest) + " ]";

            if (!execPrivilegedCommand(cmd)) {
                throw new Exception(isShizukuMode() ? "Shizuku Paste Failed" : "Root Paste Failed");
            }
        } finally {
            if (tmp.exists() && !tmp.delete()) {
                try { execPrivilegedCommand("rm -f " + quote(tmp.getAbsolutePath())); } catch (Throwable ignored) {}
            }
        }
    }

    private String getOwnerUidForPath(String path) {
        if (isShizukuMode()) {
            return "";
        }
        String statCmd = "stat -c '%u' " + quote(path) + " 2>/dev/null";
        String[] suBins = {
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/data/adb/magisk/su",
                "/debug_ramdisk/su",
                "su"
        };
        for (String bin : suBins) {
            java.lang.Process p = null;
            try {
                p = Runtime.getRuntime().exec(new String[]{bin, "-c", statCmd});
                BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                String line = br.readLine();
                p.waitFor();
                if (line != null && line.trim().matches("\\d+")) {
                    return line.trim();
                }
            } catch (Exception ignored) {
            } finally {
                if (p != null) p.destroy();
            }
        }
        return "";
    }

    private boolean execPrivilegedCommand(String cmd) throws Exception {
        if (isShizukuMode()) {
            if (!shizukuRunner.isInstalled(this)) {
                throw new Exception("Shizuku Not Installed");
            }
            if (!shizukuRunner.isBinderReady()) {
                throw new Exception("Shizuku Not Running");
            }
            if (!shizukuRunner.hasPermission()) {
                shizukuRunner.requestPermissionIfNeeded();
                throw new Exception("Allow Shizuku Permission");
            }
            ShizukuResult res = shizukuRunner.runDetailed(cmd);
            if (!res.ok) {
                String errMsg = !res.text.isEmpty() ? res.text : ("Exit " + res.exitCode);
                throw new Exception(errMsg);
            }
            return true;
        }

        String[][] attempts = {
                {"/system/bin/su", "-c", cmd},
                {"/data/adb/magisk/su", "-c", cmd},
                {"/system/xbin/su", "-c", cmd},
                {"/sbin/su", "-c", cmd},
                {"/debug_ramdisk/su", "-c", cmd},
                {"su", "-c", cmd}
        };

        for (String[] args : attempts) {
            java.lang.Process p = null;
            try {
                p = Runtime.getRuntime().exec(args);
                BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()));
                while (err.readLine() != null) {
                }
                int code = p.waitFor();
                if (code == 0) {
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                if (p != null) p.destroy();
            }
        }
        throw new Exception("Root / su Failed");
    }

    private byte[] parseSearchOrReplaceBytes(String input) {
        if (input == null) return new byte[0];
        String trimmed = input.trim();
        if (trimmed.isEmpty()) return new byte[0];

        if (trimmed.toLowerCase(Locale.ROOT).startsWith("hex:")) {
            String hexClean = trimmed.substring(4)
                    .replace("0x", "")
                    .replace("0X", "")
                    .replaceAll("[^0-9a-fA-F]", "");
            if (hexClean.length() < 2 || hexClean.length() % 2 != 0) return null;
            byte[] out = new byte[hexClean.length() / 2];
            for (int i = 0; i < hexClean.length(); i += 2) {
                out[i / 2] = (byte) Integer.parseInt(hexClean.substring(i, i + 2), 16);
            }
            return out;
        }
        return input.getBytes(StandardCharsets.UTF_8);
    }

    private byte[] replaceAllByteSequence(byte[] src, byte[] target, byte[] replacement) {
        if (src == null || target == null || target.length == 0) return null;

        List<Integer> matchIndices = new ArrayList<Integer>();
        for (int i = 0; i <= src.length - target.length; ) {
            boolean matched = true;
            for (int j = 0; j < target.length; j++) {
                if (src[i + j] != target[j]) {
                    matched = false;
                    break;
                }
            }
            if (matched) {
                matchIndices.add(i);
                i += target.length;
            } else {
                i++;
            }
        }

        if (matchIndices.isEmpty()) return null;

        ByteArrayOutputStream baos = new ByteArrayOutputStream(src.length + matchIndices.size() * replacement.length);
        int cursor = 0;
        for (int idx : matchIndices) {
            if (idx > cursor) {
                baos.write(src, cursor, idx - cursor);
            }
            baos.write(replacement, 0, replacement.length);
            cursor = idx + target.length;
        }
        if (cursor < src.length) {
            baos.write(src, cursor, src.length - cursor);
        }
        return baos.toByteArray();
    }

    private byte[] readAllBytes(File file) throws Exception {
        FileInputStream fis = new FileInputStream(file);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = fis.read(buf)) != -1) {
            bos.write(buf, 0, n);
        }
        fis.close();
        return bos.toByteArray();
    }

    private void writeAllBytes(File file, byte[] data) throws Exception {
        FileOutputStream fos = new FileOutputStream(file);
        fos.write(data);
        fos.flush();
        fos.close();
    }

    private String extractFileName(String rawUrl, String targetPath) {
        if (rawUrl != null && !rawUrl.trim().isEmpty()) {
            String clean = rawUrl.split("\\?")[0];
            int idx = clean.lastIndexOf('/');
            if (idx >= 0 && idx < clean.length() - 1) return clean.substring(idx + 1).trim();
        }
        if (targetPath != null && !targetPath.trim().isEmpty()) {
            String clean = targetPath.trim();
            int idx = clean.lastIndexOf('/');
            if (idx >= 0 && idx < clean.length() - 1) return clean.substring(idx + 1).trim();
        }
        return "zerox_file.bin";
    }

    private String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static int parseColorSafe(String hex, int fallback) {
        if (TextUtils.isEmpty(hex)) return fallback;
        String clean = hex.trim();
        if (!clean.startsWith("#")) {
            clean = "#" + clean;
        }
        try {
            return Color.parseColor(clean);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private String getFirstNonEmpty(DataSnapshot snap, String... keys) {
        for (String k : keys) {
            String val = getStr(snap, k);
            if (!val.isEmpty()) return val;
        }
        return "";
    }

    private String getStr(DataSnapshot snap, String key) {
        if (snap == null || !snap.exists() || TextUtils.isEmpty(key)) return "";
        Object v = snap.child(key).getValue();
        return v != null ? String.valueOf(v).trim() : "";
    }

    private static String firstNonEmpty(String... vals) {
        if (vals == null) return "";
        for (String v : vals) {
            if (!TextUtils.isEmpty(v)) return v.trim();
        }
        return "";
    }

    private void savePasteState(String id, String targetPath, String backupPath, boolean hadBackup, boolean createdBySwitch, String sha256, long sizeBytes) {
        getSharedPreferences(PREFS_PASTED, MODE_PRIVATE).edit()
                .putString("f_" + id, targetPath)
                .putString("target_" + id, targetPath)
                .putString("backup_" + id, backupPath != null ? backupPath : "")
                .putBoolean("had_backup_" + id, hadBackup)
                .putBoolean("created_by_switch_" + id, createdBySwitch)
                .putString("sha_" + id, sha256 != null ? sha256 : "")
                .putLong("size_" + id, sizeBytes)
                .apply();
    }

    private boolean hasActivePasteState(String id) {
        SharedPreferences sp = getSharedPreferences(PREFS_PASTED, MODE_PRIVATE);
        String t = sp.getString("target_" + id, sp.getString("f_" + id, ""));
        return t != null && !t.isEmpty();
    }

    private void clearPasteState(String id) {
        getSharedPreferences(PREFS_PASTED, MODE_PRIVATE).edit()
                .remove("f_" + id)
                .remove("target_" + id)
                .remove("backup_" + id)
                .remove("had_backup_" + id)
                .remove("created_by_switch_" + id)
                .remove("sha_" + id)
                .remove("size_" + id)
                .apply();
    }

    private void saveHexBackupInfo(String id, String targetPath, String backupPath) {
        getSharedPreferences(PREFS_BACKUP, MODE_PRIVATE).edit()
                .putString("target_" + id, targetPath)
                .putString("backup_" + id, backupPath)
                .apply();
    }

    private boolean hasHexBackup(String id) {
        String t = getSharedPreferences(PREFS_BACKUP, MODE_PRIVATE).getString("target_" + id, "");
        return t != null && !t.isEmpty();
    }

    private void clearHexBackupInfo(String id) {
        getSharedPreferences(PREFS_BACKUP, MODE_PRIVATE).edit()
                .remove("target_" + id)
                .remove("backup_" + id)
                .apply();
    }

    private void createServiceToastView() {
        if (windowManager == null) return;
        float d = getResources().getDisplayMetrics().density;
        toastBox = new LinearLayout(this);
        toastBox.setOrientation(LinearLayout.HORIZONTAL);
        toastBox.setGravity(Gravity.CENTER);
        toastBox.setPadding((int) (13 * d), (int) (7 * d), (int) (13 * d), (int) (7 * d));

        GradientDrawable tBg = new GradientDrawable();
        tBg.setShape(GradientDrawable.RECTANGLE);
        tBg.setColor(Color.parseColor("#F4080C12"));
        tBg.setStroke((int) (1.8f * d), secondaryColor);
        tBg.setCornerRadius(12 * d);
        toastBox.setBackground(tBg);

        txtToastIcon = new TextView(this);
        txtToastIcon.setText("✓");
        txtToastIcon.setTextColor(secondaryColor);
        txtToastIcon.setTextSize(12.5f);
        txtToastIcon.setTypeface(txtToastIcon.getTypeface(), android.graphics.Typeface.BOLD);

        txtToastMsg = new TextView(this);
        txtToastMsg.setTextColor(textColor);
        txtToastMsg.setTextSize(11.2f);
        txtToastMsg.setGravity(Gravity.CENTER);
        txtToastMsg.setTypeface(txtToastMsg.getTypeface(), android.graphics.Typeface.BOLD);
        txtToastMsg.setPadding((int) (6 * d), 0, 0, 0);

        toastBox.addView(txtToastIcon);
        toastBox.addView(txtToastMsg);
        toastBox.setVisibility(View.GONE);

        int typeFlag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams tp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                typeFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        tp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        tp.y = (int) (24 * d);
        try {
            windowManager.addView(toastBox, tp);
            toastAttachedToWindow = true;
        } catch (Throwable ignored) {
            toastAttachedToWindow = false;
        }
    }

    private void showServiceToast(final boolean ok, final String msg) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (toastBox == null || txtToastMsg == null || txtToastIcon == null) return;
                if (hideToastRunnable != null) {
                    mainHandler.removeCallbacks(hideToastRunnable);
                }
                txtToastIcon.setText(ok ? "✓" : "✕");
                txtToastIcon.setTextColor(ok ? Color.parseColor("#69F0AE") : Color.parseColor("#FF6B6B"));
                txtToastMsg.setText(msg);
                toastBox.setVisibility(View.VISIBLE);
                toastBox.bringToFront();
                toastBox.invalidate();

                hideToastRunnable = new Runnable() {
                    @Override
                    public void run() {
                        if (toastBox != null) {
                            toastBox.setVisibility(View.GONE);
                        }
                    }
                };
                mainHandler.postDelayed(hideToastRunnable, 2400L);
            }
        });
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        isClosingOrBlocked = true;
        mainHandler.removeCallbacks(antiCheatWatcherRunnable);
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                cleanupAllActiveFilesAndFirebaseNow(false, "TASK REMOVED");
            }
        });
    }

    @Override
    public void onDestroy() {
        isClosingOrBlocked = true;
        viewAttachedToWindow = false;
        clearTextAnimations();
        unregisterShizukuListenerSafe();
        mainHandler.removeCallbacks(antiCheatWatcherRunnable);
        mainHandler.removeCallbacksAndMessages(null);
        if (ttsEngine != null) {
            try {
                ttsEngine.stop();
                ttsEngine.shutdown();
            } catch (Throwable ignored) {
            }
            ttsEngine = null;
        }
        try {
            if (floatingRootView != null && windowManager != null) windowManager.removeView(floatingRootView);
            if (toastBox != null && toastAttachedToWindow && windowManager != null) {
                windowManager.removeView(toastBox);
                toastAttachedToWindow = false;
            }
            dismissBlockedFloatingCardIfAny();
        } catch (Exception ignored) {
        }
        bgExecutor.shutdownNow();
        super.onDestroy();
    }
}
