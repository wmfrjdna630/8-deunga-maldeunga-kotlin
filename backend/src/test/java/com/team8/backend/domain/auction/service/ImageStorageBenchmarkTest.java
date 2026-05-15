//package com.team8.backend.domain.auction.service;
//
//import com.team8.backend.domain.auction.dto.ImageFile;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.util.StopWatch;
//
//import java.io.ByteArrayInputStream;
//
//@SpringBootTest
//@ActiveProfiles("test")
//class ImageStorageBenchmarkTest {
//
//    @Autowired
//    @Qualifier("localImageService")
//    private ImageService localService;
//
//    @Autowired
//    @Qualifier("s3ImageService")
//    private ImageService s3Service;
//
//    @Test
//    @DisplayName("성능 비교: Local vs S3 업로드 속도 및 리소스 측정")
//    void comparePerformance() {
//        byte[] largeContent = new byte[5 * 1024 * 1024]; // 5MB 가짜 데이터
//
//        // 💡 1. 로컬용 파일 객체 생성 (전용 스트림)
//        ImageFile localMockFile = new ImageFile(
//                new ByteArrayInputStream(largeContent),
//                "benchmark-local.jpg",
//                "image/jpeg",
//                largeContent.length
//        );
//
//        // 💡 2. S3용 파일 객체 생성 (새로운 스트림)
//        ImageFile s3MockFile = new ImageFile(
//                new ByteArrayInputStream(largeContent),
//                "benchmark-s3.jpg",
//                "image/jpeg",
//                largeContent.length
//        );
//
//        StopWatch stopWatch = new StopWatch("Image Storage Benchmark");
//
//        // Local 업로드 측정
//        stopWatch.start("Local Storage Upload");
//        String localUrl = localService.upload(localMockFile, "benchmark");
//        stopWatch.stop();
//
//        // AWS S3 업로드 측정 (이제 새로운 스트림을 사용하므로 성공함)
//        stopWatch.start("AWS S3 Upload");
//        String s3Url = s3Service.upload(s3MockFile, "benchmark");
//        stopWatch.stop();
//
//        System.out.println(stopWatch.prettyPrint());
//
//        // 청소
//        localService.delete(localUrl);
//        s3Service.delete(s3Url);
//    }
//}