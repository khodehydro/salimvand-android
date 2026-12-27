package com.hydro.salimvand.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * مشخصات حرکت.
 *
 * هدف: انیمیشن‌های «روان و خمیری» — استفاده از spring با damping بالا و stiffness پایین
 * (به‌جای tween خطی) در تمام جابه‌جایی‌ها، باز و بسته شدن شیت‌ها و فیدبک لمس.
 *
 * همهٔ مدت‌ها و منحنی‌های زیر عین WalletApp.tsx ریپوی مرجع (Drop) هستند؛
 * فقط رنگ‌ها با سرمه‌ای برند جایگزین شده‌اند (هویت برنامه).
 */
object Motion {

    /** معادل cubic-bezier(.2,.8,.2,1) در CSS پنل وب */
    val Ease: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    // --- منحنی‌های دقیقِ انیمیشن WalletApp.tsx ریپوی مرجع (Drop) ---
    /** sheet/anim-down/anim-up/anim-slide: cubic-bezier(.2,1,.3,1) */
    val WebSheet: Easing = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
    /** باز/بسته‌شدن هیرو و کارت و شورون: cubic-bezier(.3,1.3,.5,1) — .5s */
    val WebSpring: Easing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
    /** ورود اکشن‌ها anim-pop: cubic-bezier(.3,1.7,.5,1) — .55s */
    val WebPop: Easing = CubicBezierEasing(0.3f, 1.7f, 0.5f, 1f)
    /** ورود داک anim-nav: cubic-bezier(.3,1.2,.5,1) — .8s */
    val WebNav: Easing = CubicBezierEasing(0.3f, 1.2f, 0.5f, 1f)
    /** شناور حباب‌های هیرو و خط اسکن: ease-in-out */
    val WebEaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
    /** countTo موجودی: 1-(1-t)^4 روی ۱۶۰۰ms با تأخیر ۳۵۰ms (تقریب Bézier استاندارد easeOutQuart) */
    val QuartOut: Easing = CubicBezierEasing(0.165f, 0.84f, 0.44f, 1f)

    // --- مدت‌های دقیق مرجع (ms) — WalletApp.tsx ---
    /** anim-down: .7s */
    const val DownMillis = 700
    /** anim-card: .8s با تأخیر .08s */
    const val CardMillis = 800
    const val CardDelayMillis = 80
    /** anim-up: .7s */
    const val UpMillis = 700
    /** anim-pop: .55s با تأخیر .35s + ‎۸۰ms×index‎ */
    const val PopMillis = 550
    const val PopDelayMillis = 350
    const val PopStaggerMillis = 80
    /** anim-slide: .6s */
    const val SlideMillis = 600
    /** anim-nav: .8s با تأخیر .3s */
    const val NavMillis = 800
    const val NavDelayMillis = 300
    /** float حباب‌های هیرو: 7s */
    const val FloatMillis = 7000
    /** shine کارت: 6s با تأخیر 1.4s */
    const val ShineMillis = 6000
    const val ShineDelayMillis = 1400
    /** bob آیکون: .6s (اکشن) / .7s (شورون) */
    const val BobMillis = 600
    /** bounce ناوبری: .5s */
    const val BounceMillis = 500
    /** pulse نقطهٔ اعلان: 1.6s */
    const val PulseMillis = 1600
    /** wiggle زنگ: 4s با تأخیر 1.5s */
    const val WiggleMillis = 4000
    const val WiggleDelayMillis = 1500
    /** wave حلقهٔ FAB: 2.4s با تأخیر 1.5s */
    const val WaveMillis = 2400
    const val WaveDelayMillis = 1500
    /** fadeIn پردهٔ شیت: .25s */
    const val FadeInMillis = 250
    /** sheet: .4s */
    const val SheetMillis = 400
    /** blink کرسر مبلغ: 1s */
    const val BlinkMillis = 1000
    /** scan خط اسکن: 1.6s */
    const val ScanMillis = 1600
    /** toast: 2.2s */
    const val ToastMillis = 2200
    /** flip تغییر عدد: .4s */
    const val FlipMillis = 400
    /** press: .2s */
    const val PressMillis = 200
    /** countTo: 1600ms با تأخیر 350ms */
    const val CountMillis = 1600
    const val CountDelayMillis = 350
    /** باز/بسته‌شدن هیرو/کارت/شورون: .5s */
    const val ExpandMillis = 500
    /** چرخش شورون: .4s */
    const val ChevronMillis = 400
    /** چرخش + در دکمهٔ افزودن: .3s */
    const val AddRotateMillis = 300
    /** کلید کی‌پد: .12s */
    const val KeyMillis = 120

