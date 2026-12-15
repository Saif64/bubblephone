package io.github.saif64.bubblephone.design

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Composable
fun GroupTitle(text: String) =
    Text(
        text,
        Modifier.padding(start = 2.dp, end = 2.dp, top = 17.dp, bottom = 8.dp).semantics { heading() },
        color = BubbleColors.TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )

/** Rows on one card. Each but the first starts with a [Line]. */
@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BubbleColors.Surface)
            .border(1.dp, BubbleColors.Border, shape),
        content = content,
    )
}

@Composable
fun Line() = Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(BubbleColors.Border))

/** A row that opens something. [value] is what is chosen now. */
@Composable
fun OpenRow(
    title: String,
    onClick: () -> Unit,
    body: String? = null,
    @DrawableRes icon: Int? = null,
    value: String = "",
    height: Dp = if (body == null) 50.dp else 62.dp,
    trailing: (@Composable () -> Unit)? = null,
) = RowFrame(Modifier.clickable(role = Role.Button, onClick = onClick), title, body, icon, height) {
    if (trailing != null) {
        trailing()
    } else {
        Row(Modifier.padding(start = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Text(value, color = BubbleColors.TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(painterResource(BubbleIcons.Chevron), contentDescription = null, Modifier.size(18.dp), BubbleColors.TextSecondary)
        }
    }
}

/** A row that is on or off: the whole row is the switch. */
@Composable
fun SwitchRow(
    title: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    body: String? = null,
    @DrawableRes icon: Int? = null,
    height: Dp = if (body == null) 50.dp else 62.dp,
) = RowFrame(Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange), title, body, icon, height) {
    val at by animateDpAsState(if (on) 24.dp else 4.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "switch")
    Box(
        Modifier.size(52.dp, 32.dp).background(if (on) BubbleColors.FirstSim else SwitchOff, RoundedCornerShape(16.dp)),
        Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = at).size(24.dp).background(if (on) readableOn(BubbleColors.FirstSim) else Color.White, CircleShape))
    }
}

/** A row that is ticked or not. */
@Composable
fun TickRow(
    title: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    body: String,
    @DrawableRes icon: Int,
) = RowFrame(Modifier.toggleable(on, role = Role.Checkbox, onValueChange = onChange), title, body, icon, 58.dp) {
    Box(Modifier.size(20.dp)) {
        if (on) Icon(painterResource(BubbleIcons.Check), contentDescription = null, Modifier.size(20.dp), BubbleColors.TextPrimary)
    }
}

@Composable
private fun RowFrame(
    action: Modifier,
    title: String,
    body: String?,
    @DrawableRes icon: Int?,
    height: Dp,
    trailing: @Composable () -> Unit,
) {
    Row(
        action.fillMaxWidth().heightIn(min = height).padding(horizontal = 14.dp, vertical = 4.dp),
        Arrangement.spacedBy(13.dp),
        Alignment.CenterVertically,
    ) {
        icon?.let { Icon(painterResource(it), contentDescription = null, Modifier.size(21.dp), BubbleColors.Link) }
        Column(Modifier.weight(1f)) {
            Text(title, color = BubbleColors.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 1.35.em)
            body?.let { Text(it, color = BubbleColors.TextSecondary, fontSize = 13.sp, lineHeight = 1.35.em) }
        }
        trailing()
    }
}

/** The white round Back button at the top of a page. */
@Composable
fun BackButton(
    label: String,
    onBack: () -> Unit,
) = RoundButton(
    BubbleIcons.Back,
    label,
    onBack,
    BubbleColors.Surface,
    BubbleColors.TextPrimary,
    Modifier.border(1.dp, BubbleColors.Border, CircleShape),
    iconSize = 22.dp,
)

private val SwitchOff = Color(0xFF85858C)
