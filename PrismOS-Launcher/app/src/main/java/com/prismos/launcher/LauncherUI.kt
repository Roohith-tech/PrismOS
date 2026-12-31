package com.prismos.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date

@Composable
fun LauncherUI(apps: AppList, repo: AppRepository, engine: ThemeEngine, homeSignal: Int) {
    val t = engine.current
    var drawer by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    LaunchedEffect(homeSignal) { drawer = false; picker = false }
    BackHandler { drawer = false; picker = false } // always consumed: Back never leaves home

    CompositionLocalProvider(LocalTextStyle provides TextStyle(color = Color.White, fontFamily = t.font)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(t.top, t.bottom)))) {
            Home(apps, repo, t, onDrawer = { drawer = true }, onPicker = { picker = true })
            AnimatedVisibility(
                drawer,
                enter = slideInVertically(spring(t.damping, t.stiffness)) { it },
                exit = slideOutVertically(spring(1f, t.stiffness)) { it }
            ) { Drawer(apps.all, repo, t) { drawer = false } }

            if (picker) Box(Modifier.fillMaxSize().background(Color(0x99000000))
                .pointerInput(Unit) { detectTapGestures { picker = false } })
            AnimatedVisibility(
                picker,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(t.damping, t.stiffness)) { it },
                exit = slideOutVertically { it }
            ) { Picker(engine) }
        }
    }
}

@Composable
private fun Modifier.bounce(t: OsTheme, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.92f else 1f, spring(t.damping, t.stiffness), label = "press")
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(source, indication = null, onClick = onClick)
}

private fun Modifier.glass(t: OsTheme, shape: Shape) = clip(shape).background(t.surface)
    .border(1.dp, Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x0DFFFFFF))), shape)

@Composable
private fun Icon(app: AppEntry, repo: AppRepository, t: OsTheme, modifier: Modifier) {
    val bitmap by produceState(repo.cached(app), app.key) { if (value == null) value = repo.icon(app) }
    val filter = remember(t.saturation) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(t.saturation) })
    }
    Box(modifier.aspectRatio(1f).clip(t.iconShape).background(t.surface)) {
        bitmap?.let {
            val image = remember(it) { it.asImageBitmap() }
            Image(image, app.label, Modifier.fillMaxSize(), colorFilter = filter)
        }
    }
}

