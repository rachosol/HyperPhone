package com.rachosol.hypershield.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class HyperTypeConverters {
  @TypeConverter fun fromCallDirection(value: CallDirection): String = value.name

  @TypeConverter
  fun toCallDirection(value: String): CallDirection =
    runCatching { CallDirection.valueOf(value) }.getOrDefault(CallDirection.SCREENED_ALLOWED)

  @TypeConverter fun fromStirShaken(value: StirShakenStatus): String = value.name

  @TypeConverter
  fun toStirShaken(value: String): StirShakenStatus =
    runCatching { StirShakenStatus.valueOf(value) }.getOrDefault(StirShakenStatus.NOT_VERIFIED)

  @TypeConverter fun fromRiskLevel(value: RiskLevel): String = value.name

  @TypeConverter
  fun toRiskLevel(value: String): RiskLevel =
    runCatching { RiskLevel.valueOf(value) }.getOrDefault(RiskLevel.SAFE)

  @TypeConverter fun fromReputationStatus(value: ReputationStatus): String = value.name

  @TypeConverter
  fun toReputationStatus(value: String): ReputationStatus =
    runCatching { ReputationStatus.valueOf(value) }.getOrDefault(ReputationStatus.SPAM_REPORTED)

  @TypeConverter fun fromRuleType(value: RuleType): String = value.name

  @TypeConverter
  fun toRuleType(value: String): RuleType =
    runCatching { RuleType.valueOf(value) }.getOrDefault(RuleType.PREFIX)

  @TypeConverter fun fromRuleAction(value: RuleAction): String = value.name

  @TypeConverter
  fun toRuleAction(value: String): RuleAction =
    runCatching { RuleAction.valueOf(value) }.getOrDefault(RuleAction.REJECT)
}

@Database(
  entities =
    [
      CallLogEntity::class,
      SmartBlockRuleEntity::class,
      SpamReputationEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(HyperTypeConverters::class)
abstract class HyperDatabase : RoomDatabase() {
  abstract fun callLogDao(): CallLogDao

  abstract fun smartBlockRuleDao(): SmartBlockRuleDao

  abstract fun spamReputationDao(): SpamReputationDao

  companion object {
    @Volatile private var instance: HyperDatabase? = null

    fun getInstance(context: Context): HyperDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                HyperDatabase::class.java,
                "hypershield_db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}
