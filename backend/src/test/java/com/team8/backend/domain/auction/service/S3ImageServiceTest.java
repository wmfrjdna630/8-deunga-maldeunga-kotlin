package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.ImageFile;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Utilities;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;
import java.net.URL;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3ImageServiceTest {

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Utilities s3Utilities;

    @InjectMocks
    private S3ImageService s3ImageService;

    private final String bucket = "test-bucket";

    @BeforeEach
    void setUp() {
        // @Value 주입
        ReflectionTestUtils.setField(s3ImageService, "bucket", bucket);
    }

    @Nested
    @DisplayName("upload 테스트")
    class UploadTest {
        @Test
        @DisplayName("성공: 파일을 S3에 업로드하고 객체 URL을 반환한다")
        void success() throws Exception {
            // Given
            String originalFileName = "test.jpg";
            byte[] content = "test content".getBytes();
            ImageFile imageFile = new ImageFile(
                    new ByteArrayInputStream(content),
                    originalFileName,
                    "image/jpeg",
                    content.length
            );

            // S3 URL 반환 모킹
            URL mockUrl = new URL("https://s3.amazonaws.com/test-bucket/auction/2026/05/14/uuid_test.jpg");
            when(s3Client.utilities()).thenReturn(s3Utilities);
            when(s3Utilities.getUrl(any(Consumer.class))).thenReturn(mockUrl);

            // When
            String resultUrl = s3ImageService.upload(imageFile, "auction");

            // Then
            assertThat(resultUrl).isEqualTo(mockUrl.toString());
            verify(s3Client, times(1)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        }

        @Test
        @DisplayName("실패: S3 업로드 중 예외 발생 시 INTERNAL_SERVER_ERROR를 던진다")
        void fail_s3Error() {
            // Given
            byte[] content = "test content".getBytes();
            ImageFile imageFile = new ImageFile(new ByteArrayInputStream(content), "test.jpg", "image/jpeg", content.length);

            when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                    .thenThrow(new RuntimeException("S3 Error"));

            // When & Then
            assertThatThrownBy(() -> s3ImageService.upload(imageFile, "auction"))
                    .isInstanceOf(CustomException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    @Nested
    @DisplayName("delete 테스트")
    class DeleteTest {
        @Test
        @DisplayName("성공: 유효한 S3 URL이 주어지면 객체를 삭제한다")
        void success() {
            // Given
            String imageUrl = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/auction/file.jpg";

            // When
            s3ImageService.delete(imageUrl);

            // Then
            verify(s3Client, times(1)).deleteObject(any(DeleteObjectRequest.class));
        }

        @Test
        @DisplayName("성공: 버킷명이 포함되지 않은 URL은 삭제 시도를 하지 않는다")
        void success_ignoreInvalidUrl() {
            // Given
            String externalUrl = "https://other-site.com/image.jpg";

            // When
            s3ImageService.delete(externalUrl);

            // Then
            verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
        }

        @Test
        @DisplayName("실패: 삭제 중 S3 예외 발생 시 IMAGE_DELETE_FAILED를 던진다")
        void fail_s3DeleteError() {
            // Given
            String imageUrl = "https://test-bucket.s3.amazonaws.com/auction/file.jpg";
            when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                    .thenThrow(new RuntimeException("Delete Error"));

            // When & Then
            assertThatThrownBy(() -> s3ImageService.delete(imageUrl))
                    .isInstanceOf(CustomException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ErrorCode.IMAGE_DELETE_FAILED);
        }
    }
}