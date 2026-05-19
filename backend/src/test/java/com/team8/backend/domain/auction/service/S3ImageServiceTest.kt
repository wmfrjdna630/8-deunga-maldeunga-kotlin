package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.URL
import java.util.function.Consumer
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Utilities
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetUrlRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest

@ExtendWith(MockitoExtension::class)
internal class S3ImageServiceTest {
    @Mock
    private lateinit var s3Client: S3Client

    @Mock
    private lateinit var s3Utilities: S3Utilities

    private lateinit var s3ImageService: S3ImageService

    private val bucket = "test-bucket"

    @BeforeEach
    fun setUp() {
        s3ImageService = S3ImageService(s3Client, bucket)
    }

    @Nested
    @DisplayName("upload 테스트")
    inner class UploadTest {
        @Test
        @DisplayName("성공: 파일을 S3에 업로드하고 객체 URL을 반환한다")
        fun success() {
            // Given
            val originalFileName = "test.jpg"
            val content = "test content".toByteArray()
            val imageFile =
                ImageFile(
                    ByteArrayInputStream(content),
                    originalFileName,
                    "image/jpeg",
                    content.size.toLong(),
                )

            val mockUrl: URL =
                URI
                    .create(
                        "https://s3.amazonaws.com/test-bucket/auction/2026/05/14/uuid_test.jpg",
                    ).toURL()
            whenever(s3Client.utilities()).thenReturn(s3Utilities)
            whenever(s3Utilities.getUrl(any<Consumer<GetUrlRequest.Builder>>())).thenReturn(mockUrl)

            // When
            val resultUrl = s3ImageService.upload(imageFile, "auction")

            // Then
            assertThat(resultUrl).isEqualTo(mockUrl.toString())
            verify(s3Client, times(1)).putObject(any<PutObjectRequest>(), any<RequestBody>())
        }

        @Test
        @DisplayName("실패: S3 업로드 중 예외 발생 시 INTERNAL_SERVER_ERROR를 던진다")
        fun fail_s3Error() {
            // Given
            val content = "test content".toByteArray()
            val imageFile =
                ImageFile(
                    ByteArrayInputStream(content),
                    "test.jpg",
                    "image/jpeg",
                    content.size.toLong(),
                )

            whenever(s3Client.putObject(any<PutObjectRequest>(), any<RequestBody>()))
                .thenThrow(RuntimeException("S3 Error"))

            // When & Then
            val exception =
                assertThrows<CustomException> {
                    s3ImageService.upload(imageFile, "auction")
                }
            assertThat(exception.errorCode).isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR)
        }
    }

    @Nested
    @DisplayName("delete 테스트")
    inner class DeleteTest {
        @Test
        @DisplayName("성공: 유효한 S3 URL이 주어지면 객체를 삭제한다")
        fun success() {
            // Given
            val imageUrl = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/auction/file.jpg"

            // When
            s3ImageService.delete(imageUrl)

            // Then
            verify(s3Client, times(1)).deleteObject(any<DeleteObjectRequest>())
        }

        @Test
        @DisplayName("성공: 버킷명이 포함되지 않은 URL은 삭제 시도를 하지 않는다")
        fun success_ignoreInvalidUrl() {
            // Given
            val externalUrl = "https://other-site.com/image.jpg"

            // When
            s3ImageService.delete(externalUrl)

            // Then
            verify(s3Client, never()).deleteObject(any<DeleteObjectRequest>())
        }

        @Test
        @DisplayName("실패: 삭제 중 S3 예외 발생 시 IMAGE_DELETE_FAILED를 던진다")
        fun fail_s3DeleteError() {
            // Given
            val imageUrl = "https://test-bucket.s3.amazonaws.com/auction/file.jpg"
            whenever(s3Client.deleteObject(any<DeleteObjectRequest>())).thenThrow(RuntimeException("Delete Error"))

            // When & Then
            val exception =
                assertThrows<CustomException> {
                    s3ImageService.delete(imageUrl)
                }
            assertThat(exception.errorCode).isEqualTo(ErrorCode.IMAGE_DELETE_FAILED)
        }
    }
}
