package com.team8.backend.global.response

import org.springframework.data.domain.Page

data class PageResponse<T: Any>( // Spring Page 구현체 대신 API에서 약속한 페이징 응답 필드만 노출합니다.
    val content: MutableList<T>,  // 0부터 시작하는 현재 페이지 번호입니다.
    val page: Int,  // 서버가 실제 적용한 페이지 크기입니다.
    val size: Int,
    val numberOfElements: Int,  // 현재 조회 조건에 맞는 전체 데이터 개수입니다.
    val totalElements: Long,  // 전체 데이터 개수와 size로 계산한 전체 페이지 수입니다.
    val totalPages: Int,
    val first: Boolean,
    val last: Boolean,
    val hasNext: Boolean,
    val hasPrevious: Boolean
) {
    companion object {
        fun <T: Any> from(page: Page<T>): PageResponse<T> {
            // Page 구현 세부사항이 API 계약으로 새지 않도록 공통 응답 DTO로 변환합니다.
            return PageResponse<T>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getNumberOfElements(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast(),
                page.hasNext(),
                page.hasPrevious()
            )
        }
    }
}
