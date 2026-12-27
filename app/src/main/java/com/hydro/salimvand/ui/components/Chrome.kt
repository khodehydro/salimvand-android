package com.hydro.salimvand.ui.components
import com.hydro.salimvand.ui.icons.DropIcons
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.selection.toggleable
import androidx.compose.animation.core.animateFloatAsState

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.R
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx
import kotlinx.coroutines.delay

/** هدر اپلیکیشن — پورت هدر مرجع (WalletApp.renderHeader):
 * آواتار ۳۵ در ‎x=16‎، نام ۱۱٫۵/۵۰۰ و هندل ۹٫۵، دو دکمهٔ تیرهٔ ۳۳×۳۳ با فاصلهٔ ۷
 * در انتهای ردیف؛ ورود با anim-down (از ‎-18px‎، ‌‏.۷s). */
@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    pendingCount: Int,
    onPendingClick: () -> Unit,
    onLogout: (() -> Unit)? = null,
    /** در پوستهٔ لایم ارتفاع هدر ثابت است؛ پارامتر برای سازگاری فراخوانده نگه داشته شده */
    elevated: Boolean = false,
    /** پوستهٔ سرمه‌ای مرجع؛ برای تب‌هایی که هدر داخل Canvas محصولات نیست فعال است. */
    shellBackground: Boolean = false,
    modifier: Modifier = Modifier,
    entranceKey: String,
    fastDemo: Boolean = false
) {
    // هدر در هر دو تم ثابت و سرمه‌ای است؛ سوییچ فقط بدنه (سفید/خاکستری روشن) را جابه‌جا می‌کند.
    // این کامپوزبل فقط محتوای هدر است و پس‌زمینه ندارد؛ در تب محصولات بخش بالاییِ
    // والدِ واحدِ پوسته است (هدر+کارت+فلاشر روی یک Canvas) و در دو تب دیگر مستقل روی بدنه می‌نشیند.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (shellBackground) {
                    Modifier.background(
                        Brush.linearGradient(
                            colors = listOf(
                                Zeynx.LimeHeroTop,
                                Zeynx.HeroSecond,
                                Zeynx.HeroThird,
                                Zeynx.LimeHeroBottom
                            )
                        )
                    )
                } else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .heightIn(min = Dimens.HeaderHeight)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
                .webEnter(
                    entranceKey = entranceKey,
                    durationMillis = 700,
                    fromY = (-18).dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // آواتار دایره‌ای ابتدای هدر — لمس آن خروج از حساب است (دکمهٔ خروج جداگانه در تصویر نیست)
            Box(
                modifier = Modifier
                    .size(35.dp)
                    .clip(CircleShape)
                    .background(Zeynx.Black)
                    .then(
                        if (onLogout != null) {
                            Modifier.bouncyClick(scale = 0.9f) { onLogout() }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.salimvand_logo_mark),
                    contentDescription = "خروج از حساب",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(7.dp)
                )
            }
            Spacer(modifier = Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp
                    ),
                    color = Zeynx.HeaderMuted,
                    maxLines = 1
                )
            }
            FastDemoSwitch(enabled = fastDemo, compact = true)
            Spacer(modifier = Modifier.width(4.dp))
            // سوییچ پوسته — پیل خورشید/ماه از پک مرجع (جای دکمهٔ جام تصویر مرجع)
            ThemeSwitch(darkTheme = darkTheme, onToggle = onToggleTheme)
            Spacer(modifier = Modifier.width(7.dp))
            // دکمهٔ وضعیت همگام‌سازی — زنگ مرجع با نقطهٔ قرمز پالس‌دار
            HeaderIconButton(
                icon = DropIcons.Bell,
                onClick = onPendingClick,
                contentDescription = "وضعیت همگام‌سازی" +
                    if (pendingCount > 0) " — $pendingCount مورد در انتظار" else "",
                badgeCount = pendingCount
            )
        }
    }
}


