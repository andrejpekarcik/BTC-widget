package com.btcwidget.app.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btcwidget.app.R
import com.btcwidget.app.data.BtcQuote
import com.btcwidget.app.data.BtcWidgetPrefs
import com.btcwidget.app.data.PriceFormatter
import com.btcwidget.app.data.SparklineNormalizer
import com.btcwidget.app.widget.BtcRefreshScheduler
import com.btcwidget.app.widget.BtcWidgetProvider
import com.btcwidget.app.widget.BtcWidgetUpdater
import kotlinx.coroutines.launch

private val BgDark = Color(0xFF0D1017)
private val SurfaceDark = Color(0xFF14171F)
private val SurfaceVariantDark = Color(0xFF1E2330)
private val BorderDark = Color(0xFF262C3B)
private val BtcOrange = Color(0xFFF7931A)
private val PositiveGreen = Color(0xFF22C55E)
private val NegativeRed = Color(0xFFEF4444)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF94A3B8)

private val PixeloidSansFamily = FontFamily(
    Font(R.font.pixeloid_sans, FontWeight.Normal),
    Font(R.font.pixeloid_sans_bold, FontWeight.Bold),
)

private val PixeloidMonoFamily = FontFamily(
    Font(R.font.pixeloid_mono, FontWeight.Normal),
)

private val BtcDarkColors = darkColorScheme(
    primary = BtcOrange,
    onPrimary = Color.Black,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondary,
    outline = BorderDark,
)

class MainActivity : ComponentActivity() {

