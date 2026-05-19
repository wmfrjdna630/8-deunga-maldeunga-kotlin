package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.net.URI
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Service
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest

// @Profile("prod")
@Service
@Primary
class S3ImageService(
    private val s3Client: S3Client,
    @Value("\${cloud.aws.s3.bucket}") private val bucket: String,
) : ImageService {
    companion object {
        // 롬복 @Slf4j 대신 코틀린 표준 SLF4J 로거 선언
        private val log = LoggerFactory.getLogger(S3ImageService::class.java)
    }

    override fun upload(
        file: ImageFile,
        domain: String,
    ): String {
        val datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
        // String.format 대신 코틀린 문자열 템플릿 사용
        val fileName = "$domain/$datePath/${UUID.randomUUID()}_${file.originalFilename}"

        try {
            val putObjectRequest =
                PutObjectRequest
                    .builder()
                    .bucket(bucket)
                    .key(fileName)
                    .contentType(file.contentType)
                    .build()

            s3Client.putObject(
                putObjectRequest,
                RequestBody.fromInputStream(file.inputStream, file.size),
            )

            // 자바 Consumer 인터페이스를 코틀린 람다식으로 간결하게 변경
            return s3Client
                .utilities()
                .getUrl { builder -> builder.bucket(bucket).key(fileName) }
                .toString()
        } catch (e: Exception) {
            log.error("S3 Upload Failed: ", e)
            throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
        }
    }

    override fun delete(imageUrl: String) {
        if (imageUrl.isBlank()) return

        try {
            val uri = URI.create(imageUrl)
            val host = uri.host
            val path = uri.path

            if (host == null || !host.contains(bucket)) {
                return
            }

            // 자바식 삼항 연산자 구조를 코틀린 확장함수 removePrefix로 깔끔하게 정리
            val key = path?.removePrefix("/")

            if (key.isNullOrBlank()) {
                throw CustomException(ErrorCode.INVALID_IMAGE_URL)
            }

            val deleteObjectRequest =
                DeleteObjectRequest
                    .builder()
                    .bucket(bucket)
                    .key(key)
                    .build()

            s3Client.deleteObject(deleteObjectRequest)
        } catch (e: IllegalArgumentException) {
            throw CustomException(ErrorCode.INVALID_IMAGE_URL)
        } catch (e: Exception) {
            throw CustomException(ErrorCode.IMAGE_DELETE_FAILED)
        }
    }
}
