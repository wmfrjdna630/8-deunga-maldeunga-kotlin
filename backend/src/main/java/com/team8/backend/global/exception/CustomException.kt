package com.team8.backend.global.exception

class CustomException(
    val errorCode: ErrorCode,
) : RuntimeException(
        errorCode.message,
    )
