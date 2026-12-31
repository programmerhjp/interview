package com.followup.common;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import lombok.Getter;

@Getter
public class ApiResponse<T> {

    private final String code;
    private final String message;
    private final T data;
    private final String requestId;
    private final OffsetDateTime timestamp;

    public ApiResponse(String code, String message, T data, String requestId, OffsetDateTime timestamp) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.requestId = requestId;
        this.timestamp = timestamp;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(
                "OK",
                "success",
                data,
                RequestIds.current(),
                OffsetDateTime.now(ZoneOffset.UTC)
        );
    }

    public static <T> ApiResponse<T> error(String code, String message) {
        return new ApiResponse<>(
                code,
                message,
                null,
                RequestIds.current(),
                OffsetDateTime.now(ZoneOffset.UTC)
        );
    }
}
