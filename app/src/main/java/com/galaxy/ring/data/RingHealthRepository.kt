package com.galaxy.ring.data

import android.content.Context
import android.content.SharedPreferences
import com.galaxy.ring.debug.AppLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RingHealthRepository(private val context: Context) {

    private val tag = "GalaxyRingSync"
    private val database = RingDatabase.getDatabase(context)
    private val hrDao = database.heartRateDao()
    private val spo2Dao = database.oxygenSaturationDao()
    private val stepsDao = database.dailyStepsDao()
    private val sleepDao = database.sleepDao()
    private val hrvDao = database.hrvDao()
    private val stressDao = database.stressDao()
    private val workoutDao = database.workoutDao()

    private val prefs: SharedPreferences =
        context.getSharedPreferences("galaxy_ring_prefs", Context.MODE_PRIVATE)

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    // Sleep target (in hours, e.g. 8.0f)
    var sleepTargetHours: Float
        get() = prefs.getFloat("sleep_target_hours", 8.0f)
        set(value) = prefs.edit().putFloat("sleep_target_hours", value).apply()

    // Scheduled checks preferences
    var isScheduleEnabled: Boolean
        get() = prefs.getBoolean("schedule_enabled", false)
        set(value) = prefs.edit().putBoolean("schedule_enabled", value).apply()

    var scheduleIntervalMinutes: Int
        get() = prefs.getInt("schedule_interval_minutes", 30)
        set(value) = prefs.edit().putInt("schedule_interval_minutes", value).apply()

    var scheduleCheckHeartRate: Boolean
        get() = prefs.getBoolean("schedule_check_hr", true)
        set(value) = prefs.edit().putBoolean("schedule_check_hr", value).apply()

    var scheduleCheckSpo2: Boolean
        get() = prefs.getBoolean("schedule_check_spo2", true)
        set(value) = prefs.edit().putBoolean("schedule_check_spo2", value).apply()

    var lastConnectedAddress: String?
        get() = prefs.getString("last_connected_address", null)
        set(value) = prefs.edit().putString("last_connected_address", value).apply()

    var lastConnectedName: String?
        get() = prefs.getString("last_connected_name", "Galaxy Ring")
        set(value) = prefs.edit().putString("last_connected_name", value).apply()

    // Keep ring connected foreground persistence
    var isKeepConnected: Boolean
        get() = prefs.getBoolean("keep_connected", false)
        set(value) = prefs.edit().putBoolean("keep_connected", value).apply()

    // Bluetooth bonding preference
    var isBondingEnabled: Boolean
        get() = prefs.getBoolean("bonding_enabled", true)
        set(value) = prefs.edit().putBoolean("bonding_enabled", value).apply()

    // Scheduled background checks run tracking
    var lastScheduleRunTimestamp: Long
        get() = prefs.getLong("last_schedule_run_timestamp", 0L)
        set(value) = prefs.edit().putLong("last_schedule_run_timestamp", value).apply()

    var lastScheduleRunResult: String?
        get() = prefs.getString("last_schedule_run_result", null)
        set(value) = prefs.edit().putString("last_schedule_run_result", value).apply()

    // Sleep apnea screening self-reported checklist
    var apneaLoudSnoring: Boolean
        get() = prefs.getBoolean("apnea_loud_snoring", false)
        set(value) = prefs.edit().putBoolean("apnea_loud_snoring", value).apply()

    var apneaDaytimeSleepiness: Boolean
        get() = prefs.getBoolean("apnea_daytime_sleepiness", false)
        set(value) = prefs.edit().putBoolean("apnea_daytime_sleepiness", value).apply()

    var apneaObservedPauses: Boolean
        get() = prefs.getBoolean("apnea_observed_pauses", false)
        set(value) = prefs.edit().putBoolean("apnea_observed_pauses", value).apply()

    // Ring display ON/OFF toggle (default ON = true)
    var isRingDisplayEnabled: Boolean
        get() = prefs.getBoolean("ring_display_enabled", true)
        set(value) = prefs.edit().putBoolean("ring_display_enabled", value).apply()

    // Cached confirmed key for ring display toggle
    var displayCommandKey: Int?
        get() {
            if (!prefs.contains("display_command_key")) return null
            val k = prefs.getInt("display_command_key", -1).takeIf { it != -1 }
            if (k == 0x0208) {
                prefs.edit().remove("display_command_key").apply()
                return null
            }
            return k
        }
        set(value) {
            if (value != null && value != 0x0208) prefs.edit().putInt("display_command_key", value).apply()
            else prefs.edit().remove("display_command_key").apply()
        }

    // Cached confirmed working path for sleep sync (0x0505) and advance mechanism
    var sleepWorkingKey: Int
        get() = prefs.getInt("sleep_working_key", 0x0505)
        set(value) = prefs.edit().putInt("sleep_working_key", value).apply()

    var sleepRequiresDeleteToAdvance: Boolean
        get() = prefs.getBoolean("sleep_requires_delete", false)
        set(value) = prefs.edit().putBoolean("sleep_requires_delete", value).apply()

    // Cached confirmed measurement type & push key for HRV
    var hrvWorkingType: Byte?
        get() = if (prefs.contains("hrv_working_type")) prefs.getInt("hrv_working_type", -1).takeIf { it != -1 }?.toByte() else null
        set(value) {
            if (value != null) prefs.edit().putInt("hrv_working_type", value.toInt() and 0xFF).apply()
            else prefs.edit().remove("hrv_working_type").apply()
        }

    var hrvWorkingPushKey: Int?
        get() = if (prefs.contains("hrv_working_push_key")) prefs.getInt("hrv_working_push_key", -1).takeIf { it != -1 } else null
        set(value) {
            if (value != null) prefs.edit().putInt("hrv_working_push_key", value).apply()
            else prefs.edit().remove("hrv_working_push_key").apply()
        }

    // Cached confirmed measurement type & push key for Stress
    var stressWorkingType: Byte?
        get() = if (prefs.contains("stress_working_type")) prefs.getInt("stress_working_type", -1).takeIf { it != -1 }?.toByte() else null
        set(value) {
            if (value != null) prefs.edit().putInt("stress_working_type", value.toInt() and 0xFF).apply()
            else prefs.edit().remove("stress_working_type").apply()
        }

    var stressWorkingPushKey: Int?
        get() = if (prefs.contains("stress_working_push_key")) prefs.getInt("stress_working_push_key", -1).takeIf { it != -1 } else null
        set(value) {
            if (value != null) prefs.edit().putInt("stress_working_push_key", value).apply()
            else prefs.edit().remove("stress_working_push_key").apply()
        }

    // Track previous sample for spike suppression before saving to DB
    private var lastSavedHrBpm: Int? = null
    private var lastSavedHrTimestamp: Long = 0L
    private var lastSavedSpo2Percentage: Float? = null
    private var lastSavedSpo2Timestamp: Long = 0L
    private var lastSavedHrvMs: Int? = null
    private var lastSavedHrvTimestamp: Long = 0L
    private var lastSavedStressScore: Int? = null
    private var lastSavedStressTimestamp: Long = 0L

    /**
     * Saves a single Heart Rate sample to Room DB.
     * Safety net: If a sample exists within +-60s, updates that row instead of inserting a duplicate.
     */
    suspend fun saveHeartRate(bpm: Int, timestamp: Long = System.currentTimeMillis(), isManual: Boolean = false) {
        // Range check: reject values outside 30..240 bpm. Drop or clamp, do not insert to DB.
        if (bpm !in 30..240) {
            AppLog.w(tag, "Rejecting out-of-range HR sample before DB save: $bpm bpm (valid bounds: 30..240)")
            return
        }
        // Spike filter: drop single-sample spikes (delta > 40 bpm from previous sample when interval < 2 s)
        val prevBpm = lastSavedHrBpm
        val prevTime = lastSavedHrTimestamp
        val interval = timestamp - prevTime
        if (prevBpm != null && kotlin.math.abs(bpm - prevBpm) > 40 && interval in 0 until 2000L) {
            AppLog.w(
                tag,
                "Dropping HR spike before DB save: $bpm bpm (delta: ${kotlin.math.abs(bpm - prevBpm)} > 40 from $prevBpm bpm, interval: ${interval}ms < 2000ms)"
            )
            return
        }
        lastSavedHrBpm = bpm
        lastSavedHrTimestamp = timestamp

        val existing = hrDao.findSampleBetween(timestamp - 60000L, timestamp + 60000L)
        if (existing != null) {
            val updated = existing.copy(
                timestamp = timestamp,
                bpm = bpm,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            hrDao.update(updated)
            AppLog.d(tag, "Updated existing HR sample within 60s in Room: $bpm bpm (manual=$isManual)")
        } else {
            val entity = HeartRateEntity(
                timestamp = timestamp,
                bpm = bpm,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            hrDao.insert(entity)
            AppLog.d(tag, "Saved HR sample to Room: $bpm bpm (manual=$isManual)")
        }
    }

    /**
     * Saves a single SpO2 sample to Room DB.
     * Safety net: If a sample exists within +-60s, updates that row instead of inserting a duplicate.
     */
    suspend fun saveOxygenSaturation(percentage: Float, timestamp: Long = System.currentTimeMillis(), isManual: Boolean = false) {
        // Range check: reject values outside 70..100%. Drop or clamp, do not insert to DB.
        if (percentage !in 70f..100f) {
            AppLog.w(tag, "Rejecting out-of-range SpO2 sample before DB save: $percentage% (valid bounds: 70..100)")
            return
        }
        // Spike filter: drop single-sample spikes (delta > 8% from previous sample when interval < 2 s)
        val prevSpo2 = lastSavedSpo2Percentage
        val prevTime = lastSavedSpo2Timestamp
        val interval = timestamp - prevTime
        if (prevSpo2 != null && kotlin.math.abs(percentage - prevSpo2) > 8f && interval in 0 until 2000L) {
            AppLog.w(
                tag,
                "Dropping SpO2 spike before DB save: $percentage% (delta: ${kotlin.math.abs(percentage - prevSpo2)} > 8 from $prevSpo2%, interval: ${interval}ms < 2000ms)"
            )
            return
        }
        lastSavedSpo2Percentage = percentage
        lastSavedSpo2Timestamp = timestamp

        val existing = spo2Dao.findSampleBetween(timestamp - 60000L, timestamp + 60000L)
        if (existing != null) {
            val updated = existing.copy(
                timestamp = timestamp,
                percentage = percentage,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            spo2Dao.update(updated)
            AppLog.d(tag, "Updated existing SpO2 sample within 60s in Room: $percentage% (manual=$isManual)")
        } else {
            val entity = OxygenSaturationEntity(
                timestamp = timestamp,
                percentage = percentage,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            spo2Dao.insert(entity)
            AppLog.d(tag, "Saved SpO2 sample to Room: $percentage% (manual=$isManual)")
        }
    }

    /**
     * Saves a single HRV sample to Room DB.
     * Safety net: If a sample exists within +-60s, updates that row instead of inserting a duplicate.
     */
    suspend fun saveHrv(hrvMs: Int, timestamp: Long = System.currentTimeMillis(), isManual: Boolean = false) {
        // Range check: reject values outside 5..250 ms. Drop or clamp, do not insert to DB.
        if (hrvMs !in 5..250) {
            AppLog.w(tag, "Rejecting out-of-range HRV sample before DB save: $hrvMs ms (valid bounds: 5..250)")
            return
        }
        // Spike filter: drop single-sample spikes (delta > 50 ms from previous sample when interval < 2 s)
        val prevHrv = lastSavedHrvMs
        val prevTime = lastSavedHrvTimestamp
        val interval = timestamp - prevTime
        if (prevHrv != null && kotlin.math.abs(hrvMs - prevHrv) > 50 && interval in 0 until 2000L) {
            AppLog.w(
                tag,
                "Dropping HRV spike before DB save: $hrvMs ms (delta: ${kotlin.math.abs(hrvMs - prevHrv)} > 50 from $prevHrv ms, interval: ${interval}ms < 2000ms)"
            )
            return
        }
        lastSavedHrvMs = hrvMs
        lastSavedHrvTimestamp = timestamp

        val existing = hrvDao.findSampleBetween(timestamp - 60000L, timestamp + 60000L)
        if (existing != null) {
            val updated = existing.copy(
                timestamp = timestamp,
                hrvMs = hrvMs,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            hrvDao.update(updated)
            AppLog.d(tag, "Updated existing HRV sample within 60s in Room: $hrvMs ms (manual=$isManual)")
        } else {
            val entity = HrvEntity(
                timestamp = timestamp,
                hrvMs = hrvMs,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            hrvDao.insert(entity)
            AppLog.d(tag, "Saved HRV sample to Room: $hrvMs ms (manual=$isManual)")
        }
    }

    /**
     * Saves a single Stress score sample (1..100) to Room DB.
     * Safety net: If a sample exists within +-60s, updates that row instead of inserting a duplicate.
     */
    suspend fun saveStress(stressScore: Int, timestamp: Long = System.currentTimeMillis(), isManual: Boolean = false) {
        // Range check: reject values outside 1..100. Drop or clamp, do not insert to DB.
        if (stressScore !in 1..100) {
            AppLog.w(tag, "Rejecting out-of-range Stress sample before DB save: $stressScore (valid bounds: 1..100)")
            return
        }
        // Spike filter: drop single-sample spikes (delta > 30 from previous sample when interval < 2 s)
        val prevStress = lastSavedStressScore
        val prevTime = lastSavedStressTimestamp
        val interval = timestamp - prevTime
        if (prevStress != null && kotlin.math.abs(stressScore - prevStress) > 30 && interval in 0 until 2000L) {
            AppLog.w(
                tag,
                "Dropping Stress spike before DB save: $stressScore (delta: ${kotlin.math.abs(stressScore - prevStress)} > 30 from $prevStress, interval: ${interval}ms < 2000ms)"
            )
            return
        }
        lastSavedStressScore = stressScore
        lastSavedStressTimestamp = timestamp

        val existing = stressDao.findSampleBetween(timestamp - 60000L, timestamp + 60000L)
        if (existing != null) {
            val updated = existing.copy(
                timestamp = timestamp,
                stressScore = stressScore,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            stressDao.update(updated)
            AppLog.d(tag, "Updated existing Stress sample within 60s in Room: $stressScore (manual=$isManual)")
        } else {
            val entity = StressEntity(
                timestamp = timestamp,
                stressScore = stressScore,
                recordingMethod = if (isManual) "MANUAL" else "AUTOMATIC"
            )
            stressDao.insert(entity)
            AppLog.d(tag, "Saved Stress sample to Room: $stressScore (manual=$isManual)")
        }
    }

    suspend fun saveDailySteps(steps: Long, calories: Int, distanceMeters: Double, timestamp: Long = System.currentTimeMillis()) {
        val dateStr = dateFormat.format(Date(timestamp))
        if (steps <= 0L) {
            val existing = stepsDao.getStepsForDate(dateStr).firstOrNull()
            if (existing != null && existing.steps > 0L) {
                AppLog.w(tag, "Preserving existing positive daily steps (${existing.steps}) for $dateStr; ignoring incoming steps=0")
                return
            }
        }
        val entity = DailyStepsEntity(
            date = dateStr,
            timestamp = timestamp,
            steps = steps,
            caloriesKcal = calories,
            distanceMeters = distanceMeters
        )
        stepsDao.insertOrUpdate(entity)
        AppLog.d(tag, "Saved Daily Steps to Room: $steps on $dateStr")
    }

    suspend fun saveSleepSession(session: SleepSession): Long {
        val dateStr = dateFormat.format(Date(session.endTime))
        val analysis = SleepAnalyzer.analyze(session, (sleepTargetHours * 60).toLong())
        val entity = SleepSessionEntity(
            date = dateStr,
            startTime = session.startTime,
            endTime = session.endTime,
            durationMinutes = session.durationMinutes,
            deepMinutes = analysis.deepMinutes,
            lightMinutes = analysis.lightMinutes,
            remMinutes = analysis.remMinutes,
            awakeMinutes = analysis.awakeMinutes,
            sleepScore = 0, // A1-S9: hidden; 0 = no score (column is non-null Int, no schema change)
            sleepEfficiency = analysis.sleepEfficiency,
            // Real minute-level segments ("start,end,STAGE;..."), read back with SleepSessionEntity.toSegments()
            stagesJson = SleepRecordParser.encodeStages(session.stages)
        )
        // Ensure single row per night by clearing old entry for date
        sleepDao.deleteForDate(dateStr)
        val id = sleepDao.insert(entity)
        AppLog.d(tag, "Saved Sleep Session to Room: $dateStr (single row deduplicated), score=${analysis.sleepScore}, segments=${session.stages.size}")
        return id
    }

    fun getHeartRateForDay(date: Date): Flow<List<HeartRateEntity>> {
        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis - 1
        return hrDao.getSamplesForDay(startOfDay, endOfDay)
    }

    fun getSpo2ForDay(date: Date): Flow<List<OxygenSaturationEntity>> {
        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis - 1
        return spo2Dao.getSamplesForDay(startOfDay, endOfDay)
    }

    fun getDailySteps(dateStr: String): Flow<DailyStepsEntity?> = stepsDao.getStepsForDate(dateStr)

    fun getAllDailySteps(): Flow<List<DailyStepsEntity>> = stepsDao.getAllDailySteps()

    fun getHeartRateBetween(startTime: Long, endTime: Long): Flow<List<HeartRateEntity>> =
        hrDao.getSamplesBetween(startTime, endTime)

    fun getSpo2Between(startTime: Long, endTime: Long): Flow<List<OxygenSaturationEntity>> =
        spo2Dao.getSamplesBetween(startTime, endTime)

    fun getHrvForDay(date: Date): Flow<List<HrvEntity>> {
        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis - 1
        return hrvDao.getSamplesForDay(startOfDay, endOfDay)
    }

    fun getStressForDay(date: Date): Flow<List<StressEntity>> {
        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis - 1
        return stressDao.getSamplesForDay(startOfDay, endOfDay)
    }

    fun getRecentHrv(): Flow<List<HrvEntity>> = hrvDao.getRecentSamples()

    fun getRecentStress(): Flow<List<StressEntity>> = stressDao.getRecentSamples()

    fun getSleepForDate(dateStr: String): Flow<SleepSessionEntity?> = sleepDao.getSleepForDate(dateStr)

    fun getAllSleepSessions(): Flow<List<SleepSessionEntity>> = sleepDao.getAllSleepSessions()

    fun getRecentSleepSessions(limit: Int = 14): Flow<List<SleepSessionEntity>> = sleepDao.getRecentSleepSessions(limit)

    fun getSleepSessionsInRange(startTime: Long, endTime: Long): Flow<List<SleepSessionEntity>> =
        sleepDao.getSleepSessionsInRange(startTime, endTime)

    fun getLatestHeartRate(): Flow<HeartRateEntity?> = hrDao.getLatestSample()

    fun getLatestSpo2(): Flow<OxygenSaturationEntity?> = spo2Dao.getLatestSample()

    fun getLatestSleepSession(): Flow<SleepSessionEntity?> =
        sleepDao.getRecentSleepSessions(1).map { it.firstOrNull() }

    /**
     * P0-SLEEP: Among sessions with endTime >= start of local yesterday 00:00,
     * picks max endTime; requires duration >= 15 min; else null.
     */
    fun getLastNightSleepSession(nowMs: Long = System.currentTimeMillis()): Flow<SleepSessionEntity?> =
        getAllSleepSessions().map { sessions ->
            findLastNightSleepSession(sessions, nowMs)
        }

    companion object {
        /**
         * Pure helper for P0-SLEEP logic:
         * Filters sessions with endTime >= start of local yesterday 00:00 and duration >= 15 min,
         * picking the session with the maximum endTime, or returning null if none qualify.
         */
        fun findLastNightSleepSession(
            sessions: List<SleepSessionEntity>,
            nowMs: Long = System.currentTimeMillis()
        ): SleepSessionEntity? {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfYesterday = cal.timeInMillis

            return sessions
                .filter { session ->
                    session.endTime >= startOfYesterday &&
                        (session.durationMinutes >= 15 || (session.endTime - session.startTime) >= 15 * 60_000L)
                }
                .maxByOrNull { it.endTime }
        }
    }

    suspend fun saveManualSleepSession(dateStr: String, startTime: Long, endTime: Long): Long {
        val durationMinutes = ((endTime - startTime) / 60000L).coerceAtLeast(30L)
        // Delete any existing session for this date to avoid duplicate records
        sleepDao.deleteForDate(dateStr)

        val entity = SleepSessionEntity(
            date = dateStr,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = durationMinutes,
            deepMinutes = 0L,
            lightMinutes = 0L,
            remMinutes = 0L,
            awakeMinutes = 0L,
            sleepScore = 0,
            sleepEfficiency = 0f,
            stagesJson = ""
        )
        val id = sleepDao.insert(entity)
        AppLog.d(tag, "Saved manual sleep override for date=$dateStr ($durationMinutes mins, no invented score/stages)")
        return id
    }

    /**
     * Deduplicates history: collapses samples of same metric within 60s keeping the latest nonzero value.
     * Returns Pair(hrDuplicatesRemoved, spo2DuplicatesRemoved).
     */
    suspend fun deduplicateHistory(): Pair<Int, Int> {
        var hrRemoved = 0
        var spo2Removed = 0

        val allHr = hrDao.getAllSamplesAsc()
        var lastHr: HeartRateEntity? = null
        for (record in allHr) {
            if (lastHr != null && Math.abs(record.timestamp - lastHr.timestamp) <= 60000L) {
                // If current record has valid reading, keep it and delete older record
                if (record.bpm > 0) {
                    hrDao.deleteById(lastHr.id)
                    lastHr = record
                } else {
                    hrDao.deleteById(record.id)
                }
                hrRemoved++
            } else {
                lastHr = record
            }
        }

        val allSpo2 = spo2Dao.getAllSamplesAsc()
        var lastSpo2: OxygenSaturationEntity? = null
        for (record in allSpo2) {
            if (record.percentage !in 70f..100f) {
                spo2Dao.deleteById(record.id)
                spo2Removed++
                continue
            }
            if (lastSpo2 != null && Math.abs(record.timestamp - lastSpo2.timestamp) <= 60000L) {
                if (record.percentage in 70f..100f) {
                    spo2Dao.deleteById(lastSpo2.id)
                    lastSpo2 = record
                } else {
                    spo2Dao.deleteById(record.id)
                }
                spo2Removed++
            } else {
                lastSpo2 = record
            }
        }

        val allHrv = hrvDao.getAllSamplesAsc()
        var lastHrv: HrvEntity? = null
        for (record in allHrv) {
            if (lastHrv != null && Math.abs(record.timestamp - lastHrv.timestamp) <= 60000L) {
                if (record.hrvMs > 0) {
                    hrvDao.deleteById(lastHrv.id)
                    lastHrv = record
                } else {
                    hrvDao.deleteById(record.id)
                }
            } else {
                lastHrv = record
            }
        }

        val allStress = stressDao.getAllSamplesAsc()
        var lastStress: StressEntity? = null
        for (record in allStress) {
            if (lastStress != null && Math.abs(record.timestamp - lastStress.timestamp) <= 60000L) {
                stressDao.deleteById(lastStress.id)
                lastStress = record
            } else {
                lastStress = record
            }
        }

        AppLog.i(tag, "History deduplication completed: removed $hrRemoved HR records and $spo2Removed SpO2 records")
        return Pair(hrRemoved, spo2Removed)
    }

    /**
     * Saves a list of workout sessions to Room DB.
     * Never invents synthetic sessions.
     * Replaces any existing records with the same (startTime, sportType).
     */
    suspend fun saveWorkoutSessions(sessions: List<WorkoutSession>) {
        if (sessions.isEmpty()) return
        for (session in sessions) {
            saveWorkoutSession(session)
        }
        AppLog.i(tag, "Saved ${sessions.size} workout session(s) to Room DB (replaced by (startTime, sportType))")
    }

    /**
     * Saves a single workout session to Room DB.
     * Replaces any existing record with the same (startTime, sportType).
     */
    suspend fun saveWorkoutSession(session: WorkoutSession): Long {
        // Replace existing row for the same (startTime, sportType)
        val byStart = workoutDao.findWorkoutByStartTime(session.startTime)
        if (byStart != null && byStart.sportType == session.sportType) {
            workoutDao.deleteById(byStart.id)
        }
        val existingOnDate = workoutDao.getWorkoutsForDate(session.date).first()
        for (ex in existingOnDate) {
            if (ex.startTime == session.startTime && ex.sportType == session.sportType) {
                workoutDao.deleteById(ex.id)
            }
        }
        val entity = session.toEntity()
        val id = workoutDao.insert(entity)
        AppLog.i(tag, "Saved workout session: id=$id, type=${session.sportTypeName}, start=${session.startTime}, dur=${session.durationSeconds}s")
        return id
    }

    /**
     * Returns workout sessions for a given date string ("yyyy-MM-dd").
     */
    fun getWorkoutsForDay(date: String): Flow<List<WorkoutSession>> {
        return workoutDao.getWorkoutsForDate(date).map { list ->
            list.map { it.toWorkoutSession() }
        }
    }

    /**
     * Returns workout sessions between two epoch timestamps.
     */
    fun getWorkoutsBetween(startTime: Long, endTime: Long): Flow<List<WorkoutSession>> {
        return workoutDao.getWorkoutsBetween(startTime, endTime).map { list ->
            list.map { it.toWorkoutSession() }
        }
    }

    /**
     * Returns all workout sessions sorted by newest first.
     */
    fun getAllWorkouts(): Flow<List<WorkoutSession>> {
        return workoutDao.getAllWorkouts().map { list ->
            list.map { it.toWorkoutSession() }
        }
    }

    /**
     * Returns a specific workout session by id.
     */
    fun getWorkoutById(id: Long): Flow<WorkoutSession?> {
        return workoutDao.getWorkoutById(id).map { it?.toWorkoutSession() }
    }

    /**
     * Clears all local biometric and workout history records from Room DB.
     */
    suspend fun clearAllHistory() {
        hrDao.deleteAll()
        spo2Dao.deleteAll()
        hrvDao.deleteAll()
        stressDao.deleteAll()
        stepsDao.deleteAll()
        sleepDao.deleteAll()
        workoutDao.deleteAll()
        AppLog.i(tag, "Cleared all local biometric and workout history from Room DB")
    }
}
