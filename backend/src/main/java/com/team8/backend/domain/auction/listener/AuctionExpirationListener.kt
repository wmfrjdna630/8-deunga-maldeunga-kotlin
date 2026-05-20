package com.team8.backend.domain.auction.listener

import com.team8.backend.domain.auction.facade.AuctionFacade
import com.team8.backend.domain.auction.queue.AuctionDelayQueueManager.Companion.AUCTION_CLOSE_QUEUE
import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.redisson.api.RDelayedQueue
import org.redisson.api.RedissonClient
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Suppress("DEPRECATION", "TooGenericExceptionCaught") // 디텍트 예외 규칙 예외 처리
@Component
@ConditionalOnProperty(name = ["app.worker.auction.enabled"], havingValue = "true", matchIfMissing = true)
class AuctionExpirationListener(
    private val redissonClient: RedissonClient,
    private val auctionFacade: AuctionFacade,
) {
    private lateinit var workerThread: Thread
    private lateinit var executorService: ExecutorService

    // DelayedQueue 레퍼런스를 필드로 유지하여 transfer task 가비지 컬렉션 방지
    private lateinit var auctionDelayedQueue: RDelayedQueue<Long>

    @PostConstruct
    fun init() {
        // 병렬 처리를 위한 스레드 풀
        executorService = Executors.newFixedThreadPool(THREAD_POOL_SIZE)

        val auctionBlockingQueue = redissonClient.getBlockingQueue<Long>(AUCTION_CLOSE_QUEUE)
        auctionDelayedQueue = redissonClient.getDelayedQueue(auctionBlockingQueue)

        workerThread =
            Thread {
                val retryMap = redissonClient.getMap<Long, Int>("auction:close_retry_count")

                log.info("경매 마감 감시 워커 시작 (병렬 모드)")

                while (!Thread.currentThread().isInterrupted) {
                    try {
                        val auctionId = auctionBlockingQueue.take()
                        log.info("경매 마감 이벤트 감지 - 경매 ID: $auctionId")

                        executorService.submit {
                            try {
                                auctionFacade.closeAuction(auctionId)
                                log.info("경매 ${auctionId}번 정상 마감 완료")
                                retryMap.remove(auctionId)
                            } catch (e: Exception) {
                                // SwallowedException 방지를 위해 예외 원인 e를 로그에 포함
                                log.error("경매 ${auctionId}번 마감 처리 중 에러 발생", e)
                                handleRetry(auctionId, retryMap, auctionDelayedQueue)
                            }
                        }
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
            }.apply {
                name = "Auction-Close-Worker"
                isDaemon = true
                start()
            }
    }

    private fun handleRetry(
        auctionId: Long,
        retryMap: org.redisson.api.RMap<Long, Int>,
        delayedQueue: RDelayedQueue<Long>,
    ) {
        val currentRetry = retryMap.getOrDefault(auctionId, 0)

        if (currentRetry < MAX_RETRY_COUNT) {
            val nextRetry = currentRetry + 1
            retryMap[auctionId] = nextRetry
            log.warn("경매 ${auctionId}번 마감 처리 실패 (재시도 $nextRetry/$MAX_RETRY_COUNT): ${RETRY_DELAY_SECONDS}초 뒤 재시도")

            try {
                delayedQueue.offer(auctionId, RETRY_DELAY_SECONDS.toLong(), TimeUnit.SECONDS)
            } catch (re: Exception) {
                log.error("경매 재시도 큐 등록 중 오류 발생", re)
            }
        } else {
            log.error("경매 ${auctionId}번 마감 최종 실패 (최대 재시도 $MAX_RETRY_COUNT 회 초과)")
            retryMap.remove(auctionId)
        }
    }

    @PreDestroy
    fun shutdown() {
        if (::workerThread.isInitialized) workerThread.interrupt()
        if (::executorService.isInitialized) {
            executorService.shutdown()
            try {
                if (!executorService.awaitTermination(AWAIT_TERMINATION_SECONDS, TimeUnit.SECONDS)) {
                    executorService.shutdownNow()
                }
            } catch (e: InterruptedException) {
                executorService.shutdownNow()
            }
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(AuctionExpirationListener::class.java)

        // 매직 넘버 방지를 위한 상수 선언
        private const val THREAD_POOL_SIZE = 10
        private const val MAX_RETRY_COUNT = 3
        private const val RETRY_DELAY_SECONDS = 10
        private const val AWAIT_TERMINATION_SECONDS = 20L
    }
}
