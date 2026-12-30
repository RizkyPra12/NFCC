package com.heimdall.nfcc.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.heimdall.nfcc.security.NativeCryptoBridge
import java.security.SecureRandom
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.heimdall.nfcc.core.AppLogger
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.model.BasicInfo
import com.heimdall.nfcc.model.User
import com.heimdall.nfcc.ui.motion.DefaultEffectsSpring
import com.heimdall.nfcc.ui.motion.SpatialIntOffsetSpring
import com.heimdall.nfcc.ui.motion.expressivePressBounce
import com.heimdall.nfcc.ui.theme.NfccButtonOlive
import com.heimdall.nfcc.ui.theme.NfccLightPrimary
import kotlinx.coroutines.launch

private const val GOOGLE_WEB_CLIENT_ID =
    "855337328856-u18k582udtfp7j0qohdfp7uaasjtlr8m.apps.googleusercontent.com"

private enum class AuthView {
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD
}

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var currentView by remember { mutableStateOf(AuthView.LOGIN) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var isResetLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var successText by remember { mutableStateOf<String?>(null) }

    val isBusy = isEmailLoading || isGoogleLoading || isResetLoading
    val auth = remember { FirebaseAuth.getInstance() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val pillButtonContainer = if (isDark) NfccButtonOlive else NfccLightPrimary
    val pillButtonContent = Color.White

    BackHandler(enabled = currentView != AuthView.LOGIN && !isBusy) {
        currentView = AuthView.LOGIN
        errorText = null
        successText = null
    }

    fun switchView(target: AuthView) {
        if (isBusy) return
        focusManager.clearFocus()
        currentView = target
        errorText = null
        successText = null
    }

    fun ensureGoogleUserProfile(uid: String, displayName: String?, emailFallback: String?) {
        val userRef = FirebaseDatabase.getInstance().reference
            .child("registeredUsers")
            .child(uid)

        userRef.get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    val resolvedName = displayName?.trim()?.takeIf { it.isNotEmpty() }
                        ?: emailFallback?.substringBefore("@")?.takeIf { it.isNotBlank() }
                        ?: "NFCC Member"
                    val profile = mapOf(
                        "userId" to uid,
                        "username" to "",
                        "basicInfo" to mapOf(
                            "name" to resolvedName,
                            "dateOfBirth" to "",
                            "gender" to ""
                        ),
                        "onlineStatus" to true,
                        "lastSeenTimestamp" to ServerValue.TIMESTAMP
                    )
                    userRef.updateChildren(profile)
                        .addOnCompleteListener {
                            AppMemoryCache.cacheCurrentUser(
                                uid,
                                User(
                                    userId = uid,
                                    username = "",
                                    basicInfo = BasicInfo(name = resolvedName),
                                    onlineStatus = true
                                )
                            )
                            FirebaseRepository.activeUid = uid
                            isGoogleLoading = false
                            onAuthenticated()
                        }
                } else {
                    FirebaseRepository.activeUid = uid
                    AppMemoryCache.ensureUser(uid)
                    isGoogleLoading = false
                    onAuthenticated()
                }
            }
            .addOnFailureListener {
                FirebaseRepository.activeUid = uid
                AppMemoryCache.ensureUser(uid)
                isGoogleLoading = false
                onAuthenticated()
            }
    }

    fun startGoogleSignIn() {
        if (isBusy) return
        focusManager.clearFocus()
        errorText = null
        successText = null
        isGoogleLoading = true

        val activityContext = findActivity(context) ?: context

        scope.launch {
            try {
                val rawNonceBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
                val hashedNonce = NativeCryptoBridge.nativeSha256Hex(rawNonceBytes)
                val googleIdOption = GetSignInWithGoogleOption.Builder(GOOGLE_WEB_CLIENT_ID)
                    .setNonce(hashedNonce)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )
                val credential = result.credential

                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val firebaseCredential = GoogleAuthProvider.getCredential(
                        googleIdTokenCredential.idToken,
                        null
                    )
                    auth.signInWithCredential(firebaseCredential)
                        .addOnSuccessListener { authResult ->
                            val user = authResult.user
                            val uid = user?.uid
                            if (uid.isNullOrBlank()) {
                                isGoogleLoading = false
                                errorText = "ID akun tidak ditemukan."
                                return@addOnSuccessListener
                            }
                            ensureGoogleUserProfile(
                                uid = uid,
                                displayName = user.displayName ?: googleIdTokenCredential.displayName,
                                emailFallback = user.email ?: googleIdTokenCredential.id
                            )
                        }
                        .addOnFailureListener { err ->
                            isGoogleLoading = false
                            errorText = err.localizedMessage ?: "Gagal login dengan Google."
                        }
                } else {
                    isGoogleLoading = false
                    errorText = "Kredensial tidak didukung."
                }
            } catch (_: GetCredentialCancellationException) {
                isGoogleLoading = false
                errorText = null
            } catch (_: NoCredentialException) {
                isGoogleLoading = false
                errorText = "Tidak ada akun Google di perangkat ini. Login pakai email aja."
            } catch (_: GoogleIdTokenParsingException) {
                isGoogleLoading = false
                errorText = "Token Google tidak valid."
            } catch (e: GetCredentialException) {
                isGoogleLoading = false
                errorText = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Google Sign-In belum tersedia di perangkat ini."
            } catch (e: Exception) {
                isGoogleLoading = false
                errorText = mapFirebaseAuthError(e, "Login Google gagal.")
            }
        }
    }

    fun submitLogin() {
        if (isBusy) return
        focusManager.clearFocus()
        val cleanEmail = email.trim()

        if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            errorText = "Format email belum valid."
            return
        }
        if (password.length < 6) {
            errorText = "Password minimal 6 karakter."
            return
        }

        errorText = null
        successText = null
        isEmailLoading = true

        auth.signInWithEmailAndPassword(cleanEmail, password)
            .addOnSuccessListener { result ->
                result.user?.uid?.let { uid ->
                    FirebaseRepository.activeUid = uid
                    AppMemoryCache.ensureUser(uid)
                }
                isEmailLoading = false
                AppLogger.action("Auth", "login ok")
                onAuthenticated()
            }
            .addOnFailureListener { err ->
                isEmailLoading = false
                AppLogger.warn("Auth", "login fail: ${err::class.java.simpleName}")
                errorText = mapFirebaseAuthError(err, "Login gagal. Cek lagi email dan password kamu.")
            }
    }

    fun submitRegister() {
        if (isBusy) return
        focusManager.clearFocus()
        val cleanEmail = email.trim()

        if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            errorText = "Format email belum valid."
            return
        }
        if (password.length < 6) {
            errorText = "Password minimal 6 karakter."
            return
        }
        if (password != confirmPassword) {
            errorText = "Konfirmasi password belum cocok."
            return
        }

        errorText = null
        successText = null
        isEmailLoading = true

        val defaultName = cleanEmail.substringBefore("@")
            .takeIf { it.isNotBlank() }
            ?: "NFCC Member"

        auth.createUserWithEmailAndPassword(cleanEmail, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (uid.isNullOrBlank()) {
                    isEmailLoading = false
                    errorText = "Akun berhasil dibuat, namun ID pengguna tidak ditemukan."
                    return@addOnSuccessListener
                }
                val profile = mapOf(
                    "userId" to uid,
                    "username" to "",
                    "basicInfo" to mapOf(
                        "name" to defaultName,
                        "dateOfBirth" to "",
                        "gender" to ""
                    ),
                    "onlineStatus" to true,
                    "lastSeenTimestamp" to ServerValue.TIMESTAMP
                )
                FirebaseDatabase.getInstance().reference
                    .child("registeredUsers")
                    .child(uid)
                    .updateChildren(profile)
                    .addOnCompleteListener {
                        AppMemoryCache.cacheCurrentUser(
                            uid,
                            User(
                                userId = uid,
                                username = "",
                                basicInfo = BasicInfo(name = defaultName),
                                onlineStatus = true
                            )
                        )
                        FirebaseRepository.activeUid = uid
                        isEmailLoading = false
                        AppLogger.action("Auth", "register ok")
                        onAuthenticated()
                    }
            }
            .addOnFailureListener { err ->
                isEmailLoading = false
                AppLogger.warn("Auth", "register fail: ${err::class.java.simpleName}")
                errorText = mapFirebaseAuthError(err, "Daftar gagal. Coba lagi bentar.")
            }
    }

    fun submitForgotPassword() {
        if (isBusy) return
        focusManager.clearFocus()
        val cleanEmail = email.trim()

        if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            errorText = "Format email belum valid."
            return
        }

        errorText = null
        successText = null
        isResetLoading = true

        auth.sendPasswordResetEmail(cleanEmail)
            .addOnSuccessListener {
                isResetLoading = false
                successText = "Link reset password dikirim ke $cleanEmail."
            }
            .addOnFailureListener { err ->
                isResetLoading = false
                errorText = mapFirebaseAuthError(err, "Gagal kirim link reset password.")
            }
    }

    val fieldShape = RoundedCornerShape(16.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary
    )

    val canRegister = email.trim().isNotEmpty() &&
        password.length >= 6 &&
        password == confirmPassword

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        AnimatedContent(
                targetState = currentView,
                transitionSpec = {
                    val forward = targetState != AuthView.LOGIN
                    val slideIn = slideInHorizontally(animationSpec = SpatialIntOffsetSpring) { fullWidth ->
                        if (forward) fullWidth / 5 else -fullWidth / 5
                    } + fadeIn(animationSpec = DefaultEffectsSpring)
                    val slideOut = slideOutHorizontally(animationSpec = SpatialIntOffsetSpring) { fullWidth ->
                        if (forward) -fullWidth / 5 else fullWidth / 5
                    } + fadeOut(animationSpec = DefaultEffectsSpring)
                    slideIn togetherWith slideOut
                },
                label = "authViewTransition"
            ) { view ->
                when (view) {
                    AuthView.LOGIN -> {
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
                            AuthBrandBadge()

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Selamat Datang\nKembali!",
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
                                text = "Login buat lanjutin chat dan info terbaru NFCC.",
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
                                        value = email,
                                        onValueChange = {
                                            email = it
                                            errorText = null
                                        },
                                        label = { Text("Email") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Email,
                                                contentDescription = null,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        shape = fieldShape,
                                        colors = fieldColors,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            errorText = null
                                        },
                                        label = { Text("Password") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { passwordVisible = !passwordVisible },
                                                enabled = !isBusy
                                            ) {
                                                Icon(
                                                    imageVector = if (passwordVisible) {
                                                        Icons.Outlined.VisibilityOff
                                                    } else {
                                                        Icons.Outlined.Visibility
                                                    },
                                                    contentDescription = "Tampilkan atau sembunyikan password"
                                                )
                                            }
                                        },
                                        visualTransformation = if (passwordVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        shape = fieldShape,
                                        colors = fieldColors,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { submitLogin() }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Lupa password?",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .clickable(enabled = !isBusy) {
                                                    switchView(AuthView.FORGOT_PASSWORD)
                                                }
                                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                        )
                                    }

                                    AuthFeedbackBanner(errorText = errorText, successText = null)

                                    Spacer(modifier = Modifier.height(14.dp))

                                    AuthPrimaryButton(
                                        label = "Login",
                                        loadingLabel = "Memproses...",
                                        isLoading = isEmailLoading,
                                        enabled = !isBusy,
                                        containerColor = pillButtonContainer,
                                        contentColor = pillButtonContent,
                                        onClick = { submitLogin() }
                                    )

                                    Spacer(modifier = Modifier.height(18.dp))

                                    AuthOrDivider()

                                    Spacer(modifier = Modifier.height(18.dp))

                                    GoogleAuthPillButton(
                                        isLoading = isGoogleLoading,
                                        enabled = !isBusy,
                                        onClick = { startGoogleSignIn() }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Belum memiliki akun?",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Daftar",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable(enabled = !isBusy) {
                                            switchView(AuthView.REGISTER)
                                        }
                                        .padding(vertical = 6.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    AuthView.REGISTER -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .imePadding()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp)
                                .padding(top = 8.dp, bottom = 32.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { switchView(AuthView.LOGIN) },
                                    enabled = !isBusy,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Box(
                                        modifier = Modifier.padding(10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Kembali",
                                            tint = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                AuthBrandBadge()
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "Buat Akun",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 33.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Bergabung dengan komunitas NFCC dalam hitungan detik.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(20.dp))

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
                                        value = email,
                                        onValueChange = {
                                            email = it
                                            errorText = null
                                        },
                                        label = { Text("Email") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Email,
                                                contentDescription = null,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        shape = fieldShape,
                                        colors = fieldColors,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            errorText = null
                                        },
                                        label = { Text("Password") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { passwordVisible = !passwordVisible },
                                                enabled = !isBusy
                                            ) {
                                                Icon(
                                                    imageVector = if (passwordVisible) {
                                                        Icons.Outlined.VisibilityOff
                                                    } else {
                                                        Icons.Outlined.Visibility
                                                    },
                                                    contentDescription = "Tampilkan atau sembunyikan password"
                                                )
                                            }
                                        },
                                        visualTransformation = if (passwordVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        shape = fieldShape,
                                        colors = fieldColors,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    OutlinedTextField(
                                        value = confirmPassword,
                                        onValueChange = {
                                            confirmPassword = it
                                            errorText = null
                                        },
                                        label = { Text("Konfirmasi Password") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { confirmPasswordVisible = !confirmPasswordVisible },
                                                enabled = !isBusy
                                            ) {
                                                Icon(
                                                    imageVector = if (confirmPasswordVisible) {
                                                        Icons.Outlined.VisibilityOff
                                                    } else {
                                                        Icons.Outlined.Visibility
                                                    },
                                                    contentDescription = "Tampilkan atau sembunyikan konfirmasi password"
                                                )
                                            }
                                        },
                                        visualTransformation = if (confirmPasswordVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        singleLine = true,
                                        enabled = !isBusy,
                                        shape = fieldShape,
                                        colors = fieldColors,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { focusManager.clearFocus() }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(18.dp))

                                    AuthFeedbackBanner(errorText = errorText, successText = null)

                                    Spacer(modifier = Modifier.height(16.dp))

                                    AuthPrimaryButton(
                                        label = "Buat Akun",
                                        loadingLabel = "Mendaftarkan...",
                                        isLoading = isEmailLoading,
                                        enabled = canRegister && !isBusy,
                                        containerColor = pillButtonContainer,
                                        contentColor = pillButtonContent,
                                        onClick = { submitRegister() }
                                    )

                                    Spacer(modifier = Modifier.height(18.dp))

                                    AuthOrDivider()

                                    Spacer(modifier = Modifier.height(18.dp))

                                    GoogleAuthPillButton(
                                        isLoading = isGoogleLoading,
                                        enabled = !isBusy,
                                        onClick = { startGoogleSignIn() }
                                    )
                                }
                            }
                        }
                    }

                    AuthView.FORGOT_PASSWORD -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .imePadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    onClick = { switchView(AuthView.LOGIN) },
                                    enabled = !isBusy,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Box(
                                        modifier = Modifier.padding(10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Kembali",
                                            tint = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Reset Password",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 20.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 26.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Lupa Password?",
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontSize = 27.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            textAlign = TextAlign.Center
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = "Masukkan email akun kamu, nanti kami kirim link reset password.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )

                                        Spacer(modifier = Modifier.height(24.dp))

                                        OutlinedTextField(
                                            value = email,
                                            onValueChange = {
                                                email = it
                                                errorText = null
                                                successText = null
                                            },
                                            label = { Text("Email") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Email,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            },
                                            singleLine = true,
                                            enabled = !isBusy,
                                            shape = fieldShape,
                                            colors = fieldColors,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = { submitForgotPassword() }
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        AuthFeedbackBanner(errorText = errorText, successText = successText)

                                        Spacer(modifier = Modifier.height(20.dp))

                                        AuthPrimaryButton(
                                            label = "Kirim Link Reset",
                                            loadingLabel = "Mengirim...",
                                            isLoading = isResetLoading,
                                            enabled = !isBusy,
                                            containerColor = pillButtonContainer,
                                            contentColor = pillButtonContent,
                                            onClick = { submitForgotPassword() }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(72.dp))
                            }
                        }
                    }
                }
            }
    }
}

