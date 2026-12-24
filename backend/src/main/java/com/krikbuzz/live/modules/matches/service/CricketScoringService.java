package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class CricketScoringService {

    public void applyDelivery(Match match, BallDelivery delivery) {
        int deliveryTotalRuns = delivery.getRuns() + delivery.getExtras();
        delivery.setTotalRuns(deliveryTotalRuns);
        delivery.setLegalDelivery(isLegalDelivery(delivery.getExtraType()));
        match.setTotalRuns(match.getTotalRuns() + deliveryTotalRuns);
        if (delivery.isWicket()) {
            match.setWickets(match.getWickets() + 1);
        }
        if (isLegalDelivery(delivery.getExtraType())) {
            match.setLegalBalls(match.getLegalBalls() + 1);
        }
    }

    public boolean isLegalDelivery(ExtraType extraType) {
        return extraType.isLegalDelivery();
    }

    public String formatOvers(int legalBalls) {
        if (legalBalls < 0) {
            throw new IllegalArgumentException("Legal balls cannot be negative.");
        }
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public BigDecimal calculateRunRate(int totalRuns, int legalBalls) {
        if (totalRuns < 0 || legalBalls < 0) {
            throw new IllegalArgumentException("Runs and legal balls cannot be negative.");
        }
        if (legalBalls == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        return BigDecimal.valueOf(totalRuns)
                .multiply(BigDecimal.valueOf(6))
                .divide(BigDecimal.valueOf(legalBalls), 2, RoundingMode.HALF_UP);
    }
}