    private var configuringWidgetId by mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID)
    private var exactAlarmsAllowed by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractWidgetId(intent)
        if (configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
        }
        exactAlarmsAllowed = BtcRefreshScheduler.canScheduleExactAlarms(this)

        val prefs = BtcWidgetPrefs(this)
        val canPinWidget = AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported

        setContent {
            MaterialTheme(colorScheme = BtcDarkColors) {
                BtcConfigScreen(
                    prefs = prefs,
                    isWidgetConfigureMode = configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                    exactAlarmsAllowed = exactAlarmsAllowed,
                    canPinWidget = canPinWidget,
                    onRefreshNow = {
                        BtcWidgetUpdater.fetchAndUpdateAll(this@MainActivity, showLoadingState = false)
                    },
                    onSaveSettings = { intervalMinutes, showDecimals ->
                        applySettings(prefs, intervalMinutes, showDecimals)
                    },
                    onOpenExactAlarmSettings = {
                        openExactAlarmPermissionSettings()
                    },
                    onPinWidget = {
                        requestPinWidget()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetId(intent)
    }

    override fun onResume() {
        super.onResume()
        exactAlarmsAllowed = BtcRefreshScheduler.canScheduleExactAlarms(this)
    }

    private fun extractWidgetId(intent: Intent?) {
        val id = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        configuringWidgetId = id
    }

    private suspend fun applySettings(
        prefs: BtcWidgetPrefs,
        intervalMinutes: Int,
        showDecimals: Boolean,
    ) {
        prefs.setRefreshIntervalMinutes(intervalMinutes)
        prefs.setShowDecimals(showDecimals)
        BtcWidgetUpdater.renderAllWidgets(this)
        BtcWidgetUpdater.fetchAndUpdateAll(this, showLoadingState = false)

        if (configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            BtcRefreshScheduler.scheduleNextRefresh(this, intervalMinutes)
            val resultIntent = Intent().putExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                configuringWidgetId,
            )
            setResult(RESULT_OK, resultIntent)
            finish()
        } else {
            BtcRefreshScheduler.scheduleNextRefresh(this, intervalMinutes)
        }
    }

    private fun openExactAlarmPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun requestPinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (manager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(this, BtcWidgetProvider::class.java)
            manager.requestPinAppWidget(provider, null, null)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BtcConfigScreen(
    prefs: BtcWidgetPrefs,
    isWidgetConfigureMode: Boolean,
    exactAlarmsAllowed: Boolean,
    canPinWidget: Boolean,
    onRefreshNow: suspend () -> Result<BtcQuote>,
    onSaveSettings: suspend (Int, Boolean) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onPinWidget: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val presetIntervals = remember { listOf(1, 2, 5, 15, 30, 60) }
    val initialInterval = remember { prefs.getRefreshIntervalMinutes() }

    var selectedMinutes by remember { mutableIntStateOf(initialInterval) }
    var customInput by remember { mutableStateOf(initialInterval.toString()) }
    var customError by remember { mutableStateOf<String?>(null) }
    var showDecimals by remember { mutableStateOf(prefs.getShowDecimals()) }

    var quote by remember { mutableStateOf(prefs.getLastQuote()) }
    var lastError by remember { mutableStateOf(prefs.getLastError()) }
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isLoading = true
        val res = onRefreshNow()
        res.fold(
            onSuccess = {
                quote = it
                lastError = null
            },
            onFailure = {
                lastError = it.message ?: "Unable to fetch Yahoo Finance quote"
            },
        )
        isLoading = false
    }

    Scaffold(
        containerColor = BgDark,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(BtcOrange),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "₿",
                        color = Color.White,
                        fontFamily = PixeloidSansFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column {
                    Text(
                        text = if (isWidgetConfigureMode) "Configure BTC Widget" else "Bitcoin Price Widget",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Live BTC-USD via Yahoo Finance",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            // Live Price Preview Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, BorderDark),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "BTC / USD",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = PixeloidSansFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SurfaceVariantDark,
                            ) {
                                Text(
                                    text = PriceFormatter.formatIntervalShort(selectedMinutes),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    color = BtcOrange,
                                    fontFamily = PixeloidMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                if (!isLoading) {
                                    scope.launch {
                                        isLoading = true
                                        val res = onRefreshNow()
                                        res.fold(
                                            onSuccess = {
                                                quote = it
                                                lastError = null
                                            },
                                            onFailure = {
                                                lastError = it.message ?: "Refresh failed"
                                            },
                                        )
                                        isLoading = false
                                    }
                                }
                            },
                            enabled = !isLoading,
                            border = BorderStroke(1.dp, BorderDark),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = BtcOrange,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Fetching…", color = TextPrimary, fontSize = 12.sp)
                            } else {
                                Text("Refresh Now", color = TextPrimary, fontSize = 12.sp)
                            }
                        }
                    }

                    val currentQuote = quote
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = currentQuote?.let { PriceFormatter.formatUsdPrice(it.priceUsd, showDecimals) }
                                ?: if (isLoading) "Loading…" else "--",
                            fontFamily = PixeloidSansFamily,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                        )

                        val sparkPoints = currentQuote?.historyPrices.orEmpty()
                        if (sparkPoints.size >= 2) {
                            val trendDelta = currentQuote?.changeUsd
                                ?: (sparkPoints.last() - sparkPoints.first())
                            val sparkColor = when {
                                trendDelta > 0.0 -> PositiveGreen
                                trendDelta < 0.0 -> NegativeRed
                                else -> TextSecondary
                            }
                            PreviewSparkline(
                                prices = sparkPoints,
                                lineColor = sparkColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp),
                            )
                        }
                    }

                    val changeStr = PriceFormatter.formatChange(
                        currentQuote?.changeUsd,
                        currentQuote?.changePercent,
                        showDecimals,
                    )
                    if (changeStr != null) {
                        val deltaColor = when {
                            (currentQuote?.changeUsd ?: 0.0) > 0.0 -> PositiveGreen
                            (currentQuote?.changeUsd ?: 0.0) < 0.0 -> NegativeRed
                            else -> TextSecondary
                        }
                        Text(
                            text = changeStr,
                            fontFamily = PixeloidMonoFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            color = deltaColor,
                        )
                    }

                    val footer = when {
                        lastError != null -> "Error: $lastError"
                        currentQuote != null ->
                            "Updated ${PriceFormatter.formatClockTime(currentQuote.fetchedAtEpochMs, includeSeconds = true)} · Yahoo Finance"
                        else -> "Source: query2.finance.yahoo.com (BTC-USD)"
                    }
                    Text(
                        text = footer,
                        fontFamily = PixeloidMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lastError != null) NegativeRed else TextSecondary,
                    )
                }
            }

            // Refresh Interval Configuration Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, BorderDark),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Refresh Interval",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Current schedule: ${PriceFormatter.formatIntervalLong(selectedMinutes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presetIntervals.forEach { mins ->
                            val isSelected = selectedMinutes == mins
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedMinutes = mins
                                    customInput = mins.toString()
                                    customError = null
                                },
                                label = {
                                    Text(
                                        text = PriceFormatter.formatIntervalShort(mins),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BtcOrange,
                                    selectedLabelColor = Color.Black,
                                    containerColor = SurfaceVariantDark,
                                    labelColor = TextPrimary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = BorderDark,
                                    selectedBorderColor = BtcOrange,
                                ),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            customInput = digits
                            val parsed = digits.toIntOrNull()
                            if (parsed == null || parsed !in BtcWidgetPrefs.MIN_REFRESH_MINUTES..BtcWidgetPrefs.MAX_REFRESH_MINUTES) {
                                customError = "Enter between ${BtcWidgetPrefs.MIN_REFRESH_MINUTES} and ${BtcWidgetPrefs.MAX_REFRESH_MINUTES} minutes"
                            } else {
                                selectedMinutes = parsed
                                customError = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Custom interval (minutes)") },
                        singleLine = true,
                        isError = customError != null,
                        supportingText = {
                            Text(
                                text = customError ?: "Default is 1 minute (range: 1–1440 min)",
                                color = if (customError != null) NegativeRed else TextSecondary,
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BtcOrange,
                            unfocusedBorderColor = BorderDark,
                            focusedLabelColor = BtcOrange,
                            unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = BtcOrange,
                        ),
                    )
                }
            }

            // Display Settings Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, BorderDark),
            ) {
                val samplePrice = quote?.priceUsd ?: 96450.25
                val exampleFormatted = PriceFormatter.formatUsdPrice(samplePrice, showDecimals)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = showDecimals,
                            role = Role.Checkbox,
                            onValueChange = { showDecimals = it },
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(
                        checked = showDecimals,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = BtcOrange,
                            uncheckedColor = TextSecondary,
                            checkmarkColor = Color.Black,
                        ),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show decimals in price",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Display format: $exampleFormatted",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }

            // Android 12+ Exact Alarm Notice (helpful for 1-minute precision)
            if (!exactAlarmsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark),
                    border = BorderStroke(1.dp, BtcOrange.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Enable Exact 1-Minute Timing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BtcOrange,
                        )
                        Text(
                            text = "Android may batch background widget updates in Doze mode unless Alarms & reminders permission is granted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        OutlinedButton(
                            onClick = onOpenExactAlarmSettings,
                            border = BorderStroke(1.dp, BtcOrange),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Allow Exact Alarms", color = BtcOrange)
                        }
                    }
                }
            }

            // Primary Save Button
            Button(
                onClick = {
                    val parsed = customInput.toIntOrNull()
                    if (parsed == null || parsed !in BtcWidgetPrefs.MIN_REFRESH_MINUTES..BtcWidgetPrefs.MAX_REFRESH_MINUTES) {
                        customError = "Enter between ${BtcWidgetPrefs.MIN_REFRESH_MINUTES} and ${BtcWidgetPrefs.MAX_REFRESH_MINUTES} minutes"
                        return@Button
                    }
                    scope.launch {
                        isSaving = true
                        onSaveSettings(parsed, showDecimals)
                        isSaving = false
                        if (!isWidgetConfigureMode) {
                            val decimalsLabel = if (showDecimals) "decimals on" else "decimals off"
                            snackbarHostState.showSnackbar(
                                "Saved: ${PriceFormatter.formatIntervalLong(parsed).lowercase()}, $decimalsLabel"
                            )
                        }
                    }
                },
                enabled = !isSaving && customError == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BtcOrange,
                    contentColor = Color.Black,
                ),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.Black,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = if (isWidgetConfigureMode) "Save & Add Widget" else "Save Widget Settings",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }

            // Pin Widget Shortcut when launched as regular app
            if (!isWidgetConfigureMode && canPinWidget) {
                OutlinedButton(
                    onClick = onPinWidget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderDark),
                ) {
                    Text(
                        text = "Add Widget to Home Screen",
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewSparkline(
    prices: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val normalized = remember(prices) { SparklineNormalizer.normalize(prices) }
    if (normalized.size < 2) return

    Canvas(modifier = modifier) {
        val strokePx = 2.dp.toPx()
        val dotRadiusPx = 2.5.dp.toPx()
        val leftX = dotRadiusPx
        val rightX = (size.width - dotRadiusPx).coerceAtLeast(leftX + 1f)
        val topY = strokePx
        val bottomY = (size.height - strokePx).coerceAtLeast(topY + 1f)
        val drawWidth = rightX - leftX
        val drawHeight = bottomY - topY

        val linePath = Path()
        val fillPath = Path()
        val lastIdx = normalized.lastIndex
        var endX = leftX
        var endY = bottomY

        normalized.forEachIndexed { index, value ->
            val x = leftX + (index.toFloat() / lastIdx) * drawWidth
            val y = bottomY - value * drawHeight
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, bottomY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (index == lastIdx) {
                endX = x
                endY = y
            }
        }
        fillPath.lineTo(endX, bottomY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                startY = topY,
                endY = bottomY,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawCircle(
            color = lineColor,
            radius = dotRadiusPx,
            center = Offset(endX, endY),
        )
    }
}
