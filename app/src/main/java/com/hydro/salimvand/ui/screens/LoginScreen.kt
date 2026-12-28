package com.hydro.salimvand.ui.screens

import com.hydro.salimvand.ui.icons.DropIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppLogo
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.FastDemoSwitch
import com.hydro.salimvand.ui.components.ReferenceHero
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx

/**
 * صفحهٔ ورود — همان پوستهٔ گرادیانی، حباب‌های float و کارتِ ۲۵ با shine مرجع.
 * هویت سلیم‌وند (Estedad، فارسی/RTL، سرمه‌ای #071C30 و انبارداری) حفظ شده و
 * تنها ظاهر و انیمیشن‌ها از WalletApp.tsx پیاده شده‌اند.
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
            .backgroundLogin(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ReferenceHero(
                modifier = Modifier.webEnter(
                    entranceKey = "login:hero",
                    durationMillis = Motion.DownMillis,
                    fromY = (-Motion.DownOffset).dp,
                    easing = Motion.WebSheet
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AppLogo(size = 64.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "سلیم‌وند",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "مدیریت موجودی، فاکتور و ثبت کالا",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Zeynx.HeaderMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "ورود به پنل انبارداری",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        ),
                        color = Zeynx.CardLabel
                    )
                }
            }

            // کارت فرم روی لبهٔ پوسته می‌نشیند؛ ورودی anim-card و shine دقیق مرجع.
            Box(
                modifier = Modifier
                    .padding(horizontal = Dimens.ScreenPadding)
                    .offset(y = (-24).dp)
            ) {
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .webEnter(
                            entranceKey = "login:form",
                            delayMillis = Motion.CardDelayMillis,
                            durationMillis = Motion.CardMillis,
                            fromY = Motion.CardOffset.dp,
                            fromScale = Motion.CardScale,
                            easing = Motion.WebSpring
                        ),
                    shape = RoundedCornerShape(Dimens.RadiusCard),
                    contentPadding = PaddingValues(20.dp),
                    elevation = 0.dp,
                    shine = true
                ) {
                    Text(
                        text = "ورود به حساب",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        ),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "نام کاربری و رمز عبور پنل مدیریت را وارد کنید.",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
                        ),
                        color = colors.text3
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    AppTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = "نام کاربری",
                        placeholder = "username",
                        leadingIcon = DropIcons.User,
                        enabled = !loggingIn
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AppTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "رمز عبور",
                        placeholder = "••••••••",
                        leadingIcon = DropIcons.Lock,
                        enabled = !loggingIn,
                        keyboardType = KeyboardType.Password,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailing = {
                            SquareIconButton(
                                icon = if (passwordVisible) DropIcons.EyeOff else DropIcons.Eye,
                                onClick = { passwordVisible = !passwordVisible },
                                size = Dimens.SquareButtonSize,
                                iconSize = 17.dp,
                                contentDescription = if (passwordVisible) {
                                    "پنهان کردن رمز عبور"
                                } else "نمایش رمز عبور"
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
                        icon = DropIcons.Login,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FastDemoSwitch(
                        enabled = state.fastDemo,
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

/** Keep the root background explicit while retaining the theme's color token. */
private fun Modifier.backgroundLogin(color: Color): Modifier =
    this.background(color)
