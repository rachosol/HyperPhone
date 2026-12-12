package com.rachosol.hypershield.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CallLogDao {
  @Query("SELECT * FROM call_logs ORDER BY timestamp DESC, id DESC")
  fun observeAllLogs(): Flow<List<CallLogEntity>>

  @Query("SELECT * FROM call_logs ORDER BY timestamp DESC, id DESC")
  suspend fun getAllLogsOnce(): List<CallLogEntity>

  @Query("SELECT COUNT(*) FROM call_logs WHERE phoneNumber = :number AND timestamp >= :sinceMillis")
  suspend fun countRecentCallsSince(number: String, sinceMillis: Long): Int

  @Query(
    "UPDATE call_logs SET direction = :newDirection, riskLevel = :newRisk, blockReason = :reason WHERE phoneNumber = :number"
  )
  suspend fun updateReputationForNumber(
    number: String,
    newDirection: CallDirection,
    newRisk: RiskLevel,
    reason: String,
  )

  @Query(
    "UPDATE call_logs SET direction = :newDirection, riskLevel = :newRisk, screeningReason = :reason, blockReason = :reason, classificationSource = :source WHERE phoneNumber = :number AND direction != :newDirection"
  )
  suspend fun promoteSuspiciousLogsToBlocked(
    number: String,
    newDirection: CallDirection,
    newRisk: RiskLevel,
    reason: String,
    source: String,
  )

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLog(log: CallLogEntity): Long

  @Query("DELETE FROM call_logs WHERE id = :id")
  suspend fun deleteLogById(id: Long)

  @Query("DELETE FROM call_logs WHERE id IN (:ids)")
  suspend fun deleteLogsByIds(ids: List<Long>)

  @Query("DELETE FROM call_logs")
  suspend fun clearAllLogs()
}

@Dao
interface SpamReputationDao {
  @Query("SELECT * FROM spam_reputation ORDER BY updatedAt DESC")
  fun observeAllReputation(): Flow<List<SpamReputationEntity>>

  @Query("SELECT * FROM spam_reputation WHERE normalizedNumber = :normalized LIMIT 1")
  suspend fun findByNormalized(normalized: String): SpamReputationEntity?

  @Query("SELECT * FROM spam_reputation")
  suspend fun getAllOnce(): List<SpamReputationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: SpamReputationEntity)

  @Query("DELETE FROM spam_reputation WHERE normalizedNumber = :normalized")
  suspend fun deleteByNormalized(normalized: String)
}

@Dao
interface SmartBlockRuleDao {
  @Query("SELECT * FROM smart_block_rules ORDER BY createdAt DESC")
  fun observeAllRules(): Flow<List<SmartBlockRuleEntity>>

  @Query("SELECT * FROM smart_block_rules WHERE isEnabled = 1")
  suspend fun getEnabledRulesOnce(): List<SmartBlockRuleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRule(rule: SmartBlockRuleEntity): Long

  @Update
  suspend fun updateRule(rule: SmartBlockRuleEntity)

  @Query("UPDATE smart_block_rules SET hitCount = hitCount + 1 WHERE id = :ruleId")
  suspend fun incrementHitCount(ruleId: Long)

  @Query("DELETE FROM smart_block_rules WHERE id = :id")
  suspend fun deleteRuleById(id: Long)
}

@Dao
interface PhoneReputationCacheDao {
  @Query(
    "SELECT * FROM phone_reputation_cache WHERE normalizedE164 = :normalizedE164 AND expiresAt > :nowMillis LIMIT 1"
  )
  suspend fun findValidByE164(
    normalizedE164: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): PhoneReputationCacheEntity?

  @Query("SELECT COUNT(*) FROM phone_reputation_cache WHERE expiresAt > :nowMillis")
  fun observeValidCount(nowMillis: Long): Flow<Int>

  @Query("SELECT * FROM phone_reputation_cache ORDER BY cachedAt DESC")
  suspend fun getAllOnce(): List<PhoneReputationCacheEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: PhoneReputationCacheEntity)

  @Query("DELETE FROM phone_reputation_cache WHERE expiresAt <= :nowMillis")
  suspend fun deleteExpired(nowMillis: Long = System.currentTimeMillis())

  @Query("DELETE FROM phone_reputation_cache")
  suspend fun clearAll()
}

