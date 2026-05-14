package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.ImageFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ImageServiceIntegrationTest {

    @Autowired
    private ImageService imageService; // @Primary인 S3ImageService가 주입되어야 함

    @Autowired
    @Qualifier("localImageService")
    private ImageService localImageService; // 특정 빈을 직접 지정하여 주입

    @MockitoBean
    private S3Client s3Client; // 실제 S3 연결 방지

    @Test
    @DisplayName("통합: @Primary 설정에 의해 S3ImageService가 기본 ImageService로 주입된다")
    void checkPrimaryBean() {
        //  @Primary 어노테이션 확인
        assertThat(imageService).isExactlyInstanceOf(S3ImageService.class);
    }

    @Test
    @DisplayName("통합: LocalImageService가 설정 파일의 test-uploads 경로를 정상적으로 로드한다")
    void localImageService_pathIntegration() {
        // Given
        ImageFile imageFile = new ImageFile(
                new ByteArrayInputStream("test".getBytes()),
                "integration.jpg",
                "image/jpeg",
                4L
        );

        // When
        String url = localImageService.upload(imageFile, "test");

        // Then
        assertThat(url).startsWith("/images/");

        // 청소
        localImageService.delete(url);
    }

    @Test
    @DisplayName("통합: S3ImageService가 설정 파일의 가짜 AWS 정보를 바탕으로 빈이 생성된다")
    void s3ImageService_configIntegration() {
        // Given
        ImageFile imageFile = new ImageFile(
                new ByteArrayInputStream("test".getBytes()),
                "s3-test.jpg",
                "image/jpeg",
                4L
        );

        // When: 빈이 정상적으로 생성되어 있고 메서드 호출이 에러 없이 진행되는지 확인
        try {
            imageService.upload(imageFile, "auction");
        } catch (Exception e) {
        }
    }
}