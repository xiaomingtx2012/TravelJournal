package cn.traveljournal.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.ui.AppTheme
import cn.traveljournal.app.ui.LevelDialogContent
import cn.traveljournal.app.ui.PerfCheckScreen
import cn.traveljournal.app.ui.glass.AuroraBackground
import cn.traveljournal.app.ui.glass.GlassCard
import cn.traveljournal.app.ui.glass.LocalGlassLevel
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.i18n.LocalStrings
import org.junit.Rule
import org.junit.Test

/** 画质档位相关的界面快照：首启自检页、设置弹窗、三档玻璃对比 */
class PerfSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    @Test
    fun perfCheckBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    PerfCheckScreen(onDone = {}, onSkip = {})
                }
            }
        }
    }

    @Test
    fun levelDialogBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(28.dp), elevation = 26.dp) {
                            LevelDialogContent(
                                current = GlassLevel.BALANCED,
                                onPick = {}, onRerun = {}, onDismiss = {}
                            )
                        }
                    }
                }
            }
        }
    }

    /** 三档并排：用来核对"低端机更实、顶档更透"的取舍是否成立 */
    @Test
    fun glassLevelsBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Column(
                        Modifier.fillMaxSize().statusBarsPadding().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("画质档位对比", fontSize = 24.sp, fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp)
                        LevelSample(GlassLevel.RICH, "精致", "全量：色散、光斑、扫光、深阴影")
                        LevelSample(GlassLevel.BALANCED, "均衡", "轻颗粒 + 完整转场")
                        LevelSample(GlassLevel.SMOOTH, "流畅", "无颗粒无模糊，玻璃更实，转场只淡入")
                    }
                }
            }
        }
    }

    @Composable
    private fun LevelSample(level: GlassLevel, title: String, desc: String) {
        Column {
            Text("$title · $desc", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Spacer(Modifier.height(6.dp))
            CompositionLocalProvider(LocalGlassLevel provides level) {
                GlassCard(Modifier.fillMaxWidth().height(92.dp), shape = SquircleShape(22.dp), elevation = 14.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.Center) {
                        Text("MU5103", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text("08:25 → 10:40 · 上海虹桥 T2 → 首都 T3",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}
