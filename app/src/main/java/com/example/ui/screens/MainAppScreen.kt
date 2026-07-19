package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.example.data.local.*
import com.example.ui.viewmodel.ChatMessage
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SimulatedLeaf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()

    var activeScreen by remember { mutableStateOf("home") }
    var selectedLeafForAnalysis by remember { mutableStateOf<SimulatedLeaf?>(null) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (!isLoggedIn) {
            OnboardingAuthScreen(
                onLoginSuccess = { phone, otp -> viewModel.performLogin(phone, otp) },
                onGuestLogin = { viewModel.performGuestLogin() }
            )
        } else if (userProfile == null) {
            ProfileSetupScreen(
                onSave = { name, village, state, lat, lng, size, soil, crops, irrigation, lang ->
                    viewModel.saveFarmerProfile(name, village, state, lat, lng, size, soil, crops, irrigation, lang)
                }
            )
        } else {
            // Logged in with completed profile
            val profile = userProfile!!
            Scaffold(
                bottomBar = {
                    NavigationBar(
                        modifier = Modifier.testTag("bottom_nav_bar"),
                        containerColor = GeoSurface,
                        tonalElevation = 8.dp
                    ) {
                        val navItems = listOf(
                            Triple("home", Icons.Default.Home, "Home"),
                            Triple("scanner", Icons.Default.CameraAlt, "Leaf Scan"),
                            Triple("yield", Icons.Default.TrendingUp, "Yield"),
                            Triple("irrigation", Icons.Default.WaterDrop, "Smart Water"),
                            Triple("chat", Icons.Default.ChatBubble, "AI Chat")
                        )
                        navItems.forEach { (route, icon, label) ->
                            NavigationBarItem(
                                selected = activeScreen == route || (route == "scanner" && activeScreen == "scanner_detail"),
                                onClick = { activeScreen = route },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GeoTextDark,
                                    selectedTextColor = GeoTextDark,
                                    indicatorColor = GeoHighlightBg,
                                    unselectedIconColor = GeoSecondary,
                                    unselectedTextColor = GeoSecondary
                                ),
                                modifier = Modifier.testTag("nav_item_$route")
                            )
                        }
                    }
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    when (activeScreen) {
                        "home" -> HomeScreen(
                            viewModel = viewModel,
                            profile = profile,
                            onNavigateTo = { activeScreen = it }
                        )
                        "scanner" -> DiseaseScannerScreen(
                            viewModel = viewModel,
                            onLeafSelected = {
                                selectedLeafForAnalysis = it
                                viewModel.runDiseaseDiagnosis(it)
                                activeScreen = "scanner_detail"
                            }
                        )
                        "scanner_detail" -> DiseaseScannerDetailScreen(
                            viewModel = viewModel,
                            leaf = selectedLeafForAnalysis,
                            onBack = { activeScreen = "scanner" }
                        )
                        "yield" -> YieldPredictorScreen(viewModel = viewModel)
                        "irrigation" -> IrrigationAndSoilScreen(viewModel = viewModel)
                        "chat" -> ChatbotScreen(viewModel = viewModel)
                        "profile" -> ProfileSetupScreen(
                            onSave = { name, village, state, lat, lng, size, soil, crops, irrigation, lang ->
                                viewModel.saveFarmerProfile(name, village, state, lat, lng, size, soil, crops, irrigation, lang)
                                activeScreen = "home"
                            },
                            initialProfile = profile,
                            onBack = { activeScreen = "home" }
                        )
                        "weather" -> WeatherIntelligenceScreen(viewModel = viewModel, profile = profile, onBack = { activeScreen = "home" })
                        "market" -> MarketPriceScreen(viewModel = viewModel, onBack = { activeScreen = "home" })
                        "schemes" -> GovernmentSchemesScreen(onBack = { activeScreen = "home" })
                    }
                }
            }
        }
    }
}

