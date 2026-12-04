package com.cazka.deviceregistry.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private final boolean success;
    private final String code;
    private final String message;
    private final T data;
    private final PageMeta meta;
    private final Instant timestamp;

    public static <T> ApiResponse<T> ok(String code, String message, T data, Instant timestamp) {
        return new ApiResponse<>(true, code, message, data, null, timestamp);
    }

    public static <T> ApiResponse<T> okPaged(
            String code, String message, T data, PageMeta meta, Instant timestamp) {
        return new ApiResponse<>(true, code, message, data, meta, timestamp);
    }
}
