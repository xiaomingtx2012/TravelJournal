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
            "用户协议与隐私政策",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = textColor
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "更新日期 2026 年 11 月 28 日 · 版本 1.0",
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
                    "欢迎使用「行程足迹」。开始记录你的旅程前，请阅读以下条款。它们用尽量直白的语言写成，说明我们如何对待你的数据。",
                    fontSize = 13.5.sp,
                    lineHeight = 22.sp,
                    color = textColor.copy(alpha = 0.75f)
                )

                Clause(
                    "一、服务说明",
                    "行程足迹是一款本地优先的个人行程记录工具，帮助你整理自己乘坐过的航班与列车。本应用由个人开发者免费提供，不设账号体系、不含广告、不做商业运营。"
                )
                Clause(
                    "二、数据存储与同步",
                    "• 你的行程数据默认仅保存在本机数据库中，卸载应用即随之删除。\n" +
                        "• 当你主动点击「云端同步」时，行程数据会加密传输至开发者提供的同步服务。服务端仅以应用自动生成的随机设备标识区分数据归属，不收集姓名、手机号、账号密码、通讯录、精确位置等任何个人身份信息。\n" +
                        "• 若你不希望数据离开本机，请不要使用同步功能，其余功能均可正常离线使用。"
                )
                Clause(
                    "三、权限用途",
                    "• 网络访问：查询航班与车次、加载地图底图、检查版本更新。\n" +
                        "• 网络状态：识别离线场景并给出提示。\n" +
                        "• 存储读写：仅在你主动保存或分享足迹卡片时写入图片文件。\n" +
                        "应用不申请定位、通讯录、短信、相机、麦克风等权限。"
                )
                Clause(
                    "四、第三方服务",
                    "• 地图底图来自 OpenStreetMap（ODbL 协议），由 osmdroid 渲染。\n" +
                        "• 车次与经停站数据来自中国铁路 12306 公开查询接口；航班航线来自 adsbdb 公共航空数据库；车站坐标由 OpenStreetMap Nominatim 提供。\n" +
                        "• 版本更新检查通过 GitHub Releases 接口完成，请求中不含任何个人信息。\n" +
                        "上述第三方服务的数据准确性由其提供方负责。"
                )
                Clause(
                    "五、信息准确性",
                    "航班号、车次与经停信息会随航季与铁路调图变化，查询结果仅供参考，不构成乘车或乘机依据。出行请以承运方官方发布的信息为准。"
                )
                Clause(
                    "六、责任限制",
                    "本应用为免费工具，按「现状」提供，不附带任何明示或默示担保。因使用或无法使用本应用而产生的间接损失，开发者不承担责任。"
                )
                Clause(
                    "七、协议更新",
                    "协议内容修订时版本号会递增，应用将重新请求你确认。若你继续使用，即视为接受更新后的条款。"
                )
                Clause(
                    "八、联系我们",
                    "有任何疑问或数据删除请求，可通过 GitHub 仓库提交 Issue：\ngithub.com/xiaomingtx2012/TravelJournal"
                )

                Spacer(Modifier.height(10.dp))
                if (!viewMode) {
                    Text(
                        "点击下方「同意并继续」即表示你已阅读并接受上述全部条款。",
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
                text = "返回",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassButton(
                    text = "不同意",
                    onClick = onReject,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "同意并继续",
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
