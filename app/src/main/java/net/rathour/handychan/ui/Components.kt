package net.rathour.handychan.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close

object AppInfo {
    const val BUILD_DATE = "1 December 2026"
}

fun relTime(epochSeconds: Long): String {
    if (epochSeconds <= 0L) return ""
    val diff = System.currentTimeMillis() / 1000L - epochSeconds
    return when {
        diff < 60L -> "just now"
        diff < 3600L -> "${diff / 60L}m ago"
        diff < 86400L -> "${diff / 3600L}h ago"
        diff < 86400L * 30L -> "${diff / 86400L}d ago"
        diff < 86400L * 365L -> "${diff / (86400L * 30L)}mo ago"
        else -> "${diff / (86400L * 365L)}y ago"
    }
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}

@Composable
fun IconBtn(
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalHC.current.text2,
    pressed: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 44.dp
) {
    val hc = LocalHC.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) hc.primaryC else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun HcChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    dot: Color? = null,
    selectedBg: Color = LocalHC.current.primaryC,
    selectedInk: Color = LocalHC.current.onPrimaryC,
    baseBg: Color = Color.Transparent,
    count: Int? = null
) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (selected) selectedBg else baseBg)
            .border(BorderStroke(1.dp, if (selected) selectedBg else hc.outline2), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = if (selected) selectedInk else hc.text,
            fontSize = 14.sp,
            maxLines = 1
        )
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = count.toString(),
                color = if (selected) selectedInk else hc.text2,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun HcCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(hc.surface)
            .border(BorderStroke(1.dp, hc.outline), shape)
    ) {
        content()
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    val hc = LocalHC.current
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(hc.outline)
    )
}

/** Brand header used on the top-level screens: name, small grey status and optional actions. */
@Composable
fun BrandHeader(status: String, actions: @Composable () -> Unit = {}) {
    val hc = LocalHC.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "HandyChan",
                color = hc.text,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = hc.titleFont
            )
            Text(text = status, color = hc.text2, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

/** Header for inner screens: back button, title and actions. */
@Composable
fun InnerHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    val hc = LocalHC.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBtn(
            icon = Icons.Filled.ArrowBack,
            desc = "Back",
            onClick = onBack
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = title,
                color = hc.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = hc.titleFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = hc.text2,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

@Composable
fun EmptyState(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val hc = LocalHC.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = hc.outline2, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text(text = text, color = hc.text2, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)?) {
    val hc = LocalHC.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = message, color = hc.red, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            PillButton(text = "Try again", onClick = onRetry, filled = true)
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true
) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(50)
    val bg = if (filled) hc.primary else Color.Transparent
    val ink = if (filled) hc.onPrimary else hc.primary
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (enabled) bg else hc.surface3)
            .border(BorderStroke(1.dp, if (filled) bg else hc.outline2), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) ink else hc.text2,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** A pill-shaped search box that grabs focus when it appears. */
@Composable
fun SearchBox(
    value: String,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val hc = LocalHC.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (ignored: Exception) {
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(hc.surface3)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(text = placeholder, color = hc.text2, fontSize = 15.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = hc.text, fontSize = 15.sp),
                cursorBrush = SolidColor(hc.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
            )
        }
        IconBtn(icon = Icons.Filled.Close, desc = "Close search", onClick = onClose, size = 40.dp)
    }
}

/** Connected options in one pill, like a segmented button. */
@Composable
fun Segmented(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val hc = LocalHC.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, hc.outline2), shape)
    ) {
        for ((i, opt) in options.withIndex()) {
            val on = opt.first == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .background(if (on) hc.primaryC else Color.Transparent)
                    .clickable(role = Role.Button) { onSelect(opt.first) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = opt.second,
                    color = if (on) hc.onPrimaryC else hc.text,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1
                )
            }
            if (i < options.size - 1) {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(40.dp)
                        .background(hc.outline2)
                )
            }
        }
    }
}
