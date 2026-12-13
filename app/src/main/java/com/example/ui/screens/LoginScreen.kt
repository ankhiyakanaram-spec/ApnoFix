package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.RegisteredCustomerProfile
import com.example.sim.DetectedSimOption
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
    lookedUpProfile: RegisteredCustomerProfile? = null,
    isLookingUpProfile: Boolean = false,
    onPhoneChangedForLookup: (String) -> Unit = {},
    onLoginSubmit: (name: String, phone: String, address: String, simVerified: Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var address by remember { mutableStateOf(initialAddress) }
    var simVerified by remember { mutableStateOf(initialPhone.isNotBlank()) }
    var allowManualEntry by remember { mutableStateOf(false) }
    var detectedSimChoices by remember { mutableStateOf<List<DetectedSimOption>>(emptyList()) }
    var simStatusMessage by remember { mutableStateOf("Tap 'Select SIM Number' to auto-fetch your mobile number") }
    var formError by remember { mutableStateOf<String?>(null) }

    var hasEditedName by remember { mutableStateOf(false) }
    var hasEditedAddress by remember { mutableStateOf(false) }
    var lastLookupPhone10 by remember { mutableStateOf("") }
    var lastAppliedMatchSignature by remember { mutableStateOf("") }

    val currentPhone10 = remember(phone) { SimPhoneDetector.last10Digits(phone) }
    val isRegisteredProfileMatched = lookedUpProfile != null &&
        currentPhone10.length == 10 &&
        lookedUpProfile.phone10 == currentPhone10

    LaunchedEffect(currentPhone10) {
        if (currentPhone10.length == 10) {
            if (lastLookupPhone10 != currentPhone10) {
                if (lastLookupPhone10.isNotBlank()) {
                    if (!hasEditedName) name = ""
                    if (!hasEditedAddress) address = ""
                    hasEditedName = false
                    hasEditedAddress = false
                    lastAppliedMatchSignature = ""
                }
                lastLookupPhone10 = currentPhone10
                onPhoneChangedForLookup(currentPhone10)
            }
        } else if (lastLookupPhone10.isNotBlank()) {
            lastLookupPhone10 = ""
            lastAppliedMatchSignature = ""
            onPhoneChangedForLookup("")
        }
    }

    LaunchedEffect(lookedUpProfile, currentPhone10) {
        val match = lookedUpProfile ?: return@LaunchedEffect
        if (currentPhone10.length == 10 && match.phone10 == currentPhone10) {
            val signature = "${match.phone10}|${match.name}|${match.address}"
            if (signature != lastAppliedMatchSignature) {
                if (!hasEditedName && match.name.isNotBlank()) {
                    name = match.name
                }
                if (!hasEditedAddress && match.address.isNotBlank()) {
                    address = match.address
                }
                lastAppliedMatchSignature = signature
                formError = null
            }
        }
    }

    fun applyDetectedSimChoices(options: List<DetectedSimOption>) {
        when {
            options.size == 1 -> {
                val chosen = options.first()
                phone = chosen.formattedPhone
                simVerified = true
                allowManualEntry = false
                simStatusMessage = "Mobile number detected from ${chosen.slotLabel}"
                formError = null
            }
            options.size > 1 -> {
                detectedSimChoices = options
                simStatusMessage = "Multiple SIM numbers found — please select your SIM."
                formError = null
            }
            else -> {
                allowManualEntry = true
                simVerified = false
                phone = SimPhoneDetector.last10Digits(phone)
                simStatusMessage = "Is SIM me number saved nahi hai — apna 10-digit mobile number type karein."
            }
        }
    }

    val simPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (SimPhoneDetector.hasSimReadPermission(context)) {
            applyDetectedSimChoices(SimPhoneDetector.readDeviceSimNumbers(context))
        } else {
            allowManualEntry = true
            simVerified = false
            phone = SimPhoneDetector.last10Digits(phone)
            simStatusMessage = "SIM permission denied — neeche apna 10-digit mobile number manually type karein."
        }
    }

    fun tryNativeSimFallback(promptPermission: Boolean) {
        if (SimPhoneDetector.hasSimReadPermission(context)) {
            applyDetectedSimChoices(SimPhoneDetector.readDeviceSimNumbers(context))
        } else if (promptPermission) {
            simStatusMessage = "Checking device SIM (Steps 2 & 3)..."
            simPermissionLauncher.launch(SimPhoneDetector.requiredSimReadPermissions())
        } else {
            allowManualEntry = false
            simStatusMessage = "Tap 'Select SIM Number' to detect your mobile number."
        }
    }

    var shouldPromptPermissionOnHintCancel by remember { mutableStateOf(false) }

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
                    allowManualEntry = false
                    simStatusMessage = "Mobile number verified from device SIM"
                    formError = null
                    return@rememberLauncherForActivityResult
                }
            } catch (_: Exception) {
            }
        }
        tryNativeSimFallback(promptPermission = shouldPromptPermissionOnHintCancel)
    }

    fun triggerSimAutoFetch(promptPermissionIfNeeded: Boolean = true) {
        allowManualEntry = false
        if (activity != null) {
            shouldPromptPermissionOnHintCancel = promptPermissionIfNeeded
            simStatusMessage = "Opening SIM phone number selector..."
            SimPhoneDetector.requestGooglePhoneNumberHint(
                activity = activity,
                onIntentReady = { request -> phoneHintLauncher.launch(request) },
                onUnavailable = {
                    tryNativeSimFallback(promptPermission = promptPermissionIfNeeded)
                }
            )
        } else if (promptPermissionIfNeeded) {
            tryNativeSimFallback(promptPermission = true)
        }
    }

    LaunchedEffect(Unit) {
        if (phone.isBlank() && activity != null) {
            triggerSimAutoFetch(promptPermissionIfNeeded = false)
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

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { raw ->
                                if (allowManualEntry) {
                                    val digitsOnly = raw.filter { it.isDigit() }
                                    phone = if (digitsOnly.length > 10) digitsOnly.takeLast(10) else digitsOnly
                                    simVerified = false
                                    formError = null
                                }
                            },
                            readOnly = !allowManualEntry,
                            label = {
                                Text(if (allowManualEntry) "10-Digit Mobile Number" else "Mobile Number (SIM Auto-Detect)")
                            },
                            placeholder = {
                                Text(if (allowManualEntry) "e.g. 9829112233" else "Tap to select SIM number")
                            },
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
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_phone_input")
                        )
                        if (!allowManualEntry) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { triggerSimAutoFetch(promptPermissionIfNeeded = true) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { triggerSimAutoFetch(promptPermissionIfNeeded = true) },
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

                    if (isLookingUpProfile && currentPhone10.length == 10) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ApnoCobalt
                            )
                            Text(
                                text = "Registered profile check ho raha hai...",
                                style = MaterialTheme.typography.bodySmall,
                                color = ApnoCobalt
                            )
                        }
                    } else if (isRegisteredProfileMatched) {
                        Surface(
                            color = StatusAvailableBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_autofill_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Profile Auto-Filled",
                                    tint = StatusAvailable,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Registered account mila — Naam aur Pata auto-fill ho gaya hai. Aap chahein to neeche badal sakte hain.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusAvailable,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            hasEditedName = true
                            formError = null
                        },
                        label = { Text("Full Name (Aapka Naam)") },
                        placeholder = { Text("e.g. Ramesh Kumar") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        trailingIcon = {
                            if (name.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        name = ""
                                        hasEditedName = true
                                        formError = null
                                    }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear Name")
                                }
                            }
                        },
                        supportingText = if (isRegisteredProfileMatched) {
                            { Text("Auto-filled hai — zarurat ho to naam badal sakte hain") }
                        } else null,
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
                            hasEditedAddress = true
                            formError = null
                        },
                        label = { Text("Village / Ward Address (Pata)") },
                        placeholder = { Text("e.g. Ward 4, Near Main Chowk, Nokhra") },
                        leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        trailingIcon = {
                            if (address.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        address = ""
                                        hasEditedAddress = true
                                        formError = null
                                    }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear Address")
                                }
                            }
                        },
                        supportingText = if (isRegisteredProfileMatched) {
                            { Text("Auto-filled hai — zarurat ho to pata badal sakte hain") }
                        } else null,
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
                            val digits = SimPhoneDetector.last10Digits(phone)
                            when {
                                digits.length != 10 -> {
                                    formError = "Please enter or select a valid 10-digit mobile number."
                                    if (!allowManualEntry) {
                                        triggerSimAutoFetch(promptPermissionIfNeeded = true)
                                    }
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

    if (detectedSimChoices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { detectedSimChoices = emptyList() },
            title = { Text("Select Your SIM Number") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    detectedSimChoices.forEach { simOption ->
                        OutlinedButton(
                            onClick = {
                                phone = simOption.formattedPhone
                                simVerified = true
                                allowManualEntry = false
                                simStatusMessage = "Mobile number detected from ${simOption.slotLabel}"
                                formError = null
                                detectedSimChoices = emptyList()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(simOption.slotLabel, style = MaterialTheme.typography.labelSmall)
                                Text(simOption.formattedPhone, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detectedSimChoices = emptyList() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
