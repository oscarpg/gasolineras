package es.gasolineras.screenshots

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import es.gasolineras.MainActivity
import es.gasolineras.MainViewModel
import es.gasolineras.R
import es.gasolineras.core.domain.AppLocale
import es.gasolineras.core.domain.Car
import es.gasolineras.core.domain.FuelType
import es.gasolineras.core.domain.Preferences
import es.gasolineras.data.prefs.savePreferences
import es.gasolineras.data.storage.FileStorage
import es.gasolineras.state.Status
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Google Play screenshots of the real app with live prices. Skipped unless the instrumentation
 * argument `storeScreenshots` is `es` or `en`; run by .github/workflows/android-screenshots.yml,
 * which sets the emulator's location (Madrid), grants the location permission and pulls the PNGs
 * from the app's files/store-screenshots/ folder. Driven with UiAutomator, like a user, so the app
 * runs exactly as in production (no Compose test dispatcher).
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val language = InstrumentationRegistry.getArguments().getString("storeScreenshots")
    private val outDir = File(context.filesDir, "store-screenshots")
    private var describe: () -> String = { "" }

    @Test
    fun takeStoreScreenshots() {
        assumeTrue(language == "es" || language == "en")
        val spanish = language == "es"
        writePreferences(spanish)
        outDir.deleteRecursively()
        outDir.mkdirs()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var viewModel: MainViewModel
            lateinit var text: (Int) -> String
            scenario.onActivity { activity ->
                viewModel = ViewModelProvider(activity)[MainViewModel::class.java]
                text = activity::getString
            }
            describe = { viewModel.ui.value.let { "status=${it.controller.status}, rows=${it.visible.rows.size}, route=${it.app.route != null}" } }

            // 1. Map near the user (GPS position set by the workflow), list peeking at the bottom.
            // If the emulator gives no location fix in time, search the same place instead.
            val ready = { viewModel.ui.value.let { it.controller.status == Status.Ready && it.visible.rows.size >= MIN_ROWS } }
            if (!waitUntil(GPS_TIMEOUT_MS, ready)) viewModel.searchAddress("Puerta del Sol, Madrid")
            waitUntil(condition = ready)
            settle(TILES_MS)
            shot("01-map")

            // 2. Station details with the 7-day chart.
            val cheapest = viewModel.ui.value.visible.rows.first().station.id
            instrumentation.runOnMainSync { viewModel.selectStation(cheapest) }
            settle(DETAIL_MS)
            shot("02-detail")
            instrumentation.runOnMainSync { viewModel.selectStation(null) }
            settle(SHORT_MS)

            // 3. Route: stations on the way to the destination.
            viewModel.calculateRoute(if (spanish) "Toledo" else "Toledo, Spain")
            waitUntil(condition = {
                val ui = viewModel.ui.value
                ui.app.route != null && ui.controller.status == Status.Ready && ui.visible.rows.isNotEmpty()
            })
            settle(TILES_MS)
            shot("03-route")
            instrumentation.runOnMainSync { viewModel.clearRoute() }
            waitUntil(condition = {
                val ui = viewModel.ui.value
                ui.app.route == null && ui.controller.status == Status.Ready && ui.visible.rows.size >= MIN_ROWS
            })
            settle(TILES_MS)

            // 4. Full list, sorted by total cost with the active car.
            val (w, h) = device.displayWidth to device.displayHeight
            device.swipe(w / 2, (h * 0.88).toInt(), w / 2, (h * 0.12).toInt(), SWIPE_STEPS)
            settle(SHORT_MS)
            shot("04-list")
            device.swipe(w / 2, (h * 0.2).toInt(), w / 2, (h * 0.9).toInt(), SWIPE_STEPS)
            settle(SHORT_MS)

            // 5. Settings: cars, discounts, language.
            device.wait(Until.findObject(By.desc(text(R.string.menu_open))), UI_TIMEOUT_MS)?.click()
                ?: error("Menu button not found")
            device.wait(Until.findObject(By.text(text(R.string.settings_open))), UI_TIMEOUT_MS)?.click()
                ?: error("Settings item not found")
            settle(SHORT_MS)
            shot("05-settings")
        }
    }

    private fun writePreferences(spanish: Boolean) {
        val cars = listOf(
            Car("car_shots_1", if (spanish) "Mi coche" else "My car", FuelType.GASOLINA_95, 50.0, 6.5),
            Car("car_shots_2", if (spanish) "Furgoneta" else "Van", FuelType.GASOLEO_A, 70.0, 8.0),
        )
        val prefs = Preferences.DEFAULT.copy(
            fuel = FuelType.GASOLINA_95,
            cars = cars,
            activeCarId = cars.first().id,
            sortByTotalCost = true,
            locale = if (spanish) AppLocale.ES else AppLocale.EN,
        )
        savePreferences(FileStorage(File(context.filesDir, "preferences")), prefs)
    }

    /** Lets the map draw its tiles, the chart load, or an animation end. */
    private fun settle(ms: Long) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(ms)
        device.waitForIdle()
    }

    /** Waits for [condition]; returns false on timeout, or fails if [required]. */
    private fun waitUntil(timeoutMs: Long = LOAD_TIMEOUT_MS, condition: () -> Boolean, required: Boolean = timeoutMs == LOAD_TIMEOUT_MS): Boolean {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (!condition()) {
            if (SystemClock.uptimeMillis() >= end) {
                if (!required) return false
                shot("timeout")
                error("Timed out waiting for the app: ${describe()}")
            }
            SystemClock.sleep(POLL_MS)
        }
        return true
    }

    private fun shot(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("No screenshot for $name")
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val MIN_ROWS = 5
        const val LOAD_TIMEOUT_MS = 120_000L
        const val TILES_MS = 6_000L
        const val DETAIL_MS = 8_000L
        const val SHORT_MS = 1_500L
        const val POLL_MS = 250L
        const val GPS_TIMEOUT_MS = 45_000L
        const val UI_TIMEOUT_MS = 10_000L
        const val SWIPE_STEPS = 40
    }
}
