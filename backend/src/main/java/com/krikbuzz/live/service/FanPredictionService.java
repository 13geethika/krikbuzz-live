package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.LeaderboardEntryResponse;
import com.krikbuzz.live.dto.LeaderboardResponse;
import com.krikbuzz.live.dto.OpenPredictionResponse;
import com.krikbuzz.live.dto.PredictionResponse;
import com.krikbuzz.live.dto.PredictionResultsResponse;
import com.krikbuzz.live.dto.PredictionSubmissionRequest;
import com.krikbuzz.live.entity.FanParticipant;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchLeaderboardEntry;
import com.krikbuzz.live.entity.MatchPrediction;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.exception.MatchNotFoundException;
import com.krikbuzz.live.exception.PredictionConflictException;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.FanParticipantRepository;
import com.krikbuzz.live.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.repository.MatchPredictionRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class FanPredictionService {

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final FanParticipantRepository participantRepository;
    private final MatchPredictionRepository predictionRepository;
    private final MatchLeaderboardRepository leaderboardRepository;

    public FanPredictionService(
            MatchRepository matchRepository,
            BallDeliveryRepository deliveryRepository,
            FanParticipantRepository participantRepository,
            MatchPredictionRepository predictionRepository,
            MatchLeaderboardRepository leaderboardRepository
    ) {
        this.matchRepository = matchRepository;
        this.deliveryRepository = deliveryRepository;
        this.participantRepository = participantRepository;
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
        PredictionResponse submitted = predictionRepository
                .findByMatch_IdAndParticipant_ParticipantIdAndInningsNumberAndOverNumber(
                        matchId,
                        participantId,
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
        Optional<MatchPrediction> existing = predictionRepository
                .findByMatch_IdAndParticipant_ParticipantIdAndInningsNumberAndOverNumber(
                        matchId,
                        request.participantId(),
                        window.innings(),
                        window.overNumber()
                );
        if (existing.isPresent()) {
            throw new PredictionConflictException("A prediction was already submitted for this over.");
        }

        FanParticipant participant = participantRepository.findById(request.participantId())
                .orElseGet(() -> participantRepository.save(new FanParticipant(
                        request.participantId(),
                        localDisplayName(request.participantId())
                )));
        MatchPrediction prediction = predictionRepository.save(new MatchPrediction(
                match,
                participant,
                window.innings(),
                window.overNumber(),
                request.predictedRuns(),
                request.wicketInOver()
        ));
        return toResponse(prediction);
    }

    @Transactional(readOnly = true)
    public PredictionResultsResponse getResults(String matchId, String participantId) {
        findMatch(matchId);
        List<PredictionResponse> predictions = predictionRepository
                .findByMatch_IdAndParticipant_ParticipantIdOrderByInningsNumberDescOverNumberDescIdDesc(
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
        Optional<com.krikbuzz.live.entity.BallDelivery> latestDelivery = deliveryRepository
                .findTopByMatch_IdAndInningsOrderBySeqDesc(match.getId(), match.getCurrentInnings());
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
        if (match.getStatus() == MatchStatus.COMPLETED) {
            return "Predictions are closed because the match is complete.";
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
                prediction.getInningsNumber(),
                prediction.getOverNumber(),
                prediction.getPredictedRuns(),
                prediction.isPredictedWicket(),
                prediction.getActualRuns(),
                prediction.getActualWicket(),
                prediction.getPointsAwarded(),
                prediction.isResolved(),
                prediction.getCreatedAt(),
                prediction.getResolvedAt()
        );
    }

    private String localDisplayName(String participantId) {
        String suffix = participantId.substring(Math.max(0, participantId.length() - 6));
        return "Local demo participant #" + suffix;
    }

    private record PredictionWindow(int innings, int overNumber) {
    }
}
