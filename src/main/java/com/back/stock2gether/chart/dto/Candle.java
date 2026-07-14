package com.back.stock2gether.chart.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Candle(
	LocalDate date,
	BigDecimal open,
	BigDecimal high,
	BigDecimal low,
	BigDecimal close,
	Long volume
) {
}