// ==========================================
// ONBOARDING / AUTHENTICATION SCREEN
// ==========================================
@Composable
fun OnboardingAuthScreen(
    onLoginSuccess: (String, String) -> Unit,
    onGuestLogin: () -> Unit
) {
    var phoneNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var isOtpSent by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf("") }

    val gradientBrush = Brush.verticalGradient(
        colors = listOf(ForestGreenPrimary, SageGreenSecondary)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(SoftFarmBg)
    ) {
        // App Hero Header Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(gradientBrush),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                // Leaf/Sprout decorative circle
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Eco,
                        contentDescription = "AgriVision AI Logo",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "AgriVision AI",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Smart Farming Assistant to Detect Diseases, Predict Yields & Schedule Irrigation",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Login Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .offset(y = (-40).dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (!isOtpSent) "Mobile OTP Login" else "Enter Verification Code",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = ForestGreenPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (!isOtpSent) "Enter your phone number to receive a 6-digit OTP verification code." else "A verification code has been sent to +91 $phoneNumber",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (showError.isNotEmpty()) {
                    Text(
                        text = showError,
                        color = AlertRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                if (!isOtpSent) {
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("Mobile Number") },
                        placeholder = { Text("98765 43210") },
                        prefix = { Text("+91 ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_input")
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (phoneNumber.length < 10) {
                                showError = "Please enter a valid 10-digit mobile number."
                            } else {
                                showError = ""
                                isOtpSent = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GeoPrimary),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_otp_button")
                    ) {
                        Text("Send OTP Code", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                } else {
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it },
                        label = { Text("OTP Code") },
                        placeholder = { Text("123456") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "OTP") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_input")
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (otpCode.length < 6) {
                                showError = "OTP code must be 6 digits."
                            } else {
                                onLoginSuccess(phoneNumber, otpCode)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GeoPrimary),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_otp_button")
                    ) {
                        Text("Verify & Continue", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { isOtpSent = false }) {
                        Text("Resend OTP or Change Number", color = GeoSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Alternatives
                OutlinedButton(
                    onClick = { onGuestLogin() },
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, GeoPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("guest_mode_button")
                ) {
                    Icon(Icons.Default.Person, contentDescription = "Guest", tint = GeoPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enter as Guest Farmer", color = GeoPrimary, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onLoginSuccess("9876543210", "123456") },
                    colors = ButtonDefaults.buttonColors(containerColor = GeoSecondary),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("google_signin_button")
                ) {
                    Icon(Icons.Default.Grain, contentDescription = "Google Sign In", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign In with Google", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==========================================
// FARMER PROFILE SETUP SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    onSave: (String, String, String, Double, Double, Double, String, String, String, String) -> Unit,
    initialProfile: FarmerProfile? = null,
    onBack: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialProfile?.name ?: "") }
    var village by remember { mutableStateOf(initialProfile?.village ?: "") }
    var state by remember { mutableStateOf(initialProfile?.state ?: "Maharashtra") }
    var farmSize by remember { mutableStateOf(initialProfile?.farmSize?.toString() ?: "") }
    var soilType by remember { mutableStateOf(initialProfile?.soilType ?: "Clay Loam") }
    var mainCrops by remember { mutableStateOf(initialProfile?.mainCrops ?: "Wheat, Cotton") }
    var irrigationMethod by remember { mutableStateOf(initialProfile?.irrigationMethod ?: "Drip Irrigation") }
    var langPref by remember { mutableStateOf(initialProfile?.languagePreference ?: "English") }

    var farmLat by remember { mutableStateOf(initialProfile?.farmLatitude ?: 19.076) }
    var farmLng by remember { mutableStateOf(initialProfile?.farmLongitude ?: 72.877) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initialProfile == null) "Setup Farmer Profile" else "Edit Farmer Profile", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForestGreenPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .background(SoftFarmBg)
                .padding(24.dp)
        ) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Personal Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ForestGreenPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Farmer's Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = village,
                        onValueChange = { village = it },
                        label = { Text("Village / Town") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_village_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Farm Parameters", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ForestGreenPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = farmSize,
                        onValueChange = { farmSize = it },
                        label = { Text("Farm Size (Acres)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = soilType,
                        onValueChange = { soilType = it },
                        label = { Text("Soil Type") },
                        placeholder = { Text("e.g. Clay Loam, Black Cotton, Sandy") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = mainCrops,
                        onValueChange = { mainCrops = it },
                        label = { Text("Main Crops Grown") },
                        placeholder = { Text("Wheat, Rice, Tomato, Chili") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = irrigationMethod,
                        onValueChange = { irrigationMethod = it },
                        label = { Text("Irrigation Method") },
                        placeholder = { Text("Drip, Sprinkler, Flood, Rainfed") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Settings & Location", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ForestGreenPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Language Pref
                    Text("Preferred Language", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Gray)
                    val languages = listOf("English", "Hindi", "Marathi", "Gujarati", "Punjabi", "Tamil", "Telugu", "Kannada", "Bengali")
                    var expandedLang by remember { mutableStateOf(false) }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { expandedLang = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestGreenPrimary)
                        ) {
                            Text(langPref)
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = expandedLang, onDismissRequest = { expandedLang = false }) {
                            languages.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text(lang) },
                                    onClick = {
                                        langPref = lang
                                        expandedLang = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = "GPS", tint = EarthBrown)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Mock Farm Location (GPS)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Lat: ${String.format("%.4f", farmLat)}, Lng: ${String.format("%.4f", farmLng)}", fontSize = 12.sp, color = Color.Gray)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                // Mock GPS change slightly
                                farmLat += (Math.random() - 0.5) * 0.05
                                farmLng += (Math.random() - 0.5) * 0.05
                            }
                        ) {
                            Text("Recalibrate", color = SageGreenSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (name.isNotBlank() && village.isNotBlank()) {
                        val sizeVal = farmSize.toDoubleOrNull() ?: 2.5
                        onSave(name, village, state, farmLat, farmLng, sizeVal, soilType, mainCrops, irrigationMethod, langPref)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_profile_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = "Save", tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Profile & Enter App", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ==========================================
// HOME DASHBOARD SCREEN
// ==========================================
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    profile: FarmerProfile,
    onNavigateTo: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(GeoBackground)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Geometric Balance Header Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FARMER ASSISTANT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoSecondary,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "AgriVision AI",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GeoTextDark,
                    letterSpacing = (-0.5).sp
                )
            }
            
            // Profile & Language Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Language status pill
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(GeoCardBorder.copy(alpha = 0.5f))
                        .border(1.dp, GeoCardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "EN",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GeoTextDark
                    )
                }

                // Farmer Avatar Pill
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { onNavigateTo("profile") }
                        .background(GeoHighlightBg)
                        .border(1.dp, GeoPrimary.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = profile.name.firstOrNull()?.uppercase() ?: "F",
                        color = GeoTextDark,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                }

                IconButton(
                    onClick = { viewModel.logout() },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AlertRed.copy(alpha = 0.1f))
                ) {
                    Icon(
                        Icons.Default.ExitToApp,
                        contentDescription = "Logout",
                        tint = AlertRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Weather Quick Info Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(GeoHighlightBg)
                .clickable { onNavigateTo("weather") }
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "☀️",
                        fontSize = 32.sp
                    )
                    Column {
                        Text(
                            text = "32°C • Sunny",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = GeoTextDark
                        )
                        Text(
                            text = "${profile.village}, ${profile.state}".uppercase(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = GeoSecondary,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Spray Alert",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GeoPrimary
                    )
                    Text(
                        text = "Best time for pesticides",
                        fontSize = 9.sp,
                        color = GeoSecondary
                    )
                }
            }
        }

        // Main AI Action Hero - Detect Disease Leaf Scanner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(GeoPrimary)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            // Backdrop decorative translucent balance circles
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.05f))
                    .align(Alignment.TopEnd)
                    .offset(x = 40.dp, y = (-40).dp)
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Circular icon hero
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Scan Icon",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "Detect Disease",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = "Point camera at a leaf to identify crop issues instantly",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = { onNavigateTo("scanner") },
                    colors = ButtonDefaults.buttonColors(containerColor = GeoTertiary),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("start_scan_hero_btn")
                ) {
                    Text(
                        text = "START SCAN",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GeoTextDark,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // Section Title
        Text(
            text = "AI Smart Services",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = GeoTextDark
        )

        // Data Grid Section (Yield, Soil, Water, Market)
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Yield Card
                GridDataCard(
                    title = "Yield",
                    value = "85%",
                    caption = "High Expectancy",
                    icon = Icons.Default.TrendingUp,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("yield") }
                )
                // Soil Card
                GridDataCard(
                    title = "Soil",
                    value = "6.4 pH",
                    caption = "Optimal Health",
                    icon = Icons.Default.Eco,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("irrigation") }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Water Card
                GridDataCard(
                    title = "Water",
                    value = "Next: 4h",
                    caption = "Plan for Evening",
                    icon = Icons.Default.WaterDrop,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("irrigation") }
                )
                // Market Card
                GridDataCard(
                    title = "Market",
                    value = "↑ ₹2.4k",
                    caption = "Wheat per Quintal",
                    icon = Icons.Default.MonetizationOn,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTo("market") }
                )
            }
        }

        // Today's Farming Advice
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GeoSurface),
            border = BorderStroke(1.dp, GeoCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Eco,
                        contentDescription = "Advisory",
                        tint = GeoPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Today's AI Advisory",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = GeoPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "High relative humidity (88%) and cloudy skies create conditions ripe for fungal outbreaks like Early Blight on Tomato. Delay scheduled pesticide sprays until tomorrow's showers have cleared to avoid chemical runoff.",
                    fontSize = 12.sp,
                    color = GeoTextMedium,
                    lineHeight = 17.sp
                )
            }
        }

        // Browse Subsidies & Schemes Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(GeoTertiary.copy(alpha = 0.15f))
                .border(1.dp, GeoTertiary, RoundedCornerShape(20.dp))
                .clickable { onNavigateTo("schemes") }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(GeoTertiary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Stars,
                    contentDescription = "Schemes",
                    tint = GeoPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Browse Subsidies & Schemes",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = GeoTextDark
                )
                Text(
                    text = "PM-KISAN, crop insurance, solar pump subsidies...",
                    fontSize = 11.sp,
                    color = GeoTextMedium
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Go",
                tint = GeoSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun GridDataCard(
    title: String,
    value: String,
    caption: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(120.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = GeoSurface),
        border = BorderStroke(1.dp, GeoCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = GeoPrimary
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(GeoPrimary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = GeoPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            
            Column {
                Text(
                    text = value,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoTextDark
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = caption.uppercase(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = GeoSecondary,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ServiceCard(
    title: String,
    desc: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = GeoSurface),
        border = BorderStroke(1.dp, GeoCardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = GeoTextDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(4.dp))
            Text(desc, fontSize = 10.sp, color = GeoSecondary, lineHeight = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ==========================================
// CROP DISEASE SCANNER SCREEN
// ==========================================
@Composable
fun DiseaseScannerScreen(
    viewModel: MainViewModel,
    onLeafSelected: (SimulatedLeaf) -> Unit
) {
    val diseaseHistory by viewModel.diseaseReports.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftFarmBg)
            .padding(16.dp)
    ) {
        // Upper banner
        Text("AI Crop Disease Scanner", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ForestGreenPrimary)
        Text("Select a crop leaf to simulate scanner and analyze health parameters using Gemini AI", fontSize = 12.sp, color = Color.Gray)

        Spacer(modifier = Modifier.height(16.dp))

        // Scrollable Crops list representing the 10 supported crops
        Text("Select Plant Leaf to Scan", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(viewModel.simulatedLeaves) { leaf ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardLeafBg)
                        .border(1.dp, Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable { onLeafSelected(leaf) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Simulated Leaf Scan Icon
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ForestGreenPrimary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Eco,
                            contentDescription = leaf.cropName,
                            tint = ForestGreenPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(leaf.cropName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(WarningAmber.copy(alpha = 0.15f))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(leaf.expectedDisease, color = WarningAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(leaf.description, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Default.Camera, contentDescription = "Scan", tint = ForestGreenPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // History
        if (diseaseHistory.isNotEmpty()) {
            Text("Recent Scans History", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(diseaseHistory) { report ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardLeafBg)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Done", tint = ForestGreenPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${report.cropName}: ${report.diseaseName}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Severity: ${report.severity}% | Confidence: ${(report.confidence * 100).toInt()}%", fontSize = 10.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// CROP DISEASE SCANNER DETAIL SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiseaseScannerDetailScreen(
    viewModel: MainViewModel,
    leaf: SimulatedLeaf?,
    onBack: () -> Unit
) {
    val isAnalyzing by viewModel.isAnalyzingDisease.collectAsStateWithLifecycle()
    val report by viewModel.currentDiagnosis.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${leaf?.cropName ?: "Crop"} Health Diagnosis", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForestGreenPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SoftFarmBg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isAnalyzing) {
                Spacer(modifier = Modifier.height(100.dp))
                CircularProgressIndicator(color = ForestGreenPrimary)
                Spacer(modifier = Modifier.height(16.dp))
                Text("Analyzing leaf symptoms...", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ForestGreenPrimary)
                Text("Querying Gemini AI Model for diagnosis report...", fontSize = 12.sp, color = Color.Gray)
            } else if (report != null) {
                val rep = report!!

                // Severity Circular gauge indicator
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .padding(8.dp)
                        .drawBehind {
                            drawArc(
                                color = Color.LightGray.copy(alpha = 0.5f),
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = Stroke(width = 12.dp.toPx())
                            )
                            drawArc(
                                color = if (rep.severity < 30) HealthyGreen else if (rep.severity < 60) WarningAmber else AlertRed,
                                startAngle = 135f,
                                sweepAngle = (rep.severity / 100f) * 270f,
                                useCenter = false,
                                style = Stroke(width = 12.dp.toPx())
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${rep.severity}%", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Text("Infection Severity", fontSize = 10.sp, color = Color.Gray)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Core details card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Eco, contentDescription = null, tint = ForestGreenPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(rep.cropName, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDark)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Detected: ${rep.diseaseName}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = AlertRed
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "AgriVision AI Diagnosis Confidence: ${(rep.confidence * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Treatments
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Nature, contentDescription = null, tint = HealthyGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Organic / Eco-friendly Treatment", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = HealthyGreen)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(rep.organicSolutions, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Healing, contentDescription = null, tint = EarthBrown)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Chemical / Pesticide Recommendations", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = EarthBrown)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(rep.treatment, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Analyze Another Plant Leaf", color = Color.White)
                }
            } else {
                Text("Failed to diagnose leaf symptoms.", color = AlertRed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ==========================================
// AI YIELD PREDICTOR SCREEN
// ==========================================
@Composable
fun YieldPredictorScreen(viewModel: MainViewModel) {
    val isPredicting by viewModel.isPredictingYield.collectAsStateWithLifecycle()
    val predictions by viewModel.yieldPredictions.collectAsStateWithLifecycle()

    var cropType by remember { mutableStateOf("Wheat") }
    var soilHealth by remember { mutableStateOf("Clay Loam - High Nitrogen") }
    var rainfall by remember { mutableStateOf("600") }
    var temp by remember { mutableStateOf("28") }
    var humidity by remember { mutableStateOf("65") }
    var fertilizer by remember { mutableStateOf("Urea 50kg/acre, SSP 30kg/acre") }
    var irrigationHistory by remember { mutableStateOf("Drip - Once in 4 days") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftFarmBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("AI Crop Yield Predictor", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ForestGreenPrimary)
        Text("Estimate your harvest productivity using local parameters analyzed by our ML models", fontSize = 12.sp, color = Color.Gray)

        Spacer(modifier = Modifier.height(16.dp))

        // Form Card
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CardLeafBg),
            elevation = CardDefaults.cardElevation(2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Input Farm Parameters", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = cropType,
                    onValueChange = { cropType = it },
                    label = { Text("Crop Type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = soilHealth,
                    onValueChange = { soilHealth = it },
                    label = { Text("Soil Health Profile") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = rainfall,
                        onValueChange = { rainfall = it },
                        label = { Text("Rainfall (mm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = temp,
                        onValueChange = { temp = it },
                        label = { Text("Temp (°C)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = fertilizer,
                    onValueChange = { fertilizer = it },
                    label = { Text("Fertilizers Used") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = irrigationHistory,
                    onValueChange = { irrigationHistory = it },
                    label = { Text("Irrigation Regimen") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val rainVal = rainfall.toIntOrNull() ?: 600
                        val tempVal = temp.toIntOrNull() ?: 28
                        val humVal = humidity.toIntOrNull() ?: 65
                        viewModel.predictYield(cropType, soilHealth, rainVal, tempVal, humVal, fertilizer, irrigationHistory)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("predict_yield_btn")
                ) {
                    if (isPredicting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        Text("Calculate Estimated Yield", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Predictions List
        Text("Yield Estimation History", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
        Spacer(modifier = Modifier.height(8.dp))

        if (predictions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No predictions yet. Fill form and calculate yield.", color = Color.Gray, fontSize = 12.sp)
            }
        } else {
            predictions.forEach { pred ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(pred.cropType, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ForestGreenPrimary)
                            Spacer(modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(HealthyGreen.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Confidence: ${pred.confidenceScore}%", color = HealthyGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ESTIMATED TOTAL YIELD", fontSize = 10.sp, color = Color.Gray)
                                Text(pred.estimatedYield, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("EXPECTED HARVEST DATE", fontSize = 10.sp, color = Color.Gray)
                                Text(pred.expectedHarvestDate, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("AI Agronomic Advice", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = EarthBrown)
                        Text(pred.suggestions, fontSize = 12.sp, color = Color.DarkGray, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}

// ==========================================
// SMART IRRIGATION AND SOIL SCREEN
// ==========================================
@Composable
fun IrrigationAndSoilScreen(viewModel: MainViewModel) {
    val soilRecords by viewModel.soilHealthRecords.collectAsStateWithLifecycle()
    val irrigationSchedules by viewModel.irrigationSchedules.collectAsStateWithLifecycle()

    var showSoilDialog by remember { mutableStateOf(false) }
    var showIrrigationDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftFarmBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Soil & Smart Irrigation", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ForestGreenPrimary)
                Text("Track soil metrics and keep plants hydrated with water conservation planning", fontSize = 11.sp, color = Color.Gray)
            }
            IconButton(onClick = { showIrrigationDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Schedule", tint = ForestGreenPrimary)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick overview cards
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { showSoilDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = EarthBrown),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("add_soil_record_btn")
            ) {
                Icon(Icons.Default.Spa, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log Soil Test", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { showIrrigationDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("add_irrigation_btn")
            ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Schedule Water", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section: Soil health status
        Text("Latest Soil Parameters", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
        Spacer(modifier = Modifier.height(8.dp))

        if (soilRecords.isEmpty()) {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CardLeafBg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No soil reports logged yet.", fontSize = 13.sp, color = Color.Gray)
                    TextButton(onClick = { showSoilDialog = true }) {
                        Text("Add first Soil Report", color = ForestGreenPrimary)
                    }
                }
            }
        } else {
            val record = soilRecords.first()
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardLeafBg),
                elevation = CardDefaults.cardElevation(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Soil pH Level", fontSize = 10.sp, color = Color.Gray)
                            Text("${record.ph}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = EarthBrown)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Moisture", fontSize = 10.sp, color = Color.Gray)
                            Text("${record.moisture}%", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = InfoBlue)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Organic Carbon", fontSize = 10.sp, color = Color.Gray)
                            Text("${record.organicCarbon}%", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = HealthyGreen)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Nitrogen (N)", fontSize = 10.sp, color = Color.Gray)
                            Text("${record.nitrogen} ppm", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Phosphorus (P)", fontSize = 10.sp, color = Color.Gray)
                            Text("${record.phosphorus} ppm", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Potassium (K)", fontSize = 10.sp, color = Color.Gray)
                            Text("${record.potassium} ppm", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("AI Fertilizer Advisory", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ForestGreenPrimary)
                    Text(record.recommendation, fontSize = 12.sp, color = Color.DarkGray, lineHeight = 16.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section: Irrigation planner schedules
        Text("Smart Irrigation Schedules", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
        Spacer(modifier = Modifier.height(8.dp))

        if (irrigationSchedules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No upcoming schedules. Create one optimized for weather forecasts.", color = Color.Gray, fontSize = 12.sp)
            }
        } else {
            irrigationSchedules.forEach { sched ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = sched.isCompleted,
                            onCheckedChange = { viewModel.toggleIrrigationStatus(sched.id, sched.isCompleted) }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row {
                                Text(sched.cropType, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(InfoBlue.copy(alpha = 0.12f))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(sched.waterQuantity, color = InfoBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text("Scheduled: ${sched.scheduleDate} | Method: ${sched.method}", fontSize = 11.sp, color = Color.Gray)
                            if (sched.notes.isNotBlank()) {
                                Text(sched.notes, fontSize = 11.sp, color = Color.DarkGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Sub Dialog: Log Soil Test Report ---
    if (showSoilDialog) {
        Dialog(onDismissRequest = { showSoilDialog = false }) {
            var inputPh by remember { mutableStateOf("6.4") }
            var inputN by remember { mutableStateOf("140") }
            var inputP by remember { mutableStateOf("28") }
            var inputK by remember { mutableStateOf("180") }
            var inputC by remember { mutableStateOf("0.45") }
            var inputMoisture by remember { mutableStateOf("32") }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardLeafBg)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("Record Soil Test", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = EarthBrown)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = inputPh,
                        onValueChange = { inputPh = it },
                        label = { Text("pH Level") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row {
                        OutlinedTextField(
                            value = inputN,
                            onValueChange = { inputN = it },
                            label = { Text("Nitrogen (N) ppm") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(
                            value = inputP,
                            onValueChange = { inputP = it },
                            label = { Text("Phosphorus (P) ppm") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row {
                        OutlinedTextField(
                            value = inputK,
                            onValueChange = { inputK = it },
                            label = { Text("Potassium (K) ppm") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(
                            value = inputC,
                            onValueChange = { inputC = it },
                            label = { Text("Organic Carbon %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = inputMoisture,
                        onValueChange = { inputMoisture = it },
                        label = { Text("Soil Moisture %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showSoilDialog = false }, modifier = Modifier.weight(1f)) {
                            Text("Cancel", color = Color.Gray)
                        }
                        Button(
                            onClick = {
                                val ph = inputPh.toDoubleOrNull() ?: 6.4
                                val n = inputN.toIntOrNull() ?: 140
                                val p = inputP.toIntOrNull() ?: 28
                                val k = inputK.toIntOrNull() ?: 180
                                val c = inputC.toDoubleOrNull() ?: 0.45
                                val m = inputMoisture.toDoubleOrNull() ?: 32.0
                                viewModel.submitSoilHealth(ph, n, p, k, c, m)
                                showSoilDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Text("Save Report")
                        }
                    }
                }
            }
        }
    }

    // --- Sub Dialog: Smart Irrigation Scheduler ---
    if (showIrrigationDialog) {
        Dialog(onDismissRequest = { showIrrigationDialog = false }) {
            var crop by remember { mutableStateOf("Wheat") }
            var date by remember { mutableStateOf("2026-07-21") }
            var qty by remember { mutableStateOf("12,000 Liters") }
            var method by remember { mutableStateOf("Drip Irrigation") }
            var note by remember { mutableStateOf("Pre-emptive watering based on high tomorrow temperatures.") }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardLeafBg)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("Schedule Smart Irrigation", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ForestGreenPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = crop,
                        onValueChange = { crop = it },
                        label = { Text("Crop Type") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Schedule Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Water Volume Needed") },
                        placeholder = { Text("e.g. 15,000 Liters") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = method,
                        onValueChange = { method = it },
                        label = { Text("Irrigation Method") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Advisory Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showIrrigationDialog = false }, modifier = Modifier.weight(1f)) {
                            Text("Cancel", color = Color.Gray)
                        }
                        Button(
                            onClick = {
                                viewModel.addIrrigationSchedule(crop, date, qty, method, note)
                                showIrrigationDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Text("Save Schedule")
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// WEATHER INTELLIGENCE SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherIntelligenceScreen(
    viewModel: MainViewModel,
    profile: FarmerProfile,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Weather Intelligence", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForestGreenPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SoftFarmBg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Main Live Advisory
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardLeafBg)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Today's Weather Advisory", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ForestGreenPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Rain of 14mm is predicted in your village (${profile.village}) starting around 2:00 PM. High winds up to 18 km/h may blow from West direction. Please avoid scheduled fertilizer application or pesticides sprays as they will wash out completely.",
                        fontSize = 13.sp,
                        color = Color.DarkGray,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Forecast lists
            Text("7-Day Agricultural Forecast", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))

            val forecastDays = listOf(
                Quadruple("Mon", "32°C / 24°C", "Heavy Rain", "Avoid spraying, safe for sowing"),
                Quadruple("Tue", "30°C / 23°C", "Showers", "Dewater clay fields"),
                Quadruple("Wed", "31°C / 24°C", "Partly Cloudy", "Best day for weeding"),
                Quadruple("Thu", "33°C / 25°C", "Sunny Clear", "Spraying recommended"),
                Quadruple("Fri", "34°C / 26°C", "Sunny Hot", "Schedule drip irrigation"),
                Quadruple("Sat", "34°C / 26°C", "Sunny Dry", "Excellent day to harvest"),
                Quadruple("Sun", "32°C / 25°C", "Overcast", "Harvest sowed grains")
            )

            forecastDays.forEach { (day, temp, desc, advisory) ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(day, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f), color = EarthBrown)
                        Column(modifier = Modifier.weight(2f)) {
                            Text(temp, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(desc, fontSize = 11.sp, color = Color.Gray)
                        }
                        Column(modifier = Modifier.weight(3f), horizontalAlignment = Alignment.End) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ForestGreenPrimary.copy(alpha = 0.1f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(advisory, color = ForestGreenPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// MARKET PRICE SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketPriceScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Live Mandi Market Prices", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForestGreenPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SoftFarmBg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Live Prices list
            Text("Nearby Markets & Mandis (Live)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))

            val prices = listOf(
                MandiPrice("Wheat", "Pune Mandi", "₹2,650 / Quintal", "+₹40", true),
                MandiPrice("Cotton", "Nagpur Mandi", "₹7,200 / Quintal", "-₹150", false),
                MandiPrice("Rice (Basmati)", "Mandi No. 1", "₹6,800 / Quintal", "+₹110", true),
                MandiPrice("Tomato", "Nashik APMC", "₹1,800 / Quintal", "+₹200", true),
                MandiPrice("Potato", "Mumbai APMC", "₹2,100 / Quintal", "Stable", true)
            )

            prices.forEach { price ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.5f)) {
                            Text(price.cropName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(price.mandiName, fontSize = 11.sp, color = Color.Gray)
                        }
                        Column(modifier = Modifier.weight(1.5f), horizontalAlignment = Alignment.End) {
                            Text(price.rate, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (price.isUp) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                    contentDescription = null,
                                    tint = if (price.isUp) HealthyGreen else AlertRed,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(price.trend, color = if (price.isUp) HealthyGreen else AlertRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Simple Canvas Chart representing price trends
            Text("AI Predicted Price Trend (Wheat)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardLeafBg),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val width = size.width
                        val height = size.height

                        // Draw Grid Lines
                        val gridLines = 4
                        for (i in 0..gridLines) {
                            val y = (height / gridLines) * i
                            drawLine(
                                color = Color.LightGray.copy(alpha = 0.3f),
                                start = Offset(0f, y),
                                end = Offset(width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Coordinates for Trend Line
                        val points = listOf(
                            Offset(width * 0.1f, height * 0.8f),
                            Offset(width * 0.3f, height * 0.72f),
                            Offset(width * 0.5f, height * 0.65f),
                            Offset(width * 0.7f, height * 0.45f),
                            Offset(width * 0.9f, height * 0.3f)
                        )

                        val path = Path().apply {
                            moveTo(points[0].x, points[0].y)
                            for (i in 1 until points.size) {
                                lineTo(points[i].x, points[i].y)
                            }
                        }

                        // Draw price curve line
                        drawPath(
                            path = path,
                            color = ForestGreenPrimary,
                            style = Stroke(width = 3.dp.toPx())
                        )

                        // Draw highlight points
                        points.forEach { pt ->
                            drawCircle(
                                color = WarmGoldAccent,
                                radius = 5.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                    // Legend Overlay
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("May", fontSize = 10.sp, color = Color.Gray)
                        Text("Jun", fontSize = 10.sp, color = Color.Gray)
                        Text("Jul (Today)", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        Text("Aug (AI)", fontSize = 10.sp, color = ForestGreenPrimary, fontWeight = FontWeight.Bold)
                        Text("Sep (AI)", fontSize = 10.sp, color = ForestGreenPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==========================================
// AI FARM ASSISTANT CHATBOT SCREEN
// ==========================================
@Composable
fun ChatbotScreen(viewModel: MainViewModel) {
    val history by viewModel.chatbotHistory.collectAsStateWithLifecycle()
    val isChatLoading by viewModel.isChatLoading.collectAsStateWithLifecycle()

    var chatText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftFarmBg)
    ) {
        // Chat Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestGreenPrimary)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("AgriVision AI Assistant", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    Text("Powered by Google Gemini AI • Multilingual", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { viewModel.clearChat() }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat", tint = Color.White)
                }
            }
        }

        // Chat messages box
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            reverseLayout = false
        ) {
            items(history) { msg ->
                ChatBubble(msg = msg)
            }
            if (isChatLoading) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.LightGray.copy(alpha = 0.3f))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Assistant is thinking...", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }

        // Input bottom row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = chatText,
                onValueChange = { chatText = it },
                placeholder = { Text("Ask about crops, soils, subsidies...", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (chatText.isNotBlank()) {
                        viewModel.sendChatMessage(chatText)
                        chatText = ""
                    }
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ForestGreenPrimary)
                    .testTag("chat_send_button")
            ) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White)
            }
        }
    }
}

@Composable
fun ChatBubble(msg: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (msg.isUser) 16.dp else 0.dp,
                        bottomEnd = if (msg.isUser) 0.dp else 16.dp
                    )
                )
                .background(if (msg.isUser) ForestGreenPrimary else Color.White)
                .border(1.dp, if (msg.isUser) ForestGreenPrimary else Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(12.dp)
                .widthIn(max = 280.dp)
        ) {
            Text(
                text = msg.text,
                color = if (msg.isUser) Color.White else TextDark,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

// ==========================================
// GOVERNMENT SCHEMES COMPOSABLE
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GovernmentSchemesScreen(onBack: () -> Unit) {
    val schemes = listOf(
        SchemeInfo("Pradhan Mantri Kisan Samman Nidhi (PM-KISAN)", "Direct income support of ₹6,000 per year in three equal installments to all landholding farmer families.", "Eligible: All landholding farmers. Documents required: Aadhaar, Land record proof, bank account details."),
        SchemeInfo("Pradhan Mantri Fasal Bima Yojana (Crop Insurance)", "Yield insurance scheme offering cover against natural calamities, pests, and local losses at minimal premium.", "Eligible: Sowing food, oilseeds, and horticultural crops. Premium caps: 1.5% - 2.0%."),
        SchemeInfo("Agricultural Machinery Subsidy Scheme", "Financial assistance of 40% - 80% to purchase modern machinery like Solar Water pumps, rotavators, tractors.", "Eligible: Priority to small/marginal farmers, women farmers, SC/ST groups."),
        SchemeInfo("Kisan Credit Card (KCC) Loan Scheme", "Short-term credit lines with low-interest rates (4% effective) to meet cultivation expenses.", "Eligible: Cultivator owners, joint liability groups, tenant farmers.")
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Government Schemes & Subsidies", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ForestGreenPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SoftFarmBg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            schemes.forEach { sch ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardLeafBg)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Stars, contentDescription = null, tint = WarningAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(sch.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextDark)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(sch.description, fontSize = 12.sp, color = Color.DarkGray, lineHeight = 16.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SoftFarmBg)
                                .padding(10.dp)
                        ) {
                            Text(sch.eligibility, fontSize = 11.sp, color = EarthBrown, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

// Data Helper Classes
data class MandiPrice(
    val cropName: String,
    val mandiName: String,
    val rate: String,
    val trend: String,
    val isUp: Boolean
)

data class SchemeInfo(
    val title: String,
    val description: String,
    val eligibility: String
)

data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
