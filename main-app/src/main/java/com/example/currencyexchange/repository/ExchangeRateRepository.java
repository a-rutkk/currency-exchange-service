package com.example.currencyexchange.repository;

import com.example.currencyexchange.model.Currency;
import com.example.currencyexchange.model.ExchangeRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repository for ExchangeRate entity.
 */
@Repository
public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {

    @Query("SELECT er FROM ExchangeRate er WHERE er.baseCurrency = :base "
           + "AND er.targetCurrency = :target AND er.timestamp >= :fromTime "
           + "ORDER BY er.timestamp DESC")
    Optional<ExchangeRate> findLatestRate(@Param("base") Currency base,
                                          @Param("target") Currency target,
                                          @Param("fromTime") LocalDateTime fromTime);

    @Query(value = "SELECT * FROM exchange_rates er WHERE er.base_currency_id = :#{#base.id} "
           + "AND er.target_currency_id = :#{#target.id} "
           + "ORDER BY ABS(EXTRACT(EPOCH FROM (er.timestamp - :targetTime))) ASC LIMIT 1",
           nativeQuery = true)
    Optional<ExchangeRate> findClosestToTimestamp(@Param("base") Currency base,
                                                   @Param("target") Currency target,
                                                   @Param("targetTime") LocalDateTime targetTime);
}
