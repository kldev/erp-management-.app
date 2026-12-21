package erp.shared.adapter.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import erp.shared.application.RefusedException;
import erp.shared.domain.FieldError;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Refusal;
import erp.shared.domain.Result;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.databind.DatabindException;

/** The only place that turns refusals and errors into HTTP responses. */
@RestControllerAdvice
public class Problems extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(Problems.class);

    /** The limit is left out where there is none, instead of a null in every error. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record ErrorBody(String field, String code, Integer limit) {

        static ErrorBody of(FieldError error) {
            return new ErrorBody(error.field(), error.code(), error.limit());
        }
    }

    /** Response for a refusal returned by an operation. */
    public static ResponseEntity<Object> of(Refusal refusal) {
        var status =
                switch (refusal.kind()) {
                    case INVALID_DATA -> HttpStatus.BAD_REQUEST;
                    case NOT_SIGNED_IN -> HttpStatus.UNAUTHORIZED;
                    case FORBIDDEN -> HttpStatus.FORBIDDEN;
                    case NOT_FOUND -> HttpStatus.NOT_FOUND;
                    case CONFLICT -> HttpStatus.CONFLICT;
                };
        var problem = ProblemDetail.forStatus(status);
        problem.setProperty("code", refusal.code());
        if (!refusal.errors().isEmpty()) {
            problem.setProperty("errors", refusal.errors().stream().map(ErrorBody::of).toList());
        }
        return ResponseEntity.of(problem).build();
    }

    /**
     * Response for the result of an operation. The success has a known type, which the API
     * describes.
     */
    @SuppressWarnings("unchecked")
    public static <T, R> ResponseEntity<R> respond(
            Result<T> result, Function<T, ResponseEntity<R>> success) {
        return switch (result) {
            case Result.Ok<T>(var value) -> success.apply(value);
            // Spring writes whatever the body is, so the declared type does not matter here.
            case Result.Refused<T>(var refusal) -> (ResponseEntity<R>) of(refusal);
        };
    }

    @ExceptionHandler
    ResponseEntity<Object> refused(RefusedException e) {
        return of(e.refusal());
    }

    @ExceptionHandler
    ResponseEntity<Object> unexpected(Exception e) {
        if (DatabaseUnavailable.isCauseOf(e)) {
            log.warn("The database could not serve the request in time", e);
            return ResponseEntity.of(ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE))
                    .build();
        }
        log.error("Unexpected error", e);
        return ResponseEntity.of(ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR)).build();
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        var errors =
                e.getFieldErrors().stream()
                        .map(error -> new FieldError(error.getField(), codeOf(error.getCode())))
                        .toList();
        return of(Refusal.invalidData(errors));
    }

    /** Constraints on parameters of the address, e.g. a page number. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        var errors =
                e.getParameterValidationResults().stream()
                        .flatMap(result ->
                                result.getResolvableErrors().stream()
                                        .map(error -> toFieldError(result, error)))
                        .toList();
        return of(Refusal.invalidData(errors));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        return of(
                Refusal.invalidData(
                        List.of(new FieldError(e.getParameterName(), GeneralErrors.REQUIRED))));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        var errors =
                e.getCause() instanceof DatabindException cause && !cause.getPath().isEmpty()
                        ? List.of(new FieldError(pathOf(cause), GeneralErrors.INVALID_FORMAT))
                        : List.<FieldError>of();
        return of(Refusal.invalidData(errors));
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        var name =
                e instanceof MethodArgumentTypeMismatchException argument
                        ? argument.getName()
                        : String.valueOf(e.getPropertyName());
        return of(Refusal.invalidData(List.of(new FieldError(name, GeneralErrors.INVALID_FORMAT))));
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        return of(GeneralErrors.NOT_FOUND);
    }

    private static FieldError toFieldError(
            ParameterValidationResult result, MessageSourceResolvable error) {
        var field =
                error instanceof org.springframework.validation.FieldError bodyField
                        ? bodyField.getField()
                        : result.getMethodParameter().getParameterName();
        // The last code is the name of the constraint, the others add the field and the type.
        var codes = error.getCodes();
        return new FieldError(
                field, codeOf(codes == null || codes.length == 0 ? null : codes[codes.length - 1]));
    }

    private static String codeOf(String constraint) {
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> GeneralErrors.REQUIRED;
            case "Size" -> GeneralErrors.TOO_LONG;
            case "Pattern", "Email", "typeMismatch" -> GeneralErrors.INVALID_FORMAT;
            case null, default -> GeneralErrors.OUT_OF_RANGE;
        };
    }

    private static String pathOf(DatabindException e) {
        var path = new StringBuilder();
        for (var step : e.getPath()) {
            if (step.getPropertyName() == null) {
                path.append('[').append(step.getIndex()).append(']');
            } else {
                path.append(path.isEmpty() ? "" : ".").append(step.getPropertyName());
            }
        }
        return path.toString();
    }
}
