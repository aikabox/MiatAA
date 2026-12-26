package com.example.car

import android.graphics.Rect
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.MiatAAApp
import com.example.R
import com.example.data.DashboardPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Event-driven, low-heat renderer for MiatAA on Android Auto's NavigationTemplate Surface.
 *
 * - Redraws ONLY when displayed data, layout config, or BLE connection state changes (no idle loop).
 * - On the Graph layout, adapts frame cadence to the fastest sensor currently plotted on the graph,
 *   clamped to >= 100 ms (max 10 fps) to keep the phone cool.
 * - Starts/stops BLE auto-reconnect cleanly with the USB Android Auto session lifecycle.
 */
class MiatAACarScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback, DefaultLifecycleObserver {

    private val app = carContext.applicationContext as MiatAAApp
    private val telemetryRepo = app.telemetryRepository
    private val settingsRepo = app.settingsRepository
    private val renderer = GaugeCanvasRenderer(carContext)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var renderJob: Job? = null

    @Volatile
    private var surface: Surface? = null
    @Volatile
    private var surfaceWidth: Int = 0
    @Volatile
    private var surfaceHeight: Int = 0
    @Volatile
    private var visibleArea: Rect? = null
    @Volatile
    private var lastDrawMs: Long = 0L
    @Volatile
    private var lastPage: DashboardPage? = null

    init {
        lifecycle.addObserver(this)
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
    }

    override fun onGetTemplate(): Template {
        val prevIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_aa_prev)).build()
        val nextIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_aa_next)).build()

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(prevIcon)
                    .setOnClickListener {
                        scope.launch {
                            settingsRepo.setActivePage(telemetryRepo.config.value.activePage.prev())
                        }
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(nextIcon)
                    .setOnClickListener {
                        scope.launch {
                            settingsRepo.setActivePage(telemetryRepo.config.value.activePage.next())
                        }
                    }
                    .build()
            )
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .build()
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        surface = surfaceContainer.surface
        surfaceWidth = surfaceContainer.width
        surfaceHeight = surfaceContainer.height
        visibleArea = null
        telemetryRepo.onCarSurfaceAvailable(
            width = surfaceContainer.width,
            height = surfaceContainer.height,
            dpi = surfaceContainer.dpi
        )
        telemetryRepo.onCarSessionStarted()
        startEventDrivenRenderer()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        if (!visibleArea.isEmpty) {
            this.visibleArea = visibleArea
            telemetryRepo.onCarVisibleAreaChanged(
                left = visibleArea.left,
                top = visibleArea.top,
                right = visibleArea.right,
                bottom = visibleArea.bottom
            )
            drawOnce()
        }
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        if (!stableArea.isEmpty) {
            telemetryRepo.onCarStableAreaChanged(
                left = stableArea.left,
                top = stableArea.top,
                right = stableArea.right,
                bottom = stableArea.bottom
            )
            if (visibleArea == null) {
                this.visibleArea = stableArea
                drawOnce()
            }
        }
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        stopRenderer()
        surface = null
        telemetryRepo.onCarSurfaceDestroyed()
        telemetryRepo.setCarSurfaceVisible(false)
    }

    override fun onPause(owner: LifecycleOwner) {
        stopRenderer()
        telemetryRepo.setCarSurfaceVisible(false)
    }

    override fun onResume(owner: LifecycleOwner) {
        telemetryRepo.onCarSessionStarted()
        if (surface != null) startEventDrivenRenderer()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        stopRenderer()
        telemetryRepo.onCarSessionStopped()
        scope.cancel()
        lifecycle.removeObserver(this)
    }

    fun onCarThemeChanged() {
        drawOnce()
    }

    private fun startEventDrivenRenderer() {
        stopRenderer()
        renderJob = scope.launch(Dispatchers.Default) {
            drawOnce()
            combine(
                telemetryRepo.config,
                telemetryRepo.telemetry,
                telemetryRepo.connectionState
            ) { cfg, snap, conn -> Triple(cfg, snap, conn) }
                .collectLatest { (cfg, _, _) ->
                    val pageChanged = lastPage != cfg.activePage
                    if (cfg.activePage == DashboardPage.GRAPH && !pageChanged) {
                        // Adaptive throttle: match shortest interval among plotted sensors (>= 100ms, max 10 fps)
                        val minInterval = cfg.graphRenderMinIntervalMs()
                        val elapsed = System.currentTimeMillis() - lastDrawMs
                        if (elapsed < minInterval) {
                            delay(minInterval - elapsed)
                        }
                    }
                    lastPage = cfg.activePage
                    drawOnce()
                }
        }
    }

    private fun stopRenderer() {
        renderJob?.cancel()
        renderJob = null
    }

    private fun drawOnce() {
        val target = surface ?: return
        if (!target.isValid) return
        val canvas = runCatching { target.lockCanvas(null) }.getOrNull() ?: return
        try {
            val w = if (canvas.width > 0) canvas.width else surfaceWidth
            val h = if (canvas.height > 0) canvas.height else surfaceHeight
            renderer.render(
                canvas = canvas,
                width = w,
                height = h,
                visibleArea = visibleArea,
                config = telemetryRepo.config.value,
                snapshot = telemetryRepo.telemetry.value,
                connectionState = telemetryRepo.connectionState.value,
                isDarkMode = true
            )
            lastDrawMs = System.currentTimeMillis()
        } finally {
            runCatching { target.unlockCanvasAndPost(canvas) }
        }
    }
}
