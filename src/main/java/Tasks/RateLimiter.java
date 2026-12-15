package Tasks;

import java.util.*;

/** Sliding-window limit per IP, plus anomaly detection on total traffic. */
public class RateLimiter {
    private final int maxRequests, surgeLimit;
    private final long windowMillis;
    private final Map<String, Deque<Long>> byIp = new HashMap<>();
    private final Deque<Long> all = new ArrayDeque<>();
    private final Set<String> flagged = new HashSet<>();   // alert once per IP
    private boolean surge;

    public RateLimiter(int maxRequests, long windowMillis, int surgeLimit) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.surgeLimit = surgeLimit;
    }

    public synchronized boolean allowRequest(String ip) {
        long now = System.currentTimeMillis();
        Deque<Long> mine = byIp.computeIfAbsent(ip, k -> new ArrayDeque<>());
        trim(mine, now);
        trim(all, now);
        all.add(now);

        boolean high = all.size() > surgeLimit;       // many IPs together = DDoS
        if (high && !surge) System.out.println("[ANOMALY ALERT] Traffic surge: limits tightened");
        surge = high;

        int cap = surge ? maxRequests / 2 : maxRequests;
        if (mine.size() >= cap) {
            if (flagged.add(ip) && flagged.size() <= 3) System.out.println("[ALERT] Rate limit reached by " + ip);
            return false;
        }
        flagged.remove(ip);
        mine.add(now);
        return true;
    }

    private void trim(Deque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peek() > windowMillis) q.poll();
    }
}
