package com.team8.backend.domain.auction.service

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

//
// import com.team8.backend.domain.auction.dto.ImageFile
// import org.junit.jupiter.api.DisplayName
// import org.junit.jupiter.api.Test
// import org.springframework.beans.factory.annotation.Autowired
// import org.springframework.beans.factory.annotation.Qualifier
// import org.springframework.boot.test.context.SpringBootTest
// import org.springframework.test.context.ActiveProfiles
// import org.springframework.util.StopWatch
// import java.io.ByteArrayInputStream
//
@SpringBootTest
@ActiveProfiles("test")
internal class ImageStorageBenchmarkTest {
//
//    @Autowired
//    @Qualifier("localImageService")
//    private lateinit var localService: ImageService
//
//    @Autowired
//    @Qualifier("s3ImageService")
//    private lateinit var s3Service: ImageService
//
//    @Test
//    @DisplayName("성능 비교: Local vs S3 업로드 속도 및 리소스 측정")
//    fun comparePerformance() {
//        val largeContent = ByteArray(5 * 1024 * 1024)
//
//        val localMockFile = ImageFile(
//            ByteArrayInputStream(largeContent),
//            "benchmark-local.jpg",
//            "image/jpeg",
//            largeContent.size.toLong()
//        )
//
//        val s3MockFile = ImageFile(
//            ByteArrayInputStream(largeContent),
//            "benchmark-s3.jpg",
//            "image/jpeg",
//            largeContent.size.toLong()
//        )
//
//        val stopWatch = StopWatch("Image Storage Benchmark")
//
//        stopWatch.start("Local Storage Upload")
//        val localUrl = localService.upload(localMockFile, "benchmark")
//        stopWatch.stop()
//
//        stopWatch.start("AWS S3 Upload")
//        val s3Url = s3Service.upload(s3MockFile, "benchmark")
//        stopWatch.stop()
//
//        println(stopWatch.prettyPrint())
//
//        localService.delete(localUrl)
//        s3Service.delete(s3Url)
//    }
}
