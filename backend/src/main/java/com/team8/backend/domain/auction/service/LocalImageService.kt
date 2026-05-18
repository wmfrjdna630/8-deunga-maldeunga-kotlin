package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

// @Profile("dev")
@Service
class LocalImageService(
    @Value("\${file.upload-dir:uploads}") private val uploadDir: String,
) : ImageService {
    override fun upload(
        file: ImageFile,
        domain: String,
    ): String {
        try {
            // 문자열 결합을 템플릿 리터럴로 변경
            val fileName = "${UUID.randomUUID()}_${file.originalFilename}"
            val uploadPath = Path.of(uploadDir).toAbsolutePath().normalize()

            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath)
            }

            // DTO의 inputStream을 사용해 파일 복사
            Files.copy(file.inputStream, uploadPath.resolve(fileName), StandardCopyOption.REPLACE_EXISTING)

            return "/images/$fileName"
        } catch (e: IOException) {
            throw CustomException(ErrorCode.IMAGE_UPLOAD_FAILED)
        }
    }

    override fun delete(imageUrl: String) {
        if (!imageUrl.startsWith("/images/")) return

        try {
            // replace 대신 코틀린 확장함수인 removePrefix 사용
            val fileName = imageUrl.removePrefix("/images/")
            val filePath =
                Path
                    .of(uploadDir)
                    .resolve(fileName)
                    .toAbsolutePath()
                    .normalize()

            Files.deleteIfExists(filePath)
        } catch (e: IOException) {
            throw CustomException(ErrorCode.IMAGE_DELETE_FAILED)
        }
    }
}
