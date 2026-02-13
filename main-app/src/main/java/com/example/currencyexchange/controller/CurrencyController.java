package com.example.currencyexchange.controller;

import com.example.currencyexchange.dto.CurrencyDto;
import com.example.currencyexchange.dto.ExchangeRateDto;
import com.example.currencyexchange.dto.TrendDto;
import com.example.currencyexchange.service.CurrencyService;
import com.example.currencyexchange.service.ExchangeRateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST controller for currency exchange operations.
 */
@RestController
@RequestMapping("/api/v1/currencies")
@RequiredArgsConstructor
@Validated
@Tag(name = "Currency Exchange", description = "Currency exchange rate operations")
public class CurrencyController {

    private final CurrencyService currencyService;
    private final ExchangeRateService exchangeRateService;

    @GetMapping
    @Operation(summary = "Get list of currencies", description = "Available to everyone")
    public ResponseEntity<List<CurrencyDto>> getCurrencies() {
        return ResponseEntity.ok(currencyService.getAllCurrencies());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add new currency", description = "Available to ADMIN only",
               security = @SecurityRequirement(name = "basicAuth"))
    public ResponseEntity<CurrencyDto> addCurrency(
            @RequestParam @NotEmpty(message = "Currency code cannot be empty") String currency) {
        return ResponseEntity.ok(currencyService.addCurrency(currency));
    }

    @GetMapping("/exchange-rates")
    @Operation(summary = "Get exchange rate", description = "Available to everyone")
    public ResponseEntity<ExchangeRateDto> getExchangeRate(
            @RequestParam @NotNull(message = "Amount cannot be null") BigDecimal amount,
            @RequestParam @NotEmpty(message = "From currency cannot be empty") String from,
            @RequestParam @NotEmpty(message = "To currency cannot be empty") String to) {
        return ResponseEntity.ok(currencyService.getExchangeRate(from, to, amount));
    }

    @PostMapping("/refresh")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Refresh exchange rates", description = "Available to ADMIN only",
               security = @SecurityRequirement(name = "basicAuth"))
    public ResponseEntity<Void> refreshRates() {
        exchangeRateService.updateExchangeRates();
        return ResponseEntity.ok().build();
    }

    @GetMapping("/trends")
    @PreAuthorize("hasAnyRole('ADMIN', 'PREMIUM_USER')")
    @Operation(summary = "Get exchange rate trend", description = "Available to ADMIN and PREMIUM_USER",
               security = @SecurityRequirement(name = "basicAuth"))
    public ResponseEntity<TrendDto> getTrend(
            @RequestParam @NotEmpty(message = "From currency cannot be empty") String from,
            @RequestParam @NotEmpty(message = "To currency cannot be empty") String to,
            @Parameter(description = "Time period for trend analysis. Format: number + unit. "
                    + "Units: H (hours, minimum 12H), D (days), M (months), Y (years). "
                    + "Examples: 12H, 1D, 7D, 1M, 3M, 1Y",
                    example = "7D")
            @RequestParam @NotEmpty(message = "Period cannot be empty") String period) {
        return ResponseEntity.ok(currencyService.getTrend(from, to, period));
    }
}
