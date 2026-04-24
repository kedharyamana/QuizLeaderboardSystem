import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;

public class QuizLeaderboardSystem1007 {

    private static final String BASE_URL      = "https://devapigw.vidalhealthtpa.com/srm-quiz-task";
    private static final String REG_NO        = "RA2311003011007"; 
    private static final int    TOTAL_POLLS   = 10;
    private static final int    DELAY_SECONDS = 5;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    
    private final Map<String, Integer> deduplicatedEvents = new LinkedHashMap<>();

    public static void main(String[] args) throws Exception {
        new QuizLeaderboardSystem().run();
    }

    public void run() throws Exception {
        System.out.println("=== Quiz Leaderboard System ===");
        System.out.println("Registration Number: " + REG_NO);
        System.out.println("Starting " + TOTAL_POLLS + " polls with " + DELAY_SECONDS + "s delay between each...\n");

        
        for (int poll = 0; poll < TOTAL_POLLS; poll++) {
            System.out.printf("Poll %d/%d  →  GET /quiz/messages?regNo=%s&poll=%d%n",
                    poll + 1, TOTAL_POLLS, REG_NO, poll);

            String body = fetchMessages(poll);
            processResponse(body, poll);

            if (poll < TOTAL_POLLS - 1) {
                System.out.printf("  Waiting %d seconds...%n%n", DELAY_SECONDS);
                Thread.sleep(DELAY_SECONDS * 1000L);
            }
        }

        System.out.println("\n=== All polls complete. Deduplication done. ===\n");

        /
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : deduplicatedEvents.entrySet()) {
            String participant = e.getKey().split("::")[1];
            scores.merge(participant, e.getValue(), Integer::sum);
        }

        
        List<Map.Entry<String, Integer>> leaderboard = new ArrayList<>(scores.entrySet());
        leaderboard.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        
        int grandTotal = 0;
        System.out.println("=== LEADERBOARD ===");
        System.out.printf("%-5s %-20s %s%n", "Rank", "Participant", "Total Score");
        System.out.println("-".repeat(40));
        int rank = 1;
        for (Map.Entry<String, Integer> e : leaderboard) {
            System.out.printf("%-5d %-20s %d%n", rank++, e.getKey(), e.getValue());
            grandTotal += e.getValue();
        }
        System.out.println("-".repeat(40));
        System.out.println("Grand Total: " + grandTotal + "\n");

        
        System.out.println("Submitting leaderboard...");
        String submitResponse = submitLeaderboard(leaderboard);
        System.out.println("\n=== SUBMISSION RESPONSE ===");
        System.out.println(submitResponse);
    }

   
    private String fetchMessages(int pollIndex) throws Exception {
        String url = String.format("%s/quiz/messages?regNo=%s&poll=%d", BASE_URL, REG_NO, pollIndex);

        int[]  retryDelays = {5, 10, 20}; // seconds to wait before each retry attempt
        int    attempts    = 1 + retryDelays.length;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .GET()
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(30))
                        .build();

                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                System.out.println("  HTTP " + res.statusCode()
                        + (attempt > 1 ? "  (attempt " + attempt + ")" : ""));

                if (res.statusCode() == 200) {
                    return res.body();
                }

                
                if (res.statusCode() >= 400 && res.statusCode() < 500) {
                    throw new RuntimeException("Poll " + pollIndex + " failed with client error. Status: "
                            + res.statusCode() + "  Body: " + res.body());
                }

                
                System.out.println("  Server error " + res.statusCode() + ": " + res.body().trim());

            } catch (RuntimeException e) {
                throw e; 
            } catch (Exception e) {
                System.out.println("  Network error on attempt " + attempt + ": " + e.getMessage());
            }

            if (attempt < attempts) {
                int wait = retryDelays[attempt - 1];
                System.out.println("  Retrying in " + wait + " seconds...");
                Thread.sleep(wait * 1000L);
            } else {
                throw new RuntimeException("Poll " + pollIndex + " failed after " + attempts + " attempts.");
            }
        }

        throw new RuntimeException("Poll " + pollIndex + " failed unexpectedly.");
    }

    
    private void processResponse(String json, int pollIndex) {
       
        Pattern eventPattern = Pattern.compile(
            "\\{\\s*\"roundId\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"participant\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"score\"\\s*:\\s*(\\d+)\\s*\\}"
        );

        Matcher m = eventPattern.matcher(json);
        int newCount = 0, dupCount = 0;

        while (m.find()) {
            String roundId     = m.group(1);
            String participant = m.group(2);
            int    score       = Integer.parseInt(m.group(3));
            String key         = roundId + "::" + participant;

            if (deduplicatedEvents.containsKey(key)) {
                dupCount++;
                System.out.printf("  [DUPLICATE IGNORED] roundId=%-4s participant=%-10s score=%d%n",
                        roundId, participant, score);
            } else {
                deduplicatedEvents.put(key, score);
                newCount++;
                System.out.printf("  [NEW EVENT]         roundId=%-4s participant=%-10s score=%d%n",
                        roundId, participant, score);
            }
        }

        System.out.printf("  → Poll %d: %d new events, %d duplicates ignored%n",
                pollIndex, newCount, dupCount);
    }

    
    private String submitLeaderboard(List<Map.Entry<String, Integer>> leaderboard) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"regNo\":\"").append(REG_NO).append("\",\"leaderboard\":[");

        for (int i = 0; i < leaderboard.size(); i++) {
            Map.Entry<String, Integer> e = leaderboard.get(i);
            sb.append("{\"participant\":\"")
              .append(e.getKey())
              .append("\",\"totalScore\":")
              .append(e.getValue())
              .append("}");
            if (i < leaderboard.size() - 1) sb.append(",");
        }
        sb.append("]}");

        String requestBody = sb.toString();
        System.out.println("Request Body: " + requestBody);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/quiz/submit"))
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .build();

        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        System.out.println("Submit HTTP " + res.statusCode());

        return res.body();
    }
}
