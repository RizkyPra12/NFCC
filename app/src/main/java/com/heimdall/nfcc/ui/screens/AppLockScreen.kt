package com.heimdall.nfcc.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.heimdall.nfcc.core.AppLockManager
import com.heimdall.nfcc.main.activities.MainActivity
import com.heimdall.nfcc.ui.theme.NfccButtonOlive
import com.heimdall.nfcc.ui.theme.NfccDarkPrimaryAccent
import com.heimdall.nfcc.ui.theme.NfccLightPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val PIN_LENGTH = 4

@Composable
fun AppLockScreen(
    activity: MainActivity,
    onUnlocked: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val biometricEnabled = remember { AppLockManager.isBiometricEnabled(context) }
    val fragmentActivity = remember(activity, context) {
        findFragmentActivity(activity) ?: findFragmentActivity(context)
    }
    val canPromptBiometric = biometricEnabled && fragmentActivity != null
    val biometricFallbackNote = biometricEnabled && fragmentActivity == null

    var usePinOnly by remember(canPromptBiometric) { mutableStateOf(!canPromptBiometric) }
    var pin by remember { mutableStateOf("") }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var lockoutSeconds by remember { mutableIntStateOf(AppLockManager.getRemainingLockoutSeconds(context)) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val lockBadgeColor = if (isDark) NfccButtonOlive else NfccLightPrimary
    val accentLime = if (isDark) NfccDarkPrimaryAccent else NfccLightPrimary

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds = AppLockManager.getRemainingLockoutSeconds(context)
        }
    }

    fun triggerBiometric() {
        val host = fragmentActivity
        if (host == null) {
            usePinOnly = true
            errorMessage = "Biometrik butuh FragmentActivity. Pakai PIN kamu dulu."
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt = BiometricPrompt(
                host,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        AppLockManager.markUnlocked()
                        onUnlocked()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                        ) {
                            errorMessage = errString.toString()
                        }
                    }

                    override fun onAuthenticationFailed() {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Buka Kunci NFCC")
                .setSubtitle("Pindai biometrik kamu untuk lanjut")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            prompt.authenticate(info)
        } catch (_: Exception) {
            usePinOnly = true
            errorMessage = "Biometrik lagi gak tersedia. Pakai PIN kamu dulu."
        }
    }

    LaunchedEffect(canPromptBiometric) {
        if (canPromptBiometric && lockoutSeconds == 0) {
            delay(200L)
            triggerBiometric()
        }
    }

    fun submitPin(candidate: String) {
        if (isVerifying || lockoutSeconds > 0 || candidate.length < PIN_LENGTH) return
        isVerifying = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                AppLockManager.verifyPin(context, candidate)
            }
            isVerifying = false
            if (ok) {
                errorMessage = null
                pin = ""
                onUnlocked()
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                shakeTrigger += 1
                val remaining = AppLockManager.getRemainingLockoutSeconds(context)
                lockoutSeconds = remaining
                errorMessage = if (remaining > 0) {
                    "Terlalu banyak percobaan. Coba lagi dalam ${remaining}d."
                } else {
                    "PIN salah. Silakan coba lagi."
                }
                pin = ""
            }
        }
    }

    val isLockedOut = lockoutSeconds > 0
    val hasError = !errorMessage.isNullOrBlank()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (!usePinOnly && canPromptBiometric) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LockEmblemBadge(badgeColor = lockBadgeColor)

                    Spacer(modifier = Modifier.height(26.dp))

                    Text(
                        text = "NFCC Terkunci",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Pindai biometrik kamu",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(48.dp))

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            triggerBiometric()
                        },
                        enabled = !isLockedOut,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(116.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = "Pindai biometrik",
                                tint = accentLime,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = hasError,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 18.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        errorMessage = null
                        usePinOnly = true
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "Gunakan PIN Saja",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 48.dp)
                ) {
                    LockEmblemBadge(badgeColor = lockBadgeColor)

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "NFCC Terkunci",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isLockedOut) {
                            "Terlalu banyak percobaan. Tunggu ${lockoutSeconds}d"
                        } else {
                            "Ketik 4 digit PIN"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (biometricFallbackNote) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = accentLime,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Mode PIN aktif (biometrik tidak tersedia di sesi ini)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    PinIndicatorDots(
                        enteredLength = pin.length,
                        totalLength = PIN_LENGTH,
                        isError = hasError || isLockedOut,
                        activeColor = accentLime,
                        shakeTrigger = shakeTrigger
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier.height(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasError) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                PinKeypadGrid(
                    enabled = !isLockedOut && !isVerifying,
                    showBiometricKey = canPromptBiometric,
                    accentTint = accentLime,
                    onDigit = { digit ->
                        if (pin.length < PIN_LENGTH && !isVerifying) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            errorMessage = null
                            val next = pin + digit
                            pin = next
                            if (next.length == PIN_LENGTH) {
                                submitPin(next)
                            }
                        }
                    },
                    onBackspace = {
                        if (pin.isNotEmpty() && !isVerifying) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pin = pin.dropLast(1)
                            errorMessage = null
                        }
                    },
                    onBiometricClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        errorMessage = null
                        usePinOnly = false
                        triggerBiometric()
                    }
                )
            }
        }
    }
}

/**
 * PIN setup screen (`Atur PIN`).
 * Launched from `SettingsTab` to configure or update the 4-digit PBKDF2 app lock PIN.
 */
