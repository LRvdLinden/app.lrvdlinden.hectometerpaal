/*!
 * © 2027 PixelForges. Alle rechten voorbehouden.
 * Deze code (geheel of gedeeltelijk) is eigendom van PixelForges en mag niet
 * worden gekopieerd, hergebruikt, aangepast of verspreid zonder voorafgaande
 * schriftelijke toestemming.
 * Toestemming aanvragen: https://pixelforges.nl (contactformulier) of hallo@pixelforges.nl
 *
 * © 2027 PixelForges. All rights reserved.
 * This code (in whole or in part) is the property of PixelForges and may not be
 * copied, reused, modified or distributed without prior written permission.
 * Request permission: https://pixelforges.nl (contact form) or hallo@pixelforges.nl
 */
package app.lrvdlinden.hectometerpaal

import android.content.ComponentName
import android.content.Intent
import androidx.car.app.ScreenManager
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.testing.SessionController
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** De bibliotheek van Android Auto keurt een ongeldig sjabloon af met een fout. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], application = PaalvinderApp::class)
class AutoTest {
    private val app get() = RuntimeEnvironment.getApplication() as PaalvinderApp
    private fun scherm(doe: (TestScreenManager) -> Unit) { val c = TestCarContext.createCarContext(app); val s = SessionController(AutoSessie(), c, Intent().setComponent(ComponentName(app, AutoDienst::class.java))); s.moveToState(Lifecycle.State.RESUMED); ShadowLooper.idleMainLooper(); doe(c.getCarService(ScreenManager::class.java) as TestScreenManager); s.moveToState(Lifecycle.State.DESTROYED) }
    private fun info(m: TestScreenManager) = (m.top.onGetTemplate() as NavigationTemplate).navigationInfo as MessageInfo
    @Test fun opDeWeg() { app.hier.voorbeeld(BordTekst("A1", 1, 865), Demo.verkeer); scherm { m -> assertEquals("File van 1,4 km", info(m).title.toString()); assertEquals("Over 1,3 km, bij paal 87,8", info(m).text.toString())
        (m.top.onGetTemplate() as NavigationTemplate).actionStrip!!.actions[0].onClickDelegate!!.sendClick(object : androidx.car.app.OnDoneCallback {}); ShadowLooper.idleMainLooper(); val l = m.top.onGetTemplate() as ListTemplate; assertEquals(2, l.singleList!!.items.size); assertEquals("Ongeval", (l.singleList!!.items[1] as Row).title.toString()) } }
    @Test fun rustig() { app.hier.voorbeeld(BordTekst("A1", 1, 865), Verkeer("A1", emptyMap(), emptyMap(), emptyList())); scherm { assertEquals("Lieren", info(it).title.toString()); assertEquals("Richting Duitsland", info(it).text.toString()) } }
    @Test fun nergens() { app.hier.voorbeeld(null, null); scherm { assertEquals("Niet bij een genummerde weg", info(it).title.toString()) } }
}
