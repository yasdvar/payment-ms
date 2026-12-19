package az.bank.payment.client;

import az.bank.payment.exception.AccountNotFoundException;
import az.bank.payment.exception.AccountServiceUnavailableException;
import az.bank.payment.exception.BadRequestException;
import az.bank.payment.exception.ForbiddenException;
import az.bank.payment.exception.UnauthorizedException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Slf4j
public class AccountErrorDecoder implements ErrorDecoder {

    private final ObjectMapper objectMapper;
    private final ErrorDecoder defaultDecoder = new Default();

    public AccountErrorDecoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Exception decode(String methodKey, Response response) {
        int status = response.status();
        String message = extractMessage(response);

        if (status == 400) {
            return new BadRequestException(message != null ? message : "Yanlış sorğu");
        }
        if (status == 401) {
            return new UnauthorizedException(message != null ? message : "Autentifikasiya tələb olunur");
        }
        if (status == 403) {
            return new ForbiddenException(message != null ? message : "Bu əməliyyat üçün icazəniz yoxdur");
        }
        if (status == 404) {
            return new AccountNotFoundException(message != null ? message : "Hesab tapılmadı");
        }
        if (status >= 500 && status <= 599) {
            return new AccountServiceUnavailableException(
                    message != null ? message : "Hesab servisi müvəqqəti əlçatan deyil");
        }
        return defaultDecoder.decode(methodKey, response);
    }

    private String extractMessage(Response response) {
        if (response.body() == null) {
            return null;
        }
        try (InputStream is = response.body().asInputStream()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            if (raw.isBlank()) {
                return null;
            }
            JsonNode node = objectMapper.readTree(raw);
            if (node != null && node.hasNonNull("message")) {
                return node.get("message").asText();
            }
        } catch (IOException ex) {
            log.debug("Failed to parse account-ms error response body: {}", ex.getMessage());
        }
        return null;
    }
}
