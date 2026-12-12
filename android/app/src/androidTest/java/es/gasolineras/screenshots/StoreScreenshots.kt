package es.gasolineras.screenshots

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Google Play screenshots of the real app with live prices. Skipped unless the instrumentation
 * argument `storeScreenshots` is `es` or `en`; run by .github/workflows/android-screenshots.yml,
 * which sets the emulator's location (Madrid), grants the location permission and pulls the PNGs
 * from the app's files/store-screenshots/ folder.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val language = InstrumentationRegistry.getArguments().getString("storeScreenshots")
    private val outDir = File(context.filesDir, "store-screenshots")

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

            // 1. Map near the user (GPS position set by the workflow), list peeking at the bottom.
            compose.waitUntil(LOAD_TIMEOUT_MS) {
                val ui = viewModel.ui.value
                ui.controller.status == Status.Ready && ui.visible.rows.size >= MIN_ROWS
            }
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
            compose.waitUntil(LOAD_TIMEOUT_MS) {
                val ui = viewModel.ui.value
                ui.app.route != null && ui.controller.status == Status.Ready && ui.visible.rows.isNotEmpty()
            }
            settle(TILES_MS)
            shot("03-route")
            instrumentation.runOnMainSync { viewModel.clearRoute() }
            compose.waitUntil(LOAD_TIMEOUT_MS) {
                val ui = viewModel.ui.value
                ui.app.route == null && ui.controller.status == Status.Ready && ui.visible.rows.size >= MIN_ROWS
            }
            settle(TILES_MS)

            // 4. Full list, sorted by total cost with the active car.
            compose.onRoot().performTouchInput {
                swipe(Offset(centerX, height * 0.88f), Offset(centerX, height * 0.12f), durationMillis = 400)
            }
            settle(SHORT_MS)
            shot("04-list")
            compose.onRoot().performTouchInput {
                swipe(Offset(centerX, height * 0.2f), Offset(centerX, height * 0.9f), durationMillis = 400)
            }
            settle(SHORT_MS)

            // 5. Settings: cars, discounts, language.
            compose.onNodeWithContentDescription(text(R.string.menu_open)).performClick()
            settle(SHORT_MS)
            compose.onNodeWithText(text(R.string.settings_open)).performClick()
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
        compose.waitForIdle()
        Thread.sleep(ms)
        compose.waitForIdle()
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
    }
}
