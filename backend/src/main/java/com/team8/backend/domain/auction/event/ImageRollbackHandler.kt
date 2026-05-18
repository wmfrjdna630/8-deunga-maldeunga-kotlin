package com.team8.backend.domain.auction.event

import com.team8.backend.domain.auction.service.ImageService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

private val log = LoggerFactory.getLogger(ImageRollbackHandler::class.java)

@Component
class ImageRollbackHandler(
    private val imageService: ImageService,
) {
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    fun handleRollback(event: ImageUploadEvent) {
        log.info("DB 롤백 감지. 고아 파일 삭제 시작: {}", event.imageUrl)

        runCatching {
            imageService.delete(event.imageUrl)
        }.onFailure { e ->
            log.error("고아 파일 삭제 중 에러 발생", e)
        }
    }
}
