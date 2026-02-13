package com.example.currencyexchange.scheduler;

import com.example.currencyexchange.service.ExchangeRateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduler for updating exchange rates.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ExchangeRateScheduler {

    private final ExchangeRateService exchangeRateService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        log.info("Application started, updating exchange rates...");
        exchangeRateService.updateExchangeRates();
    }

    @Scheduled(cron = "${scheduler.exchange-rates.cron}")
    public void updateRates() {
        log.info("Scheduled exchange rate update triggered");
        exchangeRateService.updateExchangeRates();
    }
}
