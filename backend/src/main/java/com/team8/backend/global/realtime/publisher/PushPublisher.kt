package com.team8.backend.global.realtime.publisher

interface PushPublisher<T> {
    fun publish(event: T)
}
