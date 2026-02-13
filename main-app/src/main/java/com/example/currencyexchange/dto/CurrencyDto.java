package com.example.currencyexchange.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for currency response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CurrencyDto {
    private String code;
    private Boolean active;
}
