package com.team8.backend.global.response

import com.team8.backend.global.exception.ErrorCode

data class ApiResponse<T>(
    val code: String,
    val message: String,
    val result: T?
) {
    companion object {
        fun <T> success(result: T): ApiResponse<T> {
            return ApiResponse("200-1", "요청 성공", result)
        }

        fun success(): ApiResponse<Unit> {
            return ApiResponse("200-1", "요청 성공", Unit)
        }

        @JvmStatic
        fun error(errorCode: ErrorCode): ApiResponse<Void> {
            return ApiResponse(
                errorCode.code,
                errorCode.message,
                null
            )
        }
    }
}