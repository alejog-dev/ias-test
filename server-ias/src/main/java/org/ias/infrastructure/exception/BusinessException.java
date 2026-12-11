package org.ias.infrastructure.exception;

import java.util.List;
import lombok.Getter;
import org.ias.infrastructure.handler.error.ErrorCode;
import org.ias.infrastructure.handler.error.ErrorDetail;

@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode code;
    private final transient List<ErrorDetail> fields;

    public BusinessException(ErrorCode code) {
        this(code, null);
    }

    public BusinessException(ErrorCode code, List<ErrorDetail> fields) {
        super(code.getDefaultMessage());
        this.code = code;
        this.fields = fields;
    }

    public static BusinessException validation(String field, String message) {
        return new BusinessException(ErrorCode.VALIDACION, List.of(new ErrorDetail(field, message)));
    }
}
