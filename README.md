# Quiz Leaderboard System — SRM Internship Assignment

A Java application that polls a quiz validator API 10 times, deduplicates events, aggregates scores, generates a sorted leaderboard, and submits the result once.

---

## Problem Summary

- Poll `GET /quiz/messages` **10 times** (poll index 0–9)
- Maintain a **5-second delay** between polls
- **Deduplicate** events using composite key `roundId + participant`
- **Aggregate** scores per participant
- Sort leaderboard by **totalScore descending**
- **Submit once** via `POST /quiz/submit`

---

## How Deduplication Works

The same event (same `roundId` + `participant`) may appear in multiple polls.  
We use a `LinkedHashMap<String, Integer>` keyed by `"roundId::participant"`.

```
Poll 0 → R1::Alice = 10   ✅ NEW
Poll 3 → R1::Alice = 10   ❌ DUPLICATE → ignored
```

This guarantees each `(roundId, participant)` pair is counted **exactly once**.

---

## Project Structure

```
quiz-leaderboard/
├── pom.xml
├── README.md
└── src/
    └── main/
        └── java/
            └── QuizLeaderboardSystem.java
```

---

## Prerequisites

| Tool | Version |
|------|---------|
| Java | 11 or higher |
| Maven | 3.6+ |

---

## Setup & Run

### 1. Clone the repository

```bash
git clone https://github.com/your-username/quiz-leaderboard.git
cd quiz-leaderboard
```

### 2. Set your registration number

Open `src/main/java/QuizLeaderboardSystem.java` and update:

```java
private static final String REG_NO = "YOUR_REG_NO"; // e.g. "2024CS101"
```

### 3. Build

```bash
mvn clean package
```

### 4. Run

```bash
java -jar target/quiz-leaderboard-1.0.0.jar
```

The program will:
1. Poll the API 10 times (with 5-second gaps → ~45 seconds total)
2. Print each event and mark duplicates
3. Print the final leaderboard
4. Submit and print the server's verdict

---

## Expected Output

```
=== Quiz Leaderboard System ===
Registration Number: 2024CS101
Starting 10 polls with 5-second delay between each...

Poll 1/10 → GET /quiz/messages?regNo=2024CS101&poll=0
  HTTP Status: 200
  [NEW EVENT]         roundId=R1 participant=Alice score=10
  [NEW EVENT]         roundId=R1 participant=Bob   score=20
  → Poll 0: 2 new events, 0 duplicates ignored
  Waiting 5 seconds before next poll...

...

=== LEADERBOARD ===
Rank  Participant          Total Score
----------------------------------------
1     Bob                  120
2     Alice                100
----------------------------------------
Grand Total: 220

Submitting leaderboard...
Submit HTTP Status: 200

=== SUBMISSION RESPONSE ===
{"isCorrect":true,"isIdempotent":true,"submittedTotal":220,"expectedTotal":220,"message":"Correct!"}

--- Summary ---
Correct     : true
Idempotent  : true
Submitted   : 220
Expected    : 220
Message     : Correct!
```

---

## Key Design Decisions

| Decision | Reason |
|----------|--------|
| `LinkedHashMap` for dedup | O(1) lookup; insertion-order preserved |
| Dedup key = `roundId::participant` | Matches the spec exactly |
| Submit only once | Avoids idempotency issues with the server |
| 5-second mandatory delay | Required by the API specification |
| Java `HttpClient` (built-in, Java 11+) | Zero extra dependencies for HTTP |
| Jackson for JSON | Industry-standard; handles all edge cases |

---

## Dependencies

```xml
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
    <version>2.15.2</version>
</dependency>
```

---

## Author

> Replace with your name and registration number before submission.
