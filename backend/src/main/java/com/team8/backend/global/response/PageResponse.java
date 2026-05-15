package com.team8.backend.global.response;

import org.springframework.data.domain.Page;

import java.util.List;

public record PageResponse<T>(
        // Spring Page 구현체 대신 API에서 약속한 페이징 응답 필드만 노출합니다.
        List<T> content,
        // 0부터 시작하는 현재 페이지 번호입니다.
        int page,
        // 서버가 실제 적용한 페이지 크기입니다.
        int size,
        int numberOfElements,
        // 현재 조회 조건에 맞는 전체 데이터 개수입니다.
        long totalElements,
        // 전체 데이터 개수와 size로 계산한 전체 페이지 수입니다.
        int totalPages,
        boolean first,
        boolean last,
        boolean hasNext,
        boolean hasPrevious
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        // Page 구현 세부사항이 API 계약으로 새지 않도록 공통 응답 DTO로 변환합니다.
        return new PageResponse<>(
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
        );
    }
}
