package com.sprint.mopl.global.exception;

import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

// 전역 예외 핸들러: 예외를 공통 에러 응답(ErrorResponse)으로 변환
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String UNIQUE_VIOLATION_SQL_STATE = "23505"; // PostgreSQL 유니크 제약 위반

    // 직접 던진 MoplException (예: USER_NOT_FOUND -> 404)
    @ExceptionHandler(MoplException.class)
    public ResponseEntity<Object> handleMoplException(MoplException e) {
        ErrorType errorType = e.getErrorType();
        logError(errorType, e, e.getDetails().toString());
        return response(errorType, e.getDetails(), null);
    }

    // @Validated 검증 실패 (400)
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException e) {
        Map<String, String> details = new LinkedHashMap<>();
        e.getConstraintViolations()
                .forEach(v -> addDetail(details, v.getPropertyPath().toString(), v.getMessage()));
        return invalidRequest(e, details, null);
    }

    // DB 유니크 제약 위반 (400), 그 외 제약 위반은 500
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleDataIntegrityViolation(
            DataIntegrityViolationException e, WebRequest request) {
        if (!isUniqueViolation(e)) {
            return handleUnexpected(e, request);
        }
        logError(CommonErrorType.DUPLICATE_RESOURCE, e, e.getMostSpecificCause().getMessage());
        return response(CommonErrorType.DUPLICATE_RESOURCE, Map.of(), null);
    }

    // 인증 실패 (401) — 서비스·컨트롤러에서 AuthenticationException이 직접 발생한 경우
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> handleAuthenticationException(AuthenticationException e) {
        logError(CommonErrorType.UNAUTHORIZED, e, e.getMessage());
        return response(CommonErrorType.UNAUTHORIZED, Map.of(), null);
    }

    // 권한 없음 (403), 로그인하지 않은 경우는 401
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException e) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        ErrorType errorType =
                authentication == null || authentication instanceof AnonymousAuthenticationToken
                        ? CommonErrorType.UNAUTHORIZED
                        : CommonErrorType.FORBIDDEN;
        logError(errorType, e, e.getMessage());
        return response(errorType, Map.of(), null);
    }

    // 그 외 예상하지 못한 예외 (500)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception e, WebRequest request) {
        if (isSseOrCommitted(request)) {
            log.debug(
                    "[SSE_DISCONNECTED] 비동기/SSE 응답 중 예외 종료: {} ({})",
                    e.getMessage(),
                    request.getDescription(false));
            return null;
        }
        logError(CommonErrorType.INTERNAL_ERROR, e, e.getMessage());
        return response(CommonErrorType.INTERNAL_ERROR, Map.of(), null);
    }

    // 요청 본문 검증 실패 (400)
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        ex.getBindingResult()
                .getFieldErrors()
                .forEach(error -> addDetail(details, error.getField(), error.getDefaultMessage()));
        ex.getBindingResult()
                .getGlobalErrors()
                .forEach(error ->
                        addDetail(details, error.getObjectName(), error.getDefaultMessage()));
        return invalidRequest(ex, details, headers);
    }

    // 요청 파라미터 검증 실패 (400)
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        ex.getParameterValidationResults()
                .forEach(result -> {
                    if (result instanceof ParameterErrors parameterErrors) {
                        parameterErrors
                                .getFieldErrors()
                                .forEach(error ->
                                        addDetail(
                                                details,
                                                error.getField(),
                                                error.getDefaultMessage()));
                        return;
                    }
                    String name = result.getMethodParameter().getParameterName();
                    result.getResolvableErrors()
                            .forEach(error ->
                                    addDetail(
                                            details,
                                            name != null ? name : "parameter",
                                            error.getDefaultMessage()));
                });
        return invalidRequest(ex, details, headers);
    }

    // 필수 파라미터 누락 (400)
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        return invalidRequest(ex, Map.of(ex.getParameterName(), "필수 값입니다"), headers);
    }

    // 파라미터 타입 불일치 (400)
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        String name = ex.getPropertyName() != null ? ex.getPropertyName() : "parameter";
        return invalidRequest(ex, Map.of(name, "형식이 올바르지 않습니다"), headers);
    }

    // 알림(SSE) 연결이 시간 만료로 끊길 때는 에러 응답·ERROR 로그 없이 조용히 종료
    @Override
    protected ResponseEntity<Object> handleAsyncRequestTimeoutException(
            AsyncRequestTimeoutException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        if (isSseOrCommitted(request)) {
            log.debug("[ASYNC_TIMEOUT] 비동기/SSE 연결 타임아웃 종료: {}", request.getDescription(false));
            return null;
        }
        return super.handleAsyncRequestTimeoutException(ex, headers, status, request);
    }

    // 스프링이 자체 처리하는 에러 (404, 405, 413, 415 등): 응답 형식만 ErrorResponse로 통일
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {
        if (isSseOrCommitted(request)) {
            log.debug(
                    "[SSE_DISCONNECTED] 비동기/SSE 응답 중 스프링 예외 종료: {} ({})",
                    ex.getMessage(),
                    request.getDescription(false));
            return null;
        }
        ErrorType errorType = errorTypeOf(statusCode);
        logError(errorType, ex, ex.getMessage());
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(statusCode);
        if (headers != null) {
            builder.headers(headers);
        }
        return builder.contentType(MediaType.APPLICATION_JSON)
                .body(ErrorResponse.of(errorType, Map.of()));
    }

    // 400 검증 실패 응답 생성
    private ResponseEntity<Object> invalidRequest(
            Exception ex, Map<String, String> details, HttpHeaders headers) {
        logError(CommonErrorType.INVALID_REQUEST, ex, details.toString());
        return response(CommonErrorType.INVALID_REQUEST, details, headers);
    }

    // ErrorResponse를 JSON으로 응답
    private ResponseEntity<Object> response(
            ErrorType errorType, Map<String, String> details, HttpHeaders headers) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(errorType.getStatus());
        if (headers != null) {
            builder.headers(headers);
        }
        return builder.contentType(MediaType.APPLICATION_JSON)
                .body(ErrorResponse.of(errorType, details));
    }

    // 서버 오류는 스택트레이스까지 기록
    private void logError(ErrorType errorType, Exception e, String detail) {
        if (errorType.getLevel() == Level.ERROR) {
            log.error("[{}] {}", errorType.name(), detail, e);
            return;
        }
        log.atLevel(errorType.getLevel()).log("[{}] {}", errorType.name(), detail);
    }

    // 같은 필드의 오류 메시지는 쉼표로 이어서 하나로 합침
    private static void addDetail(Map<String, String> details, String key, String message) {
        details.merge(key, message != null ? message : "잘못된 값입니다", (a, b) -> a + ", " + b);
    }

    // DB 중복 값 오류인지 확인
    private static boolean isUniqueViolation(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql
                    && UNIQUE_VIOLATION_SQL_STATE.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSseOrCommitted(WebRequest request) {
        if (request == null) {
            return false;
        }
        if (request instanceof ServletWebRequest servletRequest) {
            HttpServletResponse servletResponse = servletRequest.getResponse();
            if (servletResponse != null) {
                if (servletResponse.isCommitted()) {
                    return true;
                }
                String contentType = servletResponse.getContentType();
                if (contentType != null
                        && contentType.contains(MediaType.TEXT_EVENT_STREAM_VALUE)) {
                    return true;
                }
            }
        }
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        return accept != null && accept.contains(MediaType.TEXT_EVENT_STREAM_VALUE);
    }

    // 상태코드에 맞는 ErrorType 선택 (404 -> RESOURCE_NOT_FOUND 등)
    private static ErrorType errorTypeOf(HttpStatusCode statusCode) {
        if (statusCode.is5xxServerError()) {
            return CommonErrorType.INTERNAL_ERROR;
        }
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        if (status == null) {
            return CommonErrorType.INVALID_REQUEST;
        }
        return switch (status) {
            case UNAUTHORIZED -> CommonErrorType.UNAUTHORIZED;
            case FORBIDDEN -> CommonErrorType.FORBIDDEN;
            case NOT_FOUND -> CommonErrorType.RESOURCE_NOT_FOUND;
            case METHOD_NOT_ALLOWED -> CommonErrorType.METHOD_NOT_ALLOWED;
            case CONTENT_TOO_LARGE -> CommonErrorType.PAYLOAD_TOO_LARGE;
            case UNSUPPORTED_MEDIA_TYPE -> CommonErrorType.UNSUPPORTED_MEDIA_TYPE;
            default -> CommonErrorType.INVALID_REQUEST;
        };
    }
}
