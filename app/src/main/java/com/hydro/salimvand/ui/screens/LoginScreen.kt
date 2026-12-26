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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val loggingIn = state.authState == AuthState.LOGGING_IN

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                // در صفحهٔ ورود هم دکمه و فیلد رمز هنگام باز شدن IME قابل اسکرول می‌مانند.
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // پوستهٔ لایم بالای صفحه (هم‌زبان با پوستهٔ اصلی مرجع): لوگو و نام روی لایم،
            // لایم پشت نوار وضعیت هم ادامه دارد (edge-to-edge)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                com.hydro.salimvand.ui.theme.Zeynx.LimeHeroTop,
                                com.hydro.salimvand.ui.theme.Zeynx.HeroSecond,
                                com.hydro.salimvand.ui.theme.Zeynx.HeroThird
                            )
                        )
                    )
                    .statusBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppLogo(size = 64.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "سلیم‌وند",
                        style = MaterialTheme.typography.headlineMedium,
                        color = com.hydro.salimvand.ui.theme.Zeynx.OnLime
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "پنل مدیریت فروشگاه",
                        style = MaterialTheme.typography.bodyMedium,
                        color = com.hydro.salimvand.ui.theme.Zeynx.OnLimeMuted
                    )
                }
            }

            // کارت فرم روی لبهٔ پوستهٔ لایم می‌نشیند و وارد بدنهٔ تیره می‌شود
            Box(
                modifier = Modifier
                    .padding(horizontal = 17.dp)
                    .offset(y = (-24).dp)
            ) {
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

                Text(
                    text = "رمز عبور شما هیچ‌جا در گوشی ذخیره نمی‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    modifier = Modifier.padding(top = 10.dp)
                )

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
                    onClick = { state.login(username.trim(), password) },
                    enabled = !loggingIn && username.isNotBlank() && password.isNotBlank(),
                    icon = Icons.Outlined.Login,
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
