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
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests for MockService1Client using WireMock.
 */
class MockService1ClientIntegrationTest {

    private WireMockServer wireMockServer;
    private MockService1Client mockService1Client;

    @BeforeEach
    void setUp() {
        wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
        wireMockServer.start();
        WireMock.configureFor("localhost", wireMockServer.port());

        String baseUrl = "http://localhost:" + wireMockServer.port() + "/rates";
        RestTemplate restTemplate = new RestTemplate();
        mockService1Client = new MockService1Client(restTemplate, baseUrl);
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
                "EUR": 0.92,
                "GBP": 0.78,
                "JPY": 149.50
            }
            """;

        stubFor(get(urlEqualTo("/rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(responseBody)));

        // Act
        Optional<ExchangeRateResponse> result = mockService1Client.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        ExchangeRateResponse response = result.get();
        assertEquals("mock-service-1", response.getSource());
        assertNotNull(response.getRates());
        assertEquals(4, response.getRates().size());
        assertEquals(new BigDecimal("1.0"), response.getRates().get("USD"));
        assertEquals(new BigDecimal("0.92"), response.getRates().get("EUR"));
        assertEquals(new BigDecimal("0.78"), response.getRates().get("GBP"));
        assertEquals(new BigDecimal("149.50"), response.getRates().get("JPY"));

        verify(getRequestedFor(urlEqualTo("/rates")));
    }

    @Test
    void fetchRatesServerError() {
        // Arrange
        stubFor(get(urlEqualTo("/rates"))
            .willReturn(aResponse()
                .withStatus(503)
                .withBody("Service Unavailable")));

        // Act
        Optional<ExchangeRateResponse> result = mockService1Client.fetchRates();

        // Assert
        assertFalse(result.isPresent());
        verify(getRequestedFor(urlEqualTo("/rates")));
    }

    @Test
    void fetchRatesEmptyResponse() {
        // Arrange
        stubFor(get(urlEqualTo("/rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{}")));

        // Act
        Optional<ExchangeRateResponse> result = mockService1Client.fetchRates();

        // Assert
        assertTrue(result.isPresent());
        assertEquals(0, result.get().getRates().size());
    }

    @Test
    void fetchRatesNetworkError() {
        // Arrange
        stubFor(get(urlEqualTo("/rates"))
            .willReturn(aResponse()
                .withFault(com.github.tomakehurst.wiremock.http.Fault.CONNECTION_RESET_BY_PEER)));

        // Act
        Optional<ExchangeRateResponse> result = mockService1Client.fetchRates();

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void fetchRatesVerifyRequestMethod() {
        // Arrange
        stubFor(get(urlEqualTo("/rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{}")));

        // Act
        mockService1Client.fetchRates();

        // Assert - verify GET method was used
        verify(exactly(1), getRequestedFor(urlEqualTo("/rates")));
        verify(exactly(0), postRequestedFor(urlEqualTo("/rates")));
    }

    @Test
    void fetchRatesSlowResponse() {
        // Arrange
        stubFor(get(urlEqualTo("/rates"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"EUR\": 0.92}")
                .withFixedDelay(2000)));

        // Act
        long startTime = System.currentTimeMillis();
        Optional<ExchangeRateResponse> result = mockService1Client.fetchRates();
        long duration = System.currentTimeMillis() - startTime;

        // Assert
        assertTrue(result.isPresent());
        assertTrue(duration >= 2000, "Request should take at least 2 seconds");
    }
}
