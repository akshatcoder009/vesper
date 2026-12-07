package com.kio.vesper.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.LockMethod
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.ErrorBannerPill
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.LiquidGlassBackdrop
import com.kio.vesper.ui.components.LiquidGlassPillButton
import com.kio.vesper.ui.components.PatternLockView
import com.kio.vesper.ui.components.PinLockPad
import com.kio.vesper.ui.components.ProvideVitroBackdrop
import com.kio.vesper.ui.components.rememberVitroBackdrop
import com.kio.vesper.ui.components.vitroBackdropSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ChangeEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

private enum class ChangeStage {
    VERIFY_CURRENT,
    ENTER_NEW,
    CONFIRM_NEW
}

@Composable
fun ChangeCredentialScreen(
    initialTargetMethod: LockMethod?,
    onBack: () -> Unit,
    onSaved: (LockMethod) -> Unit
) {
    val context = LocalContext.current
    val repository = remember { LockRepository.getInstance(context) }
    val state by repository.state.collectAsState()

    var stage by rememberSaveable { mutableStateOf(ChangeStage.VERIFY_CURRENT) }
    var targetMethod by rememberSaveable {
        mutableStateOf(initialTargetMethod ?: state.lockMethod)
    }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var newSecret by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorTrigger by remember { mutableIntStateOf(0) }
    var patternResetKey by remember { mutableIntStateOf(0) }
    var isBusy by remember { mutableStateOf(false) }
    var lockoutSeconds by remember { mutableIntStateOf(repository.getRemainingLockoutSeconds()) }
    val scope = rememberCoroutineScope()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val rem = repository.getRemainingLockoutSeconds()
                lockoutSeconds = rem
                if (rem == 0) {
                    repository.clearExpiredLockoutIfNeeded()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(lockoutSeconds > 0) {
        while (lockoutSeconds > 0) {
            errorMessage = "Too many attempts · Try again in ${lockoutSeconds}s"
            delay(250L)
            val rem = repository.getRemainingLockoutSeconds()
            if (rem != lockoutSeconds) {
                lockoutSeconds = rem
            }
            if (rem == 0) {
                repository.clearExpiredLockoutIfNeeded()
                errorMessage = null
            }
        }
    }

    BackHandler(enabled = stage == ChangeStage.CONFIRM_NEW) {
        newSecret = ""
        pinInput = ""
        errorMessage = null
        patternResetKey++
        stage = ChangeStage.ENTER_NEW
    }

    fun verifyCurrent(secret: String) {
        if (isBusy || lockoutSeconds > 0) return
        isBusy = true
        scope.launch {
            val result = repository.verifyCredentialAsync(secret)
            isBusy = false
            when (result) {
                is LockRepository.VerifyResult.Success -> {
                    pinInput = ""
                    errorMessage = null
                    patternResetKey++
                    stage = ChangeStage.ENTER_NEW
                }
                is LockRepository.VerifyResult.Failed -> {
                    pinInput = ""
                    errorTrigger++
                    val kind = if (state.lockMethod == LockMethod.PIN) "PIN" else "pattern"
                    errorMessage = "Incorrect $kind · ${result.attemptsRemaining} left"
                }
                is LockRepository.VerifyResult.LockedOut -> {
                    pinInput = ""
                    errorTrigger++
                    lockoutSeconds = result.secondsRemaining
                }
            }
        }
    }

    fun submitNewFirst(secret: String) {
        newSecret = secret
        pinInput = ""
        errorMessage = null
        patternResetKey++
        stage = ChangeStage.CONFIRM_NEW
    }

    fun confirmNew(secret: String) {
        if (isBusy) return
        if (secret == newSecret) {
            isBusy = true
            scope.launch {
                repository.saveCredentialAsync(targetMethod, secret)
                isBusy = false
                onSaved(targetMethod)
            }
        } else {
            pinInput = ""
            errorTrigger++
            errorMessage = if (targetMethod == LockMethod.PIN) {
                "PINs didn't match. Try again."
            } else {
                "Patterns didn't match. Try again."
            }
        }
    }

    val vitroBackdrop = rememberVitroBackdrop()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .vitroBackdropSource(vitroBackdrop)
        )
        ProvideVitroBackdrop(vitroBackdrop) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp)
            ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPillButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 22.dp,
                    tone = GlassTone.STANDARD,
                    accessibilityLabel = "Back"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .padding(start = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = when (stage) {
                        ChangeStage.VERIFY_CURRENT -> "Verify current lock"
                        ChangeStage.ENTER_NEW -> "Set new ${targetMethod.title}"
                        ChangeStage.CONFIRM_NEW -> "Confirm new ${targetMethod.title}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (fadeIn(tween(240, easing = ChangeEasing)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(280, easing = ChangeEasing)
                    )) togetherWith (fadeOut(tween(170, easing = ChangeEasing)) + scaleOut(
                        targetScale = 1.03f,
                        animationSpec = tween(220, easing = ChangeEasing)
                    ))
                },
                label = "changeCredentialStage",
                modifier = Modifier.fillMaxSize()
            ) { currentStage ->
                val activeMethod = if (currentStage == ChangeStage.VERIFY_CURRENT) {
                    state.lockMethod
                } else {
                    targetMethod
                }
                val isInputAllowed = if (currentStage == ChangeStage.VERIFY_CURRENT) {
                    lockoutSeconds == 0
                } else {
                    true
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(max = 420.dp)
                    ) {
                        val prompt = when (currentStage) {
                            ChangeStage.VERIFY_CURRENT -> {
                                if (activeMethod == LockMethod.PIN) "Enter your current PIN"
                                else "Draw your current pattern"
                            }
                            ChangeStage.ENTER_NEW -> {
                                if (activeMethod == LockMethod.PIN) "Enter a new 4 to 8 digit PIN"
                                else "Draw a new pattern (at least 4 dots)"
                            }
                            ChangeStage.CONFIRM_NEW -> {
                                if (activeMethod == LockMethod.PIN) "Re-enter your ${newSecret.length}-digit PIN"
                                else "Draw the new pattern again"
                            }
                        }

                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        if (currentStage == ChangeStage.ENTER_NEW) {
                            Spacer(modifier = Modifier.height(16.dp))
                            LiquidMethodSwitcher(
                                selectedMethod = targetMethod,
                                onSelect = { method ->
                                    targetMethod = method
                                    pinInput = ""
                                    errorMessage = null
                                    patternResetKey++
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        ErrorBannerPill(message = errorMessage)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
                    ) {
                        when (activeMethod) {
                            LockMethod.PIN -> {
                                val expectedDots = when (currentStage) {
                                    ChangeStage.VERIFY_CURRENT -> state.pinLength
                                    ChangeStage.ENTER_NEW -> pinInput.length.coerceAtLeast(4)
                                    ChangeStage.CONFIRM_NEW -> newSecret.length
                                }
                                PinLockPad(
                                    pin = pinInput,
                                    dotCount = expectedDots,
                                    isError = errorMessage != null,
                                    errorTrigger = errorTrigger,
                                    enabled = isInputAllowed,
                                    showSubmitButton = currentStage == ChangeStage.ENTER_NEW,
                                    submitEnabled = pinInput.length >= 4,
                                    hapticEnabled = state.hapticFeedback,
                                    onDigitClick = { digit ->
                                        if (!isBusy && isInputAllowed && pinInput.length < 8) {
                                            errorMessage = null
                                            val updated = pinInput + digit
                                            pinInput = updated
                                            when (currentStage) {
                                                ChangeStage.VERIFY_CURRENT -> {
                                                    if (updated.length == state.pinLength) {
                                                        verifyCurrent(updated)
                                                    }
                                                }
                                                ChangeStage.CONFIRM_NEW -> {
                                                    if (updated.length == newSecret.length) {
                                                        confirmNew(updated)
                                                    }
                                                }
                                                ChangeStage.ENTER_NEW -> Unit
                                            }
                                        }
                                    },
                                    onBackspace = {
                                        if (!isBusy && isInputAllowed && pinInput.isNotEmpty()) {
                                            pinInput = pinInput.dropLast(1)
                                        }
                                    },
                                    onSubmit = {
                                        if (!isBusy && isInputAllowed && pinInput.length >= 4) {
                                            when (currentStage) {
                                                ChangeStage.VERIFY_CURRENT -> verifyCurrent(pinInput)
                                                ChangeStage.ENTER_NEW -> submitNewFirst(pinInput)
                                                ChangeStage.CONFIRM_NEW -> confirmNew(pinInput)
                                            }
                                        }
                                    }
                                )
                            }

                            LockMethod.PATTERN -> {
                                PatternLockView(
                                    enabled = !isBusy && isInputAllowed,
                                    isError = errorMessage != null,
                                    errorTrigger = errorTrigger,
                                    resetKey = patternResetKey,
                                    hapticEnabled = state.hapticFeedback,
                                    onPatternStart = { errorMessage = null },
                                    onPatternComplete = { pattern ->
                                        val count = pattern.split('-').size
                                        if (count < 4) {
                                            errorTrigger++
                                            errorMessage = "Connect at least 4 dots"
                                        } else {
                                            when (currentStage) {
                                                ChangeStage.VERIFY_CURRENT -> verifyCurrent(pattern)
                                                ChangeStage.ENTER_NEW -> submitNewFirst(pattern)
                                                ChangeStage.CONFIRM_NEW -> confirmNew(pattern)
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        if (currentStage == ChangeStage.CONFIRM_NEW) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    newSecret = ""
                                    pinInput = ""
                                    errorMessage = null
                                    patternResetKey++
                                    stage = ChangeStage.ENTER_NEW
                                }
                            ) {
                                Text("Start over", color = Color(0xFFF5F6FA))
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
