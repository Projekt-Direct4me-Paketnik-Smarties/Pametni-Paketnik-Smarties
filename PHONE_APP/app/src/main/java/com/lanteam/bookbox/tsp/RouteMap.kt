package com.lanteam.bookbox.tsp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.lanteam.bookbox.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.roundToLong

private const val STOPS_PER_REQUEST = 25
private val client = OkHttpClient()

/** Road geometry through all stops, fetched from OSRM in pieces. */
private suspend fun fetchRoad(stops: List<Locker>, userAgent: String): List<GeoPoint> =
    withContext(Dispatchers.IO) {
        val points = mutableListOf<GeoPoint>()
        // neighbouring pieces share one stop, so the line has no gaps
        for (first in 0 until stops.lastIndex step STOPS_PER_REQUEST - 1) {
            if (first > 0) delay(1100) // the public server allows 1 request per second

            val piece = stops.subList(first, minOf(first + STOPS_PER_REQUEST, stops.size))
            val coordinates = piece.joinToString(";") {
                "${it.location.longitude},${it.location.latitude}" // OSRM wants longitude first
            }
            val request = Request.Builder()
                .url("https://router.project-osrm.org/route/v1/driving/$coordinates?overview=full&geometries=geojson")
                .header("User-Agent", userAgent)
                .build()

            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "Routing server error ${response.code}" }
                val line = JSONObject(response.body!!.string())
                    .getJSONArray("routes").getJSONObject(0)
                    .getJSONObject("geometry").getJSONArray("coordinates")
                for (i in 0 until line.length()) {
                    val point = line.getJSONArray(i)
                    points.add(GeoPoint(point.getDouble(1), point.getDouble(0)))
                }
            }
        }
        points
    }

@Composable
fun RouteResultScreen(vm: RouteViewModel) {
    val result = vm.result ?: return
    val context = LocalContext.current
    val minutes = (result.time / 60).roundToLong()

    var road by remember(result) { mutableStateOf<List<GeoPoint>?>(null) }
    var failed by remember(result) { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }

    LaunchedEffect(result, attempt) {
        failed = false
        try {
            road = fetchRoad(result.stops, context.packageName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
        }
    }

    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }

    // markers appear at once, the road line when it has been downloaded
    LaunchedEffect(result, road) {
        mapView.overlays.clear()
        road?.let { points ->
            mapView.overlays.add(Polyline(mapView).apply {
                setPoints(points)
                outlinePaint.color = android.graphics.Color.BLUE
                outlinePaint.strokeWidth = 8f
            })
        }
        // the last stop is the start again, so it gets no second marker
        result.stops.dropLast(1).forEachIndexed { i, locker ->
            mapView.overlays.add(Marker(mapView).apply {
                position = locker.location.toGeoPoint()
                title = (if (i == 0) "Start: " else "${i + 1}. ") + "${locker.city}, ${locker.address}"
                icon = ContextCompat.getDrawable(context, R.drawable.marker)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            })
        }
        mapView.overlays.add(CopyrightOverlay(context))
        mapView.invalidate()
    }

    // zoom once per result, so that it does not undo the user's own zooming
    LaunchedEffect(result) {
        val box = BoundingBox.fromGeoPoints(result.stops.map { it.location.toGeoPoint() })
        mapView.addOnFirstLayoutListener { _, _, _, _, _ -> mapView.zoomToBoundingBox(box, false, 80) }
        if (mapView.width > 0) mapView.zoomToBoundingBox(box, false, 80)
    }

    Surface(Modifier.fillMaxSize()) {
        Column {
            Text(
                "%.1f km, %d h %d min".format(result.distance / 1000, minutes / 60, minutes % 60),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(16.dp)
            )
            if (failed) {
                Text(
                    "The road route could not be loaded. Check your internet connection.",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                TextButton({ attempt++ }) { Text("Try again") }
            } else if (road == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxWidth().weight(2f).clipToBounds()
            )
            LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                itemsIndexed(result.stops) { i, locker ->
                    Text("${i + 1}. ${locker.city}, ${locker.address}", Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}