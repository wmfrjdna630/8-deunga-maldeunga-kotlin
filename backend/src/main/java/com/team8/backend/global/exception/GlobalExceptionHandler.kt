package com.team8.backend.global.exception

import com.team8.backend.global.response.ApiResponse
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingRequestCookieException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice
class GlobalExceptionHandler {
    companion object {
        private val log = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationException(
        e: MethodArgumentNotValidException,
    ): ResponseEntity<ApiResponse<Map<String, String?>>> {
        val errors = e.bindingResult.fieldErrors.associate { it.field to it.defaultMessage }

        val errorCode =
            when {
                e.bindingResult.hasFieldErrors("bidUnitMultipleOf100") -> ErrorCode.BID_UNIT_NOT_MULTIPLE
                else -> ErrorCode.VALIDATION_ERROR
            }

        log.warn("[Validation Error] 글로벌 예외 처리기 포획 -> 코드: {}, 상세: {}", errorCode.name, errors)

        return ResponseEntity
            .status(errorCode.httpStatus)
            .body(ApiResponse(errorCode.code, errorCode.message, errors))
    }

    @ExceptionHandler(MissingRequestCookieException::class)
    fun handleMissingCookieException(e: MissingRequestCookieException): ResponseEntity<ApiResponse<Void>> {
        val errorCode = ErrorCode.INVALID_REQUEST
        return ResponseEntity.status(errorCode.httpStatus).body(ApiResponse.error(errorCode))
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleMethodArgumentTypeMismatchException(
        e: MethodArgumentTypeMismatchException,
    ): ResponseEntity<ApiResponse<Void>> {
        val errorCode = ErrorCode.INVALID_REQUEST
        return ResponseEntity.status(errorCode.httpStatus).body(ApiResponse.error(errorCode))
    }

    @ExceptionHandler(CustomException::class)
    fun handleCustomException(e: CustomException): ResponseEntity<ApiResponse<Void>> {
        val errorCode = e.errorCode

        return ResponseEntity
            .status(errorCode.httpStatus)
            .body(ApiResponse.error(errorCode))
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDeniedException(e: AccessDeniedException): ResponseEntity<ApiResponse<Void>> {
        val errorCode = ErrorCode.ACCESS_DENIED
        return ResponseEntity.status(errorCode.httpStatus).body(ApiResponse.error(errorCode))
    }

    @ExceptionHandler(Exception::class)
    fun handleException(e: Exception): ResponseEntity<ApiResponse<Void>> {
        log.error("Unhandled Exception: ", e) // 에러 로그 찾기 위해 추가함.
        val errorCode = ErrorCode.INTERNAL_SERVER_ERROR
        return ResponseEntity.status(errorCode.httpStatus).body(ApiResponse.error(errorCode))
    }
}
