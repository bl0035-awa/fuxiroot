package io.github.os2tapshare.fuxiroot;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.system.Os;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {

    /** 受支持的 Root 管理器，第一项优先。 */
    private static final String[] KSU_PKGS = {
        "com.sukisu.nova",
        "me.weishu.kernelsu",
        "com.resukisu.resukisu",
        "com.sukisu.ultra"
    };
    private static final String[] KSU_LABELS = {
        "SukiSU Nova",
        "KernelSU（官方）",
        "ReSukiSU",
        "SukiSU Ultra"
    };

    /** 本工具已验证的 fuxi 内核精确版本。 */
    private static final String KERNEL_178 =
            "5.15.178-android13-8-00021-g6f2f96be86b9-ab13729987";
    private static final String KERNEL_194 =
            "5.15.194-android13-8-00019-gf4321180a397-ab15212794";

    /** Shizuku 授权请求码。 */
    private static final int SHIZUKU_REQ = 4001;

    /** 运行模式：目前只有「完整提权」一条链。 */
    private static final int MODE_ROOT = 1;
    private int mode = MODE_ROOT;

    /** Path (inside the shell domain) where ksud was staged, e.g. /data/local/tmp/ksud. */
    private String ksudPath;

    /** 实际选用的 Root 管理器包名；传给 ksud late-load --package-name。 */
    private String managerPackage;
    private String managerLabel;

    /** UI 线程在下拉框中选中的管理器，供后台线程读取。 */
    private String preferredManagerAtStart;

    private Spinner managerSpinner;
    private final List<String> managerLabels = new ArrayList<>();
    private final List<String> managerPkgs = new ArrayList<>();

    private TextView output;
    private TextView status;
    private ScrollView scroll;
    private Button runBtn;
    private final StringBuilder fullLog = new StringBuilder();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private volatile boolean running = false;
    private static final Object RUNTIME_LOG_LOCK = new Object();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.main);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Button termBtn = (Button) findViewById(R.id.terminal);
        if (termBtn != null) {
            termBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new android.content.Intent(
                                MainActivity.this, ShellTerminalActivity.class));
                    } catch (Throwable t) {
                        Toast.makeText(MainActivity.this, "打开终端失败: " + t, Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
        output = (TextView) findViewById(R.id.output);
        output.setText("");
        scroll = (ScrollView) findViewById(R.id.scroll);
        runBtn = (Button) findViewById(R.id.run);
        try { status = (TextView) findViewById(R.id.status); } catch (Throwable ignored) {}
        runBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmRoot(); }
        });
        View settingsBtn = findViewById(R.id.settings);
        if (settingsBtn != null) {
            settingsBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new android.content.Intent(
                                MainActivity.this, AboutActivity.class));
                    } catch (Throwable t) {
                        Toast.makeText(MainActivity.this,
                                "打开设置失败: " + t, Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
        managerSpinner = (Spinner) findViewById(R.id.manager);
        setupManagerSpinner();
        String hyper = readProp("ro.mi.os.version.incremental");
        if (hyper.isEmpty()) hyper = readProp("ro.mi.os.version.name");
        try {
            TextView dev = (TextView) findViewById(R.id.deviceInfo);
            if (dev != null) {
                String shown = "2211133C".equals(Build.MODEL)
                        ? "Xiaomi 13 (2211133C)"
                        : Build.MANUFACTURER + " " + Build.MODEL;
                dev.setText(shown
                        + "\nAndroid " + Build.VERSION.RELEASE + " · " + Build.DEVICE
                        + "\nHyperOS " + (hyper.isEmpty() ? "未知" : hyper)
                        + "\n内核 " + System.getProperty("os.version"));
            }
        } catch (Throwable ignored) {}
        refreshCompatibilityUi();

        prepareRuntimeLog();
        log("FuxiRoot | " + Build.MODEL + " | " + System.getProperty("os.version"));
        String compatNow = compatibilityProblem();
        boolean devNow = DevGate.isUnlocked();
        log("[*] 机型/系统版本检测: "
                + (compatNow == null ? "通过" : "不通过 — " + compatNow)
                + (devNow ? "（开发者设置已解锁，已忽略）" : ""));
        log("");
        log("使用步骤：");
        log("  1) 先启动 Shizuku（ADB 模式），并在 Shizuku 中允许 FuxiRoot；重装 App 后需重新授权；");
        log("  2) 如已开启无线调试，会先尝试 0073 通道；失败后自动使用 Shizuku；");
        log("  3) 点击“一键获取 Root”；加载 OnyxZygisk 后框架可能自动软重启，App 可能被关闭；");
        log("  4) 系统恢复后打开 SukiSU Nova / KernelSU；失败或卡死请重启手机再试。");
        log("");
        log("默认使用 SukiSU Nova；可在上方切换到官方 KernelSU。");
        log("");
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCompatibilityUi();
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }

    /** 发现已安装的受支持 Root 管理器，并填充下拉框。 */
    private void setupManagerSpinner() {
        managerLabels.clear();
        managerPkgs.clear();
        PackageManager pm = getPackageManager();
        for (int i = 0; i < KSU_PKGS.length; i++) {
            try {
                pm.getPackageInfo(KSU_PKGS[i], 0);
                managerLabels.add(KSU_LABELS[i]);
                managerPkgs.add(KSU_PKGS[i]);
            } catch (Throwable ignored) {
                // 未安装
            }
        }
        if (managerLabels.isEmpty()) {
            managerLabels.add("未检测到受支持的管理器");
            managerPkgs.add(null);
        }
        if (managerSpinner != null) {
            ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                    android.R.layout.simple_spinner_item, managerLabels);
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            managerSpinner.setAdapter(ad);
        }
    }

    /** 当前下拉框选中的管理器包名；没有则为 null。 */
    private String selectedManagerPackage() {
        try {
            if (managerSpinner == null) return null;
            int pos = managerSpinner.getSelectedItemPosition();
            if (pos >= 0 && pos < managerPkgs.size()) return managerPkgs.get(pos);
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 读取系统属性（失败时返回空串）。 */
    private static String readProp(String key) {
        java.io.BufferedReader br = null;
        try {
            Process p = new ProcessBuilder("/system/bin/getprop", key)
                    .redirectErrorStream(true).start();
            br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line = br.readLine();
            try { p.waitFor(); } catch (Throwable ignored) {}
            return line == null ? "" : line.trim();
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
        }
    }

    /**
     * 硬性兼容性检测。返回 null 表示通过，否则返回给用户看的原因。
     * 仅允许 Xiaomi 13 (fuxi / 2211133C) + Android 16 (SDK 36) +
     * HyperOS OS3 + 已验证的 fuxi 内核。
     */
    private static String compatibilityProblem() {
        if (!"fuxi".equalsIgnoreCase(Build.DEVICE)) return "设备不是 fuxi";
        if (!"2211133C".equals(Build.MODEL)) return "型号不是 2211133C";
        if (Build.VERSION.SDK_INT != 36) {
            return "Android 版本不是 16（当前 SDK " + Build.VERSION.SDK_INT + "）";
        }
        String osName = readProp("ro.mi.os.version.name");
        String osCode = readProp("ro.mi.os.version.code");
        if (!osName.startsWith("OS3") || !"3".equals(osCode)) {
            return "HyperOS 版本不是 OS3"
                    + (osName.isEmpty() ? "" : "（当前 " + osName + "）");
        }
        String kernel = System.getProperty("os.version");
        if (!KERNEL_178.equals(kernel) && !KERNEL_194.equals(kernel)) {
            return "内核版本不在支持列表";
        }
        return null;
    }

    /** 每次提权前必须再次确认高风险与第三方使用免责。 */
    private void confirmRoot() {
        if (running) return;
        new AlertDialog.Builder(this)
                .setTitle("高风险操作 · 请确认")
                .setMessage(getString(R.string.confirm_root_message))
                .setPositiveButton("我已了解，继续", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { start(); }
                })
                .setNegativeButton("取消", null)
                .setCancelable(true)
                .show();
    }

    private void refreshCompatibilityUi() {
        String compatProblem = compatibilityProblem();
        boolean dev = DevGate.isUnlocked();
        try {
            TextView compatView = (TextView) findViewById(R.id.compat);
            if (compatView != null) {
                if (compatProblem == null) {
                    compatView.setText(R.string.compat_ok);
                    compatView.setTextColor(C_OK);
                } else if (dev) {
                    compatView.setText(getString(R.string.compat_fail_prefix)
                            + " — 已由开发者设置忽略（" + compatProblem + "）");
                    compatView.setTextColor(C_RUNNING);
                } else {
                    compatView.setText(getString(R.string.compat_fail_prefix)
                            + " — " + compatProblem);
                    compatView.setTextColor(C_FAIL);
                }
            }
        } catch (Throwable ignored) {}
        if (running || runBtn == null) return;
        boolean managerOk = !(managerPkgs.isEmpty() || managerPkgs.get(0) == null);
        if (!managerOk) {
            runBtn.setEnabled(false);
            setStatus(getString(R.string.manager_missing), C_FAIL);
        } else if (compatProblem != null && !dev) {
            runBtn.setEnabled(false);
            setStatus("❌ 不兼容：" + compatProblem + "；已禁用提权。", C_FAIL);
        } else {
            runBtn.setEnabled(true);
            if (dev) {
                setStatus(compatProblem != null
                        ? "⚠️ 开发者设置已解锁：已忽略硬检测；本次进程内有效。"
                        : "⚠️ 开发者设置已解锁；本次进程内有效。", C_RUNNING);
            } else {
                setStatus(getString(R.string.status_idle), C_IDLE);
            }
        }
    }

    /** 启动时准备本次会话的持久日志（供 About 页导出）。 */
    private void prepareRuntimeLog() {
        synchronized (RUNTIME_LOG_LOCK) {
            try {
                File f = new File(getFilesDir(), "fuxiroot_runtime.log");
                if (f.length() > 512 * 1024) {
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(f, false);
                    fos.close();
                }
            } catch (Throwable ignored) {
            }
        }
        appendRuntimeLog("===== session " + new java.util.Date().toString() + " =====");
    }

    /** 每条日志即时追加到私有文件，避免软重启杀进程后丢失导出内容。 */
    private void appendRuntimeLog(String s) {
        synchronized (RUNTIME_LOG_LOCK) {
            java.io.FileOutputStream fos = null;
            try {
                File f = new File(getFilesDir(), "fuxiroot_runtime.log");
                fos = new java.io.FileOutputStream(f, true);
                fos.write((s + "\n").getBytes("UTF-8"));
            } catch (Throwable ignored) {
            } finally {
                try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private void log(final String s) {
        appendRuntimeLog(s);
        ui.post(new Runnable() {
            @Override public void run() {
                fullLog.append(s).append("\n");
                output.append(s + "\n");
                scroll.post(new Runnable() {
                    @Override public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
                });
            }
        });
    }

    private void setRunning(final boolean r) {
        running = r;
        ui.post(new Runnable() {
            @Override public void run() {
                runBtn.setEnabled(!r);
                runBtn.setText(r ? "执行中…" : "一键获取 Root");
            }
        });
        setStatus(r ? "执行中…（请勿锁屏 / 保持前台）" : "就绪。请先启动 Shizuku 并授权 FuxiRoot。",
                r ? C_RUNNING : C_IDLE);
    }

    private void start() { startMode(mode); }

    /** 启动完整提权链路。 */
    private void startMode(final int m) {
        if (running) return;
        this.mode = m;
        preferredManagerAtStart = selectedManagerPackage();
        setRunning(true);
        output.setText("");
        fullLog.setLength(0);
        pool.execute(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try {
                    ok = doWork();
                }
                catch (Throwable t) { log("[!] 异常: " + t); }
                finally {
                    setRunning(false);
                    // 状态行：成功 / 失败（失败的具体原因早写在日志里了）
                    if (ok) setStatus("✅ 完成 —— Root 管理器已加载", C_OK);
                    else    setStatus("❌ 未完成 —— 请查看日志；重启后可重试", C_FAIL);
                    // 日志同时静默落盘（无按钮，用户需要时可用文件管理器取）
                    saveLogToFile();
                }
            }
        });
    }

    /* ============================ core work ============================ */

    private File nativeBin(String name) {
        return new File(getApplicationInfo().nativeLibraryDir, name);
    }

    /**
     * 完整提权链路。
     *
     * @return true = 走到了最后（8550 执行完毕且未命中已知失败特征）；false = 中途中止。
     */
    private boolean doWork() throws Exception {
        File ghost = nativeBin("libghostroot.so");
        File f8550 = nativeBin("libfuxi8550.so");
        log("[*] ghostroot : " + ghost + " exists=" + ghost.exists() + " len=" + ghost.length());
        log("[*] fuxi8550  : " + f8550 + " exists=" + f8550.exists() + " len=" + f8550.length());
        if (!ghost.exists() || !f8550.exists()) {
            log("[!] 内置二进制缺失，APK 打包异常");
            return false;
        }
        boolean devUnlocked = DevGate.isUnlocked();
        String compat = compatibilityProblem();
        if (compat != null && !devUnlocked) {
            log("[!] 机型/版本检测未通过: " + compat);
            log("[!] 支持范围: Xiaomi 13 / fuxi / 2211133C + Android 16 + HyperOS OS3 + 支持内核。");
            return false;
        }
        if (compat != null) {
            log("[!] 开发者设置已解锁：忽略硬检测 — " + compat);
        } else {
            log("[*] 机型/版本检测通过: " + Build.MANUFACTURER + " " + Build.MODEL
                    + " / Android " + Build.VERSION.RELEASE
                    + " / HyperOS " + readProp("ro.mi.os.version.incremental"));
        }
        if (devUnlocked) {
            log("[!] 开发者模式：本次进程内有效；无匹配内核时将回退 194 profile。");
        }

        // ============ 阶段 A：获取 shell 域（主路 0073 → 兜底 Shizuku） ============
        Shell shell = null;

        // A1) 主路：0073
        log("[*] 扫描无线调试端口 127.0.0.1:30000-65535 ...");
        int port = scanPort(30000, 65535);
        if (port < 0) {
            log("[!] 未扫到无线调试端口。请开启【无线调试】后立即重试。");
        } else {
            log("[+] 端口 = " + port);
            log("[*] [主路] 通过 CVE-2026-0073 获取 shell ...");
            Adb0073Shell s73 = new Adb0073Shell("127.0.0.1", port);
            String probe = s73.exec("id");
            log(s73.log());
            log(probe == null ? "(null)" : probe);
            if (probe != null && (probe.indexOf("uid=2000") >= 0 || probe.indexOf("uid=0") >= 0)) {
                log("[+] [主路] shell 域已获取");
                shell = s73;
            } else {
                log("[!] [主路] 0073 未取得 shell 域");
                s73.close();
            }
        }

        // A2) 兜底：Shizuku（由用户选择）
        if (shell == null) {
            shell = tryShizukuFallback();
        }

        if (shell == null) {
            log("[!] 0073 与 Shizuku 均未取得 shell 域，中止");
            return false;
        }
        log("[+] 当前通道: " + shell.name());

        // ============ 阶段 B：与通道无关的提权流程 ============

        // 2b) 内核版本自动选择：拿 shell 之后读，回显给用户
        log("[*] 探测内核版本 ...");
        String kver = shell.exec("uname -r");
        kver = (kver == null) ? "" : kver.trim();
        // 只取第一行（避免混入 adb 日志/多行输出）
        int nl = kver.indexOf('\n');
        if (nl >= 0) kver = kver.substring(0, nl).trim();
        log("[*] 内核: " + (kver.isEmpty() ? "(读取失败)" : kver));
        String target = kernelTarget(kver);
        if (target == null) {
            if (devUnlocked) {
                target = "194";
                log("[!] 开发者设置已解锁：内核不在支持列表，强制使用 194 profile。");
                log("[!] 可能写错内核地址并导致变砖/数据丢失；继续即按开发者风险确认。");
            } else {
                log("[!] 未识别的内核版本 [" + kver + "]。");
                log("[!] 本工具仅支持 Xiaomi 13 / fuxi 的 5.15.178 或 5.15.194 已验证内核；");
                log("[!] 已中止，避免 8550 回落到默认 profile 写坏内核");
                return false;
            }
        }
        log("[+] 检测到内核版本 " + kver + " → 使用 " + target + " profile");

        // 4a) push 8550 into shell-readable space
        log("[*] 推送 8550 到 /data/local/tmp ...");
        String remote8550 = "/data/local/tmp/fuxi8550";
        byte[] data8550 = readAllBytes(f8550);
        log("[*] 8550 size=" + data8550.length);
        boolean ok850 = shell.push(data8550, remote8550);
        log(shell.log());
        String chk850 = shell.exec(
                "ls -l " + remote8550 + "; echo SZ$(stat -c %s " + remote8550 + ")");
        log(chk850 == null ? "(null)" : chk850);
        if (!ok850 || chk850 == null || chk850.indexOf("SZ" + data8550.length) < 0) {
            log("[!] 8550 大小校验不符，中止");
            return false;
        }
        log("[+] 8550 已就位");

        // 3b) locate ksud -- done entirely inside the shell domain
        String preferredManager = preferredManagerAtStart;
        log("[*] 首选管理器: " + (preferredManager == null ? "(未选择)" : preferredManager));
        File ksud = extractKsud(shell, preferredManager);
        if (ksud == null) {
            log("[!] 未找到可用的 ksud，停止；请先安装 SukiSU Nova 或 KernelSU。");
            return false;
        }
        String remoteKsud = ksudPath != null ? ksudPath : "/data/local/tmp/ksud";
        String chkKs = shell.exec(
                "ls -l " + remoteKsud + "; echo SZSIZE; stat -c %s " + remoteKsud);
        log(chkKs == null ? "(null)" : chkKs);
        if (chkKs == null || chkKs.indexOf(remoteKsud) < 0) {
            log("[!] ksud 未就位，中止");
            return false;
        }
        log("[+] ksud 已就位: " + remoteKsud);
        log("[!] 若加载了 OnyxZygisk 等 Zygisk 模块，框架会自动软重启；App 可能随之关闭。");

        // 4c) 后台执行提权并轮询日志。
        // 不能让 Shizuku 等待 fuxi8550 的 stdout 管道 EOF：内核提权成功后，
        // ksud/zygisk 等后台进程可能继续持有该输出，令 exec() 永久阻塞。
        log("[*] 执行提权（后台运行，轮询日志；请保持屏常亮）...");
        String late = remoteKsud + " late-load";
        if (managerPackage != null) late += " --package-name " + managerPackage;
        String remoteLog = "/data/local/tmp/fuxi_run.log";
        shell.exec("rm -f " + remoteLog + " 2>&1");
        String start = "setsid " + remote8550 + " --root-command '" + late
                + "' --target " + target + " > " + remoteLog;
        start += " 2>&1 < /dev/null &";
        shell.exec(start);

        String res = "";
        long deadline = System.currentTimeMillis() + 80000L;
        while (System.currentTimeMillis() < deadline) {
            try { Thread.sleep(2000L); } catch (InterruptedException ignored) {}
            String t = shell.exec("cat " + remoteLog + " 2>/dev/null");
            if (t != null) res = t;
            if (isRootSuccess(res) || isOneShotStateAlive(res)
                    || isCredVerifyFailed(res)) {
                break;
            }
        }
        log(res.length() == 0 ? "(尚无输出或提权超时)" : res);
        log("");

        // ============ 阶段 C：结果判定 ============
        // 8550 在 futex PI 竞态里如果没能一次性把 one-shot PI 状态"消费"掉，
        // 内核里会残留一个活着的 PI 状态，此时**再跑一次只会更糟**，
        // 必须重启（清掉残留状态）后重试。
        if (isOneShotStateAlive(res)) {
            log("");
            log("========================================");
            log("[✗] 提权失败：内核残留 one-shot PI 状态");
            log("[!] 请【重启手机】后再试，直接重试必定再次失败。");
            log("========================================");
            return false;
        }
        if (isCredVerifyFailed(res)) {
            log("");
            log("========================================");
            log("[✗] 提权失败：atomic credential transaction 校验未通过");
            log("[!] 建议【重启手机】后再试。");
            log("========================================");
            return false;
        }
        // ============ 阶段 D：成功收尾 ============
        // 只有确认「root 真的拿到了」才做收尾。
        if (!isRootSuccess(res)) {
            log("");
            log("[!] 未检测到明确的 root 成功标志，跳过收尾（不清理临时文件）。");
            log("==== 未完成（结果见上）====");
            shell.close();
            return false;
        }

        log("");
        log("========================================");
        log("[+] 提权成功：已获得 root 权限（UID/GID 0）");
        log("[*] 检查 Root 管理器内核模块 ...");
        log("========================================");

        boolean managerLoaded = false;
        String mods = "";
        for (int i = 0; i < 15; i++) {
            mods = shell.exec("grep -i kernelsu /proc/modules 2>&1");
            if (mods != null && mods.toLowerCase().indexOf("kernelsu") >= 0) {
                managerLoaded = true;
                break;
            }
            try { Thread.sleep(2000L); } catch (InterruptedException ignored) {}
        }
        log(mods == null ? "(null)" : mods.trim());

        if (!managerLoaded) {
            log("");
            log("[!] root 已获得，但 kernelsu 内核模块没有加载，管理器不可用。");
            log("[!] 可能所选管理器与当前内核不兼容。");
            log("[!] 请重启后切换另一个管理器再试。临时文件已保留，便于排查。");
            log("==== 未完成（结果见上）====");
            shell.close();
            return false;
        }

        log("");
        log("[+] kernelsu 内核模块已加载。");
        log("[+] Root 管理器: " + (managerLabel != null ? managerLabel : managerPackage)
                + " (" + managerPackage + ")");
        cleanupStaging(shell, remote8550, remoteKsud);
        log("[+] 收尾完成。请打开 SukiSU Nova / KernelSU 管理器查看状态。");
        log("==== 完成（结果见上）====");
        shell.close();
        return true;
    }

    /* ======================= 阶段 D：成功收尾（#10） ======================= */

    /**
     * 判定 8550 是否真的拿到了 root。
     *
     * 8550 成功时会打印（取自 libfuxi8550.so 的 strings）：
     *   {@code [+] ROOT SUCCESS: UID/GID 0 with full capabilities; pid=...}
     *   {@code [+] su daemon activated, socket=...}
     *   {@code [+] SU DAEMON READY: ...}
     *
     * 只要命中 `ROOT SUCCESS` 即认为提权成功（最权威的一条）。
     */
    private boolean isRootSuccess(String out) {
        if (out == null) return false;
        String s = out.toLowerCase();
        return s.indexOf("root success") >= 0
                || s.indexOf("uid/gid 0 with full capabilities") >= 0;
    }

    /**
     * #10-D1：清理 /data/local/tmp 里本次运行落地的文件。
     *
     * 只删我们明确知道路径的几个（8550 与 ksud），**不做通配符删除**，
     * 以免误伤用户自己放在 /data/local/tmp 的东西。
     */
    private void cleanupStaging(Shell shell, String remote8550, String remoteKsud) {
        try {
            log("[*] D1) 清理 /data/local/tmp ...");
            String cmd = "rm -f " + remote8550 + " 2>&1; "
                    + "rm -f " + remoteKsud + " 2>&1; "
                    + "rm -f " + remoteKsud + ".log 2>&1; "
                    + "rm -f /data/local/tmp/fuxi_run.log 2>&1; "
                    + "echo '--- remain(应为空) ---'; "
                    + "ls -l " + remote8550 + " 2>&1; "
                    + "ls -l " + remoteKsud + " 2>&1";
            String r = shell.exec(cmd);
            log(r == null ? "(null)" : r);
            log("[+] D1) 清理完成（显示 No such file 即为已删除）");
        } catch (Throwable t) {
            log("[!] D1) 清理异常: " + t);
        }
    }

    /**
     * 失败特征 1：内核残留 one-shot PI 状态。
     *
     * 8550 输出：{@code [-] root chain stopped with one-shot PI state alive; reboot before retrying}
     *
     * 含义：futex PI 竞态本轮没能"消费"掉那个一次性状态，内核里还留着一个活着的
     * PI 持有者。这个状态下**直接重试不会成功**（状态不是干净的），
     * 而且反复跑会加重内核负担 → 必须重启后重试。
     */
    private boolean isOneShotStateAlive(String out) {
        if (out == null) return false;
        String s = out.toLowerCase();
        return s.indexOf("one-shot pi state alive") >= 0
                || s.indexOf("reboot before retrying") >= 0;
    }

    /**
     * 失败特征 2：atomic credential transaction 校验失败。
     *
     * 8550 输出：{@code [-] atomic credential transaction verification failed}
     *
     * 含义：篡改后的 cred 结构在 atomic_cred 提交校验时被内核识破（竞态窗口没抢准）。
     * 稳妥做法同样是重启后再试，避免带着半改的 cred 继续跑。
     */
    private boolean isCredVerifyFailed(String out) {
        if (out == null) return false;
        String s = out.toLowerCase();
        return s.indexOf("atomic credential transaction verification failed") >= 0;
    }

    /**
     * 0073 失败后的兜底：Shizuku 通道。
     *
     * 流程：bootstrap 拿 binder → 看服务在不在 → 看有没有授权 →
     *      弹窗让【用户自己选】→ 选了就 verify 并返回。
     */
    private Shell tryShizukuFallback() {
        log("");
        log("[*] [兜底] 尝试 Shizuku 通道 ...");

        // 1) 手动绑定 Shizuku binder（替代 ShizukuProvider）
        boolean boot = ShizukuBridge.bootstrap(this);
        log("[*] shizuku bootstrap = " + boot);
                log("[*] lastError = " + ShizukuBridge.lastError());
        if (!boot || !ShizukuBridge.isBinderAlive()) {
            log("[!] [兜底] 未检测到运行中的 Shizuku");
            log("[*]       如需使用兜底通道：安装并启动 Shizuku（ADB 模式）后重试");
            return null;
        }
        log("[*] shizuku 状态: " + ShizukuBridge.describe());

        // 2) 授权检查
        if (!ShizukuBridge.isGranted()) {
            log("[!] [兜底] FuxiRoot 尚未获得 Shizuku 授权");
            log("[*]       请在弹窗中允许授权后重试");
            askShizukuPermission();
            return null;
        }

        // 3) 弹窗：让用户自己选
        final boolean[] useIt = { false };
        final java.util.concurrent.CountDownLatch latch =
                new java.util.concurrent.CountDownLatch(1);
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    new AlertDialog.Builder(MainActivity.this)
                        .setTitle("0073 通道未打通")
                        .setMessage("检测到 Shizuku 可用（uid=2000，与 0073 等价的 shell 域）。\n\n"
                                + "是否改用 Shizuku 通道继续提权？")
                        .setPositiveButton("用 Shizuku", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                useIt[0] = true; latch.countDown();
                            }
                        })
                        .setNegativeButton("中止", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                useIt[0] = false; latch.countDown();
                            }
                        })
                        .setCancelable(false)
                        .show();
                } catch (Throwable t) {
                    latch.countDown();
                }
            }
        });
        try { latch.await(); } catch (Throwable ignored) {}
        if (!useIt[0]) {
            log("[*] 用户选择中止");
            return null;
        }

        // 4) 用户选了 → 验证并返回
        log("[*] [兜底] 用户选择使用 Shizuku，正在验证 shell 域 ...");
        ShizukuShell ss = new ShizukuShell(this);
        String id = ss.exec("id");
        log(id == null ? "(null)" : (id.length() == 0 ? "(空)" : id));
        log(ss.log());          // 把 exec 过程的诊断一并输出
        if (!ss.verify()) {
            log(ss.log());      // verify 的第二次 exec 也输出
            log("[!] [兜底] Shizuku 通道未取得 shell 域");
            return null;
        }
        log("[+] [兜底] shell 域已获取（Shizuku / " + ShizukuBridge.selinuxContext() + "）");
        return ss;
    }

    /** 请求 Shizuku 授权（结果会弹 Shizuku 自己的授权窗）。 */
    private void askShizukuPermission() {
        try {
            ui.post(new Runnable() {
                @Override public void run() {
                    try { ShizukuBridge.requestPermission(SHIZUKU_REQ); }
                    catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    /** Return the app-private path of libksud.so (or a local copy) for pushing. */
    /**
     * Locate libksud.so from whatever KernelSU / ReSukiSU / SukiSU variant is
     * installed, copy it into our private dir and return that copy.
     *
     * Strategy: try the well-known package names first, then fall back to
     * walking EVERY installed package looking for a libksud.so.  Manager app
     * package names differ wildly between forks, so a hardcoded list is not
     * reliable.
     */
    /**
     * Locate the ksud binary that the 8550 late-load path should execute.
     *
     * Everything here goes through the *shell* domain (uid=2000), NOT through
     * PackageManager: our app targets SDK 34, so Android package-visibility
     * filters getInstalledApplications() down to just ourselves -- which is
     * exactly the "1 packages" we saw.  `pm list packages` run as shell has no
     * such restriction.
     *
     * 唯一可行路径：从 **KernelSU / ReSukiSU / SukiSU 管理器 APK 的
     * lib/arm64/libksud.so** 取一份。
     *
     * v28 起**删除**了原先的 direct 探测（`/data/adb/ksu/ksud` 与
     * `/data/adb/ksud`）：`/data/adb` 目录是 `root:root 0700`，**普通 App 域读不到**；
     * 即使走 shell 域（uid=2000）去 ls 也一律 `Permission denied`，
     * 那两步纯属浪费一次往返，永远不可能命中。
     */
    private File extractKsud(Shell sh, String preferred) {
        log("[*] 定位 ksud ...");
        List<String> order = new ArrayList<String>();
        if (preferred != null && preferred.length() > 0) order.add(preferred);
        for (String p : KSU_PKGS) if (!order.contains(p)) order.add(p);

        for (String pkg : order) {
            String pathOut = sh.exec("pm path " + pkg + " 2>&1");
            log("[*] pm path " + pkg + " -> " + (pathOut == null ? "(null)" : pathOut.trim()));
            if (pathOut == null) continue;
            for (String pl : pathOut.split("\\r?\\n")) {
                pl = pl.trim();
                if (!pl.startsWith("package:")) continue;
                String apk = pl.substring(8).trim();
                int slash = apk.lastIndexOf('/');
                if (slash <= 0) continue;
                String lib = apk.substring(0, slash) + "/lib/arm64";

                String candidate = null;
                String libksud = lib + "/libksud.so";
                String probe = sh.exec("ls -l " + libksud + " 2>&1");
                if (probe != null && probe.indexOf("No such file") < 0) {
                    candidate = libksud;
                } else {
                    // SukiSU Nova 等管理器把 ksud 命名为随机名 .so；
                    // 用二进制里的标记定位，而不是写死文件名。
                    String scan = sh.exec(
                            "for f in " + lib + "/*.so; do "
                          + "if grep -q 'userspace/ksud/src' \"$f\" 2>/dev/null; "
                          + "then echo \"$f\"; break; fi; done");
                    log("[*] 扫描 ksud -> " + (scan == null ? "(null)" : scan.trim()));
                    if (scan != null) {
                        for (String sl : scan.split("\\r?\\n")) {
                            sl = sl.trim();
                            if (sl.startsWith("/")) {
                                candidate = sl;
                                break;
                            }
                        }
                    }
                }
                if (candidate == null) {
                    log("[!] " + pkg + " 中未找到 ksud");
                    continue;
                }
                log("[*] ksud 文件: " + candidate);

                String dst = "/data/local/tmp/ksud";
                String c = sh.exec("rm -f " + dst + " 2>&1; cp " + candidate + " " + dst
                        + " 2>&1; chmod 755 " + dst + " 2>&1; ls -l " + dst
                        + "; stat -c %s " + dst);
                log("[*] copy -> " + dst + " : " + (c == null ? "(null)" : c.trim()));
                if (c != null && c.indexOf(dst) >= 0) {
                    ksudPath = dst;
                    managerPackage = pkg;
                    managerLabel = labelFor(pkg);
                    log("[+] ksud 已就位（" + managerLabel + " / " + pkg + "）");
                    return new File(dst);
                }
            }
        }

        log("[!] 未找到可用的 ksud");
        return null;
    }

    /** 包名对应的界面显示名。 */
    private static String labelFor(String pkg) {
        for (int i = 0; i < KSU_PKGS.length; i++) {
            if (KSU_PKGS[i].equals(pkg)) return KSU_LABELS[i];
        }
        return pkg;
    }

    /**
     * 从 uname -r 输出中提取剖面号（内核版本后三位），映射到 8550 的 --target 选择器。
     *
     *   5.15.178-android13-8-00021-g6f2f96be86b9-ab13729987  ->  "178"
     *   5.15.194-android13-8-00019-gf4321180a397-ab15212794  ->  "194"
     *
     * 为什么要显式传 --target：8550 自己也会匹配，但匹配不上时它会"静默回落到
     * OS3.0.303.0.WNKCNXM"的默认 profile（其自带告警：default addresses may
     * corrupt an incompatible kernel）。显式指定可彻底避免那个坑。
     *
     * @return "178" / "194"；无法识别时返回 null（调用方应中止，不要硬跑）
     */
    private static String kernelTarget(String kver) {
        if (kver == null) return null;
        String k = kver.trim();
        if (KERNEL_178.equals(k)) return "178";
        if (KERNEL_194.equals(k)) return "194";
        return null;
    }

    /** Return the text after the first occurrence of key, or null. */
    private static String after(String s, String key) {
        int i = s.indexOf(key);
        if (i < 0) return null;
        i += key.length();
        int j = i;
        while (j < s.length() && s.charAt(j) != '\n' && s.charAt(j) != '\r') j++;
        return s.substring(i, j);
    }

    private void copyFile(File src, File dst) throws Exception {
        InputStream in = new FileInputStream(src);
        FileOutputStream fos = new FileOutputStream(dst, false);
        byte[] buf = new byte[32768];
        int n;
        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        fos.flush(); fos.close(); in.close();
    }

    private static byte[] readAllBytes(File f) throws Exception {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        InputStream in = new FileInputStream(f);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }

    /* ============================ 端口扫描 ============================ */

    private int scanPort(int lo, int hi) {
        final List<Integer> found = new ArrayList<Integer>();
        final int workers = 24;
        final int[] next = { lo };
        Thread[] ts = new Thread[workers];
        for (int i = 0; i < workers; i++) {
            ts[i] = new Thread(new Runnable() {
                @Override public void run() {
                    for (;;) {
                        int p;
                        synchronized (next) {
                            if (next[0] > hi) return;
                            p = next[0]++;
                        }
                        Socket s = new Socket();
                        try {
                            s.connect(new InetSocketAddress("127.0.0.1", p), 40);
                            synchronized (found) { found.add(p); }
                        } catch (Throwable ignored) {
                        } finally {
                            try { s.close(); } catch (Throwable ignored) {}
                        }
                    }
                }
            });
            ts[i].setDaemon(true);
            ts[i].start();
        }
        for (Thread t : ts) { try { t.join(); } catch (InterruptedException ignored) {} }
        // pick a port that speaks the ADB/STLS handshake
        for (Integer p : found) {
            if (speaksAdb(p)) return p;
        }
        return found.isEmpty() ? -1 : found.get(0);
    }

    /** Send a cleartext CNXN and check whether the reply is STLS/CNXN (i.e. adbd). */
    private boolean speaksAdb(int port) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", port), 400);
            s.setSoTimeout(700);
            s.getOutputStream().write(buildCnxn());
            s.getOutputStream().flush();
            byte[] hdr = new byte[24];
            int got = 0;
            while (got < 24) {
                int r = s.getInputStream().read(hdr, got, 24 - got);
                if (r <= 0) break;
                got += r;
            }
            if (got < 24) return false;
            int cmd = (hdr[0] & 0xff) | ((hdr[1] & 0xff) << 8) | ((hdr[2] & 0xff) << 16) | ((hdr[3] & 0xff) << 24);
            return cmd == 0x534c5453 /*STLS*/ || cmd == 0x4e584e43 /*CNXN*/;
        } catch (Throwable t) {
            return false;
        } finally {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    private byte[] buildCnxn() {
        String banner = "host::features=shell_v2,cmd,stat_v2,delayed_ack";
        byte[] pay = banner.getBytes();
        int len = pay.length;
        int csum = 0; for (byte x : pay) csum += (x & 0xff);
        int magic = 0x4e584e43 ^ 0xFFFFFFFF;
        byte[] p = new byte[24 + len];
        put(p, 0, 0x4e584e43); put(p, 4, 0x01000001); put(p, 8, 256 * 1024);
        put(p, 12, len); put(p, 16, csum); put(p, 20, magic);
        System.arraycopy(pay, 0, p, 24, len);
        return p;
    }

    private static void put(byte[] b, int off, int v) {
        b[off]     = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >>> 8) & 0xff);
        b[off + 2] = (byte) ((v >>> 16) & 0xff);
        b[off + 3] = (byte) ((v >>> 24) & 0xff);
    }

    /* ============================ status / log export ============================ */

    /**
     * 更新顶部状态行（UI 优化 #8）。
     *
     * @param text  要显示的文案
     * @param color 颜色（ARGB）；传 0 表示用默认灰
     */
    private void setStatus(final String text, final int color) {
        ui.post(new Runnable() {
            @Override public void run() {
                if (status == null) return;
                status.setText(text);
                if (color != 0) status.setTextColor(color);
            }
        });
    }

    /** 状态色：就绪 / 进行中 / 成功 / 失败。 */
    private static final int C_IDLE    = 0xFF8B949E;
    private static final int C_RUNNING = 0xFFFFC107;
    private static final int C_OK      = 0xFF4CAF50;
    private static final int C_FAIL    = 0xFFF44336;

    /**
     * 注：v28 起删除了「复制日志」按钮（copyLogToClipboard）。
     *     日志区 TextView 自带 android:textIsSelectable="true"，
     *     用户长按即可选中 / 复制任意片段，比整段复制的按钮更好用。
     */
    /** Always write to app-private dir; also try /sdcard for easy pickup. */
    private void saveLogToFile() {
        try {
            String body = "FuxiRoot log\nmodel=" + Build.MODEL + "\nfp=" + Build.FINGERPRINT + "\n" + fullLog.toString();
            File priv = new File(getFilesDir(), "fuxiroot_log.txt");
            FileOutputStream f1 = new FileOutputStream(priv, false);
            f1.write(body.getBytes()); f1.flush(); f1.close();
            String pubPath = "/sdcard/FuxiRoot_log.txt";
            try {
                FileOutputStream f2 = new FileOutputStream(pubPath, false);
                f2.write(body.getBytes()); f2.flush(); f2.close();
            } catch (Throwable t) { pubPath = priv.getAbsolutePath() + " (sdcard failed)"; }
            final String shown = pubPath;
            ui.post(new Runnable() {
                @Override public void run() {
                    Toast.makeText(MainActivity.this, "日志已存: " + shown, Toast.LENGTH_LONG).show();
                }
            });
        } catch (Throwable t) {
            // ignore
        }
    }
    /* ============================ exec helper ============================ */

    private String execCapture(String[] argv, long timeoutMs) {
        Process p = null;
        try {
            p = new ProcessBuilder(argv).redirectErrorStream(true).start();
            final Process fp = p;
            final StringBuilder sb = new StringBuilder();
            Thread rd = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        BufferedReader br = new BufferedReader(new InputStreamReader(fp.getInputStream()));
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line).append("\n");
                    } catch (Throwable ignored) {}
                }
            });
            rd.setDaemon(true);
            rd.start();
            boolean done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!done) {
                p.destroy();
                p.waitFor(2, TimeUnit.SECONDS);
                p.destroyForcibly();
            }
            rd.join(1500);
            return sb.toString();
        } catch (Throwable t) {
            return "[exec error] " + t;
        } finally {
            if (p != null) { try { p.getInputStream().close(); } catch (Throwable ignored) {} }
        }
    }

    private static String tailOf(String s) {
        if (s == null) return "";
        int n = s.length();
        return " | " + (n > 600 ? s.substring(n - 600) : s).replace("\n", " ");
    }

}