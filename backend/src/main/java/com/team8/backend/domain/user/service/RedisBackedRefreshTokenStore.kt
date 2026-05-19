package com.team8.backend.domain.user.service

import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Primary
import org.springframework.data.redis.RedisConnectionFailureException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component

@Primary
@Component
@ConditionalOnProperty(prefix = "custom.refresh-token.redis", name = ["enabled"], havingValue = "true")
class RedisBackedRefreshTokenStore private constructor(
    private val dbRefreshTokenStore: DbRefreshTokenStore,
    private val redisTemplate: StringRedisTemplate,
    private val redisDisabledUntil: AtomicLong,
    private val invalidatedJtis: MutableSet<String>,
) : RefreshTokenStore {
    @Autowired
    constructor(
        dbRefreshTokenStore: DbRefreshTokenStore,
        redisTemplate: StringRedisTemplate,
    ) : this(
        dbRefreshTokenStore,
        redisTemplate,
        AtomicLong(0),
        ConcurrentHashMap.newKeySet(),
    )

    companion object {
        private const val KEY_PREFIX = "refresh-token:sessions:"
        private const val NULL_VALUE = "-"
        private const val DISABLE_MILLIS = 30000L
    }

    override fun save(
        userId: Long,
        jti: String,
        tokenHash: String,
        expiresAt: Instant,
        metadata: RefreshTokenMetadata,
    ) {
        dbRefreshTokenStore.save(userId, jti, tokenHash, expiresAt, metadata)
        invalidatedJtis.remove(jti)
        cache(RefreshTokenRecord(userId, jti, tokenHash, expiresAt, null, null))
    }

    override fun findByJti(jti: String): RefreshTokenRecord? {
        val cached = findCachedByJti(jti)
        if (cached != null) {
            return cached
        }

        val record = dbRefreshTokenStore.findByJti(jti)
        if (record != null) {
            cache(record)
        }
        return record
    }

    override fun markUsed(
        jti: String,
        usedAt: Instant,
    ) {
        dbRefreshTokenStore.markUsed(jti, usedAt)
    }

    override fun replace(
        oldJti: String,
        newJti: String,
        replacedAt: Instant,
    ) {
        dbRefreshTokenStore.replace(oldJti, newJti, replacedAt)
        evict(oldJti)
    }

    override fun revoke(
        jti: String,
        revokedAt: Instant,
    ) {
        dbRefreshTokenStore.revoke(jti, revokedAt)
        evict(jti)
    }

    override fun revokeTokenFamily(
        jti: String,
        revokedAt: Instant,
    ) {
        dbRefreshTokenStore.revokeTokenFamily(jti, revokedAt)

        var currentJti: String? = jti
        while (currentJti != null) {
            evict(currentJti)
            val record = dbRefreshTokenStore.findByJti(currentJti) ?: return
            currentJti = record.replacedByJti
        }
    }

    private fun findCachedByJti(jti: String): RefreshTokenRecord? {
        if (this.isRedisDisabled || invalidatedJtis.contains(jti)) {
            return null
        }

        try {
            val value = redisTemplate.opsForValue().get(key(jti)) ?: return null
            return deserialize(value)
        } catch (e: RuntimeException) {
            disableRedisTemporarily()
            return null
        }
    }

    private fun cache(record: RefreshTokenRecord) {
        if (this.isRedisDisabled || invalidatedJtis.contains(record.jti)) {
            return
        }

        val ttl = Duration.between(Instant.now(), record.expiresAt)
        if (!ttl.isPositive) {
            evict(record.jti)
            return
        }

        try {
            redisTemplate.opsForValue().set(key(record.jti), serialize(record), ttl)
        } catch (e: RuntimeException) {
            disableRedisTemporarily()
        }
    }

    private fun evict(jti: String) {
        invalidatedJtis.add(jti)

        if (this.isRedisDisabled) {
            return
        }

        try {
            redisTemplate.delete(key(jti))
        } catch (e: RedisConnectionFailureException) {
            disableRedisTemporarily()
        } catch (e: RuntimeException) {
            disableRedisTemporarily()
        }
    }

    private val isRedisDisabled: Boolean
        get() = System.currentTimeMillis() < redisDisabledUntil.get()

    private fun disableRedisTemporarily() {
        redisDisabledUntil.set(System.currentTimeMillis() + DISABLE_MILLIS)
    }

    private fun key(jti: String): String = KEY_PREFIX + jti

    private fun serialize(record: RefreshTokenRecord): String =
        listOf(
            record.userId.toString(),
            record.jti,
            record.tokenHash,
            record.expiresAt.toEpochMilli().toString(),
            instantToString(record.revokedAt),
            nullableToString(record.replacedByJti),
        ).joinToString("|")

    private fun deserialize(value: String): RefreshTokenRecord {
        val parts: Array<String?> = value.split("\\|".toRegex()).toTypedArray()
        return RefreshTokenRecord(
            parts[0]!!.toLong(),
            parts[1]!!,
            parts[2]!!,
            Instant.ofEpochMilli(parts[3]!!.toLong()),
            stringToInstant(parts[4]!!),
            stringToNullable(parts[5]),
        )
    }

    private fun instantToString(instant: Instant?): String = instant?.toEpochMilli()?.toString() ?: NULL_VALUE

    private fun stringToInstant(value: String): Instant? =
        if (NULL_VALUE ==
            value
        ) {
            null
        } else {
            Instant.ofEpochMilli(value.toLong())
        }

    private fun nullableToString(value: String?): String = value ?: NULL_VALUE

    private fun stringToNullable(value: String?): String? = if (NULL_VALUE == value) null else value
}