/**
 * سوییچ واقعی روشن/تیره در هدر — پیل ‎۵۴×۲۸‎ با شستِ لغزان و آیکون‌های
 * Sun/Moon از پک مرجع ([DropIcons]). روشن: شست سمت آغاز (راست در RTL) با
 * خورشید سرمه‌ای روی سفید؛ تیره: شست به سمت انتها می‌لغزد و ماه دیده می‌شود.
 * نقش Switch برای دسترسی‌پذیری دارد و انتخاب در [AppState] ذخیره می‌شود
 * (ماندگار در اجرای بعدی برنامه از طریق MainActivity).
 */
@Composable
private fun ThemeSwitch(darkTheme: Boolean, onToggle: () -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val thumbProgress by animateFloatAsState(
        targetValue = if (darkTheme) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = Motion.WebEaseInOut),
        label = "themeThumb"
    )
    val thumbShift = (if (rtl) (-26).dp else 26.dp) * thumbProgress
    Box(
        modifier = Modifier
            .size(width = 54.dp, height = 28.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Zeynx.Black)
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(99.dp))
            .semantics {
                contentDescription =
                    if (darkTheme) "پوستهٔ تیره فعال است" else "پوستهٔ روشن فعال است"
            }
            .toggleable(value = darkTheme, onValueChange = { onToggle() }, role = Role.Switch)
    ) {
        Icon(
            imageVector = DropIcons.Sun,
            contentDescription = null,
            tint = Zeynx.HeaderMuted.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .size(15.dp)
        )
        Icon(
            imageVector = DropIcons.Moon,
            contentDescription = null,
            tint = Zeynx.HeaderMuted.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .size(15.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 3.dp)
                .offset(x = thumbShift)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (darkTheme) DropIcons.Moon else DropIcons.Sun,
                contentDescription = null,
                tint = Zeynx.Accent,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/** نشان رسمی سلیم‌وند، استخراج‌شده از لوگوی ارسالی برند و مشترک با icon/Splash. */
@Composable
fun AppLogo(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 39.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(Zeynx.Deep),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.salimvand_logo_mark),
            contentDescription = "نشان سلیم‌وند",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp)
        )
    }
}

/** خانهٔ داک پایینی — چهار خانهٔ عادی + دکمهٔ مرکزی اسکن (مثل تصویر مرجع) */
data class BottomNavItemData(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val selected: Boolean,
    /** دکمهٔ دایره‌ای مرکزیِ بیرون‌زده از داک (اسکن بارکد) */
    val center: Boolean = false,
    val onClick: () -> Unit
)

/**
 * داک پایینی — پورت مستقیم مسیر SVG مرجع در WalletApp.tsx:
 * `M41 706C41 691 50 682 66 682H161C176 682 179 667.5 204.5 667.5S233 682 248 682H348…`
 * یعنی نوار تمام‌عرضِ چسبیده به پایین صفحه با گوشه‌های بالایی افقیِ ۴۵ و
 * ارتفاع قوسِ ۳۰، قوس وسطِ فقط ۱۴٫۵ بالاتر از لبهٔ تخت (بدون سکوی تخت — یک گنبد نرم)
 * و گوشه‌های پایینیِ ۴۵ که کف صفحه را پر می‌کنند. ارتفاع کامل مسیر ۹۲ است تا
 * منو به نوار ناوبری سیستم نزدیک بماند. روی اندروید اینست ناوبری سیستم به
 * پایین آن اضافه می‌شود تا لایم با ناوبری سیستم ادغام شود و ردیف آیتم‌ها
 * بالای آن بایستد. دایرهٔ مرکزی ۵۵ با گرادیان شعاعی ‎#8b9d27→#475209→#1c2402‎
 * و حلقهٔ موج ۲٫۴ ثانیه‌ای (با تأخیر شروع ۱٫۵s) عین مرجع است.
 * ورود کل داک با anim-nav: از ‎translateY(110px)‎، ‏.۸s با تأخیر ‎.۳s‎.
 * فراخواند باید آن را با align در پایینِ والدِ تمام‌صفحه قرار دهد.
 */
