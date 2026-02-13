package com.example.currencyexchange.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Set;

/**
 * Currency entity.
 */
@Entity
@Table(name = "currencies")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Currency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 3)
    private String code;

    @Column(nullable = false)
    private Boolean active;

    @OneToMany(mappedBy = "baseCurrency", cascade = CascadeType.ALL)
    @Builder.Default
    private Set<ExchangeRate> baseRates = new HashSet<>();

    @OneToMany(mappedBy = "targetCurrency", cascade = CascadeType.ALL)
    @Builder.Default
    private Set<ExchangeRate> targetRates = new HashSet<>();
}
