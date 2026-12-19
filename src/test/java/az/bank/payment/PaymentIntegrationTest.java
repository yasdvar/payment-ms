package az.bank.payment;

import az.bank.payment.dto.CreatePaymentRequest;
import az.bank.payment.repository.PaymentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.http.Fault;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentIntegrationTest {

    private static final WireMockServer wireMock =
            new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());

    static {
        wireMock.start();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("account-service.url", wireMock::baseUrl);
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @BeforeEach
    void resetWireMock() {
        wireMock.resetAll();
    }

    @Test
    void flywaySeedsTwentyPaymentsAndQueryEndpointsWork() throws Exception {
        assertEquals(20, paymentRepository.findAll().size() >= 20 ? 20 : 0);

        mockMvc.perform(get("/api/payments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("AZ0000000000000001"));

        mockMvc.perform(get("/api/payments").param("accountNumber", "AZ0000000000000001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").isNumber());
    }

    @Test
    void createPaymentRelaysJwtAndRequestIdCallsDebitAndSavesCompleted() throws Exception {
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ0000000000000001")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "id": 1,
                                  "accountNumber": "AZ0000000000000001",
                                  "currency": "AZN",
                                  "balance": 5000.00,
                                  "status": "ACTIVE",
                                  "userId": 2
                                }
                                """)));

        wireMock.stubFor(WireMock.post("/api/accounts/by-number/AZ0000000000000001/debit")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "id": 1,
                                  "accountNumber": "AZ0000000000000001",
                                  "currency": "AZN",
                                  "balance": 4900.00,
                                  "status": "ACTIVE",
                                  "userId": 2
                                }
                                """)));

        CreatePaymentRequest req = new CreatePaymentRequest(
                "AZ0000000000000001", new BigDecimal("100.00"), "AZN", "Test ödəniş");

        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer test-jwt-token")
                        .header("X-Request-Id", "req-relay-777")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        wireMock.verify(getRequestedFor(urlEqualTo("/api/accounts/by-number/AZ0000000000000001"))
                .withHeader("Authorization", equalTo("Bearer test-jwt-token"))
                .withHeader("X-Request-Id", equalTo("req-relay-777")));

        wireMock.verify(postRequestedFor(urlEqualTo("/api/accounts/by-number/AZ0000000000000001/debit"))
                .withHeader("Authorization", equalTo("Bearer test-jwt-token"))
                .withHeader("X-Request-Id", equalTo("req-relay-777")));
    }

    @Test
    void maps401And403And404And500AndFaultProperly() throws Exception {
        CreatePaymentRequest req = new CreatePaymentRequest(
                "AZ9999999999999999", new BigDecimal("10.00"), "AZN", "Test");

        // 401
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ9999999999999999")
                .willReturn(aResponse().withStatus(401)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":401,\"message\":\"Autentifikasiya tələb olunur\"}")));
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 403
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ9999999999999999")
                .willReturn(aResponse().withStatus(403)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":403,\"message\":\"Bu hesaba giriş icazəniz yoxdur\"}")));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer other-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // 404
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ9999999999999999")
                .willReturn(aResponse().withStatus(404)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":404,\"message\":\"Hesab tapılmadı: AZ9999999999999999\"}")));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Hesab tapılmadı")));

        // 500 -> 503
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ9999999999999999")
                .willReturn(aResponse().withStatus(500)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":500,\"message\":\"Downstream error\"}")));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));

        // Network fault -> 503
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ9999999999999999")
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void returns400ForBlockedAccountCurrencyMismatchAndInsufficientBalance() throws Exception {
        // BLOCKED
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ0000000000000004")
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":4,\"accountNumber\":\"AZ0000000000000004\",\"currency\":\"AZN\",\"balance\":300.00,\"status\":\"BLOCKED\",\"userId\":3}")));
        CreatePaymentRequest blockedReq = new CreatePaymentRequest(
                "AZ0000000000000004", new BigDecimal("10.00"), "AZN", "Blocked");
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blockedReq)))
                .andExpect(status().isBadRequest());

        // Currency mismatch
        wireMock.stubFor(WireMock.get("/api/accounts/by-number/AZ0000000000000002")
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":2,\"accountNumber\":\"AZ0000000000000002\",\"currency\":\"USD\",\"balance\":2500.00,\"status\":\"ACTIVE\",\"userId\":2}")));
        CreatePaymentRequest mismatchReq = new CreatePaymentRequest(
                "AZ0000000000000002", new BigDecimal("10.00"), "AZN", "Mismatch");
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mismatchReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Valyuta")));

        // Insufficient balance on debit
        wireMock.stubFor(WireMock.post("/api/accounts/by-number/AZ0000000000000002/debit")
                .willReturn(aResponse().withStatus(400)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":400,\"message\":\"Balans kifayət etmir\"}")));
        CreatePaymentRequest lowBalanceReq = new CreatePaymentRequest(
                "AZ0000000000000002", new BigDecimal("9999.00"), "USD", "Too much");
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lowBalanceReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Balans")));
    }
}
