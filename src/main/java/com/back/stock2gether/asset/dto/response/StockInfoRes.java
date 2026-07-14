package com.back.stock2gether.asset.dto.response;

public record StockInfoRes(
        String stockCode,
        long quantity
) { }
