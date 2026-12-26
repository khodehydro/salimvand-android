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
