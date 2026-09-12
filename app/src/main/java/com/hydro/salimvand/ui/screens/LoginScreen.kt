package com.hydro.salimvand.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppLogo
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion

/**
 * صفحهٔ ورود — نقطهٔ شروع فاز A نقشهٔ راه.
 * بعد از موفقیت: ثبت دستگاه، بوت‌استرپ و بارگذاری محصولات از سرور انجام می‌شود.
 */
@Composable
fun LoginScreen(state: AppState) {
    val colors = LocalAppColors.current
    var username by remember { mutableStateOf(state.rememberedUsername) }
    var password by remember { mutableStateOf(state.rememberedPassword) }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(state.rememberCredentials) }
    val loggingIn = state.authState == AuthState.LOGGING_IN

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // هالهٔ بالای صفحه، هم‌زبان با پنل وب
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(colors.brand900.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(46.dp))

            AppLogo(size = 66.dp)

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "سلیم‌وند",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "پنل مدیریت فروشگاه",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.height(28.dp))

            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "ورود به حساب",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "نام کاربری و رمز عبور پنل مدیریت را وارد کنید.",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(16.dp))

                AppTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "نام کاربری",
                    placeholder = "username",
                    leadingIcon = Icons.Outlined.Person,
                    enabled = !loggingIn
                )

                Spacer(modifier = Modifier.height(12.dp))

                AppTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "رمز عبور",
                    placeholder = "••••••••",
                    leadingIcon = Icons.Outlined.Lock,
                    enabled = !loggingIn,
                    keyboardType = KeyboardType.Password,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailing = {
                        SquareIconButton(
                            icon = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            onClick = { passwordVisible = !passwordVisible },
                            size = 34.dp,
                            iconSize = 17.dp,
                            contentDescription = if (passwordVisible) "پنهان کردن رمز عبور" else "نمایش رمز عبور"
                        )
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberMe,
                        onCheckedChange = {
                            rememberMe = it
                            if (!it) state.forgetCredentials()
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.brand600,
                            uncheckedColor = colors.text3,
                            checkmarkColor = Color.White
                        )
                    )
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = "مرا به خاطر بسپار",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.text2
                        )
                        Text(
                            text = "اطلاعات ورود فقط در حافظهٔ رمزنگاری‌شدهٔ گوشی نگه داشته می‌شود",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.authError != null,
                    enter = expandVertically(Motion.gooey()),
                    exit = shrinkVertically(Motion.gooey())
                ) {
                    Text(
                        text = state.authError.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.danger,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                AppButton(
                    text = if (loggingIn) "در حال ورود…" else "ورود",
                    onClick = { state.login(username.trim(), password, rememberMe) },
                    enabled = !loggingIn && username.isNotBlank() && password.isNotBlank(),
                    icon = Icons.Outlined.Login,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "اتصال به api.salimvand.ir",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
