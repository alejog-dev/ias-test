package org.ias.infrastructure.rest.transfer.request;

import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.ACCOUNT_NUMBER;
import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.DESCRIPTION;
import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.MAX_AMOUNT;
import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.MAX_DESCRIPTION_LENGTH;
import static org.ias.infrastructure.rest.shared.validation.ValidationPatterns.MIN_AMOUNT;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTransferRequest(
        @NotBlank(message = "La cuenta de origen es obligatoria")
        @Pattern(regexp = ACCOUNT_NUMBER, message = "La cuenta de origen debe tener 10 dígitos")
        String cuentaOrigen,

        @NotBlank(message = "La cuenta de destino es obligatoria")
        @Pattern(regexp = ACCOUNT_NUMBER, message = "La cuenta de destino debe tener 10 dígitos")
        String cuentaDestino,

        @NotNull(message = "El monto es obligatorio")
        @Min(value = MIN_AMOUNT, message = "El monto mínimo es 1.000")
        @Max(value = MAX_AMOUNT, message = "El monto máximo es 3.000.000")
        Long monto,

        @Size(max = MAX_DESCRIPTION_LENGTH, message = "La descripción admite hasta 40 caracteres")
        @Pattern(regexp = DESCRIPTION, message = "La descripción solo admite letras, números, espacios y . , -")
        String descripcion) {
}
