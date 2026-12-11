package org.ias.infrastructure.handler.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    VALIDACION(HttpStatus.BAD_REQUEST, "La solicitud contiene datos inválidos"),
    SESION_EXPIRADA(HttpStatus.UNAUTHORIZED, "La sesión expiró; inicie sesión nuevamente"),
    CUENTA_NO_PERMITIDA(HttpStatus.FORBIDDEN, "La cuenta no está permitida para este usuario"),
    MISMA_CUENTA(HttpStatus.UNPROCESSABLE_ENTITY, "La cuenta de origen y la de destino deben ser distintas"),
    CUENTA_ORIGEN_NO_DISPONIBLE(HttpStatus.UNPROCESSABLE_ENTITY, "La cuenta de origen no está disponible para débitos"),
    CUENTA_DESTINO_NO_DISPONIBLE(HttpStatus.UNPROCESSABLE_ENTITY, "La cuenta de destino no está disponible"),
    SALDO_INSUFICIENTE(HttpStatus.UNPROCESSABLE_ENTITY, "El saldo disponible no cubre el monto y el GMF"),
    TOPE_DIARIO_EXCEDIDO(HttpStatus.UNPROCESSABLE_ENTITY, "La transferencia supera el tope diario de la cuenta"),
    ERROR_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servicio");

    private final HttpStatus status;
    private final String defaultMessage;
}