@Composable
private fun AppCell(app: AppEntry, repo: AppRepository, t: OsTheme, label: Boolean = true) {
    Column(Modifier.bounce(t) { repo.launch(app) }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(app, repo, t, Modifier.size(56.dp))
        if (label) Text(app.label, Modifier.padding(top = 4.dp), fontSize = 11.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AppRow(list: List<AppEntry>, repo: AppRepository, t: OsTheme, label: Boolean = true) {
    Row(Modifier.fillMaxWidth()) {
        repeat(4) { i ->
            Box(Modifier.weight(1f), Alignment.Center) { list.getOrNull(i)?.let { AppCell(it, repo, t, label) } }
        }
    }
}

@Composable
private fun Home(apps: AppList, repo: AppRepository, t: OsTheme, onDrawer: () -> Unit, onPicker: () -> Unit) {
    val drawerNow by rememberUpdatedState(onDrawer)
    val pickerNow by rememberUpdatedState(onPicker)
    val home = remember(apps) { apps.all.filterNot { it in apps.dock }.take(8) }
    Column(Modifier.fillMaxSize()
        .pointerInput(Unit) {
            var total = 0f
            detectVerticalDragGestures(onDragStart = { total = 0f }) { _, dy ->
                val before = total
                total += dy
                val limit = -60.dp.toPx()
                if (before > limit && total <= limit) drawerNow()
            }
        }
        .pointerInput(Unit) { detectTapGestures(onLongPress = { pickerNow() }) }
        .systemBarsPadding().padding(16.dp)) {
        Widget(t)
        Spacer(Modifier.weight(1f))
        when {
            t.folders -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                home.chunked(4).forEach { group ->
                    Column(Modifier.weight(1f).aspectRatio(1f).glass(t, RoundedShape28).padding(8.dp),
                        verticalArrangement = Arrangement.SpaceEvenly) {
                        group.chunked(2).forEach { pair ->
                            Row { pair.forEach { Box(Modifier.weight(1f), Alignment.Center) { AppCell(it, repo, t, false) } } }
                        }
                    }
                }
            }
            t.shelf -> home.chunked(4).forEach {
                Box(Modifier.padding(top = 12.dp).glass(t, t.widgetShape).padding(vertical = 8.dp)) { AppRow(it, repo, t) }
            }
            else -> home.chunked(4).forEach { AppRow(it, repo, t) }
        }
        Spacer(Modifier.weight(if (t.reach) 0.1f else 0.6f))
        Text("Swipe up for apps", Modifier.align(Alignment.CenterHorizontally).bounce(t, onDrawer).padding(12.dp),
            fontSize = 12.sp, color = t.accent)
        Box(Modifier.glass(t, t.widgetShape).padding(vertical = 4.dp)) { AppRow(apps.dock, repo, t, false) }
    }
}

private val RoundedShape28 = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)

@Composable
private fun Widget(t: OsTheme) {
    val context = LocalContext.current
    fun now() = DateFormat.getTimeFormat(context).format(Date())
    var time by remember { mutableStateOf(now()) }
    var date by remember { mutableStateOf(DateFormat.format("EEE, d MMM", Date()).toString()) }
    var battery by remember { mutableStateOf("--") }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                time = now()
                date = DateFormat.format("EEE, d MMM", Date()).toString()
                if (i.action == Intent.ACTION_BATTERY_CHANGED) {
                    val level = i.getIntExtra("level", -1)
                    val scale = i.getIntExtra("scale", 100)
                    if (level >= 0 && scale > 0) battery = "${level * 100 / scale}%"
                }
            }
        }
        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        })
        onDispose { context.unregisterReceiver(receiver) }
    }
    Row(Modifier.fillMaxWidth().glass(t, t.widgetShape).padding(horizontal = 28.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(time, fontSize = 36.sp)
            Text(date, fontSize = 13.sp)
        }
        Text(battery, fontSize = 20.sp, color = t.accent)
    }
}

@Composable
private fun Drawer(apps: List<AppEntry>, repo: AppRepository, t: OsTheme, close: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { apps.filter { it.label.contains(query.trim(), ignoreCase = true) } }
    val closeNow by rememberUpdatedState(close)
    val pullDown = remember {
        object : NestedScrollConnection {
            var total = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                total = if (available.y > 0) total + available.y else 0f
                if (total > 160f) { total = 0f; closeNow() }
                return Offset.Zero
            }
        }
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(t.top, t.bottom)))
        .pointerInput(Unit) { detectTapGestures { } }
        .systemBarsPadding().imePadding().padding(horizontal = 12.dp)) {
        if (!t.reach) Text("All apps", Modifier.padding(16.dp), fontSize = 28.sp)
        LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f).nestedScroll(pullDown)) {
            items(shown, key = { it.key }) { AppCell(it, repo, t) }
        }
        if (t.reach) Text("All apps", Modifier.padding(16.dp), fontSize = 34.sp)
        BasicTextField(
            query, { query = it },
            Modifier.fillMaxWidth().padding(vertical = 12.dp).glass(t, t.widgetShape).padding(18.dp),
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
            cursorBrush = SolidColor(t.accent),
            decorationBox = { field ->
                Box { if (query.isEmpty()) Text("Search apps", color = Color(0x99FFFFFF)); field() }
            }
        )
    }
}

@Composable
private fun Picker(engine: ThemeEngine) {
    LazyRow(Modifier.navigationBarsPadding().padding(bottom = 24.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(OsThemes.all) { o ->
            val selected = o.title == engine.current.title
            Column(Modifier.width(150.dp).bounce(o) { engine.select(o) }
                .clip(RoundedShape28).background(Brush.verticalGradient(listOf(o.top, o.bottom)))
                .border(if (selected) 3.dp else 1.dp, if (selected) o.accent else Color(0x44FFFFFF), RoundedShape28)
                .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(36.dp).glass(o, o.widgetShape))
                repeat(2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { i ->
                            Box(Modifier.size(32.dp).clip(o.iconShape).background(if (i == 0) o.accent else o.surface))
                        }
                    }
                }
                Text(o.title, fontFamily = o.font, fontSize = 14.sp)
            }
        }
    }
}
