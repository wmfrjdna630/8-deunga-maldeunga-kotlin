package com.team8.backend.domain.bid.event

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import java.time.LocalDateTime
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.BDDMockito.then
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension

@ExtendWith(MockitoExtension::class)
@DisplayName("BidEventListener 단위 테스트")
internal class BidEventListenerUnitTest {
    @Mock
    private lateinit var bidPushPublisher: BidPushPublisher

    @InjectMocks
    private lateinit var listener: BidEventListener

    @Test
    @DisplayName("handle(BidEvent) → publisher.publish에 동일 객체 전달")
    fun handle_delegatesToPublisher() {
        val event =
            BidEvent(
                auctionId = 3L,
                bidPrice = 1500L,
                bidderId = 9L,
                bidedAt = LocalDateTime.now().toString(),
                nickname = "입찰자",
            )

        listener.handle(event)

        then(bidPushPublisher)
            .should()
            .publish(event)
    }
}
