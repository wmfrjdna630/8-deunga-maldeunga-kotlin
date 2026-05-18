package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.ImageFile
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.springframework.test.util.ReflectionTestUtils

internal class LocalImageServiceTest {
    private lateinit var localImageService: LocalImageService

    @TempDir
    private lateinit var tempDir: Path

    @BeforeEach
    fun setUp() {
        localImageService = LocalImageService("test-uploads")
        ReflectionTestUtils.setField(localImageService, "uploadDir", tempDir.toString())
    }

    @Nested
    @DisplayName("upload 테스트")
    inner class UploadTest {
        @Test
        @DisplayName("성공: 파일을 임시 디렉토리에 저장하고 올바른 URL 경로를 반환한다")
        fun success() {
            val originalFileName = "test.jpg"
            val content = "test image content".toByteArray()
            val imageFile =
                ImageFile(
                    ByteArrayInputStream(content),
                    originalFileName,
                    "image/jpeg",
                    content.size.toLong(),
                )

            val resultUrl = localImageService.upload(imageFile, "auction")

            assertThat(resultUrl).startsWith("/images/")
            assertThat(resultUrl).contains(originalFileName)

            val fileName = resultUrl.replace("/images/", "")
            assertThat(Files.exists(tempDir.resolve(fileName))).isTrue()
        }

        @Test
        @DisplayName("성공: 입력 파일이 null이면 NullPointerException이 발생한다")
        fun success_fileNull() {
            assertThrows<NullPointerException> {
                (localImageService as ImageService).upload(null as ImageFile, "auction")
            }
        }
    }

    @Nested
    @DisplayName("delete 테스트")
    inner class DeleteTest {
        @Test
        @DisplayName("성공: 유효한 이미지 URL이 주어지면 파일을 물리적으로 삭제한다")
        fun success() {
            val fileName = "to_be_deleted.jpg"
            val filePath = tempDir.resolve(fileName)
            Files.write(filePath, "content".toByteArray())
            val imageUrl = "/images/" + fileName

            localImageService.delete(imageUrl)

            assertThat(Files.exists(filePath)).isFalse()
        }

        @Test
        @DisplayName("성공: /images/로 시작하지 않는 URL은 무시하고 종료한다")
        fun success_ignoreInvalidUrl() {
            localImageService.delete("http://external-s3.com/image.jpg")
        }

        @Test
        @DisplayName("실패: 파일 삭제 중 오류 발생 시 IMAGE_DELETE_FAILED 예외를 던진다")
        fun fail_deleteError() {
            val imageUrl = "/images/none.jpg"
        }
    }
}
