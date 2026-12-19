package az.bank.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountDto(
        Long id,
        String accountNumber,
        String currency,
        BigDecimal balance,
        String status,
        Long userId,
        LocalDateTime createdAt
) {
}
