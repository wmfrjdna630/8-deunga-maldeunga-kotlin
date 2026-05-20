package com.team8.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaAuditing
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableJpaAuditing
@EnableScheduling // [스케줄러]
@EnableAsync // [비동기]
class BackendApplication

fun main(args: Array<String>) {
    runApplication<BackendApplication>(*args)
}
