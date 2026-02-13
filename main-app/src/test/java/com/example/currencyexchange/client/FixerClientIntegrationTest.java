package com.example.currencyexchange.client;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Optional;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for FixerClient using WireMock.
 */
class FixerClientIntegrationTest {

    private WireMockServer wireMockServer;
    private FixerClient fixerClient;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
        wireMockServer.start();
        WireMock.configureFor("localhost", wireMockServer.port());

        String baseUrl = "http://localhost:" + wireMockServer.port() + "/latest";
        RestTemplate restTemplate = new RestTemplate();
        fixerClient = new FixerClient(restTemplate, baseUrl, "test-api-key");
    }

    @AfterEach
    void tearDown() {
        wireMockServer.stop();
    }

    @Test
    void fetchRatesSuccess() {
        // Arrange
        String responseBody = """
            {
                "base": "EUR",
                "rates": {
                    "USD": 1.08,
                    "GBP": 0.86,
                    "JPY": 161.50
                }
            }
            """;

        stubFor(get(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = fixerClient.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        ExchangeRateResponse response = result.get();
        assertEquals("fixer.io", response.getSource());
        assertNotNull(response.getRates());
        assertEquals(3, response.getRates().size());
        assertEquals(new BigDecimal("1.08"), response.getRates().get("USD"));
        assertEquals(new BigDecimal("0.86"), response.getRates().get("GBP"));
        assertEquals(new BigDecimal("161.50"), response.getRates().get("JPY"));

        verify(getRequestedFor(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key")));
    }

    @Test
    void fetchRatesServerError() {
        // Arrange
        stubFor(get(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key"))
            .willReturn(aResponse()
                .withStatus(500)
                .withBody("Internal Server Error")));

        // Act
        Optional<ExchangeRateResponse> result = fixerClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
        verify(getRequestedFor(urlPathEqualTo("/latest")));
    }

    @Test
    void fetchRatesInvalidResponse() {
        // Arrange
        stubFor(get(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{}")));

        // Act
        Optional<ExchangeRateResponse> result = fixerClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesTimeout() {
        // Arrange
        stubFor(get(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key"))
            .willReturn(aResponse()
                .withFixedDelay(5000)
                .withStatus(200)));

        // Act
        Optional<ExchangeRateResponse> result = fixerClient.fetchRates();

        // Assert - should handle timeout gracefully
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesMalformedJson() {
        // Arrange
        stubFor(get(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("invalid json")));

        // Act
        Optional<ExchangeRateResponse> result = fixerClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesEmptyRates() {
        // Arrange
        String responseBody = """
            {
                "base": "EUR",
                "rates": {}
            }
            """;

        stubFor(get(urlPathEqualTo("/latest"))
            .withQueryParam("access_key", equalTo("test-api-key"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = fixerClient.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        assertEquals(0, result.get().getRates().size());
    }

    @Test
    void fetchRatesVerifyRequestUrl() {
        // Arrange
        stubFor(get(urlPathEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"rates\": {}}")));

        // Act
        fixerClient.fetchRates();

        // Assert - verify the correct endpoint was called
        verify(exactly(1), getRequestedFor(urlPathEqualTo("/latest")));
    }
}
