package cn.traveljournal.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import cn.traveljournal.app.data.TripRepository
import cn.traveljournal.app.data.distanceKm
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.glass.GlassCard
import cn.traveljournal.app.ui.glass.LiquidTitle
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.glass.liquidGlass
import cn.traveljournal.app.ui.i18n.LocalStrings
import cn.traveljournal.app.ui.map.AmapTileSource
import cn.traveljournal.app.ui.map.Gcj02
import org.osmdroid.config.Configuration
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

@Composable
fun OverviewScreen(repo: TripRepository) {
    val s = LocalStrings.current
    val trips by repo.trips.collectAsState(initial = emptyList())
    val flights = trips.count { it.type == "flight" }
    val trains = trips.count { it.type == "train" }
    val cities = trips.flatMap { listOf(it.fromName, it.toName) }
        .map { it.replace(Regex("(国际机场|机场|站)$"), "") }.toSet().size
    val totalKm = trips.sumOf { distanceKm(it.fromLat, it.fromLng, it.toLat, it.toLng) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            LiquidTitle(s.overviewTitle, s.overviewSubtitle(cities, "%.0f".format(totalKm)))
            Spacer(Modifier.weight(1f))
        }

        // 统计小卡
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatChip("✈️", s.flights, "$flights", Modifier.weight(1f))
            StatChip("🚄", s.trains, "$trains", Modifier.weight(1f))
            StatChip("📍", s.citiesLabel, "$cities", Modifier.weight(1f))
            StatChip("🛣️", s.distanceLabel, String.format(java.util.Locale.US, "%,.0f", totalKm), Modifier.weight(1f))
        }

        // 地图玻璃容器
        GlassCard(
            Modifier.fillMaxWidth().weight(1f).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 108.dp),
            shape = SquircleShape(32.dp), elevation = 20.dp
        ) {
            Box(Modifier.fillMaxSize().padding(6.dp).clip(SquircleShape(26.dp))) {
                OsmMapView(trips)
                // 地图顶部的柔光蒙层，让玻璃质感更连贯
                Box(
                    Modifier.fillMaxWidth().height(70.dp).align(Alignment.TopCenter)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.06f), Color.Transparent)
                            )
                        )
                )
                if (trips.isEmpty()) {
                    Box(
                        Modifier.align(Alignment.Center).padding(20.dp)
                            .liquidGlass(SquircleShape(22.dp), elevation = 12.dp)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text(s.mapEmpty,
                            fontSize = 13.sp, lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
                    }
                }
                // 地图数据署名：境内高德、境外 Esri
                Text(
                    "© 高德地图 · © Esri",
                    fontSize = 8.sp,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 8.dp)
                        .background(Color.White.copy(alpha = 0.62f), SquircleShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun StatChip(emoji: String, label: String, value: String, modifier: Modifier = Modifier) {
    GlassCard(modifier, shape = SquircleShape(18.dp), elevation = 10.dp) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 数字和标签分两行：四个格子并排时，里程这种四位数字不会再和标签挤成一团
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Text(
                    value, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp, maxLines = 1
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                label, fontSize = 10.sp, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface.copy(0.5f)
            )
        }
    }
}

@Composable
private fun OsmMapView(trips: List<TripEntity>) {
    val ctx = LocalContext.current
    // 记住视角：切标签、从编辑页返回都不应该跳回全国视野
    val savedZoom = rememberSaveable { mutableStateOf<Float?>(null) }
    val savedLat = rememberSaveable { mutableStateOf<Double?>(null) }
    val savedLng = rememberSaveable { mutableStateOf<Double?>(null) }
    val restored = savedZoom.value != null && savedLat.value != null && savedLng.value != null

    val mapView = remember {
        Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = ctx.packageName
        MapView(ctx).apply {
            setTileSource(AmapTileSource())
            setMultiTouchControls(true)
            if (restored) {
                controller.setZoom(savedZoom.value!!.toDouble())
                controller.setCenter(GeoPoint(savedLat.value!!, savedLng.value!!))
            } else {
                controller.setZoom(4.5)
                controller.setCenter(GeoPoint(35.0, 105.0))
            }
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            runCatching {
                savedZoom.value = mapView.zoomLevel.toFloat()
                savedLat.value = mapView.mapCenter.latitude
                savedLng.value = mapView.mapCenter.longitude
            }
            mapView.onDetach()
        }
    }

    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()) { mv ->
        mv.overlays.clear()
        val points = mutableListOf<GeoPoint>()
        trips.forEach { t ->
            // 底图是高德 GCJ-02 网格，原始数据是 WGS-84，画之前先纠偏
            val from = toGcjPoint(t.fromLat, t.fromLng)
            val to = toGcjPoint(t.toLat, t.toLng)
            points += from; points += to
            mv.overlays += Marker(mv).apply {
                position = from; title = t.fromName
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            mv.overlays += Marker(mv).apply {
                position = to; title = t.toName
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            mv.overlays += Polyline(mv).apply {
                setPoints(listOf(from, to))
                outlinePaint.color =
                    if (t.type == "flight") 0xFF0A84FF.toInt() else 0xFF30B85C.toInt()
                outlinePaint.strokeWidth = 8f
            }
        }
        // 只有第一次进入（或被用户手动清空视角）时才自动缩放到全部足迹
        if (points.isNotEmpty() && !restored) {
            mv.post {
                runCatching { mv.zoomToBoundingBox(BoundingBox.fromGeoPoints(points), false, 120) }
            }
        }
        mv.invalidate()
    }
}

/** WGS-84 经纬度 → 高德底图可直接使用的 GCJ-02 点。 */
private fun toGcjPoint(lat: Double, lng: Double): GeoPoint {
    val p = Gcj02.fromWgs84(lat, lng)
    return GeoPoint(p[0], p[1])
}
