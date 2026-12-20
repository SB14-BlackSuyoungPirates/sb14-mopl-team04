package com.sprint.mopl.global.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// React SPA 화면 주소에서 새로고침·직접 진입 시 404 흰 화면을 막기 위해 index.html로 포워딩
// - 백엔드 전용 1차 세그먼트(api, ws, oauth2, login, actuator, swagger-ui, v3, error)는 제외해
//   원래 Spring MVC·Security 응답(404/405·OAuth2·WebSocket·Actuator·Swagger)을 그대로 유지
// - 확장자(.)가 포함된 경로는 정적 리소스(JS·CSS·SVG·HTML) 핸들러로 넘김
@Hidden
@Controller
public class SpaForwardController {

    private static final String SPA_FIRST_SEGMENT =
            "{first:(?!api$|ws$|oauth2$|login$|actuator$|swagger-ui$|v3$|error$)[^\\.]+}";

    @GetMapping({
        "/" + SPA_FIRST_SEGMENT,
        "/" + SPA_FIRST_SEGMENT + "/{second:[^\\.]+}",
        "/" + SPA_FIRST_SEGMENT + "/{second:[^\\.]+}/{third:[^\\.]+}"
    })
    public String forward() {
        return "forward:/index.html";
    }
}
