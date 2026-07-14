package com.back.stock2gether.achievement.rule;

import com.back.stock2gether.achievement.event.TradeCompletedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class BigSpenderRule implements AchievementRule {
    @Override
    public String getTargetAchievementCode() {
        return "BIG_SPENDER";
    }

    @Override
    public boolean isSatisfied(TradeCompletedEvent event) {
        return event.totalPurchaseAmount() >= 10_000_000L;
    }
}
