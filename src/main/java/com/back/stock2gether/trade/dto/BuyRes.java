package com.back.stock2gether.trade.dto;

public record BuyRes(
        Long tradeId,
        String stockName,
        Long quantity,
        Long price,
        Long amount,
        Long remainingDeposit
) {
}
