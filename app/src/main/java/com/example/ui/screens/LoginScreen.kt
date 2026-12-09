package com.example.ui.screens

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sim.SimPhoneCandidate
import com.example.sim.SimPhoneDetector
import com.example.ui.theme.ApnoCobalt
import com.example.ui.theme.ApnoCobaltDark
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.google.android.gms.auth.api.identity.Identity

@Composable
fun LoginScreen(
    initialName: String,
    initialPhone: String,
    initialAddress: String,
    onLoginSubmit: (name: String, phone: String, address: String, simVerified: Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var address by remember { mutableStateOf(initialAddress) }
    var simVerified by remember { mutableStateOf(initialPhone.isNotBlank()) }
    var simCandidates by remember { mutableStateOf<List<SimPhoneCandidate>>(emptyList()) }
    var simStatusMessage by remember { mutableStateOf("Select your device SIM mobile number below") }
    var formError by remember { mutableStateOf<String?>(null) }

    val phoneHintLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val detected = Identity.getSignInClient(context).getPhoneNumberFromIntent(result.data)
                val clean = SimPhoneDetector.normalizeIndianPhone(detected)
                if (clean.isNotBlank()) {
                    phone = clean
                    simVerified = true
                    simStatusMessage = "Mobile number verified from device SIM"
                    formError = null
                    return@rememberLauncherForActivityResult
                }
            } catch (_: Exception) {
            }
        }
        val subs = SimPhoneDetector.readActiveSimNumbers(context)
        if (subs.isNotEmpty()) {
            simCandidates = subs
            phone = subs.first().number
            simVerified = true
            simStatusMessage = "Detected ${subs.size} SIM number(s) from device"
        } else {
            simStatusMessage = "Please select your device SIM number below (manual typing disabled)."
        }
    }

    val readPhonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val subs = SimPhoneDetector.readActiveSimNumbers(context)
            if (subs.isNotEmpty()) {
                simCandidates = subs
                phone = subs.first().number
                simVerified = true
                simStatusMessage = "SIM auto-detected (${subs.first().carrierLabel})"
            } else if (activity != null) {
                SimPhoneDetector.requestGooglePhoneNumberHint(
                    activity = activity,
                    onIntentReady = { phoneHintLauncher.launch(it) },
                    onUnavailable = {
                        simStatusMessage = "No SIM number found on this device. Insert an active SIM card."
                    }
                )
            }
        } else {
            simStatusMessage = "SIM permission needed to verify your device phone number."
        }
    }

    fun triggerSimAutoFetch() {
        val subs = SimPhoneDetector.readActiveSimNumbers(context)
        if (subs.isNotEmpty()) {
            simCandidates = subs
            phone = subs.first().number
            simVerified = true
            simStatusMessage = "SIM auto-detected (${subs.first().carrierLabel})"
            return
        }
        if (activity != null) {
            simStatusMessage = "Opening SIM phone number selector..."
            SimPhoneDetector.requestGooglePhoneNumberHint(
                activity = activity,
                onIntentReady = { request -> phoneHintLauncher.launch(request) },
                onUnavailable = {
                    if (!SimPhoneDetector.hasReadPhoneNumbersPermission(context)) {
                        readPhonePermissionLauncher.launch(Manifest.permission.READ_PHONE_NUMBERS)
                    } else {
                        simStatusMessage = "Unable to detect SIM number. Ensure SIM card is active."
                    }
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        if (phone.isBlank()) {
            val subs = SimPhoneDetector.readActiveSimNumbers(context)
            if (subs.isNotEmpty()) {
                simCandidates = subs
                phone = subs.first().number
                simVerified = true
                simStatusMessage = "SIM auto-detected (${subs.first().carrierLabel})"
            } else if (activity != null) {
                simStatusMessage = "Opening SIM phone number selector..."
                SimPhoneDetector.requestGooglePhoneNumberHint(
                    activity = activity,
                    onIntentReady = { phoneHintLauncher.launch(it) },
                    onUnavailable = {
                        simStatusMessage = "Tap 'Select SIM Number' to auto-fetch your mobile number."
                    }
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFEEF3FF), MaterialTheme.colorScheme.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier.size(96.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_apnofix_logo),
                    contentDescription = "ApnoFix Logo",
                    modifier = Modifier.padding(10.dp),
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "ApnoFix Login",
                style = MaterialTheme.typography.headlineMedium,
                color = ApnoCobaltDark,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Village Electric, Plumbing, CCTV & Architect Booking",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = if (simVerified) StatusAvailableBg else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (simVerified) Icons.Filled.VerifiedUser else Icons.Filled.SimCard,
                                contentDescription = "SIM Verification Status",
                                tint = if (simVerified) StatusAvailable else ApnoCobalt,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = simStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (simVerified) StatusAvailable else ApnoCobaltDark,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (simCandidates.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            simCandidates.forEach { candidate ->
                                FilterChip(
                                    selected = phone == candidate.number,
                                    onClick = {
                                        phone = candidate.number
                                        simVerified = true
                                    },
                                    label = { Text("${candidate.carrierLabel}: ${candidate.number}") }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mobile Number (SIM Only)") },
                            placeholder = { Text("Tap to select SIM number") },
                            leadingIcon = {
                                Icon(Icons.Filled.PhoneAndroid, contentDescription = null)
                            },
                            trailingIcon = {
                                if (simVerified) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "SIM Verified",
                                        tint = StatusAvailable
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_phone_input")
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { triggerSimAutoFetch() }
                        )
                    }

                    OutlinedButton(
                        onClick = { triggerSimAutoFetch() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detect_sim_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.SimCard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (simVerified) "Change SIM Number" else "Select SIM Number")
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            formError = null
                        },
                        label = { Text("Full Name (Aapka Naam)") },
                        placeholder = { Text("e.g. Ramesh Kumar") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_name_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = {
                            address = it
                            formError = null
                        },
                        label = { Text("Village / Ward Address (Pata)") },
                        placeholder = { Text("e.g. Ward 4, Near Main Chowk, Nokhra") },
                        leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_address_input")
                    )

                    AnimatedVisibility(visible = formError != null) {
                        Text(
                            text = formError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Button(
                        onClick = {
                            val digits = phone.filter { it.isDigit() }
                            when {
                                digits.length < 10 -> {
                                    formError = "Please select your SIM mobile number first."
                                    triggerSimAutoFetch()
                                }
                                name.trim().length < 2 -> formError = "Please enter your full name."
                                address.trim().length < 4 -> formError = "Please enter your village / ward address."
                                else -> {
                                    val normalized = SimPhoneDetector.normalizeIndianPhone(digits)
                                    onLoginSubmit(name.trim(), normalized, address.trim(), simVerified)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_submit_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApnoCobalt)
                    ) {
                        Text(
                            text = "Continue to ApnoFix",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(id = R.string.powered_by),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
