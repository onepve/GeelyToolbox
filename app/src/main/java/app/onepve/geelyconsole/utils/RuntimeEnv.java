package app.onepve.geelyconsole.utils;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.Locale;

/**
 * 运行环境探针（通用版）。
 * 现阶段只承载「快传端口允许绑定的局域网 IP」这一个职责，
 * 与专用版 RuntimeEnv.pickBindableLanIp 逻辑逐字一致。
 */
public final class RuntimeEnv {

    private RuntimeEnv() {}

    /**
     * 挑一个允许绑定 8888 端口的局域网 IP。
     * 优先级：wlan0 > ap0/softap > eth0/rndis。
     * 绝不返回：回环、tbox*（车联网内部）、dummy/sit/p2p（虚拟网卡）、192.168.225.x（TBox 私有网段）。
     *
     * @return 可绑定的局域网 IP；一个都没有时返回 null（调用方必须拒绝绑定，不得降级绑全网卡）
     */
    public static String pickBindableLanIp() {
        String hotspotIp = null;   // ap0/softap：车机自身热点
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) return null;
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                try {
                    if (iface.isLoopback() || !iface.isUp()) continue;
                } catch (Exception ignored) {}

                String name = iface.getName().toLowerCase(Locale.ROOT);
                // 车联网 TBox 内部网卡与虚拟网卡：一律不绑
                if (name.contains("tbox") || name.startsWith("dummy")
                        || name.contains("sit") || name.contains("p2p")) continue;
                // 车主明确：只有两种热点拓扑成立才允许绑定。
                //   有线 eth0 / USB rndis 不是热点场景，绑定它等于在车主不知情时
                //   把 8888 端口挂到整个有线局域网，一律排除。
                boolean isWlanClient = name.contains("wlan");
                // 车机热点接口名精确匹配：ap0 / ap1 / softap0
                // 不能用 contains("ap")——apt、nap、wap 等都会误命中。
                boolean isCarHotspot = name.matches("ap\\d+") || name.startsWith("softap");
                if (!isWlanClient && !isCarHotspot) continue;

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr.isLoopbackAddress() || !(addr instanceof Inet4Address)) continue;
                    String host = addr.getHostAddress();
                    if (host == null || host.startsWith("127.")) continue;
                    // TBox 内部私有网段：一律不绑
                    if (host.startsWith("192.168.225.")) continue;

                    if (isWlanClient) {
                        return host;                       // 场景①：手机开热点，车机连上去
                    }
                    if (hotspotIp == null) hotspotIp = host;   // 场景②：车机开热点，手机连车机
                }
            }
        } catch (Exception ignored) {}
        // 两种热点都不成立时返回 null，WebServer 绝不降级绑 0.0.0.0
        return hotspotIp;
    }
}
