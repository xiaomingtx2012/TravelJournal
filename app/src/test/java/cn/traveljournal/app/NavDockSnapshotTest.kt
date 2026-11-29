package cn.traveljournal.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.ui.AppTheme
import cn.traveljournal.app.ui.glass.AuroraBackground
import cn.traveljournal.app.ui.glass.GlassTabBar
import cn.traveljournal.app.ui.glass.LocalGlassLevel
import cn.traveljournal.app.ui.i18n.EnStrings
import cn.traveljournal.app.ui.i18n.LocalStrings
import cn.traveljournal.app.ui.i18n.ZhStrings
import org.junit.Rule
import org.junit.Test

/**
 * 底部悬浮标签栏的三种选中态 / 深色 / 英文快照。
 * 规格对齐 FlClash（prism_ui NavigationDock）：62dp 高、21dp 边距、选中透镜比格宽 4dp。
 */
class NavDockSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    @Test
    fun navDockBoard() = board(dark = false, english = false)

    @Test
    fun navDockDarkBoard() = board(dark = true, english = false)

    @Test
    fun navDockEnBoard() = board(dark = false, english = true)

    private fun board(dark: Boolean, english: Boolean) {
        paparazzi.snapshot {
            val night = android.content.res.Configuration().apply {
                uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            CompositionLocalProvider(
                LocalStrings provides if (english) EnStrings else ZhStrings,
                LocalGlassLevel provides GlassLevel.RICH,
                LocalConfiguration provides if (dark) night else android.content.res.Configuration()
            ) {
                AppTheme {
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        Column(
                            Modifier.fillMaxSize().padding(top = 54.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            repeat(3) { index ->
                                Text(
                                    when (index) {
                                        0 -> if (english) "Selected · first" else "选中第一项"
                                        1 -> if (english) "Selected · middle" else "选中中间项"
                                        else -> if (english) "Selected · last" else "选中末项"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                                GlassTabBar(selected = index, onSelect = {})
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
