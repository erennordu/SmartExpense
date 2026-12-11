/*
 * HomeRowStorageTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki iki satırın açık/kapalı durumunun DataStore'a yazılıp geri okunduğunu cihazda dener
 *   (SettingsRepository.setHomeTopRowExpanded / setHomeBottomRowExpanded). Test bitince eski değerler geri konur.
 */
package com.eren.smartexpense.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeRowStorageTest {

    private val repository = SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext)

    @Test
    fun rowStates_areSavedIndependently() = runBlocking {
        val original = repository.settings.first()
        try {
            repository.setHomeTopRowExpanded(false)
            repository.setHomeBottomRowExpanded(true)
            var now = repository.settings.first()
            assertEquals(false, now.homeTopRowExpanded)
            assertEquals(true, now.homeBottomRowExpanded)
            repository.setHomeTopRowExpanded(true)
            repository.setHomeBottomRowExpanded(false)
            now = repository.settings.first()
            assertEquals(true, now.homeTopRowExpanded)
            assertEquals(false, now.homeBottomRowExpanded)
        } finally {
            repository.setHomeTopRowExpanded(original.homeTopRowExpanded)
            repository.setHomeBottomRowExpanded(original.homeBottomRowExpanded)
        }
    }

    // Atomik çevirme: iki ardışık toggle, ilkinin sonucunu görüp tersine çevirir (ikinci dokunuş kaybolmaz).
    @Test
    fun toggles_flipStoredValue_twiceReturnsToStart() = runBlocking {
        val original = repository.settings.first()
        try {
            repository.setHomeTopRowExpanded(true)
            repository.toggleHomeTopRowExpanded()
            assertEquals(false, repository.settings.first().homeTopRowExpanded)
            repository.toggleHomeTopRowExpanded()
            assertEquals(true, repository.settings.first().homeTopRowExpanded)
            repository.setHomeBottomRowExpanded(true)
            repository.toggleHomeBottomRowExpanded()
            repository.toggleHomeBottomRowExpanded()
            repository.toggleHomeBottomRowExpanded()
            assertEquals(false, repository.settings.first().homeBottomRowExpanded)
        } finally {
            repository.setHomeTopRowExpanded(original.homeTopRowExpanded)
            repository.setHomeBottomRowExpanded(original.homeBottomRowExpanded)
        }
    }
}