    // --- جابه‌جایی‌های دقیق مرجع (px طرح اصلی = dp) ---
    /** anim-down: از ‎-18px‎ */
    const val DownOffset = 18f
    /** anim-card: از ‎+30px‎ و مقیاس ‎.92‎ */
    const val CardOffset = 30f
    const val CardScale = 0.92f
    /** anim-up: از ‎+22px‎ */
    const val UpOffset = 22f
    /** anim-pop: از مقیاس ‎.3‎ */
    const val PopScale = 0.3f
    /** anim-slide: از ‎+34px‎ در X */
    const val SlideOffset = 34f
    /** anim-nav: از ‎+110px‎ */
    const val NavOffset = 110f
    /** گسترش هیرو: جابه‌جایی ‎56px‎ */
    const val ExpandOffset = 56f
    /** bob: ‎+3px‎ */
    const val BobOffset = 3f
    /** bounce: ‎-6px‎ و مقیاس ‎1.15‎ در ‎۴۰٪‎ */
    const val BounceOffset = 6f
    const val BounceScale = 1.15f
    /** tx hover: ‎+3px‎ در X */
    const val TxHoverOffset = 3f
    /** action hover: ‎-3px‎ در Y */
    const val ActionHoverOffset = 3f

    /** حرکت اصلی و خمیری برای جابه‌جایی‌ها */
    fun <T> gooey(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 260f,
        visibilityThreshold = visibilityThreshold
    )

    /** کمی بانس‌دار — برای حضور پیدا کردن کارت‌ها و آیتم‌ها */
    fun <T> bouncy(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy, // 0.75
        stiffness = 300f,
        visibilityThreshold = visibilityThreshold
    )

    /**
     * ترنزیشن کاربردی بدون بانس — معادل پریست smooth در iOS: جابه‌جایی‌های
     * اداری (تعویض تب، push) که نباید تاب بخورند، فقط نشستِ تمیز دارند.
     */
    fun <T> smooth(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 1f,
        stiffness = 380f,
        visibilityThreshold = visibilityThreshold
    )

    /**
     * میکروتعامل سریع با نشست کوتاه — معادل پریست snappy در iOS: toggle، چیپ،
     * فیدبک‌های لحظه‌ای که باید «تیز» تمام شوند.
     */
    fun <T> snappy(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 520f,
        visibilityThreshold = visibilityThreshold
    )

    /** فیدبک لمس: سریع و جمع‌شونده */
    val Press: SpringSpec<Float> = spring(dampingRatio = 0.62f, stiffness = 900f)

    /** باز/بسته شدن شیت و توست */
    val Sheet: SpringSpec<IntOffset> = spring(dampingRatio = 0.86f, stiffness = 340f)

    /** محو شدن */
    val Fade: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 700f)

    /** رنگ‌ها */
    val Color: SpringSpec<androidx.compose.ui.graphics.Color> = spring(
        dampingRatio = 0.9f,
        stiffness = 420f
    )

    /** اندازه و ارتفاع */
    val Size: SpringSpec<Dp> = spring(dampingRatio = 0.8f, stiffness = 320f)

    /** پیش‌فرض برای انیمیشن‌های عددی */
    val Float: SpringSpec<Float> = gooey()

    /** برای APIهایی که FiniteAnimationSpec می‌خواهند */
    val OffsetSpec: FiniteAnimationSpec<IntOffset> = Sheet
}
