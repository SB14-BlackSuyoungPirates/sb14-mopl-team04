package com.sprint.mopl.global.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

// Prometheus 지표를 내부망에서만 수집하도록 외부 접근을 막는 필터
// /actuator/health(ALB 헬스체크)만 외부 허용, 나머지 외부 요청은 404
@Component
public class ActuatorAccessFilter extends OncePerRequestFilter {

    private static final String ACTUATOR_PATH = "/actuator";
    private static final String HEALTH_PATH = "/actuator/health";

    private static final UrlPathHelper PATH_HELPER = new UrlPathHelper();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = StringUtils.cleanPath(PATH_HELPER.getPathWithinApplication(request));
        boolean actuator = path.equals(ACTUATOR_PATH) || path.startsWith(ACTUATOR_PATH + "/");
        boolean health = path.equals(HEALTH_PATH) || path.startsWith(HEALTH_PATH + "/");
        return !actuator || health;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!isInternal(request.getRemoteAddr())) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isInternal(String remoteAddr) {
        try {
            InetAddress address = InetAddress.getByName(remoteAddr);
            return address.isLoopbackAddress()
                    || address.isSiteLocalAddress()
                    || address.isLinkLocalAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
