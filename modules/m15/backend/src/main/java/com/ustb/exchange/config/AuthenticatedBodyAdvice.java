package com.ustb.exchange.config;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Type;
import java.util.Map;

/** Never use a browser-provided student or employee ID as the acting user. */
@ControllerAdvice
public class AuthenticatedBodyAdvice extends RequestBodyAdviceAdapter {
    @Override
    public boolean supports(MethodParameter method, Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType) {
        return method.getParameterType().equals(Map.class);
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter,
            Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        if (!(body instanceof Map<?, ?> raw)) return body;
        var attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servlet)) return body;
        HttpServletRequest request = servlet.getRequest();
        if (!(request.getAttribute("campus.identity") instanceof JsonNode identity)) return body;
        String businessId = identity.path("business_id").asText();
        if (businessId.isBlank()) return body;
        @SuppressWarnings("unchecked") Map<String, Object> values = (Map<String, Object>) raw;
        String role = identity.path("role").asText();
        if ("STUDENT".equals(role)) {
            values.put("studentId", businessId);
            if (values.containsKey("no")) values.put("no", businessId);
        }
        if ("TEACHER".equals(role)) values.put("empId", businessId);
        return body;
    }
}
