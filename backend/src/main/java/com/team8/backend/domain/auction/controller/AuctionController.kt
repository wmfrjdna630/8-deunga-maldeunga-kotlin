package com.team8.backend.domain.auction.controller

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.facade.AuctionFacade
import com.team8.backend.domain.auction.service.AuctionService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.response.ApiResponse
import com.team8.backend.global.response.PageResponse
import com.team8.backend.global.security.CustomUserDetails
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.io.IOException

@RestController
@RequestMapping("/api/auctions")
class AuctionController(
    private val auctionService: AuctionService,
    private val auctionFacade: AuctionFacade,
) {
    /**
     * 경매 목록 조회 (비인증 허용)
     */
    @GetMapping
    fun getAuctions(
        @PageableDefault(size = 10, sort = ["startedAt"], direction = Sort.Direction.DESC) pageable: Pageable,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(required = false) minPrice: Long?,
        @RequestParam(required = false) maxPrice: Long?,
        @RequestParam(required = false) statuses: List<AuctionStatus>?,
    ): ResponseEntity<ApiResponse<Page<AuctionResponse>>> =
        ResponseEntity.ok(
            ApiResponse.success(auctionService.getAuctions(pageable, keyword, minPrice, maxPrice, statuses)),
        )

    /**
     * 경매 상세 조회 (비인증 허용)
     */
    @GetMapping("/{auctionId}")
    fun getAuction(
        @PathVariable auctionId: Long,
    ): ResponseEntity<ApiResponse<AuctionResponse>> = ResponseEntity.ok(ApiResponse.success(auctionService.getAuction(auctionId)))

    /**
     * 내 경매 목록 조회 (판매자 전용)
     */
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/me")
    fun getMyAuctions(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int,
    ): ResponseEntity<ApiResponse<PageResponse<AuctionResponse>>> {
        val myAuctions = auctionService.getMyAuctions(userDetails.userId, page, size)
        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(myAuctions)))
    }

    /**
     * 내 경매 상세 조회 (판매자 전용)
     */
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/me/{auctionId}")
    fun getMyAuction(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @PathVariable auctionId: Long,
    ): ResponseEntity<ApiResponse<AuctionResponse>> =
        ResponseEntity.ok(ApiResponse.success(auctionService.getMyAuction(userDetails.userId, auctionId)))

    /**
     * 경매 상품 등록
     */
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun createAuction(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @RequestPart("request") @Valid request: AuctionCreateRequest,
        bindingResult: BindingResult,
        @RequestPart(value = "image") image: MultipartFile,
    ): ResponseEntity<ApiResponse<*>> {
        if (bindingResult.hasErrors()) {
            return handleValidationErrors(bindingResult)
        }

        val imageFile =
            toImageFile(image)
                ?: throw CustomException(ErrorCode.IMAGE_REQUIRED)
        val response = auctionFacade.createAuction(userDetails.userId, request, imageFile)

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response))
    }

    /**
     * 경매 철회 (Soft Delete)
     */
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @DeleteMapping("/{auctionId}")
    fun deleteAuction(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @PathVariable auctionId: Long,
    ): ResponseEntity<ApiResponse<*>> {
        auctionFacade.deleteAuction(userDetails.userId, auctionId)
        return ResponseEntity.ok(ApiResponse.success("경매가 성공적으로 삭제되었습니다."))
    }

    /**
     * 경매 정보 수정
     */
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PatchMapping(value = ["/{auctionId}"], consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun updateAuction(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @PathVariable auctionId: Long,
        @RequestPart(value = "request", required = false) @Valid request: AuctionUpdateRequest?,
        bindingResult: BindingResult,
        @RequestPart(value = "image", required = false) image: MultipartFile?,
    ): ResponseEntity<ApiResponse<*>> {
        if (bindingResult.hasErrors()) {
            return handleValidationErrors(bindingResult)
        }

        val imageFile = toImageFile(image)
        auctionFacade.updateAuction(userDetails.userId, auctionId, request, imageFile)

        return ResponseEntity.ok(ApiResponse.success(null))
    }

    /**
     * 에러 처리 중복 제거를 위한 헬퍼 메서드
     */
    private fun handleValidationErrors(bindingResult: BindingResult): ResponseEntity<ApiResponse<*>> {
        val errors = bindingResult.fieldErrors.associate { it.field to it.defaultMessage }

        val code =
            if (bindingResult.hasFieldErrors("bidUnitMultipleOf100")) {
                ErrorCode.BID_UNIT_NOT_MULTIPLE
            } else {
                ErrorCode.VALIDATION_ERROR
            }

        return ResponseEntity
            .status(code.httpStatus)
            .body(ApiResponse(code.code, code.message, errors))
    }

    /**
     * MultipartFile을 ImageFile DTO로 변환하는 헬퍼 메서드
     */
    private fun toImageFile(file: MultipartFile?): ImageFile? {
        if (file == null || file.isEmpty) return null
        return try {
            ImageFile(
                inputStream = file.inputStream,
                originalFilename = file.originalFilename,
                contentType = file.contentType,
                size = file.size,
            )
        } catch (e: IOException) {
            throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
        }
    }
}
