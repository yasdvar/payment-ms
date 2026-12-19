package az.bank.payment.service;

import az.bank.payment.client.AccountGateway;
import az.bank.payment.dto.AccountDto;
import az.bank.payment.dto.CreatePaymentRequest;
import az.bank.payment.dto.DebitRequest;
import az.bank.payment.dto.PaymentResponse;
import az.bank.payment.entity.Payment;
import az.bank.payment.entity.PaymentStatus;
import az.bank.payment.exception.BadRequestException;
import az.bank.payment.exception.PaymentNotFoundException;
import az.bank.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final AccountGateway accountGateway;

    @Transactional
    public PaymentResponse create(CreatePaymentRequest request) {
        String accountNumber = request.accountNumber().trim();
        String currency = request.currency().trim().toUpperCase();

        // 1. Feign ilə account-ms-dən hesabı oxu (token və X-Request-Id interceptor ilə ötürülür)
        AccountDto account = accountGateway.getByAccountNumber(accountNumber);

        // 2. Hesab ACTIVE olmalıdır
        if (!"ACTIVE".equalsIgnoreCase(account.status())) {
            throw new BadRequestException("Hesab aktiv deyil: " + account.status());
        }

        // 3. Valyutalar uyğun olmalıdır
        if (!currency.equalsIgnoreCase(account.currency())) {
            throw new BadRequestException(
                    "Valyuta uyğunsuzluğu: hesab=" + account.currency() + ", sorğu=" + currency);
        }

        // 4. Bonus 2: account-ms debit endpoint-i ilə balansı azalt
        accountGateway.debit(accountNumber, new DebitRequest(request.amount()));

        // 5. Ödənişi COMPLETED statusu ilə bazaya yaz
        Payment payment = new Payment();
        payment.setAccountId(account.id());
        payment.setAccountNumber(account.accountNumber());
        payment.setAmount(request.amount());
        payment.setCurrency(currency);
        payment.setDescription(request.description());
        payment.setStatus(PaymentStatus.COMPLETED);
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    public PaymentResponse getById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Ödəniş tapılmadı: " + id));
        return PaymentResponse.from(payment);
    }

    public List<PaymentResponse> getAll(String accountNumber) {
        List<Payment> payments = (accountNumber == null || accountNumber.isBlank())
                ? paymentRepository.findAll()
                : paymentRepository.findAllByAccountNumber(accountNumber.trim());
        return payments.stream().map(PaymentResponse::from).toList();
    }
}
