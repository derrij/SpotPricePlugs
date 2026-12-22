package com.spotpriceplugs.net

import com.spotpriceplugs.net.Tasmota.TimeRule
import com.spotpriceplugs.net.Tasmota.ZoneSetting
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class TasmotaZoneTest {
    private val now = Instant.parse("2026-12-22T16:00:00Z")
    private fun setting(zone: String) = Tasmota.zoneSetting(ZoneId.of(zone), now)

    @Test fun berlinIsTasmotaDefaultRules() = assertEquals(
        ZoneSetting.Rules(TimeRule(0, 0, 10, 1, 3, 60), TimeRule(0, 0, 3, 1, 2, 120)),
        setting("Europe/Berlin")
    )

    @Test fun riga() = assertEquals(
        ZoneSetting.Rules(TimeRule(0, 0, 10, 1, 4, 120), TimeRule(0, 0, 3, 1, 3, 180)),
        setting("Europe/Riga")
    )

    @Test fun london() = assertEquals(
        ZoneSetting.Rules(TimeRule(0, 0, 10, 1, 2, 0), TimeRule(0, 0, 3, 1, 1, 60)),
        setting("Europe/London")
    )

    @Test fun newYorkUsesNthSunday() = assertEquals(
        ZoneSetting.Rules(TimeRule(0, 1, 11, 1, 2, -300), TimeRule(0, 2, 3, 1, 2, -240)),
        setting("America/New_York")
    )

    @Test fun sydneyIsSouthern() = assertEquals(
        ZoneSetting.Rules(TimeRule(1, 1, 4, 1, 3, 600), TimeRule(1, 1, 10, 1, 2, 660)),
        setting("Australia/Sydney")
    )

    @Test fun fixedZones() {
        assertEquals(ZoneSetting.Fixed(180), setting("Europe/Moscow"))
        assertEquals("+05:30", (setting("Asia/Kolkata") as ZoneSetting.Fixed).text)
        assertEquals("-03:00", (setting("America/Sao_Paulo") as ZoneSetting.Fixed).text)
    }

    @Test fun nothingToWriteWhenItMatches() {
        val riga = setting("Europe/Riga")!! as ZoneSetting.Rules
        assertTrue(Tasmota.zoneCommands(riga, "99", riga.std, riga.dst).isEmpty())
        assertTrue(Tasmota.zoneCommands(ZoneSetting.Fixed(180), "+03:00", null, null).isEmpty())
    }

    @Test fun defaultPlugGetsRigaRules() {
        val plug = JSONObject("""{"TimeStd":{"Hemisphere":0,"Week":0,"Month":10,"Day":1,"Hour":3,"Offset":60}}""")
        val plugDst = JSONObject("""{"TimeDst":{"Hemisphere":0,"Week":0,"Month":3,"Day":1,"Hour":2,"Offset":120}}""")
        assertEquals(
            listOf("TimeStd 0,0,10,1,4,120", "TimeDst 0,0,3,1,3,180", "Timezone 99"),
            Tasmota.zoneCommands(
                setting("Europe/Riga")!!, "+01:00",
                Tasmota.timeRuleOf(plug, "TimeStd"), Tasmota.timeRuleOf(plugDst, "TimeDst")
            )
        )
    }

    @Test fun rulesZoneWithWrongTimezoneOnly() {
        val berlin = setting("Europe/Berlin")!! as ZoneSetting.Rules
        assertEquals(3, Tasmota.zoneCommands(berlin, "+01:00", berlin.std, berlin.dst).size)
        assertEquals(listOf("Timezone +03:00"), Tasmota.zoneCommands(ZoneSetting.Fixed(180), "99", null, null))
    }
}
