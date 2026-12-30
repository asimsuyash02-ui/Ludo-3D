package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.onGoogleSignInClicked
import java.util.Calendar

private enum class EntryView { MENU, LOGIN, REGISTER, GUEST }
private enum class OtpChannel(val label: String) { EMAIL("Email"), PHONE("Phone") }

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onGuestContinue: (name: String, dob: String, gender: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentView by remember { mutableStateOf(EntryView.MENU) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentView != EntryView.MENU) {
        feedbackBanner = null
        currentView = EntryView.MENU
    }

    fun launchGoogleSignIn() {
        isGoogleLoading = true
        feedbackBanner = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                isGoogleLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isGoogleLoading = false
                feedbackBanner = msg
            },
            onAuthCancelled = {
                isGoogleLoading = false
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (currentView) {
                EntryView.MENU -> {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hero_boards_1798608882566)
                    } else null

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(26.dp)),
                    ) {
                        AsyncImage(
                            model = R.drawable.img_hero_boards_1798608882566,
                            contentDescription = "Ludo and Snakes & Ladders boards",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9.5f),
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Choose how you'd like to start playing",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(26.dp))

                    // 1. Login
                    EntryOptionCard(
                        icon = Icons.Rounded.Login,
                        title = "Login",
                        subtitle = "Google Play, Email, or Phone OTP",
                        highlighted = true,
                        tag = "entry_login_button",
                        onClick = { feedbackBanner = null; currentView = EntryView.LOGIN },
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Registration (Coming Soon)
                    EntryOptionCard(
                        icon = Icons.Rounded.PersonAdd,
                        title = "Register",
                        subtitle = "Coming Soon • New account signup",
                        highlighted = false,
                        badge = "Coming Soon",
                        tag = "entry_register_button",
                        onClick = { feedbackBanner = null; currentView = EntryView.REGISTER },
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // 3. Play as Guest
                    EntryOptionCard(
                        icon = Icons.Rounded.SportsEsports,
                        title = "Play as Guest",
                        subtitle = "Name, DOB & Gender • Instant play",
                        highlighted = false,
                        tag = "entry_guest_button",
                        onClick = { feedbackBanner = null; currentView = EntryView.GUEST },
                    )
                }

                EntryView.LOGIN -> {
                    SubPageHeader(title = "Login") {
                        feedbackBanner = null
                        currentView = EntryView.MENU
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    GooglePrimaryButton(
                        label = "Login with Google Play",
                        loading = isGoogleLoading,
                        onClick = { launchGoogleSignIn() },
                    )

                    Spacer(modifier = Modifier.height(18.dp))
                    OrDivider("or verify with OTP")
                    Spacer(modifier = Modifier.height(16.dp))

                    OtpVerificationForm(
                        showProfileFields = false,
                        actionLabel = "Send OTP",
                        onSubmitNotice = { notice -> feedbackBanner = notice },
                    )

                    feedbackBanner?.let { NoticeCard(it) }
                }

                EntryView.REGISTER -> {
                    SubPageHeader(title = "Register") {
                        feedbackBanner = null
                        currentView = EntryView.MENU
                    }
                    Spacer(modifier = Modifier.height(36.dp))
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp),
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Coming Soon!",
                                style = MaterialTheme.typography.displaySmall,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Email & Phone OTP account registration is coming in a future update. For now, jump in right away with Google Play Login or Play as Guest!",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            GooglePrimaryButton(
                                label = "Continue with Google Play",
                                loading = isGoogleLoading,
                                onClick = { launchGoogleSignIn() },
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { currentView = EntryView.GUEST },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                            ) {
                                Text("Play as Guest Instead")
                            }
                        }
                    }
                }

                EntryView.GUEST -> {
                    SubPageHeader(title = "Play as Guest") {
                        feedbackBanner = null
                        currentView = EntryView.MENU
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    GuestForm(
                        onContinue = { name, dob, gender ->
                            onGuestContinue(name, dob, gender)
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EntryOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    tag: String,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        tonalElevation = if (highlighted) 4.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (highlighted) 0.dp else 1.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp),
            )
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (highlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SubPageHeader(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(text = title, style = MaterialTheme.typography.headlineLarge)
    }
}

@Composable
private fun GooglePrimaryButton(label: String, loading: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag("google_sign_in_button"),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Connecting…", style = MaterialTheme.typography.titleMedium)
        } else {
            Icon(Icons.Rounded.AccountCircle, null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun OrDivider(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = "  $text  ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun OtpVerificationForm(
    showProfileFields: Boolean,
    actionLabel: String,
    onSubmitNotice: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("Male") }
    var channel by remember { mutableStateOf(OtpChannel.EMAIL) }
    var contact by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showProfileFields) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                label = { Text("Full Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            DobPickerField(dob = dob, onSelect = { dob = it })
            GenderSelector(selected = gender, onSelect = { gender = it })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = channel == OtpChannel.EMAIL,
                onClick = { channel = OtpChannel.EMAIL; contact = ""; error = null },
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Rounded.Email, null, Modifier.size(18.dp)) },
            )
            FilterChip(
                selected = channel == OtpChannel.PHONE,
                onClick = { channel = OtpChannel.PHONE; contact = ""; error = null },
                label = { Text("Phone") },
                leadingIcon = { Icon(Icons.Rounded.Phone, null, Modifier.size(18.dp)) },
            )
        }

        OutlinedTextField(
            value = contact,
            onValueChange = { contact = it; error = null },
            label = { Text(if (channel == OtpChannel.EMAIL) "Email Address" else "Phone Number (+country code)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (channel == OtpChannel.EMAIL) KeyboardType.Email else KeyboardType.Phone
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = otpCode,
            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
            label = { Text("OTP Code (6 digits)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedButton(
            onClick = {
                if (showProfileFields && name.isBlank()) {
                    error = "Please enter your name."
                } else if (showProfileFields && dob.isBlank()) {
                    error = "Please select your date of birth."
                } else if (channel == OtpChannel.EMAIL && !contact.contains("@")) {
                    error = "Please enter a valid email address."
                } else if (channel == OtpChannel.PHONE && contact.length < 8) {
                    error = "Please enter a valid phone number."
                } else {
                    error = null
                    onSubmitNotice(
                        "${channel.label} OTP delivery is not yet enabled on this Firebase project. " +
                            "Enable ${if (channel == OtpChannel.PHONE) "Phone Auth" else "Email OTP / Link"} in your Firebase Console, " +
                            "or continue now using Google Play Sign-In (for online rooms) or Play as Guest."
                    )
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(actionLabel, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun GuestForm(onContinue: (name: String, dob: String, gender: String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("Male") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Jump straight into Pass & Play and Bot matches — no OTP required.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(30); error = null },
            label = { Text("Your Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("guest_name_input"),
        )
        DobPickerField(dob = dob, onSelect = { dob = it; error = null })
        GenderSelector(selected = gender, onSelect = { gender = it })

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                when {
                    name.isBlank() -> error = "Please enter your name."
                    dob.isBlank() -> error = "Please select your date of birth."
                    else -> onContinue(name.trim(), dob, gender)
                }
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("guest_continue_button"),
        ) {
            Icon(Icons.Rounded.SportsEsports, null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Continue as Guest", style = MaterialTheme.typography.titleMedium)
        }
        NoticeCard(
            "Guest profiles can play Bots, Pass & Play, and preview Play Online. Live cross-device Play With Friends rooms require Google Sign-In on this Firebase backend (Anonymous Auth is disabled)."
        )
    }
}

@Composable
private fun DobPickerField(dob: String, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    val openPicker = {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, year, month, day ->
                onSelect("%02d/%02d/%04d".format(day, month + 1, year))
            },
            cal.get(Calendar.YEAR) - 18,
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }
    OutlinedTextField(
        value = dob,
        onValueChange = {},
        readOnly = true,
        label = { Text("Date of Birth") },
        placeholder = { Text("DD/MM/YYYY") },
        trailingIcon = {
            IconButton(onClick = openPicker) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick date of birth")
            }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { openPicker() },
    )
}

@Composable
private fun GenderSelector(selected: String, onSelect: (String) -> Unit) {
    Column {
        Text("Gender", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Male", "Female", "Other").forEach { option ->
                FilterChip(
                    selected = selected == option,
                    onClick = { onSelect(option) },
                    label = { Text(option) },
                )
            }
        }
    }
}

@Composable
private fun NoticeCard(text: String) {
    Spacer(modifier = Modifier.height(12.dp))
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(
                Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
