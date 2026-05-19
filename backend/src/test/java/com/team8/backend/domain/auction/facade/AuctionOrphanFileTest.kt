package com.team8.backend.domain.auction.facade

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.AuctionDomainService
import com.team8.backend.domain.auction.service.ImageService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.test.fail
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean

@SpringBootTest
@ActiveProfiles("test")
internal class AuctionOrphanFileTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired private lateinit var auctionFacade: AuctionFacade

    @Autowired private lateinit var auctionRepository: AuctionRepository

    @Autowired private lateinit var userRepository: UserRepository

    @MockitoSpyBean private lateinit var auctionDomainService: AuctionDomainService

    @MockitoSpyBean private lateinit var imageService: ImageService

    @Value("\${file.upload-dir}")
    private lateinit var uploadDir: String

    @BeforeEach
    fun cleanUp() {
        databaseCleaner.clean()

        val path = Path.of(uploadDir)
        if (Files.exists(path)) {
            Files.walk(path).use { stream ->
                // 💡 [지적 반영] 람다 블록을 메서드 참조(Method Reference)로 더 깔끔하게 축소
                stream
                    .sorted(Comparator.reverseOrder())
                    .map(Path::toFile)
                    .forEach(File::delete)
            }
        }
    }

    @Test
    @DisplayName("경매 생성 중 DB 예외 발생 시 고아 파일이 삭제되어야 한다")
    fun orphanFileTest() {
        val testUser = User.create("test@test.com", "pw123", "고수", "서울")
        val savedUser = userRepository.save(testUser)

        val mockFile = MockMultipartFile("image", "test.jpg", "image/jpeg", "content".toByteArray())
        val imageFile = ImageFile(mockFile.inputStream, "test.jpg", "image/jpeg", mockFile.size)
        val request =
            AuctionCreateRequest(
                "상품",
                "설명",
                1000L,
                100,
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(7),
            )

        doThrow(RuntimeException("DB 저장 펑!")).whenever(auctionDomainService).save(any())

        // 💡 [지적 반영] requireNotNull을 지우고, 클로드님의 프로퍼티 접근법 + JUnit 5 fail() 어설션 조합으로 완전 무장
        val sellerId = savedUser.userId ?: fail("savedUser.userId가 null입니다")
        assertThrows<RuntimeException> {
            auctionFacade.createAuction(sellerId, request, imageFile)
        }

        val storageDir = File("$uploadDir/images")
        val files = storageDir.listFiles()

        assertThat(files).isNullOrEmpty()
    }

    @Test
    @DisplayName("경매 수정 중 DB 예외 발생 시, 새로 업로드된 파일만 삭제되고 기존 데이터는 유지되어야 한다")
    fun updateOrphanFileTest() {
        val seller = userRepository.save(User.create("seller@test.com", "pw", "판매자", "서울"))
        val oldImageUrl = "/images/old-image.jpg"
        val oldFile = File(uploadDir + oldImageUrl)
        oldFile.parentFile.mkdirs()
        oldFile.createNewFile()

        val auction =
            Auction(
                null,
                seller,
                "기존제목",
                oldImageUrl,
                null,
                1000L,
                1000L,
                null,
                100,
                AuctionStatus.ONGOING,
                LocalDateTime.now(),
                LocalDateTime.now().plusDays(7),
                0L,
                null,
            )
        val savedAuction = auctionRepository.save(auction)

        val newMockFile = MockMultipartFile("image", "new-image.jpg", "image/jpeg", "content".toByteArray())
        val newImageFile = ImageFile(newMockFile.inputStream, "new-image.jpg", "image/jpeg", newMockFile.size)
        val updateRequest = AuctionUpdateRequest("수정제목", "설명", null, 2000L, 200, 7L)

        doThrow(RuntimeException("기존 이미지 삭제 중 장애 발생!"))
            .whenever(imageService)
            .delete(oldImageUrl)

        // 💡 [지적 반영] 프로퍼티 문법 + fail() 스마트 캐시 매핑
        val sellerId = seller.userId ?: fail("seller.userId가 null입니다")
        val auctionId = savedAuction.auctionId ?: fail("savedAuction.auctionId가 null입니다")
        assertThrows<RuntimeException> {
            auctionFacade.updateAuction(sellerId, auctionId, updateRequest, newImageFile)
        }

        val storageDir = File("$uploadDir/images")
        val fileNames = storageDir.listFiles()?.map { it.name } ?: emptyList()

        assertThat(fileNames).contains("old-image.jpg")
        assertThat(fileNames).noneMatch { it.contains("new-image.jpg") }
    }

    @Test
    @DisplayName("비즈니스 로직(엔티티 수정) 중 예외 발생 시, 새 파일은 삭제되고 기존 파일은 유지되어야 한다")
    fun updateBusinessLogicFailureTest() {
        val seller = userRepository.save(User.create("seller@test.com", "pw", "판매자", "서울"))
        val oldImageUrl = "/images/old-image.jpg"
        val oldFile = File(uploadDir + oldImageUrl)
        oldFile.parentFile.mkdirs()
        oldFile.createNewFile()

        val auction =
            Auction(
                null,
                seller,
                "기존제목",
                oldImageUrl,
                null,
                1000L,
                1000L,
                null,
                100,
                AuctionStatus.ONGOING,
                LocalDateTime.now(),
                LocalDateTime.now().plusDays(7),
                0L,
                null,
            )
        val savedAuction = auctionRepository.save(auction)

        val newMockFile = MockMultipartFile("image", "new-image.jpg", "image/jpeg", "content".toByteArray())
        val newImageFile = ImageFile(newMockFile.inputStream, "new-image.jpg", "image/jpeg", newMockFile.size)
        val updateRequest = AuctionUpdateRequest("수정제목", "설명", null, 2000L, 200, 7L)

        val spyAuction = spy(savedAuction)
        doThrow(RuntimeException("엔티티 수정 중 예기치 못한 에러!"))
            .whenever(spyAuction)
            .update(any())

        // 💡 [지적 반영]
        val auctionId = savedAuction.auctionId ?: fail("savedAuction.auctionId가 null입니다")
        whenever(auctionDomainService.getById(auctionId)).thenReturn(spyAuction)

        val sellerId = seller.userId ?: fail("seller.userId가 null입니다")
        assertThrows<RuntimeException> {
            auctionFacade.updateAuction(sellerId, auctionId, updateRequest, newImageFile)
        }

        val storageDir = File("$uploadDir/images")
        val fileNames = storageDir.listFiles()?.map { it.name } ?: emptyList()

        assertThat(fileNames).contains("old-image.jpg")
        assertThat(fileNames).noneMatch { it.contains("new-image.jpg") }
    }
}