@Composable
fun SetupPinScreen(
    onBack: () -> Unit,
    onPinSaved: () -> Unit = onBack
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val accentLime = if (isDark) NfccDarkPrimaryAccent else NfccLightPrimary
    val biometricAvailable = remember { AppLockManager.isBiometricAvailable(context) }

    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isConfirmStep by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var biometricChecked by remember { mutableStateOf(AppLockManager.isBiometricEnabled(context)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }

    val activePin = if (isConfirmStep) confirmPin else firstPin

    fun savePinAndFinish(finalPin: String) {
        if (isSaving) return
        isSaving = true
        scope.launch {
            withContext(Dispatchers.Default) {
                AppLockManager.setupPin(context, finalPin, biometricChecked)
            }
            isSaving = false
            onPinSaved()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Atur PIN",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = when {
                        isSaving -> "Menyimpan PIN..."
                        isConfirmStep -> "Konfirmasi 4 digit PIN"
                        else -> "Pilih 4 digit PIN"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(24.dp))

                PinIndicatorDots(
                    enteredLength = activePin.length,
                    totalLength = PIN_LENGTH,
                    isError = !errorMessage.isNullOrBlank(),
                    activeColor = accentLime,
                    shakeTrigger = shakeTrigger
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier.height(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Biometric unlock toggle card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = accentLime,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Buka Kunci dengan\nBiometrik",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    lineHeight = 22.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Switch(
                            checked = biometricChecked,
                            onCheckedChange = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                biometricChecked = checked
                            },
                            enabled = biometricAvailable && !isSaving,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = accentLime,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = Color.Transparent,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                    }
                }
            }

            PinKeypadGrid(
                enabled = !isSaving,
                showBiometricKey = false,
                accentTint = accentLime,
                onDigit = { digit ->
                    if (isSaving) return@PinKeypadGrid
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    errorMessage = null
                    if (!isConfirmStep) {
                        if (firstPin.length < PIN_LENGTH) {
                            val next = firstPin + digit
                            firstPin = next
                            if (next.length == PIN_LENGTH) {
                                isConfirmStep = true
                            }
                        }
                    } else {
                        if (confirmPin.length < PIN_LENGTH) {
                            val next = confirmPin + digit
                            confirmPin = next
                            if (next.length == PIN_LENGTH) {
                                if (next == firstPin) {
                                    savePinAndFinish(next)
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    shakeTrigger += 1
                                    errorMessage = "PIN tidak cocok. Ulangi dari awal."
                                    firstPin = ""
                                    confirmPin = ""
                                    isConfirmStep = false
                                }
                            }
                        }
                    }
                },
                onBackspace = {
                    if (isSaving) return@PinKeypadGrid
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    errorMessage = null
                    if (isConfirmStep) {
                        if (confirmPin.isNotEmpty()) {
                            confirmPin = confirmPin.dropLast(1)
                        } else {
                            isConfirmStep = false
                        }
                    } else if (firstPin.isNotEmpty()) {
                        firstPin = firstPin.dropLast(1)
                    }
                },
                onBiometricClick = {}
            )
        }
    }
}

@Composable
private fun LockEmblemBadge(badgeColor: Color) {
    Surface(
        shape = CircleShape,
        color = badgeColor,
        shadowElevation = 6.dp,
        modifier = Modifier.size(96.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = "NFCC Terkunci",
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
private fun PinIndicatorDots(
    enteredLength: Int,
    totalLength: Int,
    isError: Boolean,
    activeColor: Color,
    shakeTrigger: Int = 0
) {
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            for (delta in listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(durationMillis = 36))
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
    ) {
        repeat(totalLength) { index ->
            val filled = index < enteredLength
            val dotSize by animateDpAsState(
                targetValue = if (filled) 20.dp else 16.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "pinDotSize"
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    isError && filled -> MaterialTheme.colorScheme.error
                    filled -> activeColor
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "pinDotColor"
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    isError -> MaterialTheme.colorScheme.error
                    filled -> activeColor
                    else -> MaterialTheme.colorScheme.outline
                },
                label = "pinDotBorder"
            )

            Box(
                modifier = Modifier.size(22.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(dotColor)
                        .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
                )
            }
        }
    }
}

@Composable
private fun PinKeypadGrid(
    enabled: Boolean,
    showBiometricKey: Boolean,
    accentTint: Color,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometricClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    ) {
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { digit ->
                    PinDigitButton(
                        label = digit,
                        enabled = enabled,
                        onClick = { onDigit(digit) }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(26.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBiometricKey) {
                TactileKeypadCircle(
                    enabled = enabled,
                    onClick = onBiometricClick
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = "Gunakan Biometrik",
                        tint = accentTint,
                        modifier = Modifier.size(32.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(76.dp))
            }

            PinDigitButton(
                label = "0",
                enabled = enabled,
                onClick = { onDigit("0") }
            )

            TactileKeypadCircle(
                enabled = enabled,
                onClick = onBackspace
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = "Hapus",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun PinDigitButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    TactileKeypadCircle(
        enabled = enabled,
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium
            ),
            color = if (enabled) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            }
        )
    }
}

@Composable
private fun TactileKeypadCircle(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "keypadPressScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed && enabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "keypadPressColor"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = bgColor,
        modifier = Modifier
            .size(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

private fun findFragmentActivity(context: Context?): FragmentActivity? {
    var current = context
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}
