package com.team8.backend.global.config;

import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QuerydslConfig {

    @PersistenceContext
    private EntityManager entityManager;

    @Bean
    public JPAQueryFactory jpaQueryFactory() {
        // RepositoryImpl에서 같은 EntityManager 기반으로 Querydsl 동적 쿼리를 만들 수 있도록 공통 빈으로 제공합니다.
        return new JPAQueryFactory(entityManager);
    }
}
