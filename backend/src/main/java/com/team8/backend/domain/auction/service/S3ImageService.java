package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.ImageFile;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
@Primary // 💡 중요: 기존 LocalImageService 대신 이 클래스가 우선적으로 사용되게 합니다.
//@Profile("prod")
@RequiredArgsConstructor
public class S3ImageService implements ImageService {

    private final S3Client s3Client;

    @Value("${cloud.aws.s3.bucket}")
    private String bucket;

    @Override
    public String upload(ImageFile file, String domain) {
        if (file == null || file.inputStream() == null) return null;

        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String fileName = String.format("%s/%s/%s_%s", domain, datePath, UUID.randomUUID(), file.originalFilename());

        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(fileName)
                    .contentType(file.contentType())
                    .build();

            s3Client.putObject(putObjectRequest,
                    RequestBody.fromInputStream(file.inputStream(), file.size()));

            // S3에 저장된 파일의 전체 URL 반환
            return s3Client.utilities().getUrl(builder -> builder.bucket(bucket).key(fileName)).toString();
        } catch (Exception e) {
            log.error("S3 Upload Failed: ", e); // 구체적으로 어떤 AWS 에러인지 출력
            throw new CustomException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public void delete(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) return;

        try {
            java.net.URI uri = java.net.URI.create(imageUrl);
            String host = uri.getHost();
            String path = uri.getPath();

            // URL의 호스트에 우리 버킷명이 포함되어 있는지 확인합니다.
            // 우리 파일이 아니면 삭제 로직을 수행하지 않고 종료합니다.
            if (host == null || !host.contains(bucket)) {
                return;
            }

            String key = (path != null && path.startsWith("/")) ? path.substring(1) : path;

            if (key == null || key.isBlank()) {
                throw new CustomException(ErrorCode.INVALID_IMAGE_URL);
            }

            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);
        } catch (IllegalArgumentException e) {
            throw new CustomException(ErrorCode.INVALID_IMAGE_URL);
        } catch (Exception e) {
            throw new CustomException(ErrorCode.IMAGE_DELETE_FAILED);
        }
    }
}