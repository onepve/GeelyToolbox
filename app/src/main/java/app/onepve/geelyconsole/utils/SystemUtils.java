package app.onepve.geelyconsole.utils;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SystemUtils {

    private static final String TAG = "SystemUtils";

    public static final String APP_USER_AGENT = "Mozilla/5.0 (Linux; Android 9; IHU516G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/100.0.0.0 Mobile Safari/537.36 GeelyToolbox";

    public static String getAppUserAgent() {
        return APP_USER_AGENT;
    }

    public static class MemInfo {
        public long totalBytes;
        public long usedBytes;
        public long freeBytes;
        public int percentUsed;

        public String getSummary() {
            double usedGb = usedBytes / (1024.0 * 1024.0 * 1024.0);
            double totalGb = totalBytes / (1024.0 * 1024.0 * 1024.0);
            return String.format(Locale.CHINA, "已用 %.1f GB / %.1f GB (%d%%)", usedGb, totalGb, percentUsed);
        }
    }

    public static class StorageInfo {
        public long totalBytes;
        public long usedBytes;
        public long freeBytes;
        public int percentUsed;

        public String getSummary() {
            double usedGb = usedBytes / (1024.0 * 1024.0 * 1024.0);
            double totalGb = totalBytes / (1024.0 * 1024.0 * 1024.0);
            double freeGb = freeBytes / (1024.0 * 1024.0 * 1024.0);
            return String.format(Locale.CHINA, "已用 %.1f GB / %.1f GB (余 %.1f GB, %d%%)", usedGb, totalGb, freeGb, percentUsed);
        }
    }

    public static class OtaExtractResult {
        public boolean success;
        public String url = "";
        public String version = "";
        public String details = "";
    }

    public static final String[] OTA_PACKAGES = new String[]{
            "ecarx.upgrade",
            "com.ecarx.eas.otaservice",
            "com.android.car.systemupdater",
            "com.desaysv.mcuupdate.mcuupdat"
    };

    public static final String KEY_ADB_MASTER_SWITCH = "adb_master_switch";

    public static boolean isAdbMasterSwitchEnabled(Context ctx) {
        if (ctx == null) return true;
        try {
            android.content.SharedPreferences sp = ctx.getSharedPreferences("toolbox_settings", Context.MODE_PRIVATE);
            return sp.getBoolean(KEY_ADB_MASTER_SWITCH, true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static void setAdbMasterSwitchEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        try {
            android.content.SharedPreferences sp = ctx.getSharedPreferences("toolbox_settings", Context.MODE_PRIVATE);
            sp.edit().putBoolean(KEY_ADB_MASTER_SWITCH, enabled).apply();
            if (!enabled) {
                AdbClient.closeAllConnections();
            }
        } catch (Throwable ignored) {}
    }

    public static MemInfo getMemInfo() {
        return getMemoryInfo();
    }

    public static MemInfo getMemoryInfo() {
        MemInfo info = new MemInfo();
        long totalKb = 0;
        long freeKb = 0;
        long buffersKb = 0;
        long cachedKb = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/meminfo"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("MemTotal:")) {
                    totalKb = parseKb(line);
                } else if (line.startsWith("MemFree:")) {
                    freeKb = parseKb(line);
                } else if (line.startsWith("Buffers:")) {
                    buffersKb = parseKb(line);
                } else if (line.startsWith("Cached:")) {
                    cachedKb = parseKb(line);
                }
            }
            long actualFreeKb = freeKb + buffersKb + cachedKb;
            info.totalBytes = totalKb * 1024;
            info.freeBytes = actualFreeKb * 1024;
            info.usedBytes = Math.max(0, info.totalBytes - info.freeBytes);
            if (info.totalBytes > 0) {
                info.percentUsed = (int) Math.round((info.usedBytes * 100.0) / info.totalBytes);
            }
        } catch (Exception e) {
            info.totalBytes = 6L * 1024 * 1024 * 1024;
            info.usedBytes = 2L * 1024 * 1024 * 1024;
            info.freeBytes = 4L * 1024 * 1024 * 1024;
            info.percentUsed = 33;
        }
        return info;
    }

    public static StorageInfo getStorageInfo() {
        StorageInfo info = new StorageInfo();
        try {
            File path = Environment.getDataDirectory();
            StatFs stat = new StatFs(path.getPath());
            long blockSize = stat.getBlockSizeLong();
            long totalBlocks = stat.getBlockCountLong();
            long availableBlocks = stat.getAvailableBlocksLong();

            info.totalBytes = totalBlocks * blockSize;
            info.freeBytes = availableBlocks * blockSize;
            info.usedBytes = Math.max(0, info.totalBytes - info.freeBytes);
            if (info.totalBytes > 0) {
                info.percentUsed = (int) Math.round((info.usedBytes * 100.0) / info.totalBytes);
            }
        } catch (Exception e) {
            info.totalBytes = 64L * 1024 * 1024 * 1024;
            info.usedBytes = 18L * 1024 * 1024 * 1024;
            info.freeBytes = 46L * 1024 * 1024 * 1024;
            info.percentUsed = 28;
        }
        return info;
    }

    private static long parseKb(String line) {
        try {
            String[] parts = line.split("\\s+");
            if (parts.length >= 2) {
                return Long.parseLong(parts[1]);
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private static long prevTotal = 0;
    private static long prevIdle = 0;
    private static int lastCpuUsage = 12;
    private static long lastSampleTime = 0;

    /**
     * Accurate CPU usage using /proc/stat timeslice delta.
     * Prevents false 99% readings caused by kernel drivers in D-state.
     */
    public static class NetStatus {
        public String ip = "127.0.0.1";
        public String ifaceName = "";
        public boolean isWifiOrLan = false;
        public boolean isCellular = false;
        public String typeName = "未连接网络";
        public String message = "车机未连接局域网 Wi-Fi，手机无法直接连接快传网页";

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("ip", ip);
                obj.put("ifaceName", ifaceName);
                obj.put("isWifiOrLan", isWifiOrLan);
                obj.put("isCellular", isCellular);
                obj.put("typeName", typeName);
                obj.put("message", message);
            } catch (Exception ignored) {
            }
            return obj;
        }
    }

    public static NetStatus getNetworkStatus() {
        NetStatus status = new NetStatus();
        String fallbackCellularIp = null;
        String fallbackCellularIface = null;
        String fallbackHotspotIp = null; // 车机自身热点 (ap0)

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                while (interfaces.hasMoreElements()) {
                    NetworkInterface iface = interfaces.nextElement();
                    try {
                        if (iface.isLoopback()) continue;
                    } catch (Exception ignored) {}

                    String name = iface.getName().toLowerCase();
                    // 彻底过滤车联网 TBox 内部专用网卡与虚拟网卡，防止 192.168.225.xx 误导车主
                    if (name.contains("tbox") || name.startsWith("dummy") || name.contains("sit") || name.contains("p2p")) continue;

                    Enumeration<InetAddress> addresses = iface.getInetAddresses();
                    while (addresses.hasMoreElements()) {
                        InetAddress addr = addresses.nextElement();
                        if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                            String host = addr.getHostAddress();
                            if (host == null || host.startsWith("127.")) continue;
                            // 排除车联 TBox 内部私有网段 (192.168.225.x)
                            if (host.startsWith("192.168.225.")) continue;

                            // 1. 优先：Wi-Fi 局域网 / 手机热点客户端 / 有线网络 (wlan0, eth0, rndis)
                            if (name.contains("wlan") || name.contains("rndis") || name.contains("eth")) {
                                status.ip = host;
                                status.ifaceName = name;
                                status.isWifiOrLan = true;
                                status.isCellular = false;
                                status.typeName = name.contains("wlan") ? "Wi-Fi / 手机热点" : "有线/USB 局域网";
                                status.message = "🟢 局域网已就绪，手机连接同一网络后可访问 http://" + host + ":8888";
                                return status;
                            }

                            // 2. 车机自身热点模式 (ap0 / softap)
                            if (name.contains("ap") || name.contains("softap")) {
                                fallbackHotspotIp = host;
                                continue;
                            }

                            // 3. 其它局域网候选
                            if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                                if (status.ip == null) {
                                    status.ip = host;
                                    status.ifaceName = name;
                                    status.isWifiOrLan = true;
                                    status.isCellular = false;
                                    status.typeName = "局域网";
                                    status.message = "🟢 局域网已就绪，手机连接同一网络后可访问 http://" + host + ":8888";
                                }
                            } else {
                                // 4. 蜂窝网络候选
                                if (fallbackCellularIp == null) {
                                    fallbackCellularIp = host;
                                    fallbackCellularIface = name;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        if (status.ip != null) {
            return status;
        }

        // 5. 如果仅检测到车机自身开启了车载热点 (ap0)：
        if (fallbackHotspotIp != null) {
            status.ip = fallbackHotspotIp;
            status.ifaceName = "ap0";
            status.isWifiOrLan = false; // 标为 false，防止误导为可直接反向连入
            status.isCellular = false;
            status.typeName = "车机热点 (仅供上网)";
            status.message = "⚠️ 当前为车机热点模式。受车载系统防火墙隔离保护，手机无法反向访问助手后台；若需使用网页后台或无线快传，请用手机开启热点，并让车机连接手机 Wi-Fi";
            return status;
        }

        // 6. 蜂窝 SIM 流量
        if (fallbackCellularIp != null) {
            status.ip = fallbackCellularIp;
            status.ifaceName = fallbackCellularIface != null ? fallbackCellularIface : "cellular";
            status.isWifiOrLan = false;
            status.isCellular = true;
            status.typeName = "车机内置 SIM 流量";
            status.message = "⚠️ 当前为车机内置 SIM 移动网络 (" + fallbackCellularIp + ")，手机无法跨公网直连！请开启手机热点供车机连接";
            return status;
        }

        return status;
    }

    public static String getCarIpAddress() {
        return getNetworkStatus().ip;
    }

    public static String calculateDynamicCode(int offset) {
        // 100% 对齐吉利车机 XCBTPhone3.apk 原厂固件源码逻辑：
        // 底层基于 SimpleDateFormat("MMddhh")，日期与 12 小时制小时必须严格补齐 2 位！
        Calendar cal = Calendar.getInstance();
        int month = cal.get(Calendar.MONTH) + 1;
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int hour24 = cal.get(Calendar.HOUR_OF_DAY);

        int hour12 = hour24 % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }

        int mVal = month + offset;
        String dayStr = (day < 10) ? ("0" + day) : String.valueOf(day);
        String hourStr = (hour12 < 10) ? ("0" + hour12) : String.valueOf(hour12);

        return "#*" + mVal + dayStr + hourStr;
    }

    /** 缤越COOL / 银河OS E02 专属推荐暗码算法（月份+10） */
    public static String calculateDynamicCode() {
        return calculateDynamicCode(10);
    }

    /** 早期/老固件变体暗码算法（月份+5） */
    public static String calculateDynamicCodePlus5() {
        return calculateDynamicCode(5);
    }

    /** 兼容方法 */
    public static boolean isPlaceholderLockActive() {
        try {
            File themeDir = new File(Environment.getExternalStorageDirectory(), "XUI/theme");
            File lockFile = new File(themeDir, "clock.boat.xtz ");
            return lockFile.exists();
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean applyPlaceholderLock() {
        boolean ok = false;
        try {
            File themeDir = new File(Environment.getExternalStorageDirectory(), "XUI/theme");
            if (!themeDir.exists()) {
                themeDir.mkdirs();
            }
            File lockFile = new File(themeDir, "clock.boat.xtz ");
            if (!lockFile.exists()) {
                ok = lockFile.createNewFile();
            } else {
                ok = true;
            }
        } catch (Exception e) {
            // Fallback using shell touch
            try {
                executeShell("mkdir -p '/sdcard/XUI/theme' && touch '/sdcard/XUI/theme/clock.boat.xtz '");
                File lockFile = new File(new File(Environment.getExternalStorageDirectory(), "XUI/theme"), "clock.boat.xtz ");
                ok = lockFile.exists();
            } catch (Exception ignored) {
            }
        }
        AppLogger.action("防覆写锁", "写入占位防覆写锁文件", ok, "clock.boat.xtz (带空格)");
        return ok;
    }

    public static boolean removePlaceholderLock() {
        boolean deleted = false;
        try {
            File themeDir = new File(Environment.getExternalStorageDirectory(), "XUI/theme");
            File lockFile = new File(themeDir, "clock.boat.xtz ");
            if (lockFile.exists()) {
                deleted = lockFile.delete();
            } else {
                deleted = true;
            }
        } catch (Exception ignored) {
        }
        try {
            executeShell("rm -f '/sdcard/XUI/theme/clock.boat.xtz '");
            File lockFile = new File(new File(Environment.getExternalStorageDirectory(), "XUI/theme"), "clock.boat.xtz ");
            if (!lockFile.exists()) {
                deleted = true;
            }
        } catch (Exception ignored) {
        }
        AppLogger.action("防覆写锁", "清除占位防覆写锁文件", deleted, "clock.boat.xtz (解除拦截)");
        return deleted;
    }

    public static final int APP_STATE_NOT_INSTALLED = 0;
    public static final int APP_STATE_DISABLED = 1;
    public static final int APP_STATE_ENABLED = 2;

    // ================= 高频状态查询缓存（车机性能铁律） =================
    // 背景：主界面顶栏每 2.5s、座舱页每 3s 都会查询「白名单/多媒体/商店/其它应用」状态。
    // 旧实现每次都 spawn 一次 `pm list packages -d <pkg>`（车机上一次 0.5~2 秒），
    // 4~5 次串行即让 WebView JS 线程 / 主线程卡死数十秒 —— 这就是「打开工具箱要等好久才能点按钮」的真凶。
    // 现改为：纯 PackageManager API 秒判 + 全量禁用集合后台预热缓存，热路径零进程开销。

    /** 全量禁用包名集合缓存（仅由后台线程预热，热路径只读） */
    private static volatile java.util.Set<String> disabledPkgsCache = null;
    private static volatile long disabledPkgsCacheAt = 0L;
    private static final long DISABLED_PKGS_TTL_MS = 60_000L;
    private static volatile boolean disabledPkgsFetching = false;

    /** 后台预热「全量禁用包名」缓存；绝不阻塞任何调用线程 */
    public static void warmDisabledPackagesCache() {
        boolean stale = disabledPkgsCache == null
                || (System.currentTimeMillis() - disabledPkgsCacheAt) > DISABLED_PKGS_TTL_MS;
        if (!stale || disabledPkgsFetching) return;
        disabledPkgsFetching = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    java.util.Set<String> set = new java.util.HashSet<>();
                    String out = executeShell("pm list packages -d");
                    if (out != null) {
                        for (String line : out.split("\n")) {
                            String s = line.trim();
                            if (s.startsWith("package:")) set.add(s.substring(8).trim());
                        }
                    }
                    disabledPkgsCache = set;
                    disabledPkgsCacheAt = System.currentTimeMillis();
                } catch (Throwable ignored) {
                } finally {
                    disabledPkgsFetching = false;
                }
            }
        }, "SysDisabledPkgsWarm");
        t.setDaemon(true);
        t.start();
    }

    /**
     * 单个应用的启用状态（性能铁律版：热路径 100% 零 shell）
     * 1. PackageManager 纯 API 秒判（用户停用 / 系统停用 / applicationInfo.enabled=false）
     * 2. 已缓存的全量禁用包名集合兜底（缓存缺失时只触发后台预热，本次直接返回，绝不阻塞）
     */
    public static int getAppDetailedState(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return APP_STATE_NOT_INSTALLED;
        try {
            PackageInfo pi;
            try {
                pi = ctx.getPackageManager().getPackageInfo(pkg, PackageManager.GET_UNINSTALLED_PACKAGES);
            } catch (PackageManager.NameNotFoundException e) {
                return APP_STATE_NOT_INSTALLED;
            }
            if (pi == null) return APP_STATE_NOT_INSTALLED;

            int setting = ctx.getPackageManager().getApplicationEnabledSetting(pkg);
            if (setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED) {
                return APP_STATE_DISABLED;
            }
            if (pi.applicationInfo != null && !pi.applicationInfo.enabled) return APP_STATE_DISABLED;

            java.util.Set<String> cached = disabledPkgsCache;
            if (cached != null && cached.contains(pkg)) return APP_STATE_DISABLED;

            warmDisabledPackagesCache();
            return APP_STATE_ENABLED;
        } catch (Throwable e) {
            return APP_STATE_NOT_INSTALLED;
        }
    }

    public static class OpResult {
        public final boolean success;
        public final String message;
        public final String rawOutput;

        public OpResult(boolean success, String message, String rawOutput) {
            this.success = success;
            this.message = message != null ? message : "";
            this.rawOutput = rawOutput != null ? rawOutput : "";
        }
    }

    public static boolean isPackageInstalled(Context ctx, String pkg) {
        return getAppDetailedState(ctx, pkg) != APP_STATE_NOT_INSTALLED;
    }

    public static boolean isOtaFrozen(Context ctx) {
        // True if ecarx.upgrade is either disabled or not enabled
        return getAppDetailedState(ctx, "ecarx.upgrade") == APP_STATE_DISABLED;
    }

    public static String executePrivileged(Context ctx, String cmd) {
        // 1. Try Localhost ADB TCP (uid 2000 shell privileged access)
        // ⚠️ 用「带缓存」的端口探测：旧实现每次都要对 127.0.0.1/localhost/车机IP 各做一次 1 秒探测，
        //    在 ADB 未开启的车机上等于每次调用先白等 3 秒 —— 常驻服务 3 秒一次轮询时直接卡死主链路。
        try {
            if (isAdbMasterSwitchEnabled(ctx) && AdbClient.isAdbPortOpenCached()) {
                AdbClient.AdbResult adbRes = AdbClient.execute(ctx, cmd);
                if (adbRes != null && adbRes.success && adbRes.output != null) {
                    return adbRes.output;
                }
            }
        } catch (Exception ignored) {
        }

        // 2. 普通 shell 执行兜底
        // ⚠️ 本软件不申请、不使用 root（su）权限：所有功能要么走常规 API，要么走本地 ADB
        //    （uid 2000 shell 特权通道）。历史上此处曾有 su 备用通道，会在无 ADB 的已 root
        //    车机上触发 root 授权弹窗，已按「零 root 申请」要求彻底移除。
        return executeShell(cmd);
    }

    /**
     * 带硬超时的进程执行（返回 null 表示超时 / 失败，绝不阻塞调用线程超过 timeoutMs）
     */
    /**
     * 带硬超时的进程执行（返回 null 表示超时 / 失败，绝不阻塞调用线程超过 timeoutMs）
     */
    public static String execProcess(String arg0, String arg1, String arg2, long timeoutMs) {
        final java.util.concurrent.atomic.AtomicReference<String> out = new java.util.concurrent.atomic.AtomicReference<>(null);
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    java.util.List<String> cmdList = new java.util.ArrayList<>();
                    if (arg0 != null) cmdList.add(arg0);
                    if (arg1 != null) cmdList.add(arg1);
                    if (arg2 != null) cmdList.add(arg2);
                    Process p = Runtime.getRuntime().exec(cmdList.toArray(new String[0]));
                    BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()), 1024);
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                        if (sb.length() > 65536) break;
                    }
                    if (!p.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                        p.destroy();
                        return;
                    }
                    if (p.exitValue() == 0 || sb.length() > 0) {
                        out.set(sb.toString());
                    }
                } catch (Throwable ignored) {
                }
            }
        }, "SysExecTimeout");
        t.setDaemon(true);
        t.start();
        try {
            t.join(timeoutMs + 200L);
        } catch (InterruptedException ignored) {
        }
        return out.get();
    }

    /**
     * 带硬超时的特权命令执行（专供常驻轮询线程使用，超时返回 ""）
     * 用于 dumpsys 等可能因权限/ADB 未开启而长时间无响应的读取，确保轮询 tick 永不卡死。
     */
    public static String executeWithTimeout(Context ctx, String cmd, long timeoutMs) {
        final java.util.concurrent.atomic.AtomicReference<String> out = new java.util.concurrent.atomic.AtomicReference<>("");
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String r = executePrivileged(ctx, cmd);
                    if (r != null) out.set(r);
                } catch (Throwable ignored) {
                }
            }
        }, "SysPrivTimeout");
        t.setDaemon(true);
        t.start();
        try {
            t.join(timeoutMs);
        } catch (InterruptedException ignored) {
        }
        return out.get();
    }

    public static String executeShell(String cmd) {
        StringBuilder sb = new StringBuilder();
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            process.waitFor();
        } catch (Exception e) {
            sb.append("Error: ").append(e.getMessage());
        }
        return sb.toString().trim();
    }

    /**
     * 强特权执行通道：必须且只能走 uid 2000 本地 ADB 特权管道！
     * 坚决严禁降级回退到无权限的普通 shell，支持自动重试确保高可靠执行。
     */
    public static String executeStrictPrivileged(Context ctx, String cmd, int maxRetries) {
        if (cmd == null || cmd.trim().isEmpty()) return null;
        if (!isAdbMasterSwitchEnabled(ctx)) return null;
        for (int i = 0; i < maxRetries; i++) {
            try {
                if (AdbClient.isAdbPortOpenCached()) {
                    AdbClient.AdbResult adbRes = AdbClient.execute(ctx, cmd);
                    if (adbRes != null && adbRes.success && adbRes.output != null) {
                        return adbRes.output;
                    }
                }
            } catch (Exception ignored) {}
            if (i < maxRetries - 1) {
                try {
                    Thread.sleep(150);
                } catch (InterruptedException ignored) {}
            }
        }
        return null;
    }

    public static OpResult setPackageEnabled(Context ctx, String pkg, boolean enable) {
        OpResult result;
        if (!isAdbMasterSwitchEnabled(ctx)) {
            result = new OpResult(false, "ADB 总开关已关闭，功能无法使用", "");
            AppLogger.action("应用冻结", (enable ? "解冻: " : "冻结: ") + pkg, false, result.message);
            return result;
        }
        // 关键：立即清空禁用包名内存缓存，强制回读底层真实状态
        disabledPkgsCache = null;
        disabledPkgsCacheAt = 0L;
        try {
            String cmd = enable ? ("pm enable " + pkg + " || pm unhide " + pkg) : ("pm disable-user --user 0 " + pkg + " || pm disable " + pkg + " || pm hide " + pkg);
            // 严禁普通 shell 兜底，必须且只能通过 ADB 特权管道执行，自动重试 3 次！
            String out = executeStrictPrivileged(ctx, cmd, 3);
            if (out == null) {
                result = new OpResult(false, "ADB 特权服务未就绪或未响应，操作未生效，请稍后重试 (请检查本地 5555 ADB 授权)", "");
                AppLogger.action("应用冻结", (enable ? "解冻: " : "冻结: ") + pkg, false, result.message);
                return result;
            }

            if (!enable) {
                try {
                    executeStrictPrivileged(ctx, "am force-stop " + pkg, 2);
                } catch (Throwable ignored) {}
            }
            disabledPkgsCache = null;
            disabledPkgsCacheAt = 0L;

            if (out.contains("new state") || out.contains("enabled") || out.contains("disabled") || out.contains("Success") || out.contains("unhidden") || out.contains("hidden") || out.contains("Package " + pkg)) {
                result = new OpResult(true, enable ? "已成功解冻恢复" : "已成功安全冻结", out);
            } else {
                try {
                    Thread.sleep(80);
                } catch (InterruptedException ignored) {}
                disabledPkgsCache = null;
                disabledPkgsCacheAt = 0L;
                int state = getAppDetailedState(ctx, pkg);
                boolean ok = enable ? (state == APP_STATE_ENABLED) : (state == APP_STATE_DISABLED);
                if (ok) {
                    result = new OpResult(true, enable ? "已成功解冻恢复" : "已成功安全冻结", out);
                } else {
                    result = new OpResult(false, "ADB 指令已发送但底层未生效: " + out.trim(), out);
                }
            }
        } catch (Exception e) {
            result = new OpResult(false, "操作异常: " + e.getMessage(), "");
        }
        if ("com.ecarx.multimedia".equals(pkg) && result.success) {
            SteeringWheelKeyManager.updateMultimediaFrozenCache(!enable);
        }
        AppLogger.action("应用冻结", (enable ? "解冻: " : "冻结: ") + pkg, result.success, result.message);
        return result;
    }

    public static void executeReboot(Context ctx) {
        AppLogger.action("系统电源", "触发一键重启车机 (reboot)", true, "整车完整冷启动");
        executePrivileged(ctx, "reboot || svc power reboot");
    }

    /** 清除应用数据（pm clear） */
    public static OpResult clearAppData(Context ctx, String pkg) {
        OpResult result;
        try {
            String out = executePrivileged(ctx, "pm clear " + pkg);
            if (out != null && out.contains("Success")) {
                result = new OpResult(true, "已清除 " + pkg + " 全部数据", out);
            } else {
                result = new OpResult(false, (out != null && !out.isEmpty()) ? out : "清除失败：ADB 端口未响应", out == null ? "" : out);
            }
        } catch (Exception e) {
            result = new OpResult(false, "清除异常: " + e.getMessage(), "");
        }
        AppLogger.action("应用管理", "清空应用数据: " + pkg, result.success, result.message);
        return result;
    }

    /** 卸载应用（pm uninstall --user 0；失败退回到 pm uninstall） */
    /** 是否系统预装应用 */
    /**
     * 获取工具箱下载目录：/sdcard/Download/
     * 保持系统原生 Download 目录，与 Android DocumentsUI 官方标准最稳契合，
     * 根治深层子目录导致的各类定制车机文件管理闪退与找不到路径问题。
     */
    public static String formatFileSize(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.CHINA, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.CHINA, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    public static long getDirSizeBytes(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        long size = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                size += (f.isFile() ? f.length() : getDirSizeBytes(f));
            }
        }
        return size;
    }

    public static class CleanDownloadResult {
        public int deletedFiles = 0;
        public long freedBytes = 0;
    }

    public static CleanDownloadResult cleanDownloadDirectory(int mode) {
        CleanDownloadResult result = new CleanDownloadResult();
        try {
            File downloadDir = getAppDownloadDir();
            if (downloadDir == null || !downloadDir.exists()) return result;
            File[] list = downloadDir.listFiles();
            if (list != null) {
                for (File file : list) {
                    String lower = file.getName().toLowerCase();
                    boolean isVoiceProtected = file.isDirectory() && (lower.contains("车载语音自定义") || lower.contains("语音") || lower.contains("voice") || lower.contains("audio") || lower.contains("sound"));
                    if (isVoiceProtected) {
                        // 语音素材专属保护白名单，清理下载目录时永久跳过，防止误删用户自定义音频源素材
                        continue;
                    }
                    if (mode == 1) {
                        result.freedBytes += (file.isFile() ? file.length() : getDirSizeBytes(file));
                        if (deleteRecursiveBool(file)) result.deletedFiles++;
                    } else if (mode == 2) {
                        if (file.isDirectory()) {
                            File[] sub = file.listFiles();
                            if (sub == null || sub.length == 0) {
                                if (file.delete()) result.deletedFiles++;
                            } else {
                                if (lower.contains("voice") || lower.contains("audio") || lower.contains("sound") || lower.contains("语音")) {
                                    continue;
                                }
                                for (File sf : sub) {
                                    if (sf.isFile() && (sf.getName().endsWith(".apk") || sf.getName().endsWith(".zip") || sf.getName().endsWith(".tmp"))) {
                                        result.freedBytes += sf.length();
                                        if (sf.delete()) result.deletedFiles++;
                                    }
                                }
                            }
                        } else if (file.isFile()) {
                            result.freedBytes += file.length();
                            if (file.delete()) result.deletedFiles++;
                        }
                    } else if (mode == 3) {
                        if (file.isFile()) {
                            result.freedBytes += file.length();
                            if (file.delete()) result.deletedFiles++;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return result;
    }

    private static boolean deleteRecursiveBool(File fileOrDirectory) {
        if (fileOrDirectory.isDirectory()) {
            File[] children = fileOrDirectory.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursiveBool(child);
                }
            }
        }
        return fileOrDirectory.delete();
    }

    public static File getAppDownloadDir() {
        File dir = new File(Environment.getExternalStorageDirectory(), "Download");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static void ensureAppDirectories(Context context) {
        try {
            File dir = getAppDownloadDir();
            if (!dir.exists()) dir.mkdirs();
            File customPoolDir = new File(dir, "车载语音自定义");
            if (!customPoolDir.exists()) customPoolDir.mkdirs();

            // 自动平滑迁移历史旧目录 00_车机应用/ 下的文件到 Download/，老版本无缝过渡（纯 Java 极速迁移，不触碰 ADB）
            try {
                File oldDedicatedDir = new File(Environment.getExternalStorageDirectory(), "Download/00_车机应用");
                if (oldDedicatedDir.exists() && oldDedicatedDir.isDirectory()) {
                    File[] oldFiles = oldDedicatedDir.listFiles();
                    if (oldFiles != null) {
                        for (File of : oldFiles) {
                            if (of.isDirectory() && "语音主题包".equals(of.getName())) {
                                // 历史遗留语音主题包迁移至 GeelyPilot/voices/ 物理隔离目录
                                File targetVoiceRoot = new File(Environment.getExternalStorageDirectory(), "GeelyPilot/voices");
                                if (!targetVoiceRoot.exists()) targetVoiceRoot.mkdirs();
                                File[] vfs = of.listFiles();
                                if (vfs != null) {
                                    for (File vf : vfs) {
                                        vf.renameTo(new File(targetVoiceRoot, vf.getName()));
                                    }
                                }
                                of.delete();
                            } else {
                                of.renameTo(new File(dir, of.getName()));
                            }
                        }
                    }
                    deleteRecursive(oldDedicatedDir);
                }
            } catch (Exception ignored) {}

            if (context != null) {
                android.media.MediaScannerConnection.scanFile(context, new String[]{
                        dir.getAbsolutePath()
                }, null, null);
            }
        } catch (Exception ignored) {}
    }

    public static boolean openFileManager(Context context) {
        return openDocumentsUI(context);
    }

    public static boolean openDocumentsUI(Context context) {

        // Strategy 1: 标准原生 Action VIEW_DOWNLOADS (原生系统下载目录，官方标准最稳入口，绝不闪退)
        try {
            Intent intent = new Intent("android.intent.action.VIEW_DOWNLOADS");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception ignored) {
        }

        // Strategy 2: LauncherActivity of DocumentsUI
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName("com.android.documentsui", "com.android.documentsui.LauncherActivity"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception ignored) {
        }

        // Strategy 3: View Storage Primary Root
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse("content://com.android.externalstorage.documents/root/primary"), "*/*");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception ignored) {
        }

        // Strategy 4: Action OPEN_DOCUMENT with OPENABLE
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception ignored) {
        }

        // Strategy 5: FilesActivity direct component
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setComponent(new ComponentName("com.android.documentsui", "com.android.documentsui.files.FilesActivity"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception ignored) {
        }

        // Strategy 5.5: 常见车载/第三方文件管理器探测启动
        String[] altFileManagers = {
            "com.cxinventor.file.extractor",
            "com.estrongs.android.pop",
            "bin.mt.plus",
            "com.ghisler.android.TotalCommander",
            "com.lonelycatgames.Xplore"
        };
        for (String pkg : altFileManagers) {
            try {
                Intent intent = context.getPackageManager().getLaunchIntentForPackage(pkg);
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                    return true;
                }
            } catch (Exception ignored) {}
        }

        // Strategy 6: Shell am start fallback
        try {
            executeShell("am start -a android.intent.action.VIEW_DOWNLOADS || am start -n com.android.documentsui/.files.FilesActivity");
            return true;
        } catch (Exception ignored) {
        }

        return false;
    }

    public static boolean openSystemSettings(Context context) {
        try {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean openApplicationSettings(Context context) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return true;
            } catch (Exception ignored) {
                return false;
            }
        }
    }

    public static boolean openAccessibilitySettings(Context context) {
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static int cleanBackgroundProcesses(Context context) {
        int count = 0;
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                List<android.app.ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
                if (list != null) {
                    String myPkg = context.getPackageName();
                    for (android.app.ActivityManager.RunningAppProcessInfo info : list) {
                        if (info.pkgList != null) {
                            for (String pkg : info.pkgList) {
                                if (!pkg.equals(myPkg) && !pkg.contains("geely") && !pkg.contains("android") && !pkg.contains("system") && !pkg.contains("ecarx")) {
                                    am.killBackgroundProcesses(pkg);
                                    count++;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return count;
    }

    /** 依次尝试 candidates 里的 pkg/activity，首个启动成功即返回 true（供原厂入口探测共用） */
    private static boolean startFirstAvailable(Context context, String[][] candidates) {
        for (String[] comp : candidates) {
            try {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.setComponent(new ComponentName(comp[0], comp[1]));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return true;
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    public static boolean openEngineerMode(Context context) {
        return startFirstAvailable(context, new String[][]{
                {"ecarx.debugtools", "ecarx.debugtools.MainActivity"},
                {"com.mediatek.engineermode", "com.mediatek.engineermode.EngineerMode"},
                {"ecarx.debugtools", "ecarx.debugtools.install.InternalInstallActivity"},
                {"com.ecarx.factory", "com.ecarx.factory.MainActivity"}
        });
    }

    public static boolean openSystemUpdate(Context context) {
        String[] updatePkgs = new String[]{
            "com.android.car.systemupdater",
            "ecarx.upgrade",
            "com.ecarx.eas.otaservice",
            "com.desaysv.mcuupdate.mcuupdat"
        };
        for (String pkg : updatePkgs) {
            try {
                Intent intent = context.getPackageManager().getLaunchIntentForPackage(pkg);
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                    return true;
                }
            } catch (Exception ignored) {}
        }
        try {
            Intent intent = new Intent("android.settings.SYSTEM_UPDATE_SETTINGS");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception ignored) {}
        try {
            executeShell("am start -a android.settings.SYSTEM_UPDATE_SETTINGS || am start -n com.android.car.systemupdater/.SystemUpdaterActivity || am start -n ecarx.upgrade/.MainActivity");
            return true;
        } catch (Exception ignored) {}
        return false;
    }

    public static volatile String sOtaCaptureUrl = "";

    public static OtaExtractResult extractOtaUrl() {
        OtaExtractResult result = new OtaExtractResult();

        // 1. Check /sdcard/ota_update/ files
        try {
            File otaDir = new File(Environment.getExternalStorageDirectory(), "ota_update");
            if (otaDir.exists()) {
                List<File> fileList = new ArrayList<>();
                collectFiles(otaDir, fileList);
                for (File f : fileList) {
                    if (f.isFile() && f.length() < 5 * 1024 * 1024) {
                        String text = readFileHead(f, 64 * 1024);
                        String url = extractUrlFromText(text);
                        if (url != null) {
                            result.success = true;
                            result.url = url;
                            sOtaCaptureUrl = url;
                            result.details = "发现于升级缓存: " + f.getName();
                            return result;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        // 2. Check logcat
        try {
            String logs = executeShell("logcat -d -v time | grep -iE 'downloadUrl|download_url|fota.*\\.zip|upgrade.*\\.zip|ota.*\\.zip' | tail -n 30");
            if (logs != null && !logs.isEmpty()) {
                String url = extractUrlFromText(logs);
                if (url != null) {
                    result.success = true;
                    result.url = url;
                    sOtaCaptureUrl = url;
                    result.details = "从系统实时日志中捕获";
                    return result;
                }
            }
        } catch (Exception ignored) {
        }

        // 3. Check shared_prefs
        try {
            String spLogs = executeShell("grep -roa 'https*://[^ \\\"\\'<>]*\\.zip' /data/data/ecarx.upgrade/ /data/data/com.ecarx.eas.otaservice/ 2>/dev/null");
            if (spLogs != null && !spLogs.isEmpty()) {
                String url = extractUrlFromText(spLogs);
                if (url != null) {
                    result.success = true;
                    result.url = url;
                    sOtaCaptureUrl = url;
                    result.details = "从 OTA 服务存储配置中提取";
                    return result;
                }
            }
        } catch (Exception ignored) {
        }

        result.success = false;
        sOtaCaptureUrl = "";
        return result;
    }

    /**
     * 将多个文件打包为 zip
     */
    public static boolean zipFiles(List<File> srcFiles, File destZip) {
        if (srcFiles == null || srcFiles.isEmpty()) return false;
        java.util.zip.ZipOutputStream zos = null;
        try {
            zos = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(destZip));
            byte[] buffer = new byte[64 * 1024];
            for (File srcFile : srcFiles) {
                if (srcFile == null || !srcFile.exists() || srcFile.length() == 0) continue;
                java.io.FileInputStream fis = null;
                try {
                    java.util.zip.ZipEntry zipEntry = new java.util.zip.ZipEntry(srcFile.getName());
                    zos.putNextEntry(zipEntry);
                    fis = new java.io.FileInputStream(srcFile);
                    int length;
                    while ((length = fis.read(buffer)) >= 0) {
                        zos.write(buffer, 0, length);
                    }
                    zos.closeEntry();
                } finally {
                    if (fis != null) {
                        try { fis.close(); } catch (Exception ignored) {}
                    }
                }
            }
            return true;
        } catch (Exception e) {
            Log.e("SystemUtils", "zipFiles error: " + e.getMessage());
            return false;
        } finally {
            if (zos != null) {
                try { zos.close(); } catch (Exception ignored) {}
            }
        }
    }

    public static boolean zipSingleFile(File srcFile, File destZip) {
        if (srcFile == null || !srcFile.exists()) return false;
        java.util.zip.ZipOutputStream zos = null;
        java.io.FileInputStream fis = null;
        try {
            zos = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(destZip));
            java.util.zip.ZipEntry zipEntry = new java.util.zip.ZipEntry(srcFile.getName());
            zos.putNextEntry(zipEntry);
            fis = new java.io.FileInputStream(srcFile);
            byte[] buffer = new byte[64 * 1024];
            int length;
            while ((length = fis.read(buffer)) >= 0) {
                zos.write(buffer, 0, length);
            }
            zos.closeEntry();
            return true;
        } catch (Exception e) {
            Log.e("SystemUtils", "zipSingleFile error: " + e.getMessage());
            return false;
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Exception ignored) {}
            }
            if (zos != null) {
                try { zos.close(); } catch (Exception ignored) {}
            }
        }
    }


    private static final java.util.regex.Pattern PATTERN_PHONE = java.util.regex.Pattern.compile("(?<!\\d)(1[3-9]\\d{9})(?!\\d)");
    private static final java.util.regex.Pattern PATTERN_VIN = java.util.regex.Pattern.compile("(?i)\\b([A-HJ-NPR-Z0-9]{4})[A-HJ-NPR-Z0-9]{9}([A-HJ-NPR-Z0-9]{4})\\b");
    private static final java.util.regex.Pattern PATTERN_LATLNG = java.util.regex.Pattern.compile("(?i)LatLng\\{[^}]*\\}");
    // 键名两侧可能带引号（埋点 JSON 写作 "latitude":31.72），旧正则只认 latitude= 因此整段漏掉
    private static final java.util.regex.Pattern PATTERN_GPS_COORD = java.util.regex.Pattern.compile("(?i)([\"']?(?:latitude|longitude|poiLatitude|poiLongitude)[\"']?\\s*[:=]\\s*)([0-9]+\\.[0-9]+)");
    // v1.8.32.13 补齐三处真实漏点（2026-11-12 430884 包实测：45,937 行里 287 行仍带明文坐标/设备号）
    // ① 系统定位原文 Location[gps 31.720748,118.353723 hAcc=...] —— 键名不是 latitude，旧正则完全没命中
    private static final java.util.regex.Pattern PATTERN_LOCATION_OBJ = java.util.regex.Pattern.compile(
            "(?i)(Location\\[(?:gps|network|passive|fused)\\s*)(-?[0-9]+\\.[0-9]+)\\s*,\\s*(-?[0-9]+\\.[0-9]+)");
    // ② MNLD/原生层 lat=31.720748 lng=118.353723 简写 —— 不是 latitude=，旧正则同样漏掉
    private static final java.util.regex.Pattern PATTERN_LATLNG_SHORT = java.util.regex.Pattern.compile(
            "(?i)\\b(lat|lon|lng|latitude|longitude)\\s*[=:]\\s*(-?[0-9]{2,3}\\.[0-9]{3,})");
    // ③ 埋点 JSON 的设备指纹（ecarx_device_id / distinct_id / anonymous_id / $device_id / pcode），
    //    与应用身份强绑定，属于必须抹除的设备标识；旧版只处理了 getXDSN:/deviceID: 两种写法
    private static final java.util.regex.Pattern PATTERN_DEVICE_FINGERPRINT = java.util.regex.Pattern.compile(
            "(?i)(\"?(?:ecarx_device_id|distinct_id|anonymous_id|\\$device_id|device_id|pcode)\"?\\s*[:=]\\s*\"?)([A-Za-z0-9_\\-]{6,})");
    // ④ 车机 IMEI（15 位 86 开头）与埋点设备 UID：430884 包实测 T-Box 串号 868337038618101、
    //    "uid.string":"B0928A74...|0" 全部裸奔。这两项能直接定位到具体一台车，比 VIN 还敏感。
    private static final java.util.regex.Pattern PATTERN_IMEI = java.util.regex.Pattern.compile("\\b86[0-9]{13}\\b");
    private static final char QUOTE = (char) 34;   // 双引号，避开 Java 源码里 \" 的转义地狱
    private static final java.util.regex.Pattern PATTERN_TRACK_UID = java.util.regex.Pattern.compile(
            "(?i)(" + QUOTE + "uid\\.string" + QUOTE + "\\s*:\\s*" + QUOTE + ")[^" + QUOTE + "]+");
    private static final java.util.regex.Pattern PATTERN_MAC = java.util.regex.Pattern.compile(
            "\\b(?:[0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}\\b");
    private static final java.util.regex.Pattern PATTERN_ADDRESS = java.util.regex.Pattern.compile("(?i)(address|geofullAddress|formatedAddress|poiName)\\s*[:=]\\s*['\"][^'\"]*['\"]");
    private static final java.util.regex.Pattern PATTERN_XDSN = java.util.regex.Pattern.compile("(?i)(getXDSN|deviceID|XDSN)\\s*[:=]\\s*([A-Za-z0-9_]{4})[A-Za-z0-9_]{4,}([A-Za-z0-9_]{4})");

    // ⑤ 亿咖通硬件唯一码 IHUID（本车日志实测 57 处裸奔：getIHUID: … 50 处 / ihuId=… 2 处 /
    //    MQTT 广播名与 X-CLIENT-ID 里的裸值 5 处），能直接定位到具体一台车机，与 VIN 同级敏感；
    //    旧版脱敏只覆盖 VIN 与埋点设备号，完全没管它。注意不能加 \b 锚点：getIHUID 前接字母会被吃掉
    private static final java.util.regex.Pattern PATTERN_IHUID = java.util.regex.Pattern.compile(
            "(?i)(ihu_?id\\s*[:=]\\s*['\"]?)([A-Za-z0-9_\\-]{8,})");

    // IHUID 真实值惰性缓存：裸值没有任何关键字可抓，只能按值全文抹除
    private static volatile String CACHED_IHUID;
    private static volatile boolean IHUID_LOADED;

    private static String cachedIhuId() {
        if (!IHUID_LOADED) {
            synchronized (SystemUtils.class) {
                if (!IHUID_LOADED) {
                    String v = getSystemProp("ro.ecarx.ihuid", "");
                    if (v.isEmpty() || isDummyVinOrSn(v)) v = getSystemProp("persist.sys.ecarx.ihuid", "");
                    if (v.isEmpty() || isDummyVinOrSn(v)) v = "";
                    if (!v.isEmpty()) {
                        String cleanIhuid = v.replaceAll("[^a-zA-Z0-9_\\-]", "");
                        v = cleanIhuid.length() >= 8 ? cleanIhuid : "";
                    }
                    CACHED_IHUID = v != null ? v : "";
                    IHUID_LOADED = true;
                }
            }
        }
        return CACHED_IHUID != null ? CACHED_IHUID : "";
    }

    /**
     * 读完整车架号（17 位）。只有真实完整 VIN 才算数：
     * 云备份用它认车，读不到就禁用云备份，绝不用硬件码、芯片序列号顶替——
     * 否则两台不同车会算出同一个云端地址、互相覆盖备份。
     */
    public static String getFullVin(Context context) {
        String vin = getSystemProp("ro.ecarx.vin", "");
        if (!isRealVin(vin)) vin = getSystemProp("persist.sys.vin", "");
        if (!isRealVin(vin)) vin = getSystemProp("ro.vin", "");
        if (!isRealVin(vin)) vin = getSystemProp("persist.sys.ecarx.vin", "");
        if (!isRealVin(vin)) {
            try {
                Class<?> devClass = Class.forName("com.ecarx.xui.adaptapi.device.Device");
                Object devObj = devClass.getMethod("create", Context.class).invoke(null, context);
                if (devObj != null) {
                    Object res = devObj.getClass().getMethod("getVin").invoke(devObj);
                    if (res instanceof String && isRealVin((String) res)) vin = (String) res;
                }
            } catch (Throwable ignored) {}
        }
        return isRealVin(vin) ? vin.trim().toUpperCase(java.util.Locale.US) : "";
    }

    /** 是否为真实完整车架号：17 位、只用 VIN 合法字符（不含 I/O/Q）、且不是出厂占位符 */
    private static boolean isRealVin(String v) {
        if (v == null) return false;
        String s = v.trim().toUpperCase(java.util.Locale.US);
        if (isDummyVinOrSn(s)) return false;
        return s.matches("^[A-HJ-NPR-Z0-9]{17}$");
    }

    // 噪音特征过滤：排除 Wi-Fi 扫描、蓝牙 BLE 嗅探、360 逐帧渲染、声卡 20ms 死循环轮询、UI 掉帧、GC、系统压制等纯噪音
    private static final String[] NOISE_PATTERNS = {
        // 1. 无线 Wi-Fi 扫描与驱动心跳
        "wificond", "WifiScanningService", "WifiScanner", "wpa_supplicant",
        "WifiHAL", "WifiConfigStore", "WifiNetworkAgent", "WifiConnectivityManager",
        "WifiProxy-->", "android.net.wifi.SCAN_RESULTS",

        // 2. 蓝牙 BLE 广播嗅探 (非车机配对/通话/音频连接)
        "BtGatt.GattService", "bt_btif_scan", "BluetoothLeScanner",

        // 3. 360 环视逐帧模型绘制与相机释放 (状态机与触发源完整保留)
        "ecarx_avm_ModelDraw", "LiteCameraFrame",

        // 4. 声卡底层死循环轮询与 20ms 级重复音量打印
        "APM_AudioPolicyManager", "abs(mReverseValue -", "setFinalVolume, v:",

        // 5. 界面掉帧与底层图形管线
        "Choreographer", "SurfaceFlinger", "OpenGLRenderer", "RenderThread",

        // 6. 虚拟机 GC 垃圾回收脉冲
        "concurrent mark sweep GC", "concurrent copying GC", "Explicit concurrent mark sweep",

        // 7. 系统压制行与大数据埋点
        // chatty = logd 按进程限流的记账行（expire N lines / identical N lines），
        // 只说明「某个进程刷屏被 limit 掉了」，**不证明缓冲区被覆盖**。
        // 保留它做排查线索：功能失灵时能一眼看出是不是目标进程的日志被限流吃掉。
        // 成本每包几十行、无功能影响，远小于丢失线索的代价。
        "SA.AnalyticsMessages", "SA.TrackTaskManager",

        // 8. 联发科 MTK GPS/GNSS 底层芯片原始时钟与测量数据 (非业务导航，高频硬件灌水)
        "get_gnss_measurement_clock_data", "update_gnss_measurement",
        "mtk_gps_mnl_trigger_mpe", "mtk_gps_sys_gps_mnl_callback", "mnl2hal_gnss_measurements",
        "mtk_gps_sys_nmea_output", "main_event_hdlr", "gps_control_thread",
        "mnld_main_thread", "update_gnss_clock", "send_active_notify",
        "GpsLocationProvider: Location changed", "NativeGnssStatus",

        // 9. 第三方音乐播放器高频 AudioTrack 缓冲心跳 (20ms/次)
        ", streamType=3",

        // 10. WiFi 内核驱动底层 Netlink 等待心跳 (不影响上层 WifiManager 开关与状态监测)
        "nl80211: wait for nl cmd",

        // 11. 预装第三方应用与桌面高频轮询噪音 (输入法、导航心跳、桌面卡片打卡)
        "lyre_logger", "iov_ime_sl", "getStackStackInfosByDisplayId",
        "PermissionUtils", "EcarxAutoFactorGps", "XCNaviService",
        "CarMediaWidget", "BD>SigCommManager", "[AutoMapSDK]MapSDKImpl",
        "Calling a method in the system process without a qualified user",
        "mGpsObserverLocation", "FlowUIHandler] >>>>> Dispatching to Handler",

        // 12. 车机触控滑动事件与系统底层冗余日志
        "BDSMessageConversionUtility", "processPointerEvent handled = true",
        "Found stale backup journal", "Ignoring duplicate uses-permissions"
    };

    // 防误杀白名单 (包含以下车身/业务核心关键字绝对不拦截)
    private static final String[] SAFE_LOG_PATTERNS = {
        "SerialControl", "VehId=", "Vehicle_Gear", "DoorState", "GearState",
        "FL_DOOR", "FR_DOOR", "RL_DOOR", "RR_DOOR", "TRUNK", "SWC",
        "reportKeyToAdaptApi", "shouldCallback", "ECARX_KEY", "CarAudioInfo",
        "Get Speed", "PEPS_PowerMode", "INFO_ID_", "GeelyToolbox", "VehicleAutomationService",
        "VehicleVoicePlayer", "ecarx_avm_state", "AvmServiceManger", "AvmStateManger",
        "camera_state", "turnlight=", "goc", "XCBTPhone", "A2dpSink", "EasMediaBridge"
    };

    public static boolean isNoiseLogLine(String line) {
        if (line == null || line.isEmpty()) return true;
        // 优先白名单放行
        for (int i = 0; i < SAFE_LOG_PATTERNS.length; i++) {
            if (line.contains(SAFE_LOG_PATTERNS[i])) {
                return false;
            }
        }
        // 黑名单噪音判定
        for (int i = 0; i < NOISE_PATTERNS.length; i++) {
            if (line.contains(NOISE_PATTERNS[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * 噪音折叠（v1.8.32.11 新增，替代 isNoiseLogLine 的「整类删除」）。
     *
     * 【车主铁律】脱敏是主目的，去噪只是减体积。噪音里也可能藏着我们需要的东西——
     *   一旦整类删掉，出问题就彻底没线索，那就没法分析问题了。
     * 【做法】每类噪音保留前 {@link #NOISE_SAMPLE_KEEP} 条原文，之后同类只累加计数，
     *   在噪音结束时补一行「同类噪音已折叠 N 条」。真正重复的才折叠，不丢证据。
     *
     * @return 命中返回 true 并累加计数；调用方据此决定是否写这一行（不写时由 endNoiseFold 补汇总行）
     */
    private static final int NOISE_SAMPLE_KEEP = 3;
    private static final java.util.HashMap<String, Integer> noiseKeepCount = new java.util.HashMap<>();
    private static final java.util.HashMap<String, Integer> noiseFoldCount = new java.util.HashMap<>();



    /** 经纬度键值脱敏：值必须以 0.000000 覆盖，用 Matcher 循环拼接避免 "$1" 后紧跟数字被误读成 $10。 */
    private static String redactGpsCoord(String text) {
        java.util.regex.Matcher m = PATTERN_GPS_COORD.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(m.group(1) + "0.000000"));
        }
        m.appendTail(sb);
        return sb.toString();
    }




    public static String getSystemProp(String key, String def) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            java.lang.reflect.Method m = sp.getMethod("get", String.class, String.class);
            String val = (String) m.invoke(null, key, def);
            if (val != null && !val.trim().isEmpty()) {
                return val.trim();
            }
        } catch (Throwable ignored) {}
        try {
            String val = executeShell("getprop " + key);
            if (val != null && !val.trim().isEmpty()) {
                return val.trim();
            }
        } catch (Throwable ignored) {}
        return def;
    }

    /** 主机代号规范格式：IHU 前缀 + 3~4 位数字 + 可选 G 后缀（如 IHU516G / IHU535G / IHU8155） */
    private static final java.util.regex.Pattern CHIP_CODE_PATTERN =
            java.util.regex.Pattern.compile("IHU\\s*([0-9]{3,4})G?", java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * 本机默认料号：缤越 COOL 2022（SX11 / E02 板族）。
     *
     * <p>本软件是专为这台车开发的，所以「什么都读不到」时按本车处理，
     * 专车功能（挡位仲裁、方控、车门、电压）照常生效 —— 这是「默认自己人」。
     * 注意与铁律的区别：车机报了别的料号就绝不覆盖，绝不拿本值顶替别人的识别结果。</p>
     */
    public static final String DEFAULT_CHIP_CODE = "IHU516G";

    /**
     * 车机是否自报了「不是本车」的身份（任何别的料号、别的车型代号、或裸报 ECARX）。
     * 命中即说明这不是我们应该默认成缤越 COOL 的场景，必须回落通用平台。
     */
    public static boolean reportsNonDefaultVehicle() {
        try {
            // 注意：必须用「车机自报的原始型号」，不能用 getCleanDeviceModel()
            // —— 后者在什么都没读到时会给回本车默认值 SX11A3，
            // 拿它来判断「是不是别的车」会永远判成「本车」，兜底边界就失效了。
            String rawModel = readRawDeviceModel();
            String fingerprint = (getSystemProp("ro.boot.ecarx_projectinfo", "") + " "
                    + rawModel + " " + getSystemProp("ro.product.name", "") + " "
                    + getSystemProp("ro.product.device", "") + " "
                    + getSystemProp("ro.board.platform", "")).toUpperCase(java.util.Locale.US);

            // 任何料号，只要不是本车板族的 516/535，就算「别人」
            java.util.regex.Matcher m = CHIP_CODE_PATTERN.matcher(fingerprint);
            while (m.find()) {
                String digits = m.group(1);
                if (!"516".equals(digits) && !"535".equals(digits)) return true;
            }
            // 本车车型代号优先：命中 SX11 即认定是本车，不再往下判
            if (fingerprint.contains("SX11")) return false;
            // 任何非本车的车型代号都算「别人」
            String[] others = {"SS13", "SS11", "SS12", "FE6A", "FE-6", "FX11",
                    "NL4", "NL3", "GS11", "GE11", "VX11", "FS11", "SX12", "BINRUI", "COOLRAY"};
            for (String o : others) {
                if (fingerprint.contains(o)) return true;
            }
            // 裸报 ECARX 主板属性（无具体料号）→ 不视为本车，回落通用
            String platform = getSystemProp("ro.board.platform", "").toUpperCase(java.util.Locale.US)
                    .replaceAll("[^A-Z0-9]", "");
            if ("ECARXP".equals(platform) || "ECARX".equals(platform)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    /** 读取车机自报的原始型号（为空就返回空，绝不填充本车默认值） */
    private static String readRawDeviceModel() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            java.lang.reflect.Method m = sp.getMethod("get", String.class, String.class);
            String model = (String) m.invoke(null, "ro.product.model", "");
            if (model == null || model.trim().isEmpty()) {
                model = executeShell("getprop ro.product.model");
            }
            if (model == null) return "";
            return model.trim().replaceAll("[^a-zA-Z0-9_-]", "");
        } catch (Throwable ignored) {
            return "";
        }
    }

    /**
     * 是否走了本车默认兜底：既读不到任何料号，也没自报别的车。
     * 用于上报/归档时把「实测」与「默认」区分开。
     */
    public static boolean isDefaultChipFallback() {
        // 车机自报了料号就一定不是「默认」；没自报、且也没报别的车，才算按本车兜底。
        return DEFAULT_CHIP_CODE.equals(getHardwareChip())
                && extractChipCode(getSystemProp("ro.boot.ecarx_projectinfo", "")) == null
                && extractChipCode(readRawDeviceModel()) == null
                && !reportsNonDefaultVehicle();
    }

    /**
     * 从任意硬件指纹串中抽取主机代号（如 "ecarx/IHU535G/IHU535G:9/..." → "IHU535G"）。
     *
     * <p>核心准则：主机代号以车机自报为准，不依赖人工预注册名单。
     * 遇到名单外的新型号料号，首次上报即可正确归类，不必等公开资料补齐。
     * 公开资料层只用于「车机没自报型号时」的车型代号换算。</p>
     *
     * @param raw 任意硬件指纹串（项目属性 / 整机型号 / ROM 标识）
     * @return 规范代号；无法抽取时返回 null
     */
    public static String extractChipCode(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        java.util.regex.Matcher m = CHIP_CODE_PATTERN.matcher(raw);
        if (!m.find()) return null;
        String digits = m.group(1);
        // 8155 为高通座舱平台代号，历史命名不带 G 后缀，保持兼容
        if ("8155".equals(digits)) return "IHU8155";
        return "IHU" + digits + "G";
    }

    public static String getHardwareChip() {
        // 1. 原厂出厂房属性最权威，命中即用
        String fromProject = extractChipCode(getSystemProp("ro.boot.ecarx_projectinfo", ""));
        if (fromProject != null) return fromProject;

        // 2. 整机型号直读：车机自报型号就是权威代号，覆盖名单外新型号（如 IHU535G）
        String model = getCleanDeviceModel().toUpperCase(java.util.Locale.US);
        String fromModel = extractChipCode(model);
        if (fromModel != null) return fromModel;

        // 3. 车型代号 → 主机代号 预注册名单（公开资料层，仅在车机未自报型号时兜底）
        if (model.contains("SX11") || model.contains("516")) return "IHU516G";
        if (model.contains("SS13") || model.contains("521")) return "IHU521G";
        if (model.contains("FE6A") || model.contains("510")) return "IHU510G";
        if (model.contains("624")) return "IHU624G";
        if (model.contains("8155")) return "IHU8155";

        // 4. 主板平台属性
        String platform = getSystemProp("ro.board.platform", "");
        if (!platform.isEmpty()) {
            String clean = platform.toUpperCase().replaceAll("[^A-Z0-9]", "");
            String fromBoard = extractChipCode(clean);
            if (fromBoard != null) return fromBoard;
            if ("ECARXP".equals(clean) || "ECARX".equals(clean)) {
                // 亿咖通核心板裸报：本车按本车料号算，别人的车如实报未知，
                // 绝不把 516 当成所有亿咖通车机的料号（那是冒充）。
                return reportsNonDefaultVehicle() ? "UNKNOWN_CHIP" : DEFAULT_CHIP_CODE;
            }
            return clean;
        }
        // 兜底：本软件是专为缤越 COOL（SX11 / E02 板族）做的，取不到任何料号时
        // 就按本车算 —— 这是「默认自己人」，不是「冒充别人」。
        // 与铁律的边界：车机自报了「别的车」（别的料号 / 别的车型代号 / 裸报 ECARX），
        // 就如实报未知，绝不拿 516 去顶替别人的识别结果。
        return reportsNonDefaultVehicle() ? "UNKNOWN_CHIP" : DEFAULT_CHIP_CODE;
    }

    public static String getVinLast6() {
        return getVinLast6(null);
    }

    public static String getVinLast6(Context context) {
        // 1. 优先从吉利亿咖通车架号系统属性抓取真实 VIN
        String vin = getSystemProp("ro.ecarx.vin", "");
        if (vin.isEmpty() || isDummyVinOrSn(vin)) vin = getSystemProp("persist.sys.vin", "");
        if (vin.isEmpty() || isDummyVinOrSn(vin)) vin = getSystemProp("ro.vin", "");
        if (vin.isEmpty() || isDummyVinOrSn(vin)) vin = getSystemProp("persist.sys.ecarx.vin", "");

        // 2. 尝试通过反射亿咖通 AdaptAPI Device 接口抓取底层真实 VIN
        if (vin.isEmpty() || isDummyVinOrSn(vin)) {
            try {
                Class<?> devClass = Class.forName("com.ecarx.xui.adaptapi.device.Device");
                java.lang.reflect.Method createMethod = devClass.getMethod("create", Context.class);
                Object devObj = createMethod.invoke(null, context);
                if (devObj != null) {
                    java.lang.reflect.Method getVinMethod = devObj.getClass().getMethod("getVin");
                    Object res = getVinMethod.invoke(devObj);
                    if (res instanceof String) {
                        String realVin = (String) res;
                        if (!realVin.isEmpty() && !isDummyVinOrSn(realVin)) {
                            vin = realVin;
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 3. 尝试从吉利硬件出厂唯一标识 IHUID 提取
        if (vin.isEmpty() || isDummyVinOrSn(vin)) {
            String ihuid = getSystemProp("ro.ecarx.ihuid", "");
            if (ihuid.isEmpty() || isDummyVinOrSn(ihuid)) {
                ihuid = getSystemProp("persist.sys.ecarx.ihuid", "");
            }
            if (!ihuid.isEmpty() && !isDummyVinOrSn(ihuid)) {
                vin = ihuid;
            }
        }

        // 4. 尝试从芯片通用序列号提取 (严格剔除 0123456789ABCDEF 等芯片出厂通用占位符)
        if (vin.isEmpty() || isDummyVinOrSn(vin)) {
            String sn = getSystemProp("ro.boot.serialno", "");
            if (sn.isEmpty() || isDummyVinOrSn(sn)) sn = getSystemProp("ro.serialno", "");
            if (sn.isEmpty() || isDummyVinOrSn(sn)) {
                try {
                    sn = android.os.Build.SERIAL;
                } catch (Throwable ignored) {}
            }
            if (!sn.isEmpty() && !isDummyVinOrSn(sn)) {
                vin = sn;
            }
        }

        // 5. 格式化提取后 6 位
        String clean = (vin != null) ? vin.replaceAll("[^a-zA-Z0-9]", "") : "";
        if (clean.length() >= 6) {
            return clean.substring(clean.length() - 6).toUpperCase(java.util.Locale.US);
        } else if (clean.length() > 0) {
            return String.format(java.util.Locale.US, "%6s", clean).replace(' ', '0').toUpperCase(java.util.Locale.US);
        }
        return "000000";
    }

    /**
     * 判断是否为车规芯片/Android通用测试占位序列号 (如 0123456789ABCDEF、unknown、000000 等)
     */
    private static boolean isDummyVinOrSn(String val) {
        if (val == null) return true;
        String s = val.trim();
        if (s.isEmpty() || "unknown".equalsIgnoreCase(s) || "null".equalsIgnoreCase(s)) return true;
        String clean = s.replaceAll("[^a-zA-Z0-9]", "").toUpperCase(java.util.Locale.US);
        return clean.contains("0123456789ABCDEF")
                || clean.equals("ABCDEF")
                || clean.endsWith("ABCDEF")
                || clean.equals("0123456789")
                || clean.equals("1234567890")
                || clean.equals("000000");
    }

    /** 本机默认设备型号：缤越 COOL 2022（SX11-A3）。仅在车机连型号都读不到时使用。 */
    public static final String DEFAULT_DEVICE_MODEL = "SX11A3";

    /** 是否为本车默认型号（车机没自报型号，走了专车兜底，而非真读到了 SX11A3） */
    public static boolean isDefaultModelFallback() {
        return DEFAULT_DEVICE_MODEL.equals(getCleanDeviceModel()) && !hasSelfReportedModel();
    }

    /** 车机是否真的自报了设备型号（区分「实测」与「默认兜底」） */
    private static boolean hasSelfReportedModel() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            java.lang.reflect.Method m = sp.getMethod("get", String.class, String.class);
            String model = (String) m.invoke(null, "ro.product.model", "");
            if (model == null || model.trim().isEmpty()) {
                model = executeShell("getprop ro.product.model");
            }
            return model != null && !model.trim().replaceAll("[^a-zA-Z0-9_-]", "").isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String getCleanDeviceModel() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            java.lang.reflect.Method m = sp.getMethod("get", String.class, String.class);
            String model = (String) m.invoke(null, "ro.product.model", "");
            if (model == null || model.trim().isEmpty()) {
                model = executeShell("getprop ro.product.model");
            }
            if (model != null) {
                model = model.trim().replaceAll("[^a-zA-Z0-9_-]", "");
            }
            if (model != null && !model.isEmpty()) {
                return model;
            }
        } catch (Throwable ignored) {}
        // 兜底：本软件专为缤越 COOL 开发，车机连型号都读不到时按本车处理，
        // 保证日志包命名、上传归档路径、诊断包都能正常生成。
        // 注意：这里只兜「一个字都读不到」的空值；车机报了什么就原样返回什么，
        // 绝不拿本车型号顶替别的车型。区分「实测」还是「默认」用 isDefaultModelFallback()。
        return DEFAULT_DEVICE_MODEL;
    }











    private static int countMatches(File file, String... needles) {
        if (file == null || !file.exists()) return 0;
        int count = 0;
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String lower = line.toLowerCase();
                boolean match = true;
                for (String n : needles) {
                    if (n != null && !lower.contains(n.toLowerCase())) {
                        match = false;
                        break;
                    }
                }
                if (match) count++;
            }
        } catch (Exception ignored) {}
        return count;
    }

    private static int countAvailableMatches(File file, String needle) {
        if (file == null || !file.exists() || needle == null) return 0;
        int count = 0;
        String lowerNeedle = needle.toLowerCase();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String lower = line.toLowerCase();
                if (lower.contains(lowerNeedle) && !lower.contains("notavailable") && !lower.contains("status(notavailable)")) {
                    count++;
                }
            }
        } catch (Exception ignored) {}
        return count;
    }

    private static void writeTextFile(File file, String text) {
        try (java.io.FileWriter writer = new java.io.FileWriter(file)) {
            writer.write(text);
        } catch (Exception ignored) {}
    }

    private static void deleteRecursive(File fileOrDirectory) {
        if (fileOrDirectory.isDirectory()) {
            File[] children = fileOrDirectory.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        fileOrDirectory.delete();
    }



    private static String extractUrlFromText(String text) {
        if (text == null || text.isEmpty()) return null;
        Pattern pattern = Pattern.compile("https?://[a-zA-Z0-9\\.\\-_/]+\\.zip[^\\s\"'<>]*", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return matcher.group();
        }

        Pattern pattern2 = Pattern.compile("https?://[a-zA-Z0-9\\.\\-_/:]+download[a-zA-Z0-9\\.\\-_/\\?=]+", Pattern.CASE_INSENSITIVE);
        Matcher matcher2 = pattern2.matcher(text);
        if (matcher2.find()) {
            return matcher2.group();
        }
        return null;
    }

    public static long getCpuFreq(String path) {
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            String line = reader.readLine();
            if (line != null) {
                return Long.parseLong(line.trim());
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    public static class CleanResult {
        public int deletedFolders = 0;
        public int validApkFiles = 0;
        public long totalApkBytes = 0;
        public String summary = "";
    }

    private static boolean cleanDirRecursive(File dir, CleanResult res, boolean isSubdir) {
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            if (isSubdir) {
                if (dir.delete()) {
                    res.deletedFolders++;
                    return true;
                }
            }
            return false;
        }

        int remainingFiles = files.length;
        for (File f : files) {
            if (f.isDirectory()) {
                boolean deleted = cleanDirRecursive(f, res, true);
                if (deleted) {
                    remainingFiles--;
                }
            } else {
                if (f.getName().toLowerCase().endsWith(".apk")) {
                    res.validApkFiles++;
                    res.totalApkBytes += f.length();
                } else if (f.getName().equals(".nomedia") || f.length() == 0) {
                    if (isSubdir && f.length() == 0) {
                        f.delete();
                        remainingFiles--;
                    }
                }
            }
        }

        if (isSubdir && remainingFiles == 0) {
            if (dir.delete()) {
                res.deletedFolders++;
                return true;
            }
        }
        return false;
    }

    /** 白名单属性缓存（车机性能铁律：顶栏每 2.5s 轮询，绝不每次都 spawn getprop 进程） */
    private static volatile Boolean whitelistCache = null;
    private static volatile long whitelistCacheAt = 0L;
    private static final long WHITELIST_TTL_MS = 3000L;

    /** 清除白名单缓存（放行/冻结白名单操作后立即调用，保证状态实时） */
    public static void clearWhitelistCache() {
        whitelistCache = null;
        whitelistCacheAt = 0L;
    }

    public static boolean isApkVerifyWhitelistEnabled() {
        long now = System.currentTimeMillis();
        Boolean cached = whitelistCache;
        if (cached != null && (now - whitelistCacheAt) < WHITELIST_TTL_MS) {
            return cached;
        }
        // 缓存过期时：先返回上一次结果并后台刷新，彻底杜绝 UI / JS 线程被 getprop 阻塞
        if (cached != null) {
            refreshWhitelistAsync();
            return cached;
        }
        boolean ok = readApkVerifyProp();
        whitelistCache = ok;
        whitelistCacheAt = now;
        return ok;
    }

    private static volatile boolean whitelistRefreshing = false;

    /** 后台刷新白名单缓存（非阻塞） */
    public static void refreshWhitelistAsync() {
        if (whitelistRefreshing) return;
        whitelistRefreshing = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    boolean ok = readApkVerifyProp();
                    whitelistCache = ok;
                    whitelistCacheAt = System.currentTimeMillis();
                } catch (Throwable ignored) {
                } finally {
                    whitelistRefreshing = false;
                }
            }
        }, "SysWhitelistRefresh");
        t.setDaemon(true);
        t.start();
    }

    /** 读取 sys.jsbd.apk_verify：优先反射 SystemProperties（零进程），失败才回退 getprop */
    private static boolean readApkVerifyProp() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            try {
                java.lang.reflect.Method m = sp.getMethod("get", String.class, String.class);
                String v = (String) m.invoke(null, "sys.jsbd.apk_verify", "");
                if (v != null && !v.trim().isEmpty()) {
                    return "1".equals(v.trim());
                }
            } catch (Throwable ignored) {
            }
            try {
                java.lang.reflect.Method m2 = sp.getMethod("get", String.class);
                String v2 = (String) m2.invoke(null, "sys.jsbd.apk_verify");
                if (v2 != null && !v2.trim().isEmpty()) {
                    return "1".equals(v2.trim());
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
        try {
            String res = executeShell("getprop sys.jsbd.apk_verify");
            return res != null && res.trim().equals("1");
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean enableApkVerifyWhitelist(Context ctx) {
        boolean ok = false;
        try {
            executePrivileged(ctx, "setprop sys.jsbd.apk_verify 1 && setprop persist.sys.jsbd.apk_verify 1 && setprop sys.geely.apk_verify 1 && setprop persist.sys.geely.apk_verify 1");
            clearWhitelistCache();
            ok = isApkVerifyWhitelistEnabled();
        } catch (Exception e) {
            ok = false;
        }
        AppLogger.action("白名单", "放行系统安装校验 (sys.jsbd.apk_verify=1)", ok, ok ? "已放行生效" : "写入受限");
        return ok;
    }

    public static boolean enableApkVerifyWhitelist() {
        return enableApkVerifyWhitelist(null);
    }

    /**
     * 车型档位特征探测（专为缤越 COOL 2022 及亿咖通方案）：
     * 低配：热擎版（9.98万，标配360、小天窗、手动座椅、定速巡航、无电动尾门）
     * 中配：激擎版（10.98万，标配 L2 领航辅助、全景天窗+电动遮阳帘、电动尾门、主驾电动座椅、540°透明底盘）
     * 顶配：Battle版（11.98万，在中配基础上独占 APA 自动泊车、RPA 遥控泊车、循迹倒车、前6驻车雷达/12雷达、BSD盲区监测、原厂内置DVR行车记录仪）
     */
    public static String getVehicleTrimName(Context context) {
        if (context == null) return "";
        try {
            // 0. 支持用户手动覆盖或持久化偏好
            android.content.SharedPreferences sp = PrefUtils.getAppPreferences(context);
            if (sp != null) {
                String manualTrim = sp.getString("custom_vehicle_trim", "");
                if (manualTrim != null && !manualTrim.trim().isEmpty()) {
                    return manualTrim.trim();
                }
            }

            String model = getCleanDeviceModel().toUpperCase(java.util.Locale.US);
            boolean isBinyueCool = model.contains("SX11") || model.contains("COOL");
            if (!isBinyueCool) {
                return "";
            }

            // 如果车主未手动指定，且没有对应日志支撑，严禁凭空瞎猜配置
            // 顶栏徽章仅展示车型（如 缤越COOL、缤越L、帝豪L 等），由车主自行在卡片中选择具体版型
            return "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static String detectVehicleTrim(Context context, File allLog) {
        // 0. 支持手动指定覆盖优先
        if (context != null) {
            android.content.SharedPreferences sp = PrefUtils.getAppPreferences(context);
            if (sp != null) {
                String manualTrim = sp.getString("custom_vehicle_trim", "");
                if (manualTrim != null && !manualTrim.trim().isEmpty()) {
                    return manualTrim.trim();
                }
            }
        }

        String baseTrim = getVehicleTrimName(context);
        String model = getCleanDeviceModel().toUpperCase(java.util.Locale.US);
        boolean isBinyueCool = model.contains("SX11") || model.contains("COOL");
        if (!isBinyueCool) {
            return baseTrim;
        }

        if (allLog != null && allLog.exists()) {
            // 若传入的是已打包的 ZIP 诊断归档，直接提取读取 summary.json 中已分析的权威结果
            if (allLog.getName().endsWith(".zip")) {
                try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(allLog)) {
                    java.util.zip.ZipEntry entry = zf.getEntry("summary.json");
                    if (entry != null) {
                        try (java.io.InputStream is = zf.getInputStream(entry);
                             java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is, "UTF-8"))) {
                            StringBuilder sb = new StringBuilder();
                            String l;
                            while ((l = br.readLine()) != null) sb.append(l);
                            org.json.JSONObject sj = new org.json.JSONObject(sb.toString());
                            String t = sj.optString("trim_name", "");
                            if (t != null && !t.trim().isEmpty()) {
                                return t.trim();
                            }
                        }
                    }
                } catch (Throwable ignored) {}
            } else {
                // 顶配独占硬件特征：APA 自动泊车、循迹倒车、前泊车雷达或盲区监测 (BSD/DOW)
                boolean hasBattleExclusive = countMatches(allLog, "APA_") > 0
                        || countMatches(allLog, "AutoParking") > 0
                        || countMatches(allLog, "RPA_") > 0
                        || countMatches(allLog, "TRACKING_REVERSE") > 0
                        || countMatches(allLog, "INFO_ID_BLIND_SPOT_MONITORING_SWITCH) return funValue(0x00000001)") > 0;
                if (hasBattleExclusive) {
                    return "Battle";
                }

                // 激擎与 Battle 共有的核心硬件特征：
                // 1. L2 级驾驶辅助（FCS 前向碰撞系统、ALAD 领航辅助、SLIF 交通标识识别）
                // 2. 电动后备箱 (POWERTAILGATE)
                // 3. 全景天窗电动遮阳帘 (INFO_ID_WINDOW_ROLLSHADE，必须剔除 notavailable 不支持状态)
                boolean hasL2Traffic = countMatches(allLog, "ADAS_FCS_ALAD") > 0
                        || countMatches(allLog, "ADAS_FRS_ALOD") > 0
                        || countMatches(allLog, "ALAD_SWITCH") > 0
                        || countMatches(allLog, "INFO_ID_ADAS_FCS_ALAD") > 0;
                boolean hasTailgate = countAvailableMatches(allLog, "POWERTAILGATE") > 0;
                boolean hasRollshade = countAvailableMatches(allLog, "INFO_ID_WINDOW_ROLLSHADE") > 0;

                // 只有确证「有」才向上判档；三条特征全无时，「没查到」绝不等于「低配」。
                // 反面教材：缤越 COOL 冠军版的实车配置不含 L2、电动尾门、电动遮阳帘，
                // 旧逻辑却把它直接推定成热擎，把车主自己的车说错了一个档，属于凭空臆测。
                if (hasL2Traffic || hasTailgate || hasRollshade) {
                    return "激擎";
                }
                // 特征不足以下结论时，如实返回空，由车主在卡片里自行选定，绝不替车主猜
                return "";
            }
        }

        if ("热擎".equals(baseTrim) || "热擎版".equals(baseTrim)) return "热擎";
        if ("冠军".equals(baseTrim) || "冠军版".equals(baseTrim)) return "冠军版";
        if ("Battle".equals(baseTrim) || "Battle版".equals(baseTrim)) return "Battle";
        // 没有任何依据时绝不替车主猜档位：过去这里默认 return "激擎"，
        // 结果冠军版车主在没提供日志的情况下被认成「激擎」，凭空高一个档。
        return "";
    }

    private static final java.util.Map<String, String> sMd5Cache = new java.util.concurrent.ConcurrentHashMap<>();

    public static String calculateMD5(File file) {
        if (file == null || !file.exists() || !file.isFile() || file.length() == 0) {
            return "";
        }
        try (java.io.InputStream is = new java.io.FileInputStream(file)) {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("MD5");
            byte[] buffer = new byte[16384];
            int read;
            while ((read = is.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
            byte[] md5sum = digest.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : md5sum) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString().toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            Log.w("SystemUtils", "calculateMD5 error: " + e.getMessage());
            return "";
        }
    }

    public static boolean installApk(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) return false;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.fromFile(apkFile), "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e("SystemUtils", "installApk error: " + e.getMessage());
            return false;
        }
    }

    /**
     * 安全直调安装器：通过 ApkProvider (ContentProvider) 暴露 URI，完全规避 FileUriExposedException，
     * 避免污染 /data/system 目录与 settings 作用域，直调系统原生 PackageInstaller。
     */
    public static boolean installApkViaProvider(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) return false;
        try {
            File cacheDir = context.getCacheDir();
            File cacheTarget = new File(cacheDir, apkFile.getName());
            if (!cacheTarget.getAbsolutePath().equals(apkFile.getAbsolutePath())) {
                copyFile(apkFile, cacheTarget);
            }
            Uri contentUri = ApkProvider.buildApkUri(apkFile.getName());
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(contentUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e("SystemUtils", "installApkViaProvider error: " + e.getMessage());
            return installApk(context, apkFile);
        }
    }

    public static boolean copyFile(File src, File dst) {
        if (src == null || dst == null || !src.exists()) return false;
        try (java.io.InputStream in = new java.io.FileInputStream(src);
             java.io.OutputStream out = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[32 * 1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            return true;
        } catch (Exception e) {
            Log.e("SystemUtils", "copyFile failed: " + e.getMessage());
            return false;
        }
    }

    public static class DetailedAppInfo {
        public String packageName;
        public String appName;
        public boolean enabled;
        public boolean isSystemApp;

        public DetailedAppInfo(String packageName, String appName, boolean enabled, boolean isSystemApp) {
            this.packageName = packageName;
            this.appName = appName;
            this.enabled = enabled;
            this.isSystemApp = isSystemApp;
        }
    }

    /** 缓存：全部应用列表（30 秒 TTL） */
    private static volatile List<DetailedAppInfo> appsCache = null;
    private static volatile long appsCacheTime = 0;
    private static final long APPS_CACHE_TTL = 30_000L;

    /**
     * 快速版：一次 pm list packages -d 拿全部禁用列表，PackageManager 纯 API 判断状态
     * （不再逐包执行 shell，秒级返回）
     */
    public static List<DetailedAppInfo> getAllInstalledApps(Context context) {
        List<DetailedAppInfo> cached = appsCache;
        if (cached != null && System.currentTimeMillis() - appsCacheTime < APPS_CACHE_TTL) {
            return cached;
        }
        List<DetailedAppInfo> list = new ArrayList<>();
        if (context == null) return list;
        try {
            // 一次性获取所有禁用包名
            java.util.Set<String> disabledSet = new java.util.HashSet<>();
            String disabledOut = executeShell("pm list packages -d");
            if (disabledOut != null && !disabledOut.trim().isEmpty()) {
                for (String line : disabledOut.split("\n")) {
                    String s = line.trim();
                    if (s.startsWith("package:")) {
                        disabledSet.add(s.substring("package:".length()).trim());
                    }
                }
            }

            PackageManager pm = context.getPackageManager();
            List<PackageInfo> installed = pm.getInstalledPackages(PackageManager.GET_UNINSTALLED_PACKAGES | PackageManager.GET_DISABLED_COMPONENTS);
            if (installed == null || installed.isEmpty()) {
                installed = pm.getInstalledPackages(0);
            }
            if (installed != null) {
                for (PackageInfo pi : installed) {
                    if (pi == null || pi.packageName == null) continue;
                    String pkg = pi.packageName;
                    String name = (pi.applicationInfo != null) ? pi.applicationInfo.loadLabel(pm).toString() : pkg;
                    boolean isSystem = (pi.applicationInfo != null && (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
                    boolean enabled = isAppEnabled(pm, pkg, pi, disabledSet);
                    list.add(new DetailedAppInfo(pkg, name, enabled, isSystem));
                }
            }
            // 排序：系统应用优先？不排序，保持 PM 返回顺序（快）
            appsCache = list;
            appsCacheTime = System.currentTimeMillis();
        } catch (Exception ignored) {
        }
        return list;
    }

    /** 纯 API 判断启用状态（不执行 shell） */
    private static boolean isAppEnabled(PackageManager pm, String pkg, PackageInfo pi, java.util.Set<String> disabledSet) {
        try {
            if (disabledSet.contains(pkg)) return false;
            int setting = pm.getApplicationEnabledSetting(pkg);
            if (setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    || setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED) {
                return false;
            }
            if (pi.applicationInfo != null && !pi.applicationInfo.enabled) return false;
            return true;
        } catch (Exception e) {
            return true;
        }
    }

    /** 清除应用列表缓存（冻结/解冻后调用） */
    private static List<DetailedAppInfo> musicAppsCache = null;
    private static long musicAppsCacheTime = 0L;
    private static List<DetailedAppInfo> naviAppsCache = null;
    private static long naviAppsCacheTime = 0L;
    private static final long MUSIC_APPS_CACHE_TTL = 60_000L;

    public static void clearAppsCache() {
        appsCache = null;
        appsCacheTime = 0;
        disabledPkgsCache = null;
        disabledPkgsCacheAt = 0L;
        musicAppsCache = null;
        musicAppsCacheTime = 0L;
        naviAppsCache = null;
        naviAppsCacheTime = 0L;
    }

    public static String getInstalledVersionName(Context context, String pkg) {
        if (context == null || pkg == null || pkg.isEmpty()) return "";
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_UNINSTALLED_PACKAGES);
            return (pi != null && pi.versionName != null) ? pi.versionName : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    /** 动态探测整车已安装的音乐与音频软件 (严禁误判系统框架与非音频应用) */
    public static List<DetailedAppInfo> getInstalledMusicApps(Context context) {
        if (musicAppsCache != null && (System.currentTimeMillis() - musicAppsCacheTime < MUSIC_APPS_CACHE_TTL)) {
            return musicAppsCache;
        }
        List<DetailedAppInfo> musicApps = new ArrayList<>();
        List<DetailedAppInfo> all = getAllInstalledApps(context);
        PackageManager pm = context.getPackageManager();

        // 1. 动态探测系统车规媒体服务 (MediaBrowserService)
        Set<String> mediaBrowserPkgs = new HashSet<>();
        try {
            Intent browserIntent = new Intent("android.media.browse.MediaBrowserService");
            List<ResolveInfo> services = pm.queryIntentServices(browserIntent, 0);
            if (services != null) {
                for (ResolveInfo ri : services) {
                    if (ri.serviceInfo != null && ri.serviceInfo.packageName != null) {
                        mediaBrowserPkgs.add(ri.serviceInfo.packageName.toLowerCase(Locale.ROOT));
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 2. 动态探测物理按键与方控切歌广播 (MEDIA_BUTTON)
        Set<String> mediaButtonPkgs = new HashSet<>();
        try {
            Intent buttonIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
            List<ResolveInfo> receivers = pm.queryBroadcastReceivers(buttonIntent, 0);
            if (receivers != null) {
                for (ResolveInfo ri : receivers) {
                    if (ri.activityInfo != null && ri.activityInfo.packageName != null) {
                        mediaButtonPkgs.add(ri.activityInfo.packageName.toLowerCase(Locale.ROOT));
                    }
                }
            }
        } catch (Throwable ignored) {}

        String[] knownMusicPkgs = {
            "com.luna.music.car", "com.luna.music", "com.qishi.music",
            "com.tencent.qqmusiccar", "com.tencent.qqmusic",
            "com.netease.cloudmusic.car", "com.netease.cloudmusiccar", "com.netease.cloudmusic",
            "cn.kuwo.kwmusiccar", "cn.kuwo.player",
            "com.kugou.androidCar", "com.kugou.android", "com.kugou.player",
            "cn.toside.music.mobile", "com.ecarx.carmedia",
            "com.ximalaya.ting.android", "com.ximalaya.ting.androidcar",
            "com.edog.car", "remix.myplayer", "com.sds.android.ttpod",
            "com.kugou.viper"
        };
        for (DetailedAppInfo app : all) {
            if (!app.enabled) continue;
            String pkgLower = app.packageName.toLowerCase(Locale.ROOT).trim();
            // 核心安全防线：严禁将 Android 核心系统框架、设置、桌面、输入法误判为多媒体
            if ("android".equals(pkgLower) || pkgLower.startsWith("com.android.") ||
                pkgLower.startsWith("com.google.") || pkgLower.contains("launcher") ||
                pkgLower.contains("settings") || pkgLower.contains("inputmethod") ||
                pkgLower.contains("keyboard") || pkgLower.contains("systemui")) {
                continue;
            }

            // 过滤系统标记的游戏应用 (Android 8.0+ CATEGORY_GAME)
            try {
                ApplicationInfo ai = pm.getApplicationInfo(app.packageName, 0);
                if (ai != null && ai.category == ApplicationInfo.CATEGORY_GAME) {
                    continue;
                }
            } catch (Throwable ignored) {}

            boolean matched = false;

            // 准入规则 1: 注册了车规级 MediaBrowserService
            if (mediaBrowserPkgs.contains(pkgLower)) {
                matched = true;
            }

            // 准入规则 2: 知名音乐应用白名单
            if (!matched) {
                for (String kp : knownMusicPkgs) {
                    if (pkgLower.equals(kp) || pkgLower.startsWith(kp + ".")) {
                        matched = true;
                        break;
                    }
                }
            }

            // 准入规则 3: 注册了 MEDIA_BUTTON 物理切歌广播且具有明确音频特征
            if (!matched && mediaButtonPkgs.contains(pkgLower)) {
                String nameLower = app.appName.toLowerCase(Locale.ROOT).trim();
                if (nameLower.contains("音乐") || nameLower.contains("电台") || nameLower.contains("听书") ||
                    nameLower.contains("伴听") || nameLower.contains("洛雪") || nameLower.contains("网易云") ||
                    nameLower.contains("qq音乐") || nameLower.contains("汽水音乐") || nameLower.contains("酷狗") ||
                    nameLower.contains("酷我") || nameLower.contains("喜马拉雅") || nameLower.contains("player") ||
                    nameLower.contains("audio") || nameLower.contains("music")) {
                    matched = true;
                }
            }

            if (matched) {
                musicApps.add(app);
            }
        }
        musicAppsCache = musicApps;
        musicAppsCacheTime = System.currentTimeMillis();
        return musicApps;
    }

    /** 动态探测整车已安装的地图与导航软件 */
    public static List<DetailedAppInfo> getInstalledNaviApps(Context context) {
        if (naviAppsCache != null && (System.currentTimeMillis() - naviAppsCacheTime < MUSIC_APPS_CACHE_TTL)) {
            return naviAppsCache;
        }
        List<DetailedAppInfo> naviApps = new ArrayList<>();
        List<DetailedAppInfo> all = getAllInstalledApps(context);
        String[] knownNaviPkgs = {
            "com.autonavi.amapauto", "com.baidu.BaiduMap.auto", "com.tencent.map.auto",
            "com.autonavi.minimap", "com.baidu.BaiduMap", "com.tencent.map",
            "com.careland", "com.sogou.map.android.automobile"
        };
        for (DetailedAppInfo app : all) {
            if (!app.enabled) continue;
            boolean matched = false;
            String pkgLower = app.packageName.toLowerCase(Locale.ROOT);
            String nameLower = app.appName.toLowerCase(Locale.ROOT);
            for (String kp : knownNaviPkgs) {
                if (pkgLower.contains(kp) || kp.contains(pkgLower)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                if (nameLower.contains("地图") || nameLower.contains("导航") ||
                    nameLower.contains("map") || nameLower.contains("navi") || nameLower.contains("高德") || nameLower.contains("百度")) {
                    matched = true;
                }
            }
            if (matched) {
                naviApps.add(app);
            }
        }
        naviAppsCache = naviApps;
        naviAppsCacheTime = System.currentTimeMillis();
        return naviApps;
    }






    private static void collectFiles(File dir, List<File> list) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) {
                    collectFiles(f, list);
                } else {
                    list.add(f);
                }
            }
        }
    }

    private static String readFileHead(File file, int maxLen) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            char[] buf = new char[1024];
            int read;
            int total = 0;
            while ((read = reader.read(buf)) != -1 && total < maxLen) {
                sb.append(buf, 0, read);
                total += read;
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }
}
