package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// --- Farmer Profile Entity & DAO ---
@Entity(tableName = "farmer_profile")
data class FarmerProfile(
    @PrimaryKey val id: Int = 0, // Single profile
    val name: String,
    val village: String,
    val state: String,
    val farmLatitude: Double,
    val farmLongitude: Double,
    val farmSize: Double,
    val soilType: String,
    val mainCrops: String, // Comma separated list of crops
    val irrigationMethod: String,
    val languagePreference: String
)

@Dao
interface FarmerProfileDao {
    @Query("SELECT * FROM farmer_profile WHERE id = 0")
    fun getProfile(): Flow<FarmerProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: FarmerProfile)
}

// --- Disease Diagnosis Report Entity & DAO ---
@Entity(tableName = "disease_reports")
data class DiseaseReport(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val cropName: String,
    val diseaseName: String,
    val severity: Int, // percentage 0-100
    val treatment: String,
    val organicSolutions: String,
    val confidence: Double, // e.g. 0.92
    val imagePath: String, // can store simulated drawable name or real path
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface DiseaseReportDao {
    @Query("SELECT * FROM disease_reports ORDER BY timestamp DESC")
    fun getAllReports(): Flow<List<DiseaseReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DiseaseReport)

    @Query("DELETE FROM disease_reports WHERE id = :id")
    suspend fun deleteReportById(id: Int)
}

// --- Yield Prediction Record Entity & DAO ---
@Entity(tableName = "yield_predictions")
data class YieldPrediction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val cropType: String,
    val soilHealth: String,
    val fertilizerUsage: String,
    val estimatedYield: String, // e.g. "2.4 Tons / Acre"
    val confidenceScore: Int, // percentage
    val expectedHarvestDate: String,
    val suggestions: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface YieldPredictionDao {
    @Query("SELECT * FROM yield_predictions ORDER BY timestamp DESC")
    fun getAllPredictions(): Flow<List<YieldPrediction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrediction(prediction: YieldPrediction)
}

// --- Soil Health Record Entity & DAO ---
@Entity(tableName = "soil_health")
data class SoilHealthRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val ph: Double,
    val nitrogen: Int, // ppm or rating
    val phosphorus: Int,
    val potassium: Int,
    val organicCarbon: Double, // percentage
    val moisture: Double, // percentage
    val recommendation: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface SoilHealthDao {
    @Query("SELECT * FROM soil_health ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<SoilHealthRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: SoilHealthRecord)
}

// --- Irrigation Schedule Entity & DAO ---
@Entity(tableName = "irrigation_schedules")
data class IrrigationSchedule(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val cropType: String,
    val scheduleDate: String, // YYYY-MM-DD
    val waterQuantity: String, // e.g. "12,000 Liters"
    val method: String, // e.g. "Drip Irrigation"
    val notes: String,
    val isCompleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface IrrigationDao {
    @Query("SELECT * FROM irrigation_schedules ORDER BY timestamp DESC")
    fun getAllSchedules(): Flow<List<IrrigationSchedule>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: IrrigationSchedule)

    @Query("UPDATE irrigation_schedules SET isCompleted = :isCompleted WHERE id = :id")
    suspend fun updateScheduleStatus(id: Int, isCompleted: Boolean)
}
