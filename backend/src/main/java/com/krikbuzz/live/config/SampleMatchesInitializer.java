package com.krikbuzz.live.config;

import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Idempotently seeds sample completed and upcoming matches so the dashboard
 * and Explore Matches views are populated in both local and production databases
 * without altering the live {@code demo} match.
 */
@Component
@ConditionalOnProperty(
        name = "app.seed.sample-matches.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class SampleMatchesInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleMatchesInitializer.class);

    public static final String COMPLETED_MATCH_1_ID = "match-completed-1";
    public static final String COMPLETED_MATCH_2_ID = "match-completed-2";
    public static final String UPCOMING_MATCH_1_ID = "match-upcoming-1";
    public static final String UPCOMING_MATCH_2_ID = "match-upcoming-2";

    private final MatchRepository matchRepository;
    private final MatchInningsRepository inningsRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final TransactionTemplate transactionTemplate;

    public SampleMatchesInitializer(
            MatchRepository matchRepository,
            MatchInningsRepository inningsRepository,
            BallDeliveryRepository deliveryRepository,
            TransactionTemplate transactionTemplate
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.deliveryRepository = deliveryRepository;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedSampleMatches();
    }

    public int seedSampleMatches() {
        Integer created = transactionTemplate.execute(status -> {
            int count = 0;
            if (seedCompletedMatch1()) {
                count++;
            }
            if (seedCompletedMatch2()) {
                count++;
            }
            if (seedUpcomingMatch(
                    UPCOMING_MATCH_1_ID,
                    "DC vs LSG",
                    "Delhi Capitals",
                    "Lucknow Super Giants"
            )) {
                count++;
            }
            if (seedUpcomingMatch(
                    UPCOMING_MATCH_2_ID,
                    "GT vs PBKS",
                    "Gujarat Titans",
                    "Punjab Kings"
            )) {
                count++;
            }
            return count;
        });
        int inserted = created == null ? 0 : created;
        if (inserted > 0) {
            log.info("Seeded {} sample matches (completed/upcoming).", inserted);
        }
        return inserted;
    }

    private boolean seedCompletedMatch1() {
        if (matchRepository.existsById(COMPLETED_MATCH_1_ID)) {
            return false;
        }

        Match match = new Match(
                COMPLETED_MATCH_1_ID,
                "RCB vs KKR",
                "Royal Challengers Bengaluru",
                "Kolkata Knight Riders",
                MatchStatus.COMPLETED,
                20,
                2
        );
        match.setCurrentCycle(1);
        match.setCurrentInnings(2);
        match.setTotalRuns(172);
        match.setWickets(8);
        match.setLegalBalls(120);
        match.setTargetRuns(177);
        match.setResult("Royal Challengers Bengaluru won by 4 runs");
        match.setStriker("Devon Brooks");
        match.setNonStriker("Karan Patel");
        match.setCurrentBowler("Rohan Verma");
        match.setLastDeliverySeq(12);
        Match saved = matchRepository.save(match);

        MatchInnings first = new MatchInnings(
                saved, 1, 1, "Royal Challengers Bengaluru", "Kolkata Knight Riders", null
        );
        first.setTotalRuns(176);
        first.setWickets(6);
        first.setLegalBalls(120);
        first.setCompleted(true);
        first.setResult("Royal Challengers Bengaluru set a target of 177");

        MatchInnings second = new MatchInnings(
                saved, 1, 2, "Kolkata Knight Riders", "Royal Challengers Bengaluru", 177
        );
        second.setTotalRuns(172);
        second.setWickets(8);
        second.setLegalBalls(120);
        second.setCompleted(true);
        second.setResult("Royal Challengers Bengaluru won by 4 runs");
        inningsRepository.saveAll(List.of(first, second));

        deliveryRepository.saveAll(List.of(
                delivery(saved, 1, 1, 19, 1, "Vikram Iyer", "Liam Carter", 4, 0, ExtraType.NONE, false, null),
                delivery(saved, 2, 1, 19, 2, "Vikram Iyer", "Liam Carter", 1, 0, ExtraType.NONE, false, null),
                delivery(saved, 3, 1, 19, 3, "Nikhil Joshi", "Liam Carter", 6, 0, ExtraType.NONE, false, null),
                delivery(saved, 4, 1, 19, 4, "Nikhil Joshi", "Liam Carter", 0, 0, ExtraType.NONE, true, "CAUGHT"),
                delivery(saved, 5, 1, 19, 5, "Samir Khan", "Liam Carter", 2, 0, ExtraType.NONE, false, null),
                delivery(saved, 6, 1, 19, 6, "Samir Khan", "Liam Carter", 1, 0, ExtraType.NONE, false, null),
                delivery(saved, 7, 2, 19, 1, "Devon Brooks", "Rohan Verma", 2, 0, ExtraType.NONE, false, null),
                delivery(saved, 8, 2, 19, 2, "Devon Brooks", "Rohan Verma", 4, 0, ExtraType.NONE, false, null),
                delivery(saved, 9, 2, 19, 3, "Devon Brooks", "Rohan Verma", 0, 0, ExtraType.NONE, true, "BOWLED"),
                delivery(saved, 10, 2, 19, 4, "Karan Patel", "Rohan Verma", 1, 0, ExtraType.NONE, false, null),
                delivery(saved, 11, 2, 19, 5, "Omar Farooq", "Rohan Verma", 2, 0, ExtraType.NONE, false, null),
                delivery(saved, 12, 2, 19, 6, "Omar Farooq", "Rohan Verma", 1, 0, ExtraType.NONE, false, null)
        ));
        return true;
    }

    private boolean seedCompletedMatch2() {
        if (matchRepository.existsById(COMPLETED_MATCH_2_ID)) {
            return false;
        }

        Match match = new Match(
                COMPLETED_MATCH_2_ID,
                "SRH vs RR",
                "Sunrisers Hyderabad",
                "Rajasthan Royals",
                MatchStatus.COMPLETED,
                20,
                2
        );
        match.setCurrentCycle(1);
        match.setCurrentInnings(2);
        match.setTotalRuns(158);
        match.setWickets(4);
        match.setLegalBalls(111);
        match.setTargetRuns(155);
        match.setResult("Rajasthan Royals won by 6 wickets");
        match.setStriker("Ethan Ross");
        match.setNonStriker("Anish Kulkarni");
        match.setCurrentBowler("Siddharth Rao");
        match.setLastDeliverySeq(9);
        Match saved = matchRepository.save(match);

        MatchInnings first = new MatchInnings(
                saved, 1, 1, "Sunrisers Hyderabad", "Rajasthan Royals", null
        );
        first.setTotalRuns(154);
        first.setWickets(8);
        first.setLegalBalls(120);
        first.setCompleted(true);
        first.setResult("Sunrisers Hyderabad set a target of 155");

        MatchInnings second = new MatchInnings(
                saved, 1, 2, "Rajasthan Royals", "Sunrisers Hyderabad", 155
        );
        second.setTotalRuns(158);
        second.setWickets(4);
        second.setLegalBalls(111);
        second.setCompleted(true);
        second.setResult("Rajasthan Royals won by 6 wickets");
        inningsRepository.saveAll(List.of(first, second));

        deliveryRepository.saveAll(List.of(
                delivery(saved, 1, 1, 19, 1, "Pranav Deshmukh", "Owen Reed", 1, 0, ExtraType.NONE, false, null),
                delivery(saved, 2, 1, 19, 2, "Tanmay Bhat", "Owen Reed", 4, 0, ExtraType.NONE, false, null),
                delivery(saved, 3, 1, 19, 3, "Tanmay Bhat", "Owen Reed", 0, 0, ExtraType.NONE, true, "LBW"),
                delivery(saved, 4, 1, 19, 4, "Farhan Ali", "Owen Reed", 2, 0, ExtraType.NONE, false, null),
                delivery(saved, 5, 1, 19, 5, "Farhan Ali", "Owen Reed", 0, 0, ExtraType.NONE, false, null),
                delivery(saved, 6, 1, 19, 6, "Farhan Ali", "Owen Reed", 1, 0, ExtraType.NONE, false, null),
                delivery(saved, 7, 2, 18, 1, "Anish Kulkarni", "Siddharth Rao", 1, 0, ExtraType.NONE, false, null),
                delivery(saved, 8, 2, 18, 2, "Ethan Ross", "Siddharth Rao", 6, 0, ExtraType.NONE, false, null),
                delivery(saved, 9, 2, 18, 3, "Ethan Ross", "Siddharth Rao", 4, 0, ExtraType.NONE, false, null)
        ));
        return true;
    }

    private boolean seedUpcomingMatch(String id, String matchName, String team1, String team2) {
        if (matchRepository.existsById(id)) {
            return false;
        }
        Match match = new Match(id, matchName, team1, team2, MatchStatus.UPCOMING, 20, 2);
        match.setCurrentCycle(1);
        match.setCurrentInnings(1);
        match.setTotalRuns(0);
        match.setWickets(0);
        match.setLegalBalls(0);
        match.setLastDeliverySeq(0);
        matchRepository.save(match);
        return true;
    }

    private BallDelivery delivery(
            Match match,
            long seq,
            int innings,
            int overNumber,
            int ballNumber,
            String batsman,
            String bowler,
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            String wicketType
    ) {
        BallDelivery delivery = new BallDelivery(
                match,
                seq,
                1,
                innings,
                overNumber,
                ballNumber,
                batsman,
                bowler,
                runs,
                extras,
                extraType,
                wicket,
                wicketType
        );
        delivery.setTotalRuns(runs + extras);
        delivery.setLegalDelivery(extraType.isLegalDelivery());
        return delivery;
    }
}
