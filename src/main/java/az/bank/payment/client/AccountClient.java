package az.bank.payment.client;

import az.bank.payment.dto.AccountDto;
import az.bank.payment.dto.DebitRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "account-ms",
        url = "${account-service.url}",
        configuration = AccountClientConfig.class
)
public interface AccountClient {

    @GetMapping("/api/accounts/by-number/{accountNumber}")
    AccountDto getByAccountNumber(@PathVariable("accountNumber") String accountNumber);

    // Bonus 2: balansın azalması üçün account-ms debit endpoint-i
    @PostMapping("/api/accounts/by-number/{accountNumber}/debit")
    AccountDto debit(@PathVariable("accountNumber") String accountNumber,
                     @RequestBody DebitRequest request);
}
