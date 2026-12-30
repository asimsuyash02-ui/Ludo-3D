package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.VibrationLevel
import com.example.ui.components.VibrationLevelSelector

private const val INSTAGRAM_URL = "https://www.instagram.com/asim.suyash/"
private const val FEEDBACK_EMAIL = "asimsuyash04@gmail.com"

@Composable
fun ProfileScreen(
    displayName: String,
    isSignedIn: Boolean,
    email: String?,
    guestDob: String = "",
    guestGender: String = "",
    darkMode: Boolean,
    soundEnabled: Boolean,
    vibrationLevel: VibrationLevel = VibrationLevel.MODERATE,
    ludoWins: Int,
    ludoPlayed: Int,
    snakesWins: Int,
    snakesPlayed: Int,
    onSaveDisplayName: (String) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onSelectVibration: (VibrationLevel) -> Unit = {},
    onSignInRequested: () -> Unit,
    onSignOutRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var nameInput by remember(displayName) { mutableStateOf(displayName) }

    fun openInstagram() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(INSTAGRAM_URL))
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open Instagram link", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendFeedbackEmail() {
        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$FEEDBACK_EMAIL")
            putExtra(Intent.EXTRA_SUBJECT, "Ludo & Ladders Feedback / Issue Report")
        }
        runCatching {
            context.startActivity(Intent.createChooser(mailIntent, "Send Feedback"))
        }.onFailure {
            Toast.makeText(context, "Email: $FEEDBACK_EMAIL", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Text(
                text = "Profile & Settings",
                style = MaterialTheme.typography.displayMedium,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Account / Guest Header
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Text(
                                text = displayName.take(1).uppercase().ifBlank { "P" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = displayName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = when {
                                    isSignedIn -> email ?: "Signed in with Google Play"
                                    guestDob.isNotBlank() && guestGender.isNotBlank() ->
                                        "Guest • $guestGender • DOB: $guestDob"
                                    else -> "Guest profile"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isSignedIn) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it.take(30) },
                                label = { Text("Display Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { if (nameInput.isNotBlank()) onSaveDisplayName(nameInput.trim()) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(54.dp),
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Lifetime Stats
            Text("Match Statistics", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                StatCard(
                    title = "Ludo",
                    wins = ludoWins,
                    played = ludoPlayed,
                    accent = Color(0xFFD93B3B),
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Snakes & Ladders",
                    wins = snakesWins,
                    played = snakesPlayed,
                    accent = Color(0xFF249354),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Appearance & Tabletop Feel
            Text("Display & Sound", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    SettingSwitchRow(
                        icon = { Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary) },
                        title = "AMOLED Dark Mode",
                        subtitle = "Pure black background to save battery",
                        checked = darkMode,
                        onCheckedChange = onToggleDarkMode,
                        tag = "amoled_dark_mode_toggle",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingSwitchRow(
                        icon = { Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = MaterialTheme.colorScheme.primary) },
                        title = "Sound Effects",
                        subtitle = "Dice rolls, leaving base, hops & victory",
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound,
                        tag = "sound_toggle",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Vibration, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Vibration", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Choose Off, Low, Moderate, or High",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        VibrationLevelSelector(
                            selected = vibrationLevel,
                            onSelect = onSelectVibration,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Community & Feedback Links
            Text("Connect & Feedback", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_instagram_button")
                            .clickable { openInstagram() }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        InstagramGlyph(modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Instagram", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "@asim.suyash",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = "Open Instagram profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_feedback_email_button")
                            .clickable { sendFeedbackEmail() }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Icon(
                                Icons.Rounded.Email,
                                contentDescription = "Feedback email",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Feedback / Report Issue", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = FEEDBACK_EMAIL,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = "Email feedback",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            if (isSignedIn) {
                OutlinedButton(
                    onClick = onSignOutRequested,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            } else {
                Button(
                    onClick = onSignInRequested,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_sign_in_button"),
                ) {
                    Icon(Icons.Rounded.AccountCircle, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Login / Switch Account")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        icon()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun InstagramGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp))) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5)),
                start = Offset(0f, h),
                end = Offset(w, 0f),
            ),
        )
        val pad = w * 0.20f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, h - pad * 2f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
            style = Stroke(width = w * 0.07f),
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.145f,
            center = Offset(w / 2f, h / 2f),
            style = Stroke(width = w * 0.07f),
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.042f,
            center = Offset(w * 0.675f, h * 0.325f),
        )
    }
}

@Composable
private fun StatCard(
    title: String,
    wins: Int,
    played: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("$wins", style = MaterialTheme.typography.displayMedium, color = accent)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SportsEsports, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Wins • $played played",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
