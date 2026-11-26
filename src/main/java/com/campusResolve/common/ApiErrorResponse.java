package com.campusResolve.common;

import java.util.List;

public record ApiErrorResponse(boolean success, ErrorBody error) {

    public record ErrorBody(String code, String message, List<String> details) {
    }

    public static ApiErrorResponse of(String code, String message) {
        return new ApiErrorResponse(false, new ErrorBody(code, message, List.of()));
    }

    public static ApiErrorResponse of(String code, String message, List<String> details) {
        return new ApiErrorResponse(false, new ErrorBody(code, message, details));
    }
}