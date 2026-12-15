package Tasks;

import java.net.*;
import java.net.http.*;

public class FloodSimulator {
    public static void main(String[] args) throws Exception {
        // 1) Real requests from one IP to the local lab server
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:8080/search?name=Ali")).build();
        int ok = 0, blocked = 0;
        try {
            for (int i = 0; i < 50; i++) {
                if (client.send(req, HttpResponse.BodyHandlers.discarding()).statusCode() == 200)
                    ok++;
                else
                    blocked++;
            }
            System.out.println("Single IP, 50 requests -> allowed " + ok + ", blocked " + blocked);
        } catch (ConnectException e) {
            System.out.println("Server is not running. Choose option 2 first.");
        }

        // 2) Distributed flood, simulated in memory (localhost has only one IP)
        RateLimiter limiter = new RateLimiter(10, 5000, 100);
        int passed = 0;
        for (int i = 0; i < 1000; i++)
            if (limiter.allowRequest("10.0.0." + (i % 100)))
                passed++;
        System.out.println("100 IPs x 10 requests -> allowed " + passed + " of 1000");
    }
}