@Composable
fun BottomNav(
    items: List<BottomNavItemData>,
    modifier: Modifier = Modifier
) {
    val haptics = rememberAppHaptics()
    val barHeight = Dimens.NavHeight
    // ارتفاع قوس وسط بالای نوار — در مرجع ۱۴٫۵ (NavHillHeight)
    val protrusion = Dimens.NavHillHeight
    // ارتفاع ناوبری سیستم: لایم داک تا پایین فیزیکی صفحه کشیده می‌شود و با
    // ناوبری سیستم ادغام می‌شود؛ ردیف نسبت به بالای داک ثابت می‌ماند.
    val navInset = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    // حلقهٔ موج دکمهٔ مرکزی — .fab:before با انیمیشن wave ‏۲٫۴s و تأخیر ۱٫۵s
    var ringReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1500)
        ringReady = true
    }
    val ringTransition = rememberInfiniteTransition(label = "fabWave")
    val ringProgress by ringTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400),
            repeatMode = RepeatMode.Restart
        ),
        label = "fabWaveProgress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            // ارتفاع قبلی برای نزدیک ماندن به نوار سیستم؛ inset فقط امتداد پایین را اضافه می‌کند.
            .height(Dimens.NavOverlayHeight + navInset)
            .webEnter(
                entranceKey = "app:bottom-navigation",
                delayMillis = 300,
                durationMillis = 800,
                fromY = 110.dp,
                easing = Motion.WebNav
            )
    ) {
        // مسیر دقیق SVG مرجع، با مختصات dp متناظر با بوم ۳۳۲تایی طرح اصلی
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val flatTopY = protrusion.toPx()
            val bottomY = size.height
            val cx = w / 2f
            val hillHalf = 43.5.dp.toPx()
            val topCornerX = Dimens.RadiusNavTop.toPx()
            val topCornerY = Dimens.RadiusNavTopVertical.toPx()
            // کنترل‌های منحنی به نسبت مرجع؛ انحنای افقی ۴۵ بدون افزایش فاصلهٔ منو.
            val cornerControlX = topCornerX * 0.375f
            val cornerControlY = topCornerY * 0.375f

            val path = Path().apply {
                moveTo(0f, flatTopY + topCornerY)
                // گوشهٔ بالای چپ: انحنای افقی ۴۵ با کنترل‌های متناسب
                cubicTo(
                    x1 = 0f, y1 = flatTopY + cornerControlY,
                    x2 = cornerControlX, y2 = flatTopY,
                    x3 = topCornerX, y3 = flatTopY
                )
                lineTo(cx - hillHalf, flatTopY)
                // گنبد وسط — اعداد دقیق مسیر مرجع: دهانهٔ ۸۷ (از ۱۲۰ تا ۲۰۷)، کنترل‌های ۱۵ و ۲۵٫۵، رأس در مرکز
                cubicTo(
                    x1 = cx - hillHalf + 15.dp.toPx(), y1 = flatTopY,
                    x2 = cx - 25.5.dp.toPx(), y2 = 0f,
                    x3 = cx, y3 = 0f
                )
                cubicTo(
                    x1 = cx + 25.5.dp.toPx(), y1 = 0f,
                    x2 = cx + hillHalf - 15.dp.toPx(), y2 = flatTopY,
                    x3 = cx + hillHalf, y3 = flatTopY
                )
                lineTo(w - topCornerX, flatTopY)
                // گوشهٔ بالای راست — کنترل y باید به سمت پایین باشد تا قوس کامل شود
                cubicTo(
                    x1 = w - cornerControlX, y1 = flatTopY,
                    x2 = w, y2 = flatTopY + cornerControlY,
                    x3 = w, y3 = flatTopY + topCornerY
                )
                lineTo(w, bottomY - 45.dp.toPx())
                // گوشهٔ پایین راست (۴۵×۴۵ با کنترل‌های ۱۷/۲۸ مرجع)
                cubicTo(
                    x1 = w, y1 = bottomY - 17.dp.toPx(),
                    x2 = w - 17.dp.toPx(), y2 = bottomY,
                    x3 = w - 45.dp.toPx(), y3 = bottomY
                )
                lineTo(45.dp.toPx(), bottomY)
                // گوشهٔ پایین چپ
                cubicTo(
                    x1 = 17.dp.toPx(), y1 = bottomY,
                    x2 = 0f, y2 = bottomY - 17.dp.toPx(),
                    x3 = 0f, y3 = bottomY - 45.dp.toPx()
                )
                lineTo(0f, flatTopY + topCornerY)
                close()
            }
            drawPath(path, Zeynx.Accent)
        }

        // ردیف آیتم‌ها از لبهٔ تخت شروع می‌شود و پدینگ ۹ دارد (مختصات مرجع).
        // inset فقط ارتفاع مسیر را به پایین اضافه می‌کند؛ آیتم‌ها جابه‌جا نمی‌شوند.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = protrusion)
                .fillMaxWidth()
                .height(barHeight)
                .padding(horizontal = 17.dp)
                .padding(top = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            items.forEach { item ->
                if (item.center) {
                    // جای خالی مرکز؛ خودِ دکمه بیرون از نوار رندر می‌شود
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    val foreground by animateColorAsState(
                        targetValue = if (item.selected) Zeynx.NavActive else Zeynx.MutedOnLime,
                        animationSpec = Motion.Color,
                        label = "navForeground"
                    )
                    // جهش آیکونِ تازه‌انتخاب‌شده — .nav.on>span ‏bounce ‏.۵s در مرجع
                    // (‎۴۰٪‎: ‏translateY(-6px) scale(1.15)‎)
                    val bounce = remember(item.label) { Animatable(0f) }
                    LaunchedEffect(item.selected) {
                        if (item.selected) {
                            bounce.snapTo(0f)
                            bounce.animateTo(1f, tween(durationMillis = 200, easing = Motion.WebSheet))
                            bounce.animateTo(0f, tween(durationMillis = 300, easing = Motion.WebSheet))
                        }
                    }
                    val bounceValue = bounce.value
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.RadiusNavItem))
                            .bouncyClick(scale = 0.9f, onClick = {
                                haptics.tick()
                                item.onClick()
                            }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Box(
                            modifier = Modifier.height(21.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (item.selected) item.filledIcon else item.outlinedIcon,
                                contentDescription = item.label,
                                tint = foreground,
                                modifier = Modifier
                                    .size(20.dp)
                                    .offset(y = (-6f * bounceValue).dp)
                                    .scale(1f + bounceValue * 0.15f)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = foreground,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // دکمهٔ مرکزی اسکن — ۵۵×۵۵؛ در مرجع رأسش ۳٫۵ پایین‌تر از رأس گنبد است
        val centerItem = items.firstOrNull { it.center }
        if (centerItem != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 3.5.dp)
                    .size(55.dp)
                    .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                    .bouncyClick(scale = 0.9f, onClick = {
                        haptics.tick()
                        centerItem.onClick()
                    }),
                contentAlignment = Alignment.Center
            ) {
                if (ringReady) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(55.dp)
                            .scale(1f + ringProgress * 0.4f)
                            .alpha((1f - ringProgress) * 0.9f)
                            .border(1.5.dp, Zeynx.FabRing, CircleShape)
                    )
                }
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Zeynx.OliveTop, Zeynx.OliveMid, Zeynx.OliveBottom),
                            center = Offset(size.width * 0.3f, size.height * 0.25f),
                            radius = size.minDimension * 0.72f
                        ),
                        radius = size.minDimension / 2f
                    )
                }
                Icon(
                    imageVector = centerItem.outlinedIcon,
                    contentDescription = centerItem.label,
                    tint = Zeynx.FabIcon,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

/**
 * دکمهٔ شناور — معادل .fab مرجع: دایرهٔ ۵۵ با گرادیان شعاعی،
 * حلقهٔ موج ۲٫۴s و press scale(.9).
 */
@Composable
fun AppFab(
    visible: Boolean,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(Motion.bouncy()) + fadeIn(Motion.Fade),
        exit = scaleOut(Motion.gooey()) + fadeOut(Motion.Fade)
    ) {
        Box(
            modifier = Modifier
                .size(55.dp)
                .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                .bouncyClick(scale = 0.9f, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            // حلقهٔ موج — .fab:before با انیمیشن wave ‏۲٫۴s
            var ringReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(Motion.WaveDelayMillis.toLong())
                ringReady = true
            }
            if (ringReady) {
                val ringTransition = rememberInfiniteTransition(label = "fabWave")
                val ringProgress by ringTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = Motion.WaveMillis),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "fabWaveProgress"
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(55.dp)
                        .scale(1f + ringProgress * 0.4f)
                        .alpha((1f - ringProgress) * 0.9f)
                        .border(1.5.dp, Zeynx.FabRing, CircleShape)
                )
            }
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Zeynx.OliveTop, Zeynx.OliveMid, Zeynx.OliveBottom),
                        center = Offset(size.width * 0.3f, size.height * 0.25f),
                        radius = size.minDimension * 0.72f
                    ),
                    radius = size.minDimension / 2f
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Zeynx.FabIcon,
                modifier = Modifier.size(25.dp)
            )
        }
    }
}

