package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeminiHelper
import com.example.data.local.AppDatabase
import com.example.data.local.DiseaseReport
import com.example.data.local.FarmerProfile
import com.example.data.local.IrrigationSchedule
import com.example.data.local.SoilHealthRecord
import com.example.data.local.YieldPrediction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Chat Message Model
data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

// Simulated Crop Image model for the Disease Scanner
data class SimulatedLeaf(
    val id: String,
    val cropName: String,
    val description: String,
    val imageName: String, // visual representation
    val expectedDisease: String,
    val severityHint: Int
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val profileDao = db.farmerProfileDao()
    private val diseaseDao = db.diseaseReportDao()
    private val yieldDao = db.yieldPredictionDao()
    private val soilDao = db.soilHealthDao()
    private val irrigationDao = db.irrigationDao()

    // --- State Observables from Room ---
    val userProfile: StateFlow<FarmerProfile?> = profileDao.getProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val diseaseReports: StateFlow<List<DiseaseReport>> = diseaseDao.getAllReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val yieldPredictions: StateFlow<List<YieldPrediction>> = yieldDao.getAllPredictions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val soilHealthRecords: StateFlow<List<SoilHealthRecord>> = soilDao.getAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val irrigationSchedules: StateFlow<List<IrrigationSchedule>> = irrigationDao.getAllSchedules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Core Navigation and Auth State ---
    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _isGuest = MutableStateFlow(false)
    val isGuest: StateFlow<Boolean> = _isGuest.asStateFlow()

    // --- Interactive State indicators ---
    private val _isAnalyzingDisease = MutableStateFlow(false)
    val isAnalyzingDisease = _isAnalyzingDisease.asStateFlow()

    private val _isPredictingYield = MutableStateFlow(false)
    val isPredictingYield = _isPredictingYield.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading = _isChatLoading.asStateFlow()

    // Chat history
    private val _chatbotHistory = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage("Namaste and Welcome to AgriVision AI Chatbot! I am your AI Farm Assistant. You can ask me about diseases, irrigation, crops, or government subsidies.", false)
        )
    )
    val chatbotHistory: StateFlow<List<ChatMessage>> = _chatbotHistory.asStateFlow()

    // List of preconfigured high quality agricultural mock leaf scans representing 10 crops
    val simulatedLeaves = listOf(
        SimulatedLeaf("w_rust", "Wheat", "Leaf showing reddish-orange spore pustules on blade surface.", "wheat_rust", "Wheat Leaf Rust", 35),
        SimulatedLeaf("r_blast", "Rice", "Spindle-shaped lesions with grayish centers on rice leaf blades.", "rice_blast", "Rice Blast", 42),
        SimulatedLeaf("c_spot", "Cotton", "Circular reddish-brown spots with lighter centers on leaves.", "cotton_spot", "Cercospora Leaf Spot", 20),
        SimulatedLeaf("m_mildew", "Maize", "Chlorotic yellowish stripes running parallel to leaf veins.", "maize_mildew", "Downy Mildew", 55),
        SimulatedLeaf("t_blight", "Tomato", "Concentric dark rings forming target-like patterns on lower leaves.", "tomato_blight", "Early Blight", 28),
        SimulatedLeaf("p_blight", "Potato", "Dark water-soaked lesions with white mold on underside in humid conditions.", "potato_blight", "Late Blight", 65),
        SimulatedLeaf("s_rust", "Soybean", "Small tan to dark brown lesions clustered on underside of leaf.", "soybean_rust", "Asian Soybean Rust", 30),
        SimulatedLeaf("sc_rot", "Sugarcane", "Red midrib spots and internal stem reddening with white cross bands.", "sugarcane_rot", "Red Rot", 50),
        SimulatedLeaf("o_blotch", "Onion", "Water-soaked purple lesions with yellow margins on onion stalks.", "onion_blotch", "Purple Blotch", 25),
        SimulatedLeaf("ch_curl", "Chili", "Severe upward curling, puckering, and reduction in leaf size.", "chili_curl", "Chili Leaf Curl", 70)
    )

    // Current diagnostic report detail view holder
    private val _currentDiagnosis = MutableStateFlow<DiseaseReport?>(null)
    val currentDiagnosis = _currentDiagnosis.asStateFlow()

    // --- Auth Functions ---
    fun performLogin(phone: String, otp: String) {
        viewModelScope.launch {
            // Simulated verified login
            _isLoggedIn.value = true
            _isGuest.value = false
        }
    }

    fun performGuestLogin() {
        _isLoggedIn.value = true
        _isGuest.value = true
    }

    fun logout() {
        _isLoggedIn.value = false
        _isGuest.value = false
    }

    // --- Profile Save ---
    fun saveFarmerProfile(
        name: String,
        village: String,
        state: String,
        latitude: Double,
        longitude: Double,
        farmSize: Double,
        soilType: String,
        mainCrops: String,
        irrigationMethod: String,
        language: String
    ) {
        viewModelScope.launch {
            val profile = FarmerProfile(
                id = 0,
                name = name,
                village = village,
                state = state,
                farmLatitude = latitude,
                farmLongitude = longitude,
                farmSize = farmSize,
                soilType = soilType,
                mainCrops = mainCrops,
                irrigationMethod = irrigationMethod,
                languagePreference = language
            )
            profileDao.saveProfile(profile)
        }
    }

    // --- AI Leaf Scanner ---
    fun runDiseaseDiagnosis(leaf: SimulatedLeaf) {
        _isAnalyzingDisease.value = true
        _currentDiagnosis.value = null
        viewModelScope.launch {
            val prompt = """
                Analyze the following crop leaf scan diagnostic request:
                Crop: ${leaf.cropName}
                Observed Symptoms: ${leaf.description}
                Expected Disease: ${leaf.expectedDisease}
                Provide a complete diagnosis. Your response MUST be structured like this:
                DIAGNOSIS: [Disease Name or Healthy]
                SEVERITY: [Estimated percentage 0-100]%
                ORGANIC TREATMENT: [List 1-2 organic/bio control methods]
                CHEMICAL TREATMENT: [List 1-2 chemical pesticide recommendations]
                CONFIDENCE SCORE: [Confidence from 0.0 to 1.0]
            """.trimIndent()

            val aiResponse = GeminiHelper.askGemini(prompt)
            
            // Parse AI Response or build fallback
            val parsedReport = parseAiDiagnosisResponse(aiResponse, leaf)
            diseaseDao.insertReport(parsedReport)
            _currentDiagnosis.value = parsedReport
            _isAnalyzingDisease.value = false
        }
    }

    private fun parseAiDiagnosisResponse(response: String, leaf: SimulatedLeaf): DiseaseReport {
        try {
            val lines = response.lines()
            var diseaseName = leaf.expectedDisease
            var severity = leaf.severityHint
            var organic = "Remove infected foliage, spray neem oil mix (5ml/L), and keep spacing."
            var chemical = "Apply a suitable copper-based fungicide or Mancozeb spray."
            var confidence = 0.88

            for (line in lines) {
                val clean = line.trim()
                when {
                    clean.startsWith("DIAGNOSIS:") -> diseaseName = clean.removePrefix("DIAGNOSIS:").trim()
                    clean.startsWith("SEVERITY:") -> {
                        val num = clean.removePrefix("SEVERITY:").replace("%", "").trim().toIntOrNull()
                        if (num != null) severity = num
                    }
                    clean.startsWith("ORGANIC TREATMENT:") -> organic = clean.removePrefix("ORGANIC TREATMENT:").trim()
                    clean.startsWith("CHEMICAL TREATMENT:") -> chemical = clean.removePrefix("CHEMICAL TREATMENT:").trim()
                    clean.startsWith("CONFIDENCE SCORE:") -> {
                        val score = clean.removePrefix("CONFIDENCE SCORE:").trim().toDoubleOrNull()
                        if (score != null) confidence = score
                    }
                }
            }

            return DiseaseReport(
                cropName = leaf.cropName,
                diseaseName = diseaseName,
                severity = severity,
                treatment = chemical,
                organicSolutions = organic,
                confidence = confidence,
                imagePath = leaf.id
            )
        } catch (e: Exception) {
            return DiseaseReport(
                cropName = leaf.cropName,
                diseaseName = leaf.expectedDisease,
                severity = leaf.severityHint,
                treatment = "Spray copper-based fungicide or Propiconazole 25% EC.",
                organicSolutions = "Prune infected parts, spray 5% neem seed kernel extract, and maintain crop distance.",
                confidence = 0.90,
                imagePath = leaf.id
            )
        }
    }

    // --- AI Yield Prediction ---
    fun predictYield(
        crop: String,
        soil: String,
        rainfall: Int,
        temperature: Int,
        humidity: Int,
        fertilizer: String,
        irrigationHistory: String
    ) {
        _isPredictingYield.value = true
        viewModelScope.launch {
            val prompt = """
                As an expert agricultural computer model, predict expected yield based on inputs:
                Crop Type: $crop
                Soil Type/Health: $soil
                Average Rainfall: ${rainfall}mm
                Forecast Temperature: ${temperature}°C
                Humidity: $humidity%
                Fertilizers Used: $fertilizer
                Irrigation History: $irrigationHistory
                
                Provide:
                1. ESTIMATED YIELD (e.g. 2.5 Tons / Acre)
                2. CONFIDENCE SCORE (e.g. 92)
                3. HARVEST DATE (e.g. Oct 15, 2026)
                4. SUGGESTIONS (Provide 3 key suggestions to improve yield)
                
                Format your response precisely like:
                YIELD: [Yield estimate]
                CONFIDENCE: [Score 0-100]
                HARVEST: [Estimated harvest date]
                ADVICE: [Advice list]
            """.trimIndent()

            val aiResponse = GeminiHelper.askGemini(prompt)
            val prediction = parseYieldResponse(aiResponse, crop, soil, fertilizer)
            yieldDao.insertPrediction(prediction)
            _isPredictingYield.value = false
        }
    }

    private fun parseYieldResponse(response: String, crop: String, soil: String, fertilizer: String): YieldPrediction {
        try {
            var yieldStr = "2.4 Tons / Acre"
            var confidence = 85
            var harvestDate = "Oct 20, 2026"
            var advice = "Keep consistent soil moisture, monitor nitrogen levels, and weed weekly."

            val lines = response.lines()
            for (line in lines) {
                val clean = line.trim()
                when {
                    clean.startsWith("YIELD:") -> yieldStr = clean.removePrefix("YIELD:").trim()
                    clean.startsWith("CONFIDENCE:") -> {
                        val score = clean.removePrefix("CONFIDENCE:").trim().toIntOrNull()
                        if (score != null) confidence = score
                    }
                    clean.startsWith("HARVEST:") -> harvestDate = clean.removePrefix("HARVEST:").trim()
                    clean.startsWith("ADVICE:") -> advice = clean.removePrefix("ADVICE:").trim()
                }
            }

            return YieldPrediction(
                cropType = crop,
                soilHealth = soil,
                fertilizerUsage = fertilizer,
                estimatedYield = yieldStr,
                confidenceScore = confidence,
                expectedHarvestDate = harvestDate,
                suggestions = advice
            )
        } catch (e: Exception) {
            return YieldPrediction(
                cropType = crop,
                soilHealth = soil,
                fertilizerUsage = fertilizer,
                estimatedYield = "2.2 Tons per Acre",
                confidenceScore = 80,
                expectedHarvestDate = "Oct 22, 2026",
                suggestions = "1. Maintain 3-split nitrogen doses.\n2. Spray potassium during booting stage.\n3. Keep field weed-free during crucial 30-45 days."
            )
        }
    }

    // --- Soil Health Submission ---
    fun submitSoilHealth(
        ph: Double,
        nitrogen: Int,
        phosphorus: Int,
        potassium: Int,
        organicCarbon: Double,
        moisture: Double
    ) {
        viewModelScope.launch {
            val recommendation = when {
                ph < 6.0 -> "Soil is acidic. Apply agricultural lime (calcium carbonate) to raise pH. Boost organic carbon by adding Farm Yard Manure."
                ph > 7.5 -> "Soil is alkaline. Apply agricultural gypsum to reduce pH. Use ammonium sulfate as nitrogen source."
                nitrogen < 150 -> "Nitrogen level is LOW. Supplement with 40-50 kg/acre Urea or grow leguminous cover crops (soybean, gram) for biological fixation."
                organicCarbon < 0.5 -> "Organic Carbon is low. Incorporate crop residues, compost, or green manure into soil during preparation."
                else -> "Soil pH and nutrient balance are EXCELLENT. Continue with current compost regime and practice standard crop rotation."
            }

            val record = SoilHealthRecord(
                ph = ph,
                nitrogen = nitrogen,
                phosphorus = phosphorus,
                potassium = potassium,
                organicCarbon = organicCarbon,
                moisture = moisture,
                recommendation = recommendation
            )
            soilDao.insertRecord(record)
        }
    }

    // --- Irrigation Plan addition ---
    fun addIrrigationSchedule(crop: String, date: String, qty: String, method: String, notes: String) {
        viewModelScope.launch {
            val schedule = IrrigationSchedule(
                cropType = crop,
                scheduleDate = date,
                waterQuantity = qty,
                method = method,
                notes = notes,
                isCompleted = false
            )
            irrigationDao.insertSchedule(schedule)
        }
    }

    fun toggleIrrigationStatus(id: Int, currentStatus: Boolean) {
        viewModelScope.launch {
            irrigationDao.updateScheduleStatus(id, !currentStatus)
        }
    }

    // --- AI Chatbot Interface ---
    fun sendChatMessage(text: String) {
        if (text.isBlank()) return
        val userMsg = ChatMessage(text, true)
        val currentHistory = _chatbotHistory.value.toMutableList()
        currentHistory.add(userMsg)
        _chatbotHistory.value = currentHistory
        _isChatLoading.value = true

        viewModelScope.launch {
            val systemInstruction = """
                You are "AgriVision AI Assistant", an agritech chatbot representing a team of expert agronomists, agritech experts, and soil scientists.
                Answer agricultural queries regarding crop diseases, fertilizers, weather advisory, irrigation, and government schemes in a simple, friendly, helpful manner.
                Respond in English (or Hindi/Marathi/etc transliterated if queried in them) so it is extremely easy for rural farmers to understand. Use bullets and short paragraphs.
            """.trimIndent()

            val aiResponse = GeminiHelper.askGemini(text, systemInstruction)
            val aiMsg = ChatMessage(aiResponse, false)
            val updatedHistory = _chatbotHistory.value.toMutableList()
            updatedHistory.add(aiMsg)
            _chatbotHistory.value = updatedHistory
            _isChatLoading.value = false
        }
    }

    fun clearChat() {
        _chatbotHistory.value = listOf(
            ChatMessage("Namaste and Welcome to AgriVision AI Chatbot! I am your AI Farm Assistant. You can ask me about diseases, irrigation, crops, or government subsidies.", false)
        )
    }
}
