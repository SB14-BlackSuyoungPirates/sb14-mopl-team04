package com.sprint.mopl.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mopl.global.exception.errortype.CommonErrorType;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("업로드 파일 크기 초과(413) 시 PAYLOAD_TOO_LARGE ErrorResponse를 반환한다")
    void handleMaxUploadSizeExceededReturnsPayloadTooLarge() throws Exception {
        ServletWebRequest webRequest =
                new ServletWebRequest(new MockHttpServletRequest(), new MockHttpServletResponse());

        ResponseEntity<Object> response =
                handler.handleException(
                        new MaxUploadSizeExceededException(10 * 1024 * 1024L), webRequest);

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(response.getBody())
                .isInstanceOfSatisfying(
                        ErrorResponse.class,
                        body -> {
                            assertThat(body.exceptionName())
                                    .isEqualTo(CommonErrorType.PAYLOAD_TOO_LARGE.name());
                            assertThat(body.message())
                                    .isEqualTo(CommonErrorType.PAYLOAD_TOO_LARGE.getMessage());
                        });
    }

    @Test
    @DisplayName("SSE(text/event-stream) 요청의 비동기 타임아웃은 JSON 응답을 쓰지 않고 null을 반환한다")
    void handleAsyncRequestTimeoutOnSseReturnsNull() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/sse");
        request.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE);
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        ServletWebRequest webRequest = new ServletWebRequest(request, servletResponse);

        ResponseEntity<Object> response =
                handler.handleException(new AsyncRequestTimeoutException(), webRequest);

        assertThat(response).isNull();
    }

    @Test
    @DisplayName("이미 커밋된 응답의 비동기 타임아웃도 null을 반환한다")
    void handleAsyncRequestTimeoutWhenCommittedReturnsNull() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/sse");
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        servletResponse.setCommitted(true);
        ServletWebRequest webRequest = new ServletWebRequest(request, servletResponse);

        ResponseEntity<Object> response =
                handler.handleException(new AsyncRequestTimeoutException(), webRequest);

        assertThat(response).isNull();
    }

    @Test
    @DisplayName("일반 요청의 비동기 타임아웃은 기존 503 INTERNAL_ERROR ErrorResponse를 반환한다")
    void handleAsyncRequestTimeoutOnNormalRequestReturns503() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/contents");
        request.addHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        ServletWebRequest webRequest =
                new ServletWebRequest(request, new MockHttpServletResponse());

        ResponseEntity<Object> response =
                handler.handleException(new AsyncRequestTimeoutException(), webRequest);

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody())
                .isInstanceOfSatisfying(
                        ErrorResponse.class,
                        body ->
                                assertThat(body.exceptionName())
                                        .isEqualTo(CommonErrorType.INTERNAL_ERROR.name()));
    }

    @Test
    @DisplayName("AuthenticationException 발생 시 401 UNAUTHORIZED ErrorResponse를 반환한다")
    void handleAuthenticationExceptionReturnsUnauthorized() {
        ResponseEntity<Object> response =
                handler.handleAuthenticationException(new BadCredentialsException("비밀번호 불일치"));

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody())
                .isInstanceOfSatisfying(
                        ErrorResponse.class,
                        body -> {
                            assertThat(body.exceptionName())
                                    .isEqualTo(CommonErrorType.UNAUTHORIZED.name());
                            assertThat(body.message())
                                    .isEqualTo(CommonErrorType.UNAUTHORIZED.getMessage());
                        });
    }

    @Test
    @DisplayName("SSE 요청에서 예상치 못한 IOException이 발생하면 null을 반환한다")
    void handleUnexpectedOnSseReturnsNull() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/sse");
        request.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE);
        ServletWebRequest webRequest =
                new ServletWebRequest(request, new MockHttpServletResponse());

        ResponseEntity<Object> response =
                handler.handleUnexpected(new IOException("Broken pipe"), webRequest);

        assertThat(response).isNull();
    }

    @Test
    @DisplayName("이미 커밋된 응답에서 예상치 못한 예외가 발생하면 null을 반환한다")
    void handleUnexpectedWhenCommittedReturnsNull() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/sse");
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        servletResponse.setCommitted(true);
        ServletWebRequest webRequest = new ServletWebRequest(request, servletResponse);

        ResponseEntity<Object> response =
                handler.handleUnexpected(new IOException("Connection reset"), webRequest);

        assertThat(response).isNull();
    }

    @Test
    @DisplayName("일반 요청에서 예상치 못한 예외가 발생하면 500 INTERNAL_ERROR ErrorResponse를 반환한다")
    void handleUnexpectedOnNormalRequestReturns500() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/contents");
        request.addHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        ServletWebRequest webRequest =
                new ServletWebRequest(request, new MockHttpServletResponse());

        ResponseEntity<Object> response =
                handler.handleUnexpected(new RuntimeException("boom"), webRequest);

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody())
                .isInstanceOfSatisfying(
                        ErrorResponse.class,
                        body ->
                                assertThat(body.exceptionName())
                                        .isEqualTo(CommonErrorType.INTERNAL_ERROR.name()));
    }

    @Test
    @DisplayName("SSE 요청이나 커밋된 응답의 스프링 내부 예외(handleExceptionInternal)는 null을 반환한다")
    void handleExceptionInternalOnSseOrCommittedReturnsNull() {
        MockHttpServletRequest sseRequest = new MockHttpServletRequest("GET", "/api/sse");
        sseRequest.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE);
        ResponseEntity<Object> sseResponse =
                handler.handleExceptionInternal(
                        new IOException("Broken pipe"),
                        null,
                        new HttpHeaders(),
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        new ServletWebRequest(sseRequest, new MockHttpServletResponse()));
        assertThat(sseResponse).isNull();

        MockHttpServletResponse committedServletResponse = new MockHttpServletResponse();
        committedServletResponse.setCommitted(true);
        ResponseEntity<Object> committedResponse =
                handler.handleExceptionInternal(
                        new IOException("Connection reset"),
                        null,
                        new HttpHeaders(),
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        new ServletWebRequest(
                                new MockHttpServletRequest("GET", "/api/sse"),
                                committedServletResponse));
        assertThat(committedResponse).isNull();
    }
}
