package com.aislp.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MQ 拓扑声明（幂等）：任何引入 common-mq 的服务都会声明同一套交换机与队列。
 *
 * <p>此前拓扑只写在 application.yml 的 app.* 键里，从未真正声明，导致：
 * 消费端启动时 queue 不存在（404 NOT_FOUND）直接退出、发布端消息被丢弃。</p>
 */
@Configuration
public class RabbitTopologyConfig {

    public static final String EVENT_EXCHANGE = "link.event.exchange";
    public static final String CACHE_EXCHANGE = "link.cache.exchange";
    public static final String VISIT_QUEUE = "link.visit.queue";
    public static final String VISIT_DLQ = "link.visit.dlq";
    public static final String CACHE_QUEUE = "link.cache.queue";
    public static final String VISIT_ROUTING = "link.visit";
    public static final String CACHE_ROUTING = "link.cache.invalidate";

    @Bean
    public TopicExchange linkEventExchange() {
        return new TopicExchange(EVENT_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange linkCacheExchange() {
        return new TopicExchange(CACHE_EXCHANGE, true, false);
    }

    @Bean
    public Queue linkVisitQueue() {
        return QueueBuilder.durable(VISIT_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(VISIT_DLQ)
                .build();
    }

    @Bean
    public Queue linkVisitDlq() {
        return QueueBuilder.durable(VISIT_DLQ).build();
    }

    @Bean
    public Queue linkCacheQueue() {
        return QueueBuilder.durable(CACHE_QUEUE).build();
    }

    @Bean
    public Binding linkVisitBinding() {
        return BindingBuilder.bind(linkVisitQueue()).to(linkEventExchange()).with(VISIT_ROUTING);
    }

    @Bean
    public Binding linkCacheBinding() {
        return BindingBuilder.bind(linkCacheQueue()).to(linkCacheExchange()).with(CACHE_ROUTING);
    }
}
