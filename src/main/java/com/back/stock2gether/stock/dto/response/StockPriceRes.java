package com.back.stock2gether.stock.dto.response;

import com.back.stock2gether.stock.entity.Stock;

public record StockPriceRes(
	Long stockId,
	String stockCode,
	String stockName
) {
	public static StockPriceRes from(Stock stock) {
		return new StockPriceRes(
			stock.getId(),
			stock.getStockCode(),
			stock.getStockName()
		);
	}
}
