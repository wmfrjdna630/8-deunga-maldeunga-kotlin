package com.team8.backend.global.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.io.File

@Configuration
class WebConfig(
    @Value("\${file.upload-dir}") private val uploadDir: String,
) : WebMvcConfigurer {
    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        // 프로젝트 루트 폴더 기준 uploads 폴더의 절대 경로를 가져옵니다.
        // 자바의 if-else 분기 프로퍼티 재할당을 코틀린의 .let 스코프 함수로 깔끔하게 처리했습니다.
        val path =
            File(uploadDir).absolutePath.let {
                if (it.endsWith(File.separator)) it else "$it${File.separator}"
            }

        registry
            .addResourceHandler("/images/**")
            .addResourceLocations("file:$path")
    }
}
