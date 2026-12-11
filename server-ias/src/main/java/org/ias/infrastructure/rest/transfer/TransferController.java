package org.ias.infrastructure.rest.transfer;

import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.ACCOUNT_NUMBER;
import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.IDEMPOTENCY_KEY;
import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.MAX_PAGE_SIZE;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.regex.Matcher;
import lombok.RequiredArgsConstructor;
import org.ias.application.service.AccountHistoryService;
import org.ias.application.service.TransferService;
import org.ias.infrastructure.exception.BusinessException;
import org.ias.infrastructure.rest.transfer.mapper.TransferMapper;
import org.ias.infrastructure.rest.transfer.request.CreateTransferRequest;
import org.ias.infrastructure.rest.transfer.response.AccountTransfersResponse;
import org.ias.infrastructure.rest.transfer.response.TransferResponse;
import org.ias.infrastructure.session.SessionInterceptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TransferController {

    private static final java.util.regex.Pattern IDEMPOTENCY_KEY_PATTERN = java.util.regex.Pattern.compile(IDEMPOTENCY_KEY);

    private final TransferService transferService;
    private final AccountHistoryService accountHistoryService;
    private final TransferMapper mapper;

    @PostMapping("/transferencias")
    public ResponseEntity<TransferResponse> create(
            @RequestAttribute(SessionInterceptor.USER_ATTRIBUTE) String userId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateTransferRequest request) {
        validateIdempotencyKey(idempotencyKey);
        String description = request.descripcion() == null || request.descripcion().isBlank()
                ? null : request.descripcion().strip();
        var applied = transferService.create(userId, request.cuentaOrigen(), request.cuentaDestino(),
                request.monto(), description, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(applied));
    }

    @GetMapping("/cuentas/{numero}/transferencias")
    public AccountTransfersResponse history(
            @RequestAttribute(SessionInterceptor.USER_ATTRIBUTE) String userId,
            @PathVariable("numero") @Pattern(regexp = ACCOUNT_NUMBER, message = "La cuenta debe tener 10 dígitos") String number,
            @RequestParam(value = "pagina", defaultValue = "1")
            @Min(value = 1, message = "La página debe ser al menos 1")
            @Max(value = 10_000, message = "La página máxima es 10.000") int page,
            @RequestParam(value = "tamano", defaultValue = "20")
            @Min(value = 1, message = "El tamaño debe ser al menos 1")
            @Max(value = MAX_PAGE_SIZE, message = "El tamaño máximo es 50") int size) {
        return mapper.toResponse(accountHistoryService.find(userId, number, page, size), page, size);
    }

    private void validateIdempotencyKey(String key) {
        if (key == null) {
            return;
        }
        Matcher matcher = IDEMPOTENCY_KEY_PATTERN.matcher(key);
        if (!matcher.matches()) {
            throw BusinessException.validation("Idempotency-Key", "Debe tener entre 1 y 64 caracteres: letras, números, _ o -");
        }
    }
}