@Composable
private fun AuthBrandBadge() {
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthPrimaryButton(
    label: String,
    loadingLabel: String,
    isLoading: Boolean,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .expressivePressBounce(0.97f)
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                fadeIn(DefaultEffectsSpring) togetherWith fadeOut(DefaultEffectsSpring)
            },
            label = "primaryButtonLoading"
        ) { loading ->
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoadingIndicator(
                        color = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = loadingLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun AuthOrDivider() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Text(
            text = "atau",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GoogleAuthPillButton(
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onBackground
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .expressivePressBounce(0.97f)
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                fadeIn(DefaultEffectsSpring) togetherWith fadeOut(DefaultEffectsSpring)
            },
            label = "googleButtonLoading"
        ) { loading ->
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Menghubungkan Google...",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    GoogleBadgeIcon(modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Lanjutkan dengan Google",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsentCheckboxRow(
    checked: Boolean,
    text: String,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.primary,
                uncheckedColor = MaterialTheme.colorScheme.outline,
                checkmarkColor = MaterialTheme.colorScheme.onPrimary
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 20.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AuthFeedbackBanner(
    errorText: String?,
    successText: String?
) {
    AnimatedVisibility(visible = !errorText.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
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

    AnimatedVisibility(visible = !successText.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = successText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun GoogleBadgeIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.19f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Blue arc (right / bottom-right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -40f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow arc (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 142f,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 218f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Horizontal bar of the "G"
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - inset * 0.35f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

private fun mapFirebaseAuthError(err: Throwable, fallback: String): String {
    val code = (err as? com.google.firebase.auth.FirebaseAuthException)?.errorCode.orEmpty()
    return when (code) {
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" -> "Email atau password salah."
        "ERROR_USER_NOT_FOUND" -> "Akun dengan email ini belum terdaftar."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "Email ini sudah dipakai akun lain."
        "ERROR_WEAK_PASSWORD" -> "Password terlalu lemah. Minimal 6 karakter."
        "ERROR_INVALID_EMAIL" -> "Format email belum valid."
        "ERROR_USER_DISABLED" -> "Akun ini sedang dinonaktifkan."
        "ERROR_TOO_MANY_REQUESTS" -> "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
        "ERROR_NETWORK_REQUEST_FAILED" -> "Kamu lagi offline. Cek koneksi internet dulu."
        else -> fallback
    }
}

private fun findActivity(context: Context?): Activity? {
    var current = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
