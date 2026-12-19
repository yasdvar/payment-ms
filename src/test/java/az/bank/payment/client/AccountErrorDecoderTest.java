package az.bank.payment.client;

import az.bank.payment.exception.AccountNotFoundException;
import az.bank.payment.exception.AccountServiceUnavailableException;
import az.bank.payment.exception.BadRequestException;
import az.bank.payment.exception.ForbiddenException;
import az.bank.payment.exception.UnauthorizedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class AccountErrorDecoderTest {

    private final AccountErrorDecoder decoder = new AccountErrorDecoder(new ObjectMapper());

    private Response response(int status, String body) {
        Request request = Request.create(
                Request.HttpMethod.GET,
                "http://localhost:8081/api/accounts/by-number/AZ1",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response.Builder builder = Response.builder()
                .status(status)
                .request(request)
                .headers(Map.of());
        if (body != null) {
            builder.body(body, StandardCharsets.UTF_8);
        }
        return builder.build();
    }

    @Test
    void decodes400ToBadRequestWithJsonMessage() {
        Exception ex = decoder.decode("AccountClient#debit", response(400, "{\"message\":\"Balans kifayət etmir\"}"));
        assertInstanceOf(BadRequestException.class, ex);
        assertEquals("Balans kifayət etmir", ex.getMessage());
    }

    @Test
    void decodes401ToUnauthorized() {
        Exception ex = decoder.decode("AccountClient#get", response(401, "{\"message\":\"Token yoxdur\"}"));
        assertInstanceOf(UnauthorizedException.class, ex);
        assertEquals("Token yoxdur", ex.getMessage());
    }

    @Test
    void decodes403ToForbidden() {
        Exception ex = decoder.decode("AccountClient#get", response(403, null));
        assertInstanceOf(ForbiddenException.class, ex);
        assertEquals("Bu əməliyyat üçün icazəniz yoxdur", ex.getMessage());
    }

    @Test
    void decodes404ToAccountNotFoundWithMessage() {
        Exception ex = decoder.decode("AccountClient#get", response(404, "{\"message\":\"Hesab tapılmadı: AZ999\"}"));
        assertInstanceOf(AccountNotFoundException.class, ex);
        assertEquals("Hesab tapılmadı: AZ999", ex.getMessage());
    }

    @Test
    void decodes5xxToAccountServiceUnavailable() {
        Exception ex500 = decoder.decode("AccountClient#get", response(500, "{\"message\":\"Server error\"}"));
        assertInstanceOf(AccountServiceUnavailableException.class, ex500);
        assertEquals("Server error", ex500.getMessage());

        Exception ex503 = decoder.decode("AccountClient#get", response(503, ""));
        assertInstanceOf(AccountServiceUnavailableException.class, ex503);
    }
}
