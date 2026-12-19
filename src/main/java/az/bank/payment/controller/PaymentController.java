package az.bank.payment.controller;

import az.bank.payment.dto.CreatePaymentRequest;
import az.bank.payment.dto.PaymentResponse;
import az.bank.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Payments", description = "Ödəniş əməliyyatları")
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "Yeni ödəniş yarat (account-ms ilə Feign əlaqəsi)")
    @PostMapping
    public ResponseEntity<PaymentResponse> create(@RequestBody @Valid CreatePaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.create(request));
    }

    @Operation(summary = "ID-yə görə ödəniş")
    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getById(id));
    }

    @Operation(summary = "Bütün ödənişlər və ya hesab nömrəsinə görə filter")
    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getAll(
            @RequestParam(required = false) String accountNumber) {
        return ResponseEntity.ok(paymentService.getAll(accountNumber));
    }
}
