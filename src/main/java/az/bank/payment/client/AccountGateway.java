package az.bank.payment.client;

import az.bank.payment.dto.AccountDto;
import az.bank.payment.dto.DebitRequest;
import az.bank.payment.exception.AccountNotFoundException;
import az.bank.payment.exception.AccountServiceUnavailableException;
import az.bank.payment.exception.BadRequestException;
import az.bank.payment.exception.ForbiddenException;
import az.bank.payment.exception.UnauthorizedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountGateway {

    private final AccountClient accountClient;

    // Bonus 3: Resilience4j Circuit Breaker + fallback
    @CircuitBreaker(name = "accountService", fallbackMethod = "getAccountFallback")
    public AccountDto getByAccountNumber(String accountNumber) {
        return accountClient.getByAccountNumber(accountNumber);
    }

    @CircuitBreaker(name = "accountService", fallbackMethod = "debitFallback")
    public AccountDto debit(String accountNumber, DebitRequest request) {
        return accountClient.debit(accountNumber, request);
    }

    private AccountDto getAccountFallback(String accountNumber, Throwable ex) throws Throwable {
        rethrowIfClientError(ex);
        log.warn("Fallback triggered for getByAccountNumber({}): {}", accountNumber, ex.getMessage());
        throw new AccountServiceUnavailableException("Hesab servisi müvəqqəti əlçatan deyil", ex);
    }

    private AccountDto debitFallback(String accountNumber, DebitRequest request, Throwable ex) throws Throwable {
        rethrowIfClientError(ex);
        log.warn("Fallback triggered for debit({}): {}", accountNumber, ex.getMessage());
        throw new AccountServiceUnavailableException("Hesab servisi müvəqqəti əlçatan deyil", ex);
    }

    private void rethrowIfClientError(Throwable ex) throws Throwable {
        if (ex instanceof AccountNotFoundException
                || ex instanceof UnauthorizedException
                || ex instanceof ForbiddenException
                || ex instanceof BadRequestException) {
            throw ex;
        }
    }
}
