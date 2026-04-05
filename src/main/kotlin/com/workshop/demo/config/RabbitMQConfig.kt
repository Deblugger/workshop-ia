package com.workshop.demo.config

import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.TopicExchange
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter
import org.springframework.amqp.support.converter.MessageConverter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class RabbitMQConfig {

    companion object {
        const val EXCHANGE = "workshop.jobs"
        const val QUEUE_JOB_BLOCKED = "workshop.jobs.blocked"
        const val QUEUE_JOB_UNBLOCKED = "workshop.jobs.unblocked"
        const val ROUTING_KEY_BLOCKED = "job.blocked"
        const val ROUTING_KEY_UNBLOCKED = "job.unblocked"

        const val OUTLET_EXCHANGE = "workshop.outlets"
        const val QUEUE_OUTLET_DISABLE = "workshop.outlets.disable"
        const val ROUTING_KEY_OUTLET_DISABLE = "outlet.disable"
        const val QUEUE_OUTLET_DISABLE_BY_COUNTRY = "workshop.outlets.disable-by-country"
        const val ROUTING_KEY_OUTLET_DISABLE_BY_COUNTRY = "outlet.disable.country"
    }

    @Bean
    fun jobExchange(): TopicExchange = TopicExchange(EXCHANGE)

    @Bean
    fun jobBlockedQueue(): Queue = Queue(QUEUE_JOB_BLOCKED, true)

    @Bean
    fun jobUnblockedQueue(): Queue = Queue(QUEUE_JOB_UNBLOCKED, true)

    @Bean
    fun blockedBinding(jobBlockedQueue: Queue, jobExchange: TopicExchange): Binding =
        BindingBuilder.bind(jobBlockedQueue).to(jobExchange).with(ROUTING_KEY_BLOCKED)

    @Bean
    fun unblockedBinding(jobUnblockedQueue: Queue, jobExchange: TopicExchange): Binding =
        BindingBuilder.bind(jobUnblockedQueue).to(jobExchange).with(ROUTING_KEY_UNBLOCKED)

    @Bean
    fun outletExchange(): TopicExchange = TopicExchange(OUTLET_EXCHANGE)

    @Bean
    fun outletDisableQueue(): Queue = Queue(QUEUE_OUTLET_DISABLE, true)

    @Bean
    fun outletDisableBinding(outletDisableQueue: Queue, outletExchange: TopicExchange): Binding =
        BindingBuilder.bind(outletDisableQueue).to(outletExchange).with(ROUTING_KEY_OUTLET_DISABLE)

    @Bean
    fun outletDisableByCountryQueue(): Queue = Queue(QUEUE_OUTLET_DISABLE_BY_COUNTRY, true)

    @Bean
    fun outletDisableByCountryBinding(outletDisableByCountryQueue: Queue, outletExchange: TopicExchange): Binding =
        BindingBuilder.bind(outletDisableByCountryQueue).to(outletExchange).with(ROUTING_KEY_OUTLET_DISABLE_BY_COUNTRY)

    @Bean
    fun jsonMessageConverter(): MessageConverter =
        Jackson2JsonMessageConverter().apply { setAlwaysConvertToInferredType(true) }
}
