package com.back.stock2gether.trade.dto.response;

public record TradeSellRes(
        Long tradeId,
        String stockName,
        Long quantity,
        Long price,
        Long amount,
        Long remainingDeposit
) {
}
