package org.ocsigram.lite.ui.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import org.ocsigram.lite.R
import org.ocsigram.lite.tdlib.ConnectionState

@Composable
fun OcsiTopBar(
    connectionState: ConnectionState,
    isDark: Boolean,
    titleOverride: String? = null,
    onBack: (() -> Unit)? = null,
    onSearch: () -> Unit,
    onSavedMessages: () -> Unit,
    onArchive: () -> Unit,
    onThemeToggle: () -> Unit,
    onProxy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val title = titleOverride ?: when (connectionState) {
        ConnectionState.WaitingForNetwork -> stringResource(R.string.connection_waiting_network)
        ConnectionState.Connecting -> stringResource(R.string.connection_connecting)
        ConnectionState.ConnectingToProxy -> stringResource(R.string.connection_connecting_proxy)
        ConnectionState.Updating -> stringResource(R.string.connection_updating)
        ConnectionState.Ready -> stringResource(R.string.chat_app_name)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .height(56.dp)
                    .fillMaxWidth()
                    .padding(start = if (onBack == null) 16.dp else 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                }
                AnimatedContent(
                    targetState = title,
                    modifier = Modifier.weight(1f),
                    label = "topBarTitle",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.chat_search_hint))
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_menu_saved)) },
                            onClick = { menuExpanded = false; onSavedMessages() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_menu_archive)) },
                            onClick = { menuExpanded = false; onArchive() },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(
                                    if (isDark) R.string.theme_enable_light
                                    else R.string.theme_enable_dark,
                                ))
                            },
                            onClick = { menuExpanded = false; onThemeToggle() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_menu_proxy)) },
                            onClick = { menuExpanded = false; onProxy() },
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            )
        }
    }
}

data class FloatingTabItem(
    val label: String,
    val icon: ImageVector,
    val badge: Int = 0,
)

@Composable
fun OcsiFloatingTabBar(
    items: List<FloatingTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "tabPosition",
    )
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Surface(
        modifier = modifier
            .widthIn(max = 328.dp)
            .fillMaxWidth()
            .height(56.dp)
            .shadow(8.dp, CircleShape)
            .border(1.dp, borderColor, CircleShape),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        shadowElevation = 8.dp,
    ) {
        BoxWithConstraints(Modifier.padding(4.dp)) {
            val tabWidth = maxWidth / items.size
            Box(
                Modifier
                    .offset { IntOffset((tabWidth.toPx() * position).roundToInt(), 0) }
                    .width(tabWidth)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            )
            Row(Modifier.height(48.dp)) {
                items.forEachIndexed { index, item ->
                    FloatingTab(
                        item = item,
                        selected = index == selectedIndex,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingTab(
    item: FloatingTabItem,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .semantics { role = Role.Tab }
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                item.icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.badge > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 7.dp, y = (-4).dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.tertiary,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = item.badge.coerceAtMost(99).toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(1.dp))
        Text(
            text = item.label,
            fontSize = 11.sp,
            maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
