package com.followup.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class RequestIds {

    private RequestIds() {
    }

    public static String current() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return "req_missing";
        }
        HttpServletRequest request = attributes.getRequest();
        Object requestId = request.getAttribute(RequestIdFilter.REQUEST_ID_ATTR);
        return requestId == null ? "req_missing" : requestId.toString();
    }
}
