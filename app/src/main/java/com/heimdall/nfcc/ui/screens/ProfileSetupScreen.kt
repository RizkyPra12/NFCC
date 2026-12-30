package com.heimdall.nfcc.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.model.BasicInfo
import com.heimdall.nfcc.model.User
import com.heimdall.nfcc.ui.components.PolicyDocuments
import com.heimdall.nfcc.ui.components.PolicySheetContent
import com.heimdall.nfcc.ui.motion.DefaultEffectsSpring
import com.heimdall.nfcc.ui.motion.expressivePressBounce
import com.heimdall.nfcc.ui.theme.NfccButtonOlive
import com.heimdall.nfcc.ui.theme.NfccLightPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val USERNAME_ERROR_MSG = "Nama pengguna harus minimal 3 karakter tanpa spasi"
private const val AGE_ERROR_MSG = "Usia minimal untuk menggunakan NFCC adalah 13 tahun"
private val CORAL_ERROR = Color(0xFFF28B72)
private val GENDER_OPTIONS = listOf("Laki-laki", "Perempuan", "Lainnya")

/**
 * Onboarding `Atur Profil` screen shown when a signed-in user's
 * `registeredUsers/<uid>/username` is missing or blank.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileSetupScreen(
    onProfileComplete: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val auth = remember { FirebaseAuth.getInstance() }
    val currentUser = auth.currentUser
    val uid = currentUser?.uid.orEmpty()

    var usernameInput by remember { mutableStateOf("") }
    var usernameTouched by remember { mutableStateOf(false) }
    var nickname by remember {
        mutableStateOf(
            currentUser?.displayName?.trim()?.takeIf { it.isNotEmpty() }.orEmpty()
        )
    }
    var dateOfBirthMillis by remember { mutableStateOf<Long?>(null) }
    var dateOfBirthText by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedGender by remember { mutableStateOf("Laki-laki") }
    var acceptedPolicies by remember { mutableStateOf(false) }
    var activePolicySheet by remember { mutableStateOf<PolicySheetContent?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val errorColor = if (isDark) CORAL_ERROR else MaterialTheme.colorScheme.error
    val pillButtonContainer = if (isDark) NfccButtonOlive else NfccLightPrimary
    val pillButtonContent = Color.White

    // Prefill nickname from RTDB basicInfo/name if available
    LaunchedEffect(uid) {
        if (uid.isNotBlank() && nickname.isBlank()) {
            FirebaseDatabase.getInstance().reference
                .child("registeredUsers")
                .child(uid)
                .child("basicInfo")
                .child("name")
                .get()
                .addOnSuccessListener { snap ->
                    val existingName = snap.getValue(String::class.java)?.trim().orEmpty()
                    if (existingName.isNotEmpty() && nickname.isBlank()) {
                        nickname = existingName
                    }
                }
        }
    }

    val cleanUsername = usernameInput.trimStart('@')
    val isUsernameValid = cleanUsername.length >= 3 && cleanUsername.none { it.isWhitespace() }
    val showUsernameError = usernameTouched && !isUsernameValid

    val isAgeValid = dateOfBirthMillis?.let { isAtLeast13YearsOld(it) } ?: false

    val maxSelectableMillis = remember {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.add(Calendar.YEAR, -13)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        cal.timeInMillis
    }

    val dateFormatter = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    val fieldShape = RoundedCornerShape(16.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        errorBorderColor = errorColor,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        errorLabelColor = errorColor,
        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary
    )

    fun submitProfile() {
        if (isSaving) return
        focusManager.clearFocus()
        usernameTouched = true

        if (uid.isBlank()) {
            errorText = "Sesi login tidak ditemukan. Login ulang dulu."
            return
        }
        if (!isUsernameValid) {
            errorText = USERNAME_ERROR_MSG
            return
        }
        val cleanNickname = nickname.trim()
        if (cleanNickname.isEmpty()) {
            errorText = "Nama panggilan tidak boleh kosong."
            return
        }
        val dobMillis = dateOfBirthMillis
        if (dobMillis == null || dateOfBirthText.isBlank()) {
            errorText = "Pilih tanggal lahir kamu dulu."
            return
        }
        if (!isAtLeast13YearsOld(dobMillis)) {
            errorText = AGE_ERROR_MSG
            return
        }
        if (!acceptedPolicies) {
            errorText = "Centang persetujuan kebijakan dulu sebelum lanjut."
            return
        }

        errorText = null
        isSaving = true

        val normalizedUsername = cleanUsername
        val updates = mapOf(
            "userId" to uid,
            "username" to normalizedUsername,
            "basicInfo" to mapOf(
                "name" to cleanNickname,
                "dateOfBirth" to dateOfBirthText,
                "gender" to selectedGender
            ),
            "onlineStatus" to true,
            "lastSeenTimestamp" to ServerValue.TIMESTAMP
        )

        FirebaseDatabase.getInstance().reference
            .child("registeredUsers")
            .child(uid)
            .updateChildren(updates)
            .addOnSuccessListener {
                AppMemoryCache.cacheCurrentUser(
                    uid,
                    User(
                        userId = uid,
                        username = normalizedUsername,
                        basicInfo = BasicInfo(
                            name = cleanNickname,
                            dateOfBirth = dateOfBirthText,
                            gender = selectedGender
                        ),
                        onlineStatus = true
                    )
                )
                FirebaseRepository.activeUid = uid
                isSaving = false
                onProfileComplete()
            }
            .addOnFailureListener { err ->
                isSaving = false
                errorText = err.localizedMessage ?: "Profil gagal disimpan. Coba lagi bentar."
            }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dateOfBirthMillis ?: maxSelectableMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= maxSelectableMillis
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pickerState.selectedDateMillis
                        if (selected != null) {
                            if (isAtLeast13YearsOld(selected)) {
                                dateOfBirthMillis = selected
                                dateOfBirthText = dateFormatter.format(Date(selected))
                                errorText = null
                                showDatePicker = false
                            } else {
                                errorText = AGE_ERROR_MSG
                                showDatePicker = false
                            }
                        } else {
                            showDatePicker = false
                        }
                    }
                ) {
                    Text(
                        text = "Pilih",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(
                        text = "Batal",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        ) {
            DatePicker(state = pickerState)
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
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "NFCC",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Atur Profil",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 33.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Lengkapi profil singkat kamu sebelum mulai pakai NFCC.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { raw ->
                                usernameInput = raw.removePrefix("@")
                                usernameTouched = true
                                errorText = null
                            },
                            label = { Text("Nama Pengguna") },
                            placeholder = { Text("contoh_user") },
                            prefix = {
                                Text(
                                    text = "@",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showUsernameError) {
                                        errorColor
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            },
                            isError = showUsernameError,
                            supportingText = {
                                AnimatedVisibility(visible = showUsernameError) {
                                    Text(
                                        text = USERNAME_ERROR_MSG,
                                        color = errorColor,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = !isSaving,
                            shape = fieldShape,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = nickname,
                            onValueChange = {
                                nickname = it
                                errorText = null
                            },
                            label = { Text("Nama Panggilan") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Badge,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            singleLine = true,
                            enabled = !isSaving,
                            shape = fieldShape,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (dateOfBirthMillis == null) showDatePicker = true
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Clickable Tanggal Lahir field opening Material 3 DatePickerDialog (13+)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = dateOfBirthText,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Tanggal Lahir") },
                                placeholder = { Text("Pilih tanggal lahir") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                singleLine = true,
                                enabled = !isSaving,
                                shape = fieldShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable(enabled = !isSaving) {
                                        focusManager.clearFocus()
                                        showDatePicker = true
                                    }
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "Jenis Kelamin",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                        ) {
                            GENDER_OPTIONS.forEachIndexed { index, option ->
                                val selected = selectedGender == option
                                val shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    GENDER_OPTIONS.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                ToggleButton(
                                    checked = selected,
                                    onCheckedChange = {
                                        if (!isSaving) {
                                            selectedGender = option
                                            errorText = null
                                        }
                                    },
                                    enabled = !isSaving,
                                    shapes = shapes,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val primaryLinkColor = MaterialTheme.colorScheme.primary
                        val consentAnnotated = remember(primaryLinkColor) {
                            val linkStyle = TextLinkStyles(
                                style = SpanStyle(
                                    color = primaryLinkColor,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = TextDecoration.Underline
                                )
                            )
                            buildAnnotatedString {
                                append("Saya setuju dengan ")
                                withLink(
                                    LinkAnnotation.Clickable(
                                        tag = "tos",
                                        styles = linkStyle,
                                        linkInteractionListener = {
                                            activePolicySheet = PolicyDocuments.termsOfService
                                        }
                                    )
                                ) { append("Ketentuan Layanan") }
                                append(", ")
                                withLink(
                                    LinkAnnotation.Clickable(
                                        tag = "guidelines",
                                        styles = linkStyle,
                                        linkInteractionListener = {
                                            activePolicySheet = PolicyDocuments.communityGuidelines
                                        }
                                    )
                                ) { append("Panduan Komunitas") }
                                append(", dan ")
                                withLink(
                                    LinkAnnotation.Clickable(
                                        tag = "privacy",
                                        styles = linkStyle,
                                        linkInteractionListener = {
                                            activePolicySheet = PolicyDocuments.privacyPolicy
                                        }
                                    )
                                ) { append("Kebijakan Privasi") }
                                append(".")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = acceptedPolicies,
                                onCheckedChange = {
                                    acceptedPolicies = it
                                    errorText = null
                                },
                                enabled = !isSaving
                            )
                            Text(
                                text = consentAnnotated,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AnimatedVisibility(
                            visible = !errorText.isNullOrBlank(),
                            enter = fadeIn(DefaultEffectsSpring),
                            exit = fadeOut(DefaultEffectsSpring)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = errorText.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = { submitProfile() },
                            enabled = !isSaving && acceptedPolicies,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = pillButtonContainer,
                                contentColor = pillButtonContent,
                                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .expressivePressBounce(0.97f)
                        ) {
                            AnimatedContent(
                                targetState = isSaving,
                                transitionSpec = {
                                    fadeIn(DefaultEffectsSpring) togetherWith fadeOut(DefaultEffectsSpring)
                                },
                                label = "profileSetupSaving"
                            ) { loading ->
                                if (loading) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        LoadingIndicator(
                                            color = pillButtonContent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Menyimpan...",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Lanjutkan",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isAgeValid || dateOfBirthMillis == null) {
                        "Minimal usia 13 tahun sesuai panduan komunitas NFCC."
                    } else {
                        AGE_ERROR_MSG
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!isAgeValid && dateOfBirthMillis != null) {
                        errorColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
        }
    }

    val sheetContent = activePolicySheet
    if (sheetContent != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activePolicySheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sheetContent.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { activePolicySheet = null }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup"
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = sheetContent.body,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun isAtLeast13YearsOld(birthDateUtcMillis: Long): Boolean {
    val birth = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = birthDateUtcMillis
    }
    val today = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    var age = today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
    val monthDiff = today.get(Calendar.MONTH) - birth.get(Calendar.MONTH)
    val dayDiff = today.get(Calendar.DAY_OF_MONTH) - birth.get(Calendar.DAY_OF_MONTH)
    if (monthDiff < 0 || (monthDiff == 0 && dayDiff < 0)) {
        age--
    }
    return age >= 13
}
