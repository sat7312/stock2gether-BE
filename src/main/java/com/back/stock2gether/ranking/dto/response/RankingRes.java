package com.back.stock2gether.ranking.dto.response;

import java.math.BigDecimal;

public record RankingRes(
        Long userId,
        String nickname,
        Integer rank,
        BigDecimal profitRate,
        Long totalAsset
) {
}