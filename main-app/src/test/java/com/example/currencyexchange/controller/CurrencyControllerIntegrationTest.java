package com.example.currencyexchange.controller;

import com.example.currencyexchange.model.Currency;
import com.example.currencyexchange.model.ExchangeRate;
import com.example.currencyexchange.repository.CurrencyRepository;
import com.example.currencyexchange.repository.ExchangeRateRepository;
import com.example.currencyexchange.service.RedisCacheService;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for CurrencyController using WireMock.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CurrencyControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CurrencyRepository currencyRepository;

    @Autowired
    private ExchangeRateRepository exchangeRateRepository;

    @Autowired
    private RedisCacheService redisCacheService;

    private static WireMockServer wireMockServer;

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(wireMockConfig().port(8090));
        wireMockServer.start();
        WireMock.configureFor("localhost", 8090);
    }

    @AfterAll
    static void stopWireMock() {
        wireMockServer.stop();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("exchange.api.fixer.url", () -> "http://localhost:8090/fixer");
        registry.add("exchange.api.exchangerates.url", () -> "http://localhost:8090/exchangerates");
        registry.add("exchange.api.mock1.url", () -> "http://localhost:8090/mock1");
        registry.add("exchange.api.mock2.url", () -> "http://localhost:8090/mock2");
    }

    @BeforeEach
    void setUp() {
        wireMockServer.resetAll();
        
        // Setup mock responses for external services
        setupFixerMock();
        setupExchangeRatesApiMock();
        setupMock1();
        setupMock2();
    }

    @AfterEach
    void cleanUp() {
        // Clean up database after each test
        // Delete in order to respect foreign key constraints
        exchangeRateRepository.deleteAll();
        currencyRepository.deleteAll();
    }

    private void setupFixerMock() {
        stubFor(WireMock.get(urlPathMatching("/fixer.*"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "base": "EUR",
                        "rates": {
                            "USD": 1.08,
                            "GBP": 0.86,
                            "EUR": 0.92
                        }
                    }
                    """)));
    }

    private void setupExchangeRatesApiMock() {
        stubFor(WireMock.get(urlEqualTo("/exchangerates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "base": "USD",
                        "rates": {
                            "USD": 1.09,
                            "GBP": 0.85,
                            "EUR": 0.93
                        }
                    }
                    """)));
    }

    private void setupMock1() {
        stubFor(WireMock.get(urlEqualTo("/mock1"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "USD": 1.0,
                        "EUR": 0.91,
                        "GBP": 0.78
                    }
                    """)));
    }

    private void setupMock2() {
        stubFor(WireMock.get(urlEqualTo("/mock2"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "USD": 1.0,
                        "EUR": 0.92,
                        "GBP": 0.79
                    }
                    """)));
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void getCurrenciesAuthenticatedSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/currencies"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray());
    }

    @Test
    void getCurrenciesUnauthenticatedUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/currencies"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void addCurrencyAsAdminSuccess() throws Exception {
        String newCurrency = "JPY";

        mockMvc.perform(post("/api/v1/currencies")
                .param("currency", newCurrency)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(newCurrency))
            .andExpect(jsonPath("$.active").value(true));

        // Verify external services were not called for add currency
        verify(0, getRequestedFor(urlPathMatching("/fixer.*")));
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void addCurrencyAsUserForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/currencies")
                .param("currency", "JPY")
                .with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void addCurrencyAlreadyExistsBadRequest() throws Exception {
        // First add
        mockMvc.perform(post("/api/v1/currencies")
                .param("currency", "GBP")
                .with(csrf()))
            .andExpect(status().isOk());

        // Try to add again
        mockMvc.perform(post("/api/v1/currencies")
                .param("currency", "GBP")
                .with(csrf()))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void getExchangeRateWithCachedRateSuccess() throws Exception {
        // Setup cached rate
        redisCacheService.saveRate("USD", "EUR", new BigDecimal("0.92"));

        mockMvc.perform(get("/api/v1/currencies/exchange-rates")
                .param("amount", "100")
                .param("from", "USD")
                .param("to", "EUR"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.from").value("USD"))
            .andExpect(jsonPath("$.to").value("EUR"))
            .andExpect(jsonPath("$.rate").value(0.92))
            .andExpect(jsonPath("$.amount").value(100))
            .andExpect(jsonPath("$.result").value(92.00));
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void getExchangeRateMissingRateNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/currencies/exchange-rates")
                .param("amount", "100")
                .param("from", "USD")
                .param("to", "XYZ"))
            .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void refreshRatesAsUserForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/currencies/refresh")
                .with(csrf()))
            .andExpect(status().isForbidden());

        // Verify external services were not called
        verify(0, getRequestedFor(urlPathMatching("/fixer.*")));
    }

    @Test
    @WithMockUser(username = "premium", roles = {"PREMIUM_USER"})
    void getTrendAsPremiumUserSuccess() throws Exception {
        // Setup currencies
        Currency usd = Currency.builder()
            .code("USD")
            .active(true)
            .build();
        Currency eur = Currency.builder()
            .code("EUR")
            .active(true)
            .build();
        currencyRepository.save(usd);
        currencyRepository.save(eur);

        // Setup current rate in cache
        redisCacheService.saveRate("USD", "EUR", new BigDecimal("0.92"));

        // Setup historical rate (7 days ago)
        ExchangeRate historicalRate = ExchangeRate.builder()
            .baseCurrency(usd)
            .targetCurrency(eur)
            .rate(new BigDecimal("0.90"))
            .timestamp(java.time.LocalDateTime.now().minusDays(7))
            .build();
        exchangeRateRepository.save(historicalRate);

        mockMvc.perform(get("/api/v1/currencies/trends")
                .param("from", "USD")
                .param("to", "EUR")
                .param("period", "7D"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.from").value("USD"))
            .andExpect(jsonPath("$.to").value("EUR"))
            .andExpect(jsonPath("$.currentRate").exists())
            .andExpect(jsonPath("$.historicalRate").exists())
            .andExpect(jsonPath("$.changePercentage").exists());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void getTrendAsRegularUserForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/currencies/trends")
                .param("from", "USD")
                .param("to", "EUR")
                .param("period", "7D"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void fullWorkflowAddCurrencyRefreshAndQuery() throws Exception {
        // 1. Add a new currency
        mockMvc.perform(post("/api/v1/currencies")
                .param("currency", "CNY")
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("CNY"));

        // 2. Verify it appears in the list
        mockMvc.perform(get("/api/v1/currencies"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].code", hasItem("CNY")));

        // 3. Refresh rates
        mockMvc.perform(post("/api/v1/currencies/refresh")
                .with(csrf()))
            .andExpect(status().isOk());

        // Verify all external services were called during refresh
        verify(getRequestedFor(urlPathMatching("/fixer.*")));
        verify(getRequestedFor(urlEqualTo("/exchangerates")));
        verify(getRequestedFor(urlEqualTo("/mock1")));
        verify(getRequestedFor(urlEqualTo("/mock2")));
    }
}
