package com.przebarcore.ordermonitoringworker.scheduler

import com.przebarcore.ordermonitoringworker.outbox.OutboxEventPublisher
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(
    name = ["outbox.scheduler-enabled"],
    havingValue = "true",
    matchIfMissing = true
)
class OutboxEventScheduler(val eventPublisher: OutboxEventPublisher) {
    @Scheduled(fixedDelay = 5000L)
    fun publishOutboxEvents(){
        eventPublisher.publishAllEvents()
    }
}