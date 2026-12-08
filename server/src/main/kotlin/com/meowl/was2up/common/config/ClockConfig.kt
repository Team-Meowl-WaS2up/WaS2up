package com.meowl.was2up.common.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

/** 현재 시각이 필요한 코드는 `Instant.now()` 대신 이 시계를 주입받는다(테스트에서 시각을 고정하기 위함). */
@Configuration
class ClockConfig {
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
