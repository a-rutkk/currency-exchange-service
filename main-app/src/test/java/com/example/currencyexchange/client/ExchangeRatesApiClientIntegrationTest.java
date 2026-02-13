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
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for ExchangeRatesApiClient using WireMock.
 */
class ExchangeRatesApiClientIntegrationTest {

    private WireMockServer wireMockServer;
    private ExchangeRatesApiClient exchangeRatesApiClient;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
        wireMockServer.start();
        WireMock.configureFor("localhost", wireMockServer.port());

        String baseUrl = "http://localhost:" + wireMockServer.port() + "/latest";
        RestTemplate restTemplate = new RestTemplate();
        exchangeRatesApiClient = new ExchangeRatesApiClient(restTemplate, baseUrl);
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
                "base": "USD",
                "rates": {
                    "EUR": 0.92,
                    "GBP": 0.79,
                    "CHF": 0.88,
                    "CAD": 1.35
                }
            }
            """;

        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = exchangeRatesApiClient.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        ExchangeRateResponse response = result.get();
        assertEquals("exchangeratesapi.io", response.getSource());
        assertNotNull(response.getRates());
        assertEquals(4, response.getRates().size());
        assertEquals(new BigDecimal("0.92"), response.getRates().get("EUR"));
        assertEquals(new BigDecimal("0.79"), response.getRates().get("GBP"));
        assertEquals(new BigDecimal("0.88"), response.getRates().get("CHF"));
        assertEquals(new BigDecimal("1.35"), response.getRates().get("CAD"));

        verify(getRequestedFor(urlEqualTo("/latest")));
    }

    @Test
    void fetchRatesNotFound() {
        // Arrange
        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(404)
                .withBody("Not Found")));

        // Act
        Optional<ExchangeRateResponse> result = exchangeRatesApiClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
        verify(getRequestedFor(urlEqualTo("/latest")));
    }

    @Test
    void fetchRatesUnauthorized() {
        // Arrange
        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(401)
                .withBody("Unauthorized")));

        // Act
        Optional<ExchangeRateResponse> result = exchangeRatesApiClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesInvalidJsonResponse() {
        // Arrange
        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("not valid json")));

        // Act
        Optional<ExchangeRateResponse> result = exchangeRatesApiClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesNullRates() {
        // Arrange
        String responseBody = """
            {
                "base": "USD",
                "rates": null
            }
            """;

        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = exchangeRatesApiClient.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesVerifyHeaders() {
        // Arrange
        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withHeader("X-RateLimit-Remaining", "100")
                .withBody("{\"rates\": {}}")));

        // Act
        exchangeRatesApiClient.fetchRates();

        // Assert
        verify(getRequestedFor(urlEqualTo("/latest"))
            .withHeader("Accept", matching(".*")));
    }

    @Test
    void fetchRatesMultipleRequests() {
        // Arrange
        stubFor(get(urlEqualTo("/latest"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"rates\": {\"EUR\": 0.92}}")));

        // Act
        exchangeRatesApiClient.fetchRates();
        exchangeRatesApiClient.fetchRates();
        exchangeRatesApiClient.fetchRates();

        // Assert
        verify(exactly(3), getRequestedFor(urlEqualTo("/latest")));
    }
}
