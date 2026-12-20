package com.sprint.mopl.global.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

// 요청별 requestId(8자)를 MDC에 설정하고 응답 헤더로 반환 - 로그 추적용

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class MdcLoggingFilter extends OncePerRequestFilter {

    private static final String ACTUATOR_PATH = "/actuator";
    private static final int REQUEST_ID_LENGTH = 8;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String requestId = UUID.randomUUID().toString().substring(0, REQUEST_ID_LENGTH);
            MDC.put(MdcKey.REQUEST_ID, requestId);
            response.setHeader(MdcKey.REQUEST_ID_HEADER, requestId);

            String requestUri = request.getRequestURI();
            if (!requestUri.startsWith(ACTUATOR_PATH)) {
                log.info("{} {} ({})", request.getMethod(), requestUri, request.getRemoteAddr());
            }
            filterChain.doFilter(request, response);
        } finally {
            MDC.clear();
        }
    }
}
