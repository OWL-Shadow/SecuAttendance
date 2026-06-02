package attendance.security;

import attendance.exception.NetworkSpoofingException;

import java.io.FileInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.Properties;

public class NetworkValidator {

    private final String[] allowedSubnets;
    private final String[] allowedMacOuis;
    private final int maxLatencyMs;
    // Host to ping for latency check — should be the admin server or LAN gateway,
    // NOT loopback (127.0.0.1 is always reachable in <1ms and defeats the VPN check).
    private final String latencyTargetHost;

    public NetworkValidator() {
        // Load network security config from config.properties, with safe defaults
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream("config.properties")) {
            props.load(fis);
        } catch (IOException e) {
            // Config file not found — use defaults
        }

        String subnets = props.getProperty("network.allowed_subnets", "192.168.1.");
        allowedSubnets = subnets.split(",");

        String ouis = props.getProperty("network.allowed_mac_ouis", "");
        allowedMacOuis = ouis.isEmpty() ? new String[0] : ouis.split(",");

        maxLatencyMs = Integer.parseInt(props.getProperty("network.max_latency_ms", "50"));

        // Derive the target host from server.url (strip scheme and port).
        // Falls back to the first allowed subnet's gateway if server.url is absent.
        String serverUrl = props.getProperty("server.url", "");
        latencyTargetHost = parseHostFromUrl(serverUrl, allowedSubnets);
    }

    /**
     * Extracts the hostname/IP from a URL like "http://192.168.1.10:7777".
     * Falls back to the first subnet prefix + "1" (e.g. "192.168.1.1") when the
     * URL is absent or malformed — a reasonable guess for the LAN gateway.
     */
    private static String parseHostFromUrl(String url, String[] subnets) {
        if (url != null && !url.isBlank()) {
            try {
                // Strip scheme
                String noScheme = url.replaceFirst("^https?://", "");
                // Strip path and port
                String host = noScheme.split("[:/]")[0];
                if (!host.isBlank()) return host;
            } catch (Exception ignored) {}
        }
        // Fallback: use first subnet prefix + "1" as gateway guess
        if (subnets.length > 0) {
            return subnets[0].trim() + "1";
        }
        return "192.168.1.1";
    }

    public void verifyLocalPresence() throws NetworkSpoofingException {
        try {
            boolean subnetValid = validateSubnet();
            if (!subnetValid) {
                throw new NetworkSpoofingException("ACCESS DENIED: IP Address is not on the allowed local network.");
            }

            if (allowedMacOuis.length > 0) {
                boolean macValid = validateMAC();
                if (!macValid) {
                    throw new NetworkSpoofingException(
                            "ACCESS DENIED: MAC Address vendor is unknown. Potential spoofing detected.");
                }
            }

            boolean latencyValid = checkLatency();
            if (!latencyValid) {
                throw new NetworkSpoofingException(
                        "ACCESS DENIED: Network latency too high. VPN connection suspected.");
            }
        } catch (NetworkSpoofingException e) {
            throw e;
        } catch (Exception e) {
            throw new NetworkSpoofingException("Validation failure due to unexpected network error.", e);
        }
    }

    private boolean validateSubnet() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces.hasMoreElements()) {
            NetworkInterface networkInterface = interfaces.nextElement();
            if (networkInterface.isLoopback() || !networkInterface.isUp())
                continue;

            Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress addr = addresses.nextElement();
                String ip = addr.getHostAddress();

                for (String subnet : allowedSubnets) {
                    if (ip.startsWith(subnet.trim())) {
                        return true;
                    }
                }
            }
        }

        return false; // No matching subnet found — deny access
    }

    private boolean validateMAC() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces.hasMoreElements()) {
            NetworkInterface networkInterface = interfaces.nextElement();
            byte[] mac = networkInterface.getHardwareAddress();
            if (mac != null) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < mac.length; i++) {
                    sb.append(String.format("%02X%s", mac[i], (i < mac.length - 1) ? ":" : ""));
                }
                String macStr = sb.toString();
                for (String oui : allowedMacOuis) {
                    if (macStr.startsWith(oui.trim())) {
                        return true;
                    }
                }
            }
        }

        return false; // No matching MAC OUI found — deny access
    }

    private boolean checkLatency() throws Exception {
        // Ping the admin server (or LAN gateway) — NOT loopback.
        // Loopback (127.0.0.1) is always reachable in <1ms and would never detect VPN tunnels.
        InetAddress target = InetAddress.getByName(latencyTargetHost);
        long startTime = System.currentTimeMillis();
        boolean reachable = target.isReachable(maxLatencyMs * 2); // generous timeout
        long endTime = System.currentTimeMillis();

        long latency = endTime - startTime;
        return reachable && latency <= maxLatencyMs;
    }
}
