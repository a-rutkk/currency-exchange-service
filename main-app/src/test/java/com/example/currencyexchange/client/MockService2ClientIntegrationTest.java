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
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for MockService2Client using WireMock.
 */
class MockService2ClientIntegrationTest {

    private WireMockServer wireMockServer;
    private MockService2Client mockService2Client;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
        wireMockServer.start();
        WireMock.configureFor("localhost", wireMockServer.port());

        String baseUrl = "http://localhost:" + wireMockServer.port() + "/exchange-rates";
        RestTemplate restTemplate = new RestTemplate();
        mockService2Client = new MockService2Client(restTemplate, baseUrl);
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
                "USD": 1.0,
                "EUR": 0.93,
                "GBP": 0.77,
                "JPY": 150.25,
                "AUD": 1.52
            }
            """;

        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        ExchangeRateResponse response = result.get();
        assertEquals("mock-service-2", response.getSource());
        assertNotNull(response.getRates());
        assertEquals(5, response.getRates().size());
        assertEquals(new BigDecimal("1.0"), response.getRates().get("USD"));
        assertEquals(new BigDecimal("0.93"), response.getRates().get("EUR"));
        assertEquals(new BigDecimal("0.77"), response.getRates().get("GBP"));
        assertEquals(new BigDecimal("150.25"), response.getRates().get("JPY"));
        assertEquals(new BigDecimal("1.52"), response.getRates().get("AUD"));

        verify(getRequestedFor(urlEqualTo("/exchange-rates")));
    }

    @Test
    void fetchRatesServiceUnavailable() {
        // Arrange
        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(503)
                .withBody("Service Temporarily Unavailable")));

        // Act
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();

        // Assert
        assertFalse(result.isPresent());
        verify(getRequestedFor(urlEqualTo("/exchange-rates")));
    }

    @Test
    void fetchRatesEmptyRatesMap() {
        // Arrange
        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{}")));

        // Act
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        assertEquals(0, result.get().getRates().size());
    }

    @Test
    void fetchRatesPartialData() {
        // Arrange
        String responseBody = """
            {
                "EUR": 0.92
            }
            """;

        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        assertEquals(1, result.get().getRates().size());
        assertTrue(result.get().getRates().containsKey("EUR"));
    }

    @Test
    void fetchRatesBadGateway() {
        // Arrange
        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(502)
                .withBody("Bad Gateway")));

        // Act
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesConnectionResetByPeer() {
        // Arrange
        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withFault(com.github.tomakehurst.wiremock.http.Fault.CONNECTION_RESET_BY_PEER)));

        // Act
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesDelayedResponse() {
        // Arrange
        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"EUR\": 0.92, \"USD\": 1.0}")
                .withFixedDelay(1500)));

        // Act
        long startTime = System.currentTimeMillis();
        Optional<ExchangeRateResponse> result = mockService2Client.fetchRates();
        long duration = System.currentTimeMillis() - startTime;

        // Assert
        assertTrue(result.isPresent());
        assertTrue(duration >= 1500, "Response should be delayed by at least 1.5 seconds");
    }

    @Test
    void fetchRatesVerifyRequestCount() {
        // Arrange
        stubFor(get(urlEqualTo("/exchange-rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{}")));

        // Act
        mockService2Client.fetchRates();
        mockService2Client.fetchRates();

        // Assert
        verify(exactly(2), getRequestedFor(urlEqualTo("/exchange-rates")));
    }
}
