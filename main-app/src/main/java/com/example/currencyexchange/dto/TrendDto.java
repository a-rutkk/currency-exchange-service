package com.example.currencyexchange.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO for trend response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrendDto {
    private String from;
    private String to;
    private BigDecimal currentRate;
    private BigDecimal historicalRate;
    private BigDecimal changePercentage;
    private Boolean approximate;
}
