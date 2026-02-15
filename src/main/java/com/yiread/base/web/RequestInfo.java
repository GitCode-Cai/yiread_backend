package com.yiread.base.web;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;


public record RequestInfo(
        String userId,
        String path
) {
    private static final String CTX_NAME_REQUEST_INFO = "requestInfo";

    public static String getUserIdOrThrow() {
        String userId = RequestInfo.getUserIdOrNull();
        if (userId != null) {
            return userId;
        } else {
            throw new YiReadException(ErrCodes.USER_NOT_LOGIN);
        }
    }

    public static String getUserIdOrNull() {
        return RequestInfo.get().userId;
    }

    public static String getPath() {
        return RequestInfo.get().path;
    }

    public static RequestInfo get() {
        RequestInfo requestInfo = (RequestInfo) RequestContextHolder
                .currentRequestAttributes()
                .getAttribute(CTX_NAME_REQUEST_INFO, RequestAttributes.SCOPE_REQUEST);
        if (requestInfo != null) {
            return requestInfo;
        } else {
            requestInfo = init();
            RequestContextHolder.currentRequestAttributes().setAttribute(CTX_NAME_REQUEST_INFO, requestInfo, RequestAttributes.SCOPE_REQUEST);
            return requestInfo;
        }
    }

    private static RequestInfo init() {
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();

        String path = request.getRequestURI();

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        LoginState loginState = LoginState.parseLoginToken(authHeader);
        if (loginState != null) {
            return new RequestInfo(loginState.userId(), path);
        } else {
            return new RequestInfo(null, path);
        }
    }
}
