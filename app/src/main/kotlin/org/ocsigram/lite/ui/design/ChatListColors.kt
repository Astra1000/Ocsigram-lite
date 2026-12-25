package org.ocsigram.lite.ui.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.ocsigram.lite.ui.design.foundation.LocalOcsiDarkTheme

@Immutable
data class ChatListColors(
    val title: Color,
    val preview: Color,
    val time: Color,
    val divider: Color,
    val unread: Color,
    val mutedUnread: Color,
    val draft: Color,
    val typing: Color,
    val verified: Color,
    val mutedIcon: Color,
    val pinnedIcon: Color,
    val online: Color,
    val deliverySent: Color,
    val deliveryRead: Color,
    val deliveryFailed: Color,
    val titleStyle: TextStyle,
    val previewStyle: TextStyle,
    val timeStyle: TextStyle,
)

@Composable
fun chatListColors(): ChatListColors {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalOcsiDarkTheme.current
    return ChatListColors(
        title = if (dark) Color(0xFFF1F1F1) else Color(0xFF1A1D21),
        preview = if (dark) Color(0xFF828282) else Color(0xFF75787A),
        time = if (dark) Color(0xFF787878) else Color(0xFF848688),
        divider = if (dark) Color(0xFF000000) else Color(0xFFD9D9D9),
        unread = if (dark) Color(0xFF399EF3) else Color(0xFF229AF0),
        mutedUnread = if (dark) Color(0xFF454545) else Color(0xFFBEC3C7),
        draft = if (dark) Color(0xFFE57373) else Color(0xFFDD4B39),
        typing = if (dark) scheme.primary else scheme.primary,
        verified = Color(0xFF33A8E6),
        mutedIcon = if (dark) Color(0xFF767676) else Color(0xFFBDC1C4),
        pinnedIcon = if (dark) Color(0xFF919294) else Color(0xFF919294),
        online = if (dark) Color(0xFF37A4F9) else Color(0xFF4BCB1C),
        deliverySent = if (dark) Color(0xFFB0B0B0) else Color(0xFF848688),
        deliveryRead = if (dark) scheme.primary else scheme.primary,
        deliveryFailed = scheme.error,
        titleStyle = TextStyle(
            fontSize = 17.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            color = if (dark) Color(0xFFF1F1F1) else Color(0xFF1A1D21),
        ),
        previewStyle = TextStyle(
            fontSize = 16.sp,
            lineHeight = 19.sp,
            color = if (dark) Color(0xFF828282) else Color(0xFF75787A),
        ),
        timeStyle = TextStyle(
            fontSize = 12.sp,
            color = if (dark) Color(0xFF787878) else Color(0xFF848688),
        ),
    )
}
