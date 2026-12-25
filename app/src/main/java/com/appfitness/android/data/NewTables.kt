package com.appfitness.android.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "water_log", indices = [Index("day")])
data class WaterLog(@PrimaryKey(autoGenerate = true) val id: Long = 0, val ts: Long, val day: Long, val ml: Int)

@Entity(tableName = "workout_log", indices = [Index("day"), Index("exerciseId")])
data class WorkoutLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long,
    val day: Long,
    val exerciseId: String,
    val name: String,
    val category: String,
    val durationMin: Int,
    val intensity: String,
    /** "walk" or "run", treadmill only. */
    val mode: String?,
    val speedKmh: Double?,
    val inclinePct: Double?,
    val sets: Int?,
    val reps: Int?,
    /** Weight lifted. */
    val loadKg: Double?,
    /** Body weight used for kcal. */
    val bodyKg: Double,
    val kcal: Int,
    val kcalEdited: Boolean,
)

@Entity(tableName = "user_machine")
data class UserMachine(@PrimaryKey val exerciseId: String, val bookmarked: Boolean, val note: String?, val lastUsed: Long?)

@Entity(tableName = "mood_log")
data class MoodLog(@PrimaryKey val day: Long, val ts: Long, val mood: Int, val stress: Int, val note: String?)

@Entity(tableName = "meal_plan", indices = [Index("inputHash")])
data class MealPlan(@PrimaryKey(autoGenerate = true) val id: Long = 0, val createdAt: Long, val inputHash: String, val json: String)

@Dao
interface TrackerDao {
    @Insert
    suspend fun addWater(w: WaterLog): Long

    @Delete
    suspend fun deleteWater(w: WaterLog)

    @Query("SELECT * FROM water_log WHERE day = :day ORDER BY ts")
    fun water(day: Long): Flow<List<WaterLog>>

    @Query("SELECT COALESCE(SUM(ml), 0) FROM water_log WHERE day = :day")
    suspend fun waterMl(day: Long): Int

    @Insert
    suspend fun addWorkout(w: WorkoutLog): Long

    @Update
    suspend fun updateWorkout(w: WorkoutLog)

    @Delete
    suspend fun deleteWorkout(w: WorkoutLog)

    @Query("SELECT * FROM workout_log WHERE day BETWEEN :from AND :to ORDER BY day, ts")
    fun workouts(from: Long, to: Long): Flow<List<WorkoutLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMachine(m: UserMachine)

    @Query("SELECT * FROM user_machine")
    fun machines(): Flow<List<UserMachine>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMood(m: MoodLog)

    @Delete
    suspend fun deleteMood(m: MoodLog)

    @Query("SELECT * FROM mood_log WHERE day BETWEEN :from AND :to ORDER BY day")
    fun moods(from: Long, to: Long): Flow<List<MoodLog>>

    @Insert
    suspend fun addMealPlan(p: MealPlan): Long

    @Query("SELECT * FROM meal_plan WHERE inputHash = :hash ORDER BY createdAt DESC LIMIT 1")
    suspend fun mealPlan(hash: String): MealPlan?

    @Query("SELECT * FROM water_log")
    suspend fun allWater(): List<WaterLog>

    @Query("SELECT * FROM workout_log")
    suspend fun allWorkouts(): List<WorkoutLog>

    @Query("SELECT * FROM user_machine")
    suspend fun allMachines(): List<UserMachine>

    @Query("SELECT * FROM mood_log")
    suspend fun allMoods(): List<MoodLog>

    @Query("SELECT * FROM meal_plan")
    suspend fun allMealPlans(): List<MealPlan>

    @Insert
    suspend fun addWaterAll(items: List<WaterLog>)

    @Insert
    suspend fun addWorkoutsAll(items: List<WorkoutLog>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMachines(items: List<UserMachine>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMoods(items: List<MoodLog>)

    @Insert
    suspend fun addMealPlans(items: List<MealPlan>)

    @Query("DELETE FROM water_log")
    suspend fun clearWater()

    @Query("DELETE FROM workout_log")
    suspend fun clearWorkouts()

    @Query("DELETE FROM user_machine")
    suspend fun clearMachines()

    @Query("DELETE FROM mood_log")
    suspend fun clearMoods()

    @Query("DELETE FROM meal_plan")
    suspend fun clearMealPlans()
}
