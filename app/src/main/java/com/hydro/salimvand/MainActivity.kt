package com.hydro.salimvand

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.hydro.salimvand.data.AppTextScalePreferences
import com.hydro.salimvand.data.FastDemo
import com.hydro.salimvand.data.ServiceLocator
import com.hydro.salimvand.state.AppForeground
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.AppRoot
import com.hydro.salimvand.ui.theme.LocalFastDemo
import com.hydro.salimvand.ui.theme.SalimvandTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // باید پیش از ساخت Activity نصب شود تا بین splash و اولین frame Compose
        // هیچ flash سفید یا صفحهٔ خالی دیده نشود.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // حالت offline runtime قبل از ساخت Room/SecureStore/WorkManager انتخاب می‌شود.
        // variant fastDemo با دادهٔ واقعی از مسیر عادی initialization عبور می‌کند.
        val fastDemo = FastDemo.isEnabled(this)
        if (!fastDemo) {
            ServiceLocator.init(this)
        }
        // هدر و داک ثابت و سرمه‌ای‌اند؛ پس آیکون‌های نوار سیستم همیشه روشن می‌مانند
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val textScalePreferences = AppTextScalePreferences(applicationContext)
        setContent {
            // اپلیکیشن کاملاً راست‌چین و فارسی است
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalFastDemo provides fastDemo
            ) {
                val scope = rememberCoroutineScope()
                val state = remember(scope) {
                    AppState(
                        scope = scope,
                        fastDemo = fastDemo,
                        initialTextScale = textScalePreferences.textScale,
                        onTextScaleSaved = { textScalePreferences.textScale = it }
                    )
                }
                // چگالی صفحه را حفظ می‌کنیم اما fontScale سیستم را با مقیاس
                // اختصاصی اپ جایگزین می‌کنیم؛ همهٔ سبک‌های sp یکجا به‌روز می‌شوند.
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = LocalDensity.current.density,
                        fontScale = state.textScale
                    )
                ) {
                    SalimvandTheme {
                        AppRoot(state = state)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppForeground.visible = true
    }

    override fun onPause() {
        AppForeground.visible = false
        super.onPause()
    }
}
