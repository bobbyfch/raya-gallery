package com.limaraya.raya.feature.shortcuts

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.limaraya.raya.R
import com.limaraya.raya.data.QUICK_WIDGET_MAX
import com.limaraya.raya.data.QuickDestination
import com.limaraya.raya.data.PrefsStore
import com.limaraya.raya.data.RayaPrefs
import com.limaraya.raya.data.isDarkTheme
import com.limaraya.raya.data.moveQuickWidgetAction
import com.limaraya.raya.data.normalizeQuickWidgetActions
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.theme.RayaTheme

/** Host-facing config for public shortcuts. No gallery data or permissions are read. */
class RayaQuickWidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        if ((intent.action != null && intent.action != AppWidgetManager.ACTION_APPWIDGET_CONFIGURE) || !RayaQuickWidgetStore.owns(this, id)) {
            finish()
            return
        }
        enableEdgeToEdge()
        val initial = RayaQuickWidgetStore.load(this, id)
        setContent {
            val prefs by remember { PrefsStore(applicationContext).prefs }.collectAsState(initial = RayaPrefs())
            val dark = isDarkTheme(prefs.themeMode, isSystemInDarkTheme())
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            RayaTheme(prefs.themeMode, prefs.accentMode, prefs.settings) {
                QuickWidgetConfiguration(initial, onCancel = { finish() }, onSave = { actions ->
                    val ok = runCatching {
                        val previous = RayaQuickWidgetStore.load(this, id)
                        if (!RayaQuickWidgetStore.save(this, id, actions)) false
                        else if (updateQuickWidget(this, AppWidgetManager.getInstance(this), id)) true
                        else { RayaQuickWidgetStore.save(this, id, previous); false }
                    }.getOrDefault(false)
                    if (ok) {
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    }
                    ok
                })
            }
        }
    }
}

@Composable
private fun QuickWidgetConfiguration(initial: List<QuickDestination>, onCancel: () -> Unit,
    onSave: (List<QuickDestination>) -> Boolean) {
    var ids by rememberSaveable { mutableStateOf(ArrayList(initial.map { it.wireId })) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val selected = normalizeQuickWidgetActions(ids)
    fun change(next: List<QuickDestination>) { ids = ArrayList(next.map { it.wireId }); failed = false }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel) { RayaIcon(R.drawable.ic_close, stringResource(R.string.quick_widget_cancel)) }
                Text(stringResource(R.string.raya_quick_widget_label), style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.quick_widget_preview), style = MaterialTheme.typography.labelLarge)
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (selected.isEmpty()) Text(stringResource(R.string.quick_widget_empty), Modifier.padding(12.dp))
                        selected.forEach { destination ->
                            val link = QuickLink.entries.first { it.destination == destination }
                            Column(Modifier.weight(1f).heightIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center) {
                                RayaIcon(link.icon, null, Modifier.size(22.dp))
                                Text(stringResource(link.label), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Text(stringResource(R.string.quick_widget_size_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.quick_widget_order), style = MaterialTheme.typography.titleMedium)
                selected.forEachIndexed { index, destination ->
                    val link = QuickLink.entries.first { it.destination == destination }
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        RayaIcon(link.icon, null, Modifier.size(22.dp))
                        Text(stringResource(link.label), Modifier.weight(1f).padding(start = 10.dp), maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        IconButton(enabled = index > 0, onClick = { change(moveQuickWidgetAction(selected, index, -1)) }) {
                            RayaIcon(R.drawable.ic_raya_arrow_left_regular, stringResource(R.string.quick_widget_earlier), Modifier.rotate(90f))
                        }
                        IconButton(enabled = index < selected.lastIndex, onClick = { change(moveQuickWidgetAction(selected, index, 1)) }) {
                            RayaIcon(R.drawable.ic_raya_arrow_left_regular, stringResource(R.string.quick_widget_later), Modifier.rotate(-90f))
                        }
                        IconButton(onClick = { change(selected - destination) }) {
                            RayaIcon(R.drawable.ic_close, stringResource(R.string.quick_widget_remove))
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.quick_widget_add_actions), style = MaterialTheme.typography.titleMedium)
                QuickLink.entries.filter { it.destination !in selected }.forEach { link ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        RayaIcon(link.icon, null, Modifier.size(22.dp))
                        Text(stringResource(link.label), Modifier.weight(1f).padding(start = 10.dp))
                        IconButton(enabled = selected.size < QUICK_WIDGET_MAX, onClick = { change(selected + link.destination) }) {
                            RayaIcon(R.drawable.ic_raya_plus_light, stringResource(R.string.quick_widget_add, stringResource(link.label)))
                        }
                    }
                }
            }
            if (failed) Text(stringResource(R.string.quick_widget_error), color = MaterialTheme.colorScheme.error)
            Button(enabled = selected.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = { failed = !onSave(selected) }) { Text(stringResource(R.string.quick_widget_save)) }
            Spacer(Modifier.height(8.dp))
        }
    }
}
