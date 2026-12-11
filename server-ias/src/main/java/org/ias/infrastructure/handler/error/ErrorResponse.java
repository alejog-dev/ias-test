package org.ias.infrastructure.handler.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

public record ErrorResponse(String codigo, String mensaje, @JsonInclude(JsonInclude.Include.NON_NULL) List<ErrorDetail> campos) {

    public static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code.name(), code.getDefaultMessage(), null);
    }
}
