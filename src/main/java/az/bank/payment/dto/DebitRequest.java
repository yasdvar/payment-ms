package az.bank.payment.dto;

import java.math.BigDecimal;

public record DebitRequest(BigDecimal amount) {
}
