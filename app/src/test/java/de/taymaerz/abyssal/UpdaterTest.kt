package de.taymaerz.abyssal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Die Update-Prüfung rein über JSON – ohne Netz, ohne Gerät. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdaterTest {

    private fun release(body: String, apk: String = "abyssal-covenant-poc.apk", draft: Boolean = false) = """
        {
          "tag_name": "latest",
          "draft": $draft,
          "html_url": "https://github.com/taynotfound/AbyssalCovenant/releases/tag/latest",
          "body": ${'"'}$body${'"'},
          "assets": [
            {"name": "$apk", "browser_download_url": "https://github.com/taynotfound/AbyssalCovenant/releases/download/latest/$apk"}
          ]
        }
    """.trimIndent()

    private fun list(vararg items: String) = items.joinToString(",", "[", "]")

    @Test
    fun findsANewerBuildWithAnApk() {
        val json = list(release("""Automatischer Build von abc.
            |versionCode: 142
            |APK auf dem Handy herunterladen und installieren.""".trimMargin()))
        val r = Updater.findRelease(json, installed = 100)
        assertNotNull(r)
        assertEquals(142, r!!.versionCode)
        assertTrue(r.apkUrl.endsWith("abyssal-covenant-poc.apk"))
    }

    @Test
    fun theNewestBuildWins() {
        val json = list(
            release("versionCode: 120", apk = "old.apk"),
            release("versionCode: 150", apk = "new.apk"),
            release("versionCode: 131", apk = "mid.apk"),
        )
        assertEquals(150, Updater.findRelease(json, 100)?.versionCode)
    }

    @Test
    fun theInstalledBuildIsNotAnUpdate() {
        val json = list(release("versionCode: 142"))
        assertNull(Updater.findRelease(json, installed = 142))
        assertNull(Updater.findRelease(json, installed = 200))
    }

    @Test
    fun releasesWithoutTheVersionLineAreIgnored() {
        val json = list(release("Automatischer Build von abc."))
        assertNull(Updater.findRelease(json, installed = 100))
    }

    @Test
    fun releasesWithoutAnApkAreIgnored() {
        val json = list(release("versionCode: 142", apk = "notes.txt"))
        assertNull(Updater.findRelease(json, installed = 100))
    }

    @Test
    fun draftsAreIgnored() {
        val json = list(release("versionCode: 142", draft = true))
        assertNull(Updater.findRelease(json, installed = 100))
    }

    @Test
    fun brokenJsonIsNoUpdateInsteadOfACrash() {
        assertNull(Updater.findRelease("<html>kein json</html>", installed = 100))
        assertNull(Updater.findRelease("[]", installed = 100))
    }

    @Test
    fun notesHideTheMachineLine() {
        val notes = Updater.cleanNotes("Automatischer Build von abc.\nversionCode: 142\nNeue Fraktionen!")
        assertEquals("Neue Fraktionen!", notes)
        assertEquals("• Ziegen\n• Käse", Updater.cleanNotes("- Ziegen\n- Käse\n\nversionCode: 7"))
    }

    @Test
    fun theSameBuildKeepsTheRicherNotes() {
        val json = list(release("Kurz.\\nversionCode: 142"), release("Eine lange Liste mit Neuem.\\nversionCode: 142"), release("versionCode: 142"))
        assertEquals("Eine lange Liste mit Neuem.", Updater.findRelease(json, 100)?.notes)
    }

    @Test
    fun starsBecomeColourInsteadOfText() {
        val t = Ui.marked("Ein **Loch** und **zwei** Treppen") as android.text.Spanned
        assertEquals("Ein Loch und zwei Treppen", t.toString()); assertEquals(2, t.getSpans(0, t.length, android.text.style.ForegroundColorSpan::class.java).size)
        assertEquals("2 ** 3", Ui.marked("2 ** 3").toString())
    }
}
