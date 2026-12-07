package com.saladay.common.web;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Business error rendered as a ProblemDetail with {@code code} and extra properties. */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Map<String, Object> properties = new LinkedHashMap<>();

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultDetail());
    }

    public ApiException(ErrorCode errorCode, String detail) {
        super(detail);
        this.errorCode = errorCode;
    }

    /** Adds a ProblemDetail property, e.g. {@code menuId} or {@code tossCode}. */
    public ApiException with(String name, Object value) {
        properties.put(name, value);
        return this;
    }

    public ErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getProperties() { return Collections.unmodifiableMap(properties); }
}
