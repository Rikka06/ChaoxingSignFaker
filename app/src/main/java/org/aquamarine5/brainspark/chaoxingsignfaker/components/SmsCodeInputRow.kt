package org.aquamarine5.brainspark.chaoxingsignfaker.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingHttpClient
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.displaySnackbar
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.getThisOrCauseNetworkExceptionMessage
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.sentryReport
import org.aquamarine5.brainspark.chaoxingsignfaker.utilities.snackbarReport

@Composable
fun SmsCodeInputRow(
    phoneNumber: String,
    smsCode: String,
    onSmsCodeChange: (String) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onError: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var smsCooldownSeconds by remember { mutableIntStateOf(0) }
    var isSendingSmsCode by remember { mutableStateOf(false) }

    LaunchedEffect(smsCooldownSeconds) {
        if (smsCooldownSeconds > 0) {
            delay(1000L)
            smsCooldownSeconds--
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = smsCode,
            onValueChange = onSmsCodeChange,
            label = { Text("验证码") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
            enabled = !isSendingSmsCode && smsCooldownSeconds == 0,
            onClick = {
                coroutineScope.launch {
                    isSendingSmsCode = true
                    runCatching {
                        ChaoxingHttpClient.sendSmsCaptcha(phoneNumber, context)
                    }.onSuccess {
                        smsCooldownSeconds = 60
                        onError?.invoke("")
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        snackbarHostState.displaySnackbar("验证码已发送", coroutineScope)
                    }.onFailure { throwable ->
                        if (throwable is CancellationException) throw throwable
                        if (onError != null) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                            throwable.sentryReport()
                            onError(
                                "发送验证码失败：" + (throwable.getThisOrCauseNetworkExceptionMessage()
                                    ?: throwable.message
                                    ?: "未知错误")
                            )
                        } else {
                            throwable.snackbarReport(
                                snackbarHostState,
                                coroutineScope,
                                "发送验证码失败",
                                hapticFeedback
                            )
                        }
                    }
                    isSendingSmsCode = false
                }
            }
        ) {
            Text(
                when {
                    isSendingSmsCode -> "发送中..."
                    smsCooldownSeconds > 0 -> "${smsCooldownSeconds}s"
                    else -> "获取验证码"
                }
            )
        }
    }
}
