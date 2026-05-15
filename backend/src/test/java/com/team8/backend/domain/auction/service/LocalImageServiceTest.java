package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.ImageFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalImageServiceTest {

    private LocalImageService localImageService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        localImageService = new LocalImageService("test-uploads");
        // @Value("${file.upload-dir}") 값을 임시 디렉토리 경로로 강제 주입
        ReflectionTestUtils.setField(localImageService, "uploadDir", tempDir.toString());
    }

    @Nested
    @DisplayName("upload 테스트")
    class UploadTest {
        @Test
        @DisplayName("성공: 파일을 임시 디렉토리에 저장하고 올바른 URL 경로를 반환한다")
        void success() {
            // Given
            String originalFileName = "test.jpg";
            byte[] content = "test image content".getBytes();
            ImageFile imageFile = new ImageFile(
                    new ByteArrayInputStream(content),
                    originalFileName,
                    "image/jpeg",
                    content.length
            );

            // When
            String resultUrl = localImageService.upload(imageFile, "auction");

            // Then
            assertThat(resultUrl).startsWith("/images/");
            assertThat(resultUrl).contains(originalFileName);

            // 실제 파일이 물리적으로 생성되었는지 확인
            String fileName = resultUrl.replace("/images/", "");
            assertThat(Files.exists(tempDir.resolve(fileName))).isTrue();
        }

        @Test
        @DisplayName("성공: 입력 파일이 null이면 NullPointerException이 발생한다")
        void success_fileNull() {
            // When & Then
            assertThatThrownBy(() -> localImageService.upload(null, "auction"))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("delete 테스트")
    class DeleteTest {
        @Test
        @DisplayName("성공: 유효한 이미지 URL이 주어지면 파일을 물리적으로 삭제한다")
        void success() throws IOException {
            // Given: 테스트용 파일 미리 생성
            String fileName = "to_be_deleted.jpg";
            Path filePath = tempDir.resolve(fileName);
            Files.write(filePath, "content".getBytes());
            String imageUrl = "/images/" + fileName;

            // When
            localImageService.delete(imageUrl);

            // Then
            assertThat(Files.exists(filePath)).isFalse();
        }

        @Test
        @DisplayName("성공: /images/로 시작하지 않는 URL은 무시하고 종료한다")
        void success_ignoreInvalidUrl() {
            // When
            localImageService.delete("http://external-s3.com/image.jpg");

            // Then: 예외 없이 정상 종료되어야 함
        }

        @Test
        @DisplayName("실패: 파일 삭제 중 오류 발생 시 IMAGE_DELETE_FAILED 예외를 던진다")
        void fail_deleteError() {
            // Given: 존재하지 않는 파일의 URL이지만 형식은 맞음
            String imageUrl = "/images/none.jpg";
        }
    }
}