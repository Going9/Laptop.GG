package going9.laptopgg.web;

import going9.laptopgg.catalog.ApplicationException;
import going9.laptopgg.catalog.ApplicationInvalidStateException;
import going9.laptopgg.catalog.AuthenticationFailedException;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.ResourceNotFoundException;
import org.springframework.http.HttpStatus;

public record WebErrorDescriptor(
        HttpStatus status,
        String code,
        String title,
        String message
) {
    public static WebErrorDescriptor badRequest() {
        return new WebErrorDescriptor(
                HttpStatus.BAD_REQUEST,
                "bad_request",
                "요청 내용을 확인해 주세요",
                "입력값을 다시 확인한 뒤 시도해 주세요.");
    }

    public static WebErrorDescriptor from(ApplicationException exception) {
        if (exception instanceof ResourceNotFoundException) {
            return new WebErrorDescriptor(
                    HttpStatus.NOT_FOUND,
                    "not_found",
                    "요청한 정보를 찾을 수 없어요",
                    "대상이 삭제되었거나 주소가 바뀌었을 수 있어요.");
        }
        if (exception instanceof InvalidCommandException) {
            return badRequest();
        }
        if (exception instanceof AuthenticationFailedException) {
            return new WebErrorDescriptor(
                    HttpStatus.FORBIDDEN,
                    "forbidden",
                    "요청을 처리할 수 없어요",
                    "비밀번호 또는 요청 권한을 확인해 주세요.");
        }
        if (exception instanceof ApplicationInvalidStateException) {
            return new WebErrorDescriptor(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "internal_error",
                    "일시적인 문제가 생겼어요",
                    "잠시 뒤 다시 시도해 주세요.");
        }
        throw new IllegalArgumentException("Unsupported application exception: " + exception.getClass().getName());
    }
}
