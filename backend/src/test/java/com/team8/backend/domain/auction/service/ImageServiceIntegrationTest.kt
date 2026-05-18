package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.ImageFile
import java.io.ByteArrayInputStream
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import software.amazon.awssdk.services.s3.S3Client

@SpringBootTest
@ActiveProfiles("test")
internal class ImageServiceIntegrationTest {
    @Autowired
    private lateinit var imageService: ImageService

    @Autowired
    @Qualifier("localImageService")
    private lateinit var localImageService: ImageService

    @MockitoBean
    private lateinit var s3Client: S3Client

    @Test
    @DisplayName("통합: @Primary 설정에 의해 S3ImageService가 기본 ImageService로 주입된다")
    fun checkPrimaryBean() {
        assertThat(imageService).isExactlyInstanceOf(S3ImageService::class.java)
    }

    @Test
    @DisplayName("통합: LocalImageService가 설정 파일의 test-uploads 경로를 정상적으로 로드한다")
    fun localImageService_pathIntegration() {
        val imageFile =
            ImageFile(
                ByteArrayInputStream("test".toByteArray()),
                "integration.jpg",
                "image/jpeg",
                4L,
            )

        val url = localImageService.upload(imageFile, "test")

        assertThat(url).startsWith("/images/")

        localImageService.delete(url)
    }

    @Test
    @DisplayName("통합: S3ImageService가 설정 파일의 가짜 AWS 정보를 바탕으로 빈이 생성된다")
    fun s3ImageService_configIntegration() {
        val imageFile =
            ImageFile(
                ByteArrayInputStream("test".toByteArray()),
                "s3-test.jpg",
                "image/jpeg",
                4L,
            )

        try {
            imageService.upload(imageFile, "auction")
        } catch (e: Exception) {
            // Configuration verification context
        }
    }
}