/**
 * کارت خلاصهٔ برندی — پورت کارت Total Balance مرجع (.card):
 * گوشه‌های بالا ۲۵ و پایین ۴۵، موج درخشش ۶s، ورود anim-card (از ‎+30px‎ و مقیاس ‎.92‎، ‏.8s با تأخیر ‎.08s‎).
 */
@Composable
fun BrandSummaryCard(
    label: String,
    value: String,
    unit: String,
    meta: String,
    modifier: Modifier = Modifier,
    stats: List<Pair<String, String>> = emptyList(),
    entranceKey: String
) {
    val cardShape = RoundedCornerShape(
        topStart = Dimens.RadiusCard,
        topEnd = Dimens.RadiusCard,
        bottomStart = Dimens.RadiusCardBottom,
        bottomEnd = Dimens.RadiusCardBottom
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = entranceKey,
                delayMillis = Motion.CardDelayMillis,
                durationMillis = Motion.CardMillis,
                fromY = Motion.CardOffset.dp,
                fromScale = Motion.CardScale,
                easing = Motion.WebSpring
            )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = Zeynx.CardOnShell,
            contentColor = Zeynx.CardAmount,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 17.dp, bottom = 17.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = Zeynx.CardLabel
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 32.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = Zeynx.CardAmount,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        ),
                        color = Zeynx.HeaderMuted,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        lineHeight = 13.sp
                    ),
                    color = Zeynx.CardLabel
                )
                if (stats.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(13.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.12f))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        stats.forEachIndexed { index, (statValue, statLabel) ->
                            if (index > 0) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(30.dp)
                                        .background(Color.White.copy(alpha = 0.13f))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = statValue,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Zeynx.CardAmount,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        lineHeight = 12.sp
                                    ),
                                    color = Zeynx.HeaderMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        ShineOverlay(shape = cardShape, modifier = Modifier.matchParentSize())
    }
}

/** تزئینات برند برای پس‌زمینه */
val BrandGradientColors: List<Color>
    @Composable
    get() = listOf(LocalAppColors.current.brand900, LocalAppColors.current.brand800)
