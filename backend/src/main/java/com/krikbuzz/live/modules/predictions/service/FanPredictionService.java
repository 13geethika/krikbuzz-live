package com.krikbuzz.live.modules.predictions.service;

import com.krikbuzz.live.modules.predictions.dto.LeaderboardEntryResponse;
import com.krikbuzz.live.modules.predictions.dto.LeaderboardResponse;
import com.krikbuzz.live.modules.predictions.dto.OpenPredictionResponse;
import com.krikbuzz.live.modules.predictions.dto.PredictionResponse;
import com.krikbuzz.live.modules.predictions.dto.PredictionResultsResponse;
import com.krikbuzz.live.modules.predictions.dto.PredictionSubmissionRequest;
import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.predictions.entity.MatchLeaderboardEntry;
import com.krikbuzz.live.modules.predictions.entity.MatchPrediction;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.exception.MatchNotFoundException;
import com.krikbuzz.live.modules.predictions.exception.PredictionConflictException;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchPredictionRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class FanPredictionService {

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final FanParticipantService participantService;
    private final MatchPredictionRepository predictionRepository;
    private final MatchLeaderboardRepository leaderboardRepository;

    public FanPredictionService(
            MatchRepository matchRepository,
            BallDeliveryRepository deliveryRepository,
            FanParticipantService participantService,
            MatchPredictionRepository predictionRepository,
            MatchLeaderboardRepository leaderboardRepository
    ) {
        this.matchRepository = matchRepository;
        this.deliveryRepository = deliveryRepository;
        this.participantService = participantService;
        this.predictionRepository = predictionRepository;
        this.leaderboardRepository = leaderboardRepository;
    }

    @Transactional(readOnly = true)
    public OpenPredictionResponse getOpenPrediction(String matchId, String participantId) {
        Match match = findMatch(matchId);
        Optional<PredictionWindow> window = openWindow(match);
        if (window.isEmpty()) {
            return closedWindow(match, closedMessage(match));
        }

        PredictionWindow current = window.get();
        PredictionResponse submitted = participantId == null
                ? null
                : predictionRepository
                        .findByMatch_IdAndParticipant_ParticipantIdAndCycleNumberAndInningsNumberAndOverNumber(
                                matchId,
                                participantId,
                                match.getCurrentCycle(),
                                current.innings(),
                                current.overNumber()
                        )
                        .map(this::toResponse)
                        .orElse(null);
        return new OpenPredictionResponse(
                true,
                current.innings(),
                current.overNumber(),
                match.getLegalBalls(),
                match.getOversLimit(),
                "Locks when innings " + current.innings() + " over "
                        + (current.overNumber() + 1) + " begins.",
                "Predict the total runs and whether a wicket will fall in this over.",
                submitted
        );
    }

    @Transactional
    public PredictionResponse submit(String matchId, PredictionSubmissionRequest request) {
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));
        PredictionWindow window = openWindow(match)
                .orElseThrow(() -> new PredictionConflictException(closedMessage(match)));
        if (window.innings() != request.innings() || window.overNumber() != request.overNumber()) {
            throw new PredictionConflictException("That prediction over has started or is no longer upcoming.");
        }
        String participantId = request.participantId() == null
                ? "local-" + UUID.randomUUID()
                : request.participantId();
        Optional<MatchPrediction> existing = predictionRepository
                .findByMatch_IdAndParticipant_ParticipantIdAndCycleNumberAndInningsNumberAndOverNumber(
                        matchId,
                        participantId,
                        match.getCurrentCycle(),
                        window.innings(),
                        window.overNumber()
                );
        if (existing.isPresent()) {
            throw new PredictionConflictException("A prediction was already submitted for this over.");
        }

        FanParticipant participant = participantService.getOrCreateLocalParticipant(participantId);
        MatchPrediction prediction = predictionRepository.save(new MatchPrediction(
                match,
                participant,
                match.getCurrentCycle(),
                window.innings(),
                window.overNumber(),
                request.resolvedRunBucket(),
                request.wicketInOver()
        ));
        return toResponse(prediction);
    }

    @Transactional(readOnly = true)
    public PredictionResultsResponse getResults(String matchId, String participantId) {
        findMatch(matchId);
        List<PredictionResponse> predictions = predictionRepository
                .findByMatch_IdAndParticipant_ParticipantIdOrderByCycleNumberDescInningsNumberDescOverNumberDescIdDesc(
                        matchId,
                        participantId
                )
                .stream()
                .map(this::toResponse)
                .toList();
        return new PredictionResultsResponse(matchId, participantId, predictions);
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId, int limit) {
        findMatch(matchId);
        List<MatchLeaderboardEntry> rows = leaderboardRepository.findRankedForMatch(
                matchId,
                PageRequest.of(0, limit)
        );
        List<LeaderboardEntryResponse> entries = new ArrayList<>(rows.size());
        for (int index = 0; index < rows.size(); index++) {
            MatchLeaderboardEntry row = rows.get(index);
            entries.add(new LeaderboardEntryResponse(
                    index + 1,
                    row.getParticipant().getParticipantId(),
                    row.getParticipant().getDisplayName(),
                    row.getTotalPoints(),
                    row.getResolvedPredictions(),
                    row.getCorrectRunPredictions(),
                    row.getCorrectWicketPredictions()
            ));
        }
        return new LeaderboardResponse(matchId, entries);
    }

    private Optional<PredictionWindow> openWindow(Match match) {
        if (match.getStatus() != MatchStatus.LIVE
                || match.getCurrentInnings() < 1
                || match.getCurrentInnings() > match.getInningsLimit()
                || match.getOversLimit() < 1
                || match.getOversLimit() > 50
                || match.getLegalBalls() < 0) {
            return Optional.empty();
        }

        int nextOver = match.getLegalBalls() / 6;
        Optional<com.krikbuzz.live.modules.matches.entity.BallDelivery> latestDelivery = deliveryRepository
                .findTopByMatch_IdAndCycleNumberAndInningsOrderBySeqDesc(
                        match.getId(), match.getCurrentCycle(), match.getCurrentInnings()
                );
        if (latestDelivery.isPresent() && latestDelivery.get().getOverNumber() >= nextOver) {
            nextOver = latestDelivery.get().getOverNumber() + 1;
        }
        if (nextOver >= match.getOversLimit()) {
            return Optional.empty();
        }
        return Optional.of(new PredictionWindow(match.getCurrentInnings(), nextOver));
    }

    private OpenPredictionResponse closedWindow(Match match, String message) {
        return new OpenPredictionResponse(
                false,
                match.getCurrentInnings(),
                null,
                Math.max(0, match.getLegalBalls()),
                Math.max(0, match.getOversLimit()),
                null,
                message,
                null
        );
    }

    private String closedMessage(Match match) {
        if (match.getStatus() == MatchStatus.UPCOMING) {
            return "Predictions open when the match starts.";
        }
        if (match.getStatus() == MatchStatus.COMPLETED) {
            return "Predictions are closed because the match is complete.";
        }
        if (match.getStatus() == MatchStatus.ARCHIVED) {
            return "Predictions are closed because this demo match was archived.";
        }
        if (match.getCurrentInnings() < 1 || match.getCurrentInnings() > match.getInningsLimit()) {
            return "Predictions are unavailable while the innings state is being repaired.";
        }
        return "There is no upcoming over available for predictions.";
    }

    private Match findMatch(String matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));
    }

    private PredictionResponse toResponse(MatchPrediction prediction) {
        return new PredictionResponse(
                prediction.getId(),
                prediction.getMatch().getId(),
                prediction.getParticipant().getParticipantId(),
                prediction.getParticipant().getDisplayName(),
                prediction.getCycleNumber(),
                prediction.getInningsNumber(),
                prediction.getOverNumber(),
                prediction.getPredictedRunBucket(),
                prediction.isPredictedWicket(),
                prediction.getActualRuns(),
                prediction.getActualRuns() == null ? null : runBucket(prediction.getActualRuns()),
                prediction.getActualWicket(),
                prediction.getPointsAwarded(),
                prediction.isResolved(),
                prediction.getCreatedAt(),
                prediction.getResolvedAt()
        );
    }

    private int runBucket(int runs) {
        return runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
    }

    private record PredictionWindow(int innings, int overNumber) {
    }
}
