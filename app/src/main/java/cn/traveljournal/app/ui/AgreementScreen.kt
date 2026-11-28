package cn.traveljournal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.ui.glass.GlassButton
import cn.traveljournal.app.ui.glass.GlassCard
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.i18n.LocalStrings

/**
 * 首次启动的用户协议页。
 * 未同意前不进入主界面，也不进行任何联网请求。
 */
@Composable
fun AgreementScreen(
    onAgree: () -> Unit,
    onReject: () -> Unit,
    viewMode: Boolean = false,
    onBack: () -> Unit = {}
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val s = LocalStrings.current

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Spacer(Modifier.height(18.dp))

        // 盾牌图标
        Box(
            Modifier
                .size(64.dp)
                .clip(SquircleShape(20.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("🛡", fontSize = 30.sp)
        }

        Spacer(Modifier.height(18.dp))
        Text(
            s.agreementTitle,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = textColor
        )
        Spacer(Modifier.height(6.dp))
        Text(
            s.agreementDate,
            fontSize = 12.5.sp,
            color = textColor.copy(alpha = 0.5f)
        )

        Spacer(Modifier.height(16.dp))

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = SquircleShape(28.dp)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Text(
                    s.agreementIntro,
                    fontSize = 13.5.sp,
                    lineHeight = 22.sp,
                    color = textColor.copy(alpha = 0.75f)
                )

                s.agreementClauses.forEach { (title, body) ->
                    Clause(title, body)
                }

                Spacer(Modifier.height(10.dp))
                if (!viewMode) {
                    Text(
                        s.agreementFooter,
                        fontSize = 13.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor.copy(alpha = 0.9f)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        if (viewMode) {
            GlassButton(
                text = s.back,
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassButton(
                    text = s.disagree,
                    onClick = onReject,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = s.agree,
                    onClick = onAgree,
                    modifier = Modifier.weight(1.35f),
                    accent = true
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun Clause(title: String, body: String) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Spacer(Modifier.height(18.dp))
    Text(
        title,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = textColor.copy(alpha = 0.95f),
        letterSpacing = (-0.1).sp
    )
    Spacer(Modifier.height(7.dp))
    Text(
        body,
        fontSize = 13.sp,
        lineHeight = 21.5.sp,
        color = textColor.copy(alpha = 0.66f)
    )
}
