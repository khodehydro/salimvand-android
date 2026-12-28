package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.BuildConfig
import com.hydro.salimvand.data.ConflictDecision
import com.hydro.salimvand.data.OperationLog
import com.hydro.salimvand.data.SyncConflict
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.IconTile
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.SectionHeader
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.num
import com.hydro.salimvand.util.timeFa

/**
 * صف همگام‌سازی: مشاهدهٔ وضعیت هر عملیات و حل تضادها.
 * مطابق بخش‌های ۱۳ تا ۱۵ نقشهٔ راه.
 */
@Composable
fun SyncQueueContent(state: AppState) {
    val colors = LocalAppColors.current
    val operations = state.operations
    val conflicts = state.conflicts

    Column {
        SheetHeader(
            title = "همگام‌سازی",
            subtitle = "عملیات‌ها ابتدا در صف محلی می‌مانند و بعد ارسال می‌شوند",
            onClose = { state.closeSheet() },
            icon = DropIcons.Sync
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QueueStat(
                label = "در صف ارسال",
                entranceKey = "sync-queue:stat:pending",
                value = state.pendingCount.num(),
                icon = DropIcons.Clock,
                tint = colors.brand300,
                background = colors.infoSoft,
                modifier = Modifier.weight(1f)
            )
            QueueStat(
                label = "تضادها",
                entranceKey = "sync-queue:stat:conflicts",
                value = conflicts.count { it.isOpen }.num(),
                icon = DropIcons.Warning,
                tint = colors.warn,
                background = colors.warnSoft,
                modifier = Modifier.weight(1f)
            )
            QueueStat(
                label = "ثبت‌شده",
                entranceKey = "sync-queue:stat:applied",
                value = operations.count { it.status == SyncStatus.APPLIED }.num(),
                icon = DropIcons.Check,
                tint = colors.ok,
                background = colors.okSoft,
                modifier = Modifier.weight(1f)
            )
        }

        if (conflicts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(
                title = "تضادها",
                subtitle = "نیازمند تصمیم شما"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                conflicts.forEach { conflict ->
                    ConflictCard(state = state, conflict = conflict)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SectionHeader(
            title = "عملیات",
            subtitle = "${operations.size.num()} مورد"
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (operations.isEmpty()) {
            EmptyState(
                entranceKey = "sync-queue:empty",
                icon = DropIcons.Check,
                message = "همهٔ تغییرها با سرور همگام است.",
                hint = "عملیات جدید ابتدا در این صف قرار می‌گیرد و سپس ارسال می‌شود."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                operations.forEach { operation ->
                    OperationRow(
                        state = state,
                        operation = operation
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val failedCount = operations.count { it.status == SyncStatus.FAILED }
        if (failedCount > 0) {
            AppButton(
                text = "تلاش مجدد همهٔ ناموفق‌ها (${failedCount.num()})",
                onClick = { state.retryAllFailed() },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        AppButton(
            text = "بررسی وضعیت عملیات در سرور",
            onClick = { state.reconcileQueue() },
            variant = AppButtonVariant.Soft,
            icon = DropIcons.Sync,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (BuildConfig.DEBUG) {
            AppButton(
                text = "شبیه‌سازی تضاد (تست رابط)",
                onClick = { state.simulateConflict() },
                variant = AppButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "تضادها از GET /api/v1/sync/conflicts خوانده می‌شوند و تصمیم شما با POST به سرور ارسال می‌گردد.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
}

@Composable
private fun QueueStat(
    label: String,
    entranceKey: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = modifier.webEnter(
            entranceKey = entranceKey,
            durationMillis = Motion.PopMillis,
            fromScale = Motion.PopScale,
            easing = Motion.WebPop
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp)
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            IconTile(icon = icon, size = 33.dp, iconSize = 17.dp, tint = tint, background = background)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = colors.text)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.text3, maxLines = 1)
        }
    }
}

@Composable
private fun OperationRow(state: AppState, operation: OperationLog) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "sync-queue:operation:${operation.operationId}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.RadiusControl),
        containerColor = colors.surface2,
        borderColor = Color.Transparent,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = operation.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfoPill(
                        text = operation.type,
                        tint = colors.text2,
                        background = colors.surface3
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = operation.createdAt.timeFa(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            SyncBadge(status = operation.status)
        }
        // پیام دقیق سرور برای عملیات ناموفق (قرارداد: عیناً به کاربر نشان داده شود)
        if (operation.status == SyncStatus.FAILED && operation.lastError.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = operation.lastError,
                style = MaterialTheme.typography.labelMedium,
                color = colors.danger
            )
        }
        // عملیات ناموفق را می‌توان دوباره به صف برگرداند یا حذف کرد
        if (operation.status == SyncStatus.FAILED) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppButton(
                    text = "تلاش مجدد",
                    onClick = { state.retryOperation(operation.operationId) },
                    variant = AppButtonVariant.Soft,
                    icon = DropIcons.Sync,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = "حذف",
                    onClick = { state.dismissOperation(operation.operationId) },
                    variant = AppButtonVariant.Ghost,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ConflictCard(state: AppState, conflict: SyncConflict) {
    val colors = LocalAppColors.current
    val resolving = conflict.status == "resolving"

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "sync-queue:conflict:${conflict.id}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        containerColor = colors.warnSoft,
        borderColor = colors.warn.copy(alpha = 0.35f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = DropIcons.Warning,
                size = 36.dp,
                iconSize = 18.dp,
                tint = colors.warn,
                background = colors.surface
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conflict.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfoPill(
                        text = conflict.code,
                        tint = colors.warn,
                        background = colors.surface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = conflict.createdAt.timeFa(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "عملیات: ${conflict.type}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
        if (conflict.serverStateJson != null) {
            Text(
                text = "وضعیت سرور: ${conflict.serverStateJson}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (conflict.status == "open") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppButton(
                    text = ConflictDecision.ACCEPT_SERVER.label,
                    onClick = { state.resolveConflict(conflict.id, ConflictDecision.ACCEPT_SERVER) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "تکرار مستقیم تا زمانی که سرور برای تضاد یک عملیات تازه صادر نکند در دسترس نیست.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppButton(
                    text = ConflictDecision.REJECT.label,
                    onClick = { state.resolveConflict(conflict.id, ConflictDecision.REJECT) },
                    variant = AppButtonVariant.Outline,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = ConflictDecision.NEW_DRAFT.label,
                    onClick = { state.resolveConflict(conflict.id, ConflictDecision.NEW_DRAFT) },
                    variant = AppButtonVariant.Ghost,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            InfoPill(
                text = if (resolving) "در حال اعلام تصمیم به سرور…" else "حل شد (${conflict.resolution})",
                tint = if (resolving) colors.warn else colors.ok,
                background = if (resolving) colors.surface else colors.okSoft
            )
        }
    }
}
