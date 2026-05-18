package com.team8.backend.global.response

import org.springframework.data.domain.Page

// Spring Page 구현체 대신 API에서 약속한 페이징 응답 필드만 노출합니다.
data class PageResponse<T : Any>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val numberOfElements: Int,
    val totalElements: Long,
    val totalPages: Int,
    val first: Boolean,
    val last: Boolean,
    val hasNext: Boolean,
    val hasPrevious: Boolean,
) {
    companion object {
        fun <T : Any> from(page: Page<T>): PageResponse<T> {
            // Page 구현 세부사항이 API 계약으로 새지 않도록 공통 응답 DTO로 변환합니다.
            return PageResponse(
                page.content,
                page.number,
                page.size,
                page.numberOfElements,
                page.totalElements,
                page.totalPages,
                page.isFirst,
                page.isLast,
                page.hasNext(),
                page.hasPrevious(),
            )
        }
    }
}
