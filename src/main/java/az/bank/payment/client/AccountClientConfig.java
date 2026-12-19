package az.bank.payment.client;

import az.bank.payment.config.RequestIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Logger;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

// Qəsdən @Configuration QOYULMUR ki, yalnız AccountClient-ə aid olsun və digər client-lərə tətbiq olunmasın
public class AccountClientConfig {

    @Bean
    public RequestInterceptor authRelayInterceptor() {
        return template -> {
            String requestId = MDC.get(RequestIdFilter.MDC_KEY);
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
                if (authHeader != null && !authHeader.isBlank()) {
                    template.header(HttpHeaders.AUTHORIZATION, authHeader);
                }
                if (requestId == null || requestId.isBlank()) {
                    requestId = request.getHeader(RequestIdFilter.HEADER);
                }
            }
            if (requestId == null || requestId.isBlank()) {
                requestId = UUID.randomUUID().toString();
            }
            template.header(RequestIdFilter.HEADER, requestId);
        };
    }

    @Bean
    public ErrorDecoder accountErrorDecoder(ObjectMapper objectMapper) {
        return new AccountErrorDecoder(objectMapper);
    }

    // Bonus 4: yalnız AccountClient üçün Feign BASIC logging
    @Bean
    public Logger.Level feignLoggerLevel() {
        return Logger.Level.BASIC;
    }
}
