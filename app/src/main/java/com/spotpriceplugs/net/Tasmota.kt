package com.spotpriceplugs.net

import com.spotpriceplugs.R
import com.spotpriceplugs.msg
import com.spotpriceplugs.domain.DeviceClock
import com.spotpriceplugs.domain.Planner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object Tasmota {
    /**
     * [openBeken]: the device is OpenBeken, which answers the same endpoint
     * but keeps its schedule differently (see [OpenBeken]). [version] is the
     * firmware version it reports.
     */
    data class Info(
        val name: String,
        val topic: String,
        val mac: String,
        val version: String = "",
        val openBeken: Boolean = false
    )

    suspend fun status(ip: String, connectMs: Int = 900, readMs: Int = 1800): Info? =
        withContext(Dispatchers.IO) {
            val text = httpGet("http://$ip/cm?cmnd=Status0", connectMs, readMs)
                ?: return@withContext null
            try {
                val root = JSONObject(text)
                val status = root.optJSONObject("Status") ?: return@withContext null
                var name = status.optString("DeviceName", "")
                if (name.isBlank()) {
                    val friendly = status.optJSONArray("FriendlyName")
                    if (friendly != null && friendly.length() > 0) name = friendly.optString(0, "")
                }
                if (name.isBlank()) name = status.optString("Topic", "")
                if (name.isBlank()) return@withContext null
                // The MAC is in StatusNET; very old builds had it in Status.
                val mac = root.optJSONObject("StatusNET")?.optString("Mac", "").orEmpty()
                    .ifBlank { status.optString("Mac", "") }
                val firmware = root.optJSONObject("StatusFWR")
                val version = firmware?.optString("Version", "").orEmpty()
                Info(
                    name, status.optString("Topic", ""), mac, version,
                    isOpenBeken(version, firmware?.optString("SDK", "").orEmpty())
                )
            } catch (e: Exception) {
                null
            }
        }

    /**
     * OpenBeken reports `"Version":"OpenBL602_1.18.247"` (OpenBK7231N_…,
     * OpenW800_…) and `"SDK":"obk"`; Tasmota's version starts with a digit.
     */
    internal fun isOpenBeken(version: String, sdk: String): Boolean =
        sdk.equals("obk", ignoreCase = true) || version.startsWith("Open", ignoreCase = true)

    /**
     * Writes the schedule into the timers and sets the current relay state.
     * Times are converted into the plug's own clock (Tasmota defaults to
     * `Timezone 1`, a fixed UTC+1, which is not the phone's zone half the year).
     * With [timersOn] == false (the user paused the plug) the timers are written
     * but stay disabled and the relay is not touched.
     *
     * With a [thermostat] the timers do not switch the relay: they tell a
     * rule (see [thermostatRule]) which temperature to hold, and the rule
     * switches the relay by the plug's own sensor.
     */
    suspend fun apply(
        ip: String,
        blocks: List<Planner.Block>,
        powerOn: Boolean,
        timersOn: Boolean = true,
        thermostat: Thermostat? = null
    ) = withContext(Dispatchers.IO) {
        if (blocks.size * 2 > Planner.MAX_TIMERS) {
            throw IllegalStateException(msg(R.string.e_too_many_blocks, Planner.MAX_TIMERS / 2))
        }
        // Thermostat mode needs the sensor: look for it before anything is changed.
        val sensor = thermostat?.let {
            readSensor(ip) ?: throw IllegalStateException(msg(R.string.e_no_sensor, ip))
        }
        // Best effort: a plug that refuses keeps its zone, and the timers are
        // converted into its clock as before.
        try {
            syncZone(ip, ZoneId.systemDefault(), Instant.now())
        } catch (e: Exception) {
        }
        val zone = deviceZone(ip)
        // Paused: disable first, so no timer fires while they are rewritten.
        if (!timersOn) command(ip, "Timers 0")
        if (thermostat == null || sensor == null) {
            dropThermostatRule(ip)
            var number = 1
            for (block in blocks) {
                val on = DeviceClock.at(block.start, block.onDays, zone)
                command(ip, "Timer$number ${timerJson(on, ACTION_ON)}")
                number++
                val off = DeviceClock.at(block.end, block.offDays, zone)
                command(ip, "Timer$number ${timerJson(off, ACTION_OFF)}")
                number++
            }
            while (number <= Planner.MAX_TIMERS) {
                command(ip, "Timer$number 0")
                number++
            }
            if (timersOn) {
                command(ip, "Timers 1")
                command(ip, "Power ${if (powerOn) "ON" else "OFF"}")
            }
            return@withContext
        }

        // Timers 1–8 start the planned windows, 9–16 end them. They only
        // raise Clock#Timer; the rule decides what the relay does.
        val half = Planner.MAX_TIMERS / 2
        for (i in 0 until half) {
            val block = blocks.getOrNull(i)
            if (block == null) {
                command(ip, "Timer${i + 1} 0")
                command(ip, "Timer${i + 1 + half} 0")
                continue
            }
            val on = DeviceClock.at(block.start, block.onDays, zone)
            command(ip, "Timer${i + 1} ${timerJson(on, ACTION_RULE)}")
            val off = DeviceClock.at(block.end, block.offDays, zone)
            command(ip, "Timer${i + 1 + half} ${timerJson(off, ACTION_RULE)}")
        }
        command(ip, "Rule$THERMO_RULE ${thermostatRule(sensor.name, thermostat, sensor.fahrenheit)}")
        command(ip, "Rule$THERMO_RULE ${if (timersOn) 1 else 0}")
        if (timersOn) {
            command(ip, "Timers 1")
            val (low, high) = thermostat.band(powerOn)
            command(ip, "Var$VAR_ON ${degrees(low, sensor.fahrenheit)}")
            command(ip, "Var$VAR_OFF ${degrees(high, sensor.fahrenheit)}")
            // The rule acts on the next sensor reading (every TelePeriod,
            // 5 min by default); the reading just taken is used right away.
            val celsius = if (sensor.fahrenheit) (sensor.value - 32.0) * 5.0 / 9.0 else sensor.value
            when {
                celsius < low -> command(ip, "Power1 ON")
                celsius > high -> command(ip, "Power1 OFF")
            }
        }
    }

    /**
     * Thermostat mode, °C: in the planned hours heat to [heatTo], otherwise
     * keep the room above [keepAbove] (0 = no such protection).
     */
    data class Thermostat(val heatTo: Double, val keepAbove: Double) {
        /** The relay goes on below the first value and off above the second. */
        fun band(planned: Boolean): Pair<Double, Double> {
            val target = if (planned) heatTo else keepAbove
            // No protection: "on" below -50 never happens, "off" above -49 always does.
            if (target <= 0.0) return -50.0 to -49.0
            return (target - HYSTERESIS) to (target + HYSTERESIS)
        }
    }

    /** The relay switches half a degree either side of the set temperature. */
    private const val HYSTERESIS = 0.5

    /** The rule set thermostat mode takes; Rule1 and Rule2 stay the user's. */
    const val THERMO_RULE = 3
    private const val VAR_ON = 4
    private const val VAR_OFF = 5
    private const val ACTION_OFF = 0
    private const val ACTION_ON = 1
    private const val ACTION_RULE = 3

    /** A temperature reading from `Status 10`; [name] is the sensor's name in rules ("DS18B20", "SI7021" …). */
    data class Sensor(val name: String, val value: Double, val fahrenheit: Boolean)

    private fun readSensor(ip: String): Sensor? {
        val text = commandText(ip, "Status 10")
        return try {
            sensorOf(JSONObject(text))
        } catch (e: Exception) {
            null
        }
    }

    /**
     * The first sensor in `{"StatusSNS":{"Time":…,"SI7021":{"Temperature":21.4,
     * "Humidity":40.1},"TempUnit":"C"}}` that reports a temperature. Several
     * DS18B20 are listed as "DS18B20-1", "DS18B20-2" …: the first one wins.
     * Names are sorted, so the choice does not depend on the JSON key order.
     */
    internal fun sensorOf(root: JSONObject): Sensor? {
        val sns = root.optJSONObject("StatusSNS") ?: return null
        val fahrenheit = sns.optString("TempUnit").equals("F", ignoreCase = true)
        for (name in sns.keys().asSequence().sorted()) {
            val reading = sns.optJSONObject(name) ?: continue
            val value = reading.optDouble("Temperature", Double.NaN)
            if (value.isFinite()) return Sensor(name, value, fahrenheit)
        }
        return null
    }

    private fun degrees(celsius: Double, fahrenheit: Boolean): String =
        String.format(Locale.US, "%.1f", if (fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius)

    /**
     * The rule behind thermostat mode. A window start (Clock#Timer 1–8) sets
     * the comfort band, a window end (9–16) the protection band; after a
     * reboot the protection band holds until the next start or update.
     * Plain triggers only: no IF, which most builds leave out.
     */
    internal fun thermostatRule(sensor: String, t: Thermostat, fahrenheit: Boolean): String {
        fun set(planned: Boolean): String {
            val (low, high) = t.band(planned)
            return "Backlog Var$VAR_ON ${degrees(low, fahrenheit)}; Var$VAR_OFF ${degrees(high, fahrenheit)}"
        }
        val half = Planner.MAX_TIMERS / 2
        return "ON System#Boot DO ${set(false)} ENDON " +
            "ON Clock#Timer<${half + 1} DO ${set(true)} ENDON " +
            "ON Clock#Timer>$half DO ${set(false)} ENDON " +
            "ON $sensor#Temperature<%var$VAR_ON% DO Power1 1 ENDON " +
            "ON $sensor#Temperature>%var$VAR_OFF% DO Power1 0 ENDON"
    }

    /** Whether a rule set is the one [thermostatRule] wrote. */
    internal fun isThermostatRule(rules: String): Boolean =
        rules.contains("Clock#Timer>", ignoreCase = true) &&
            rules.contains("%var$VAR_OFF%", ignoreCase = true)

    /**
     * Thermostat mode was switched off: remove its rule, or the relay would
     * keep following the sensor. A rule the user wrote is left alone.
     */
    private fun dropThermostatRule(ip: String) {
        val rules = try {
            JSONObject(commandText(ip, "Rule$THERMO_RULE"))
                .optJSONObject("Rule$THERMO_RULE")?.optString("Rules").orEmpty()
        } catch (e: Exception) {
            return
        }
        if (isThermostatRule(rules)) {
            command(ip, "Rule$THERMO_RULE 0")
            command(ip, "Rule$THERMO_RULE \"")
        }
    }

    /**
     * The plug's clock from `Status 7`: its UTC offset, and whether it follows
     * daylight-saving rules (`Timezone 99`) rather than a fixed offset. The
     * offset is null when the reply has a format we do not know (the phone's
     * wall time is then used as is). Throws when the clock is not set at all.
     */
    internal fun deviceZone(ip: String): DeviceClock.Zone {
        val unknown = DeviceClock.Zone(null)
        val text = commandText(ip, "Status 7")
        val tim = try {
            JSONObject(text).optJSONObject("StatusTIM")
        } catch (e: Exception) {
            null
        } ?: return unknown
        val local = parseDeviceTime(tim.optString("Local")) ?: return unknown
        val utc = parseDeviceTime(tim.optString("UTC")) ?: return unknown
        if (local.year < 2020 || utc.year < 2020) {
            throw IllegalStateException(msg(R.string.e_no_time, ip))
        }
        val instant = utc.toInstant(ZoneOffset.UTC)
        val offset = DeviceClock.offsetSeconds(local, instant)
            ?: throw IllegalStateException(msg(R.string.e_no_time, ip))
        // "Timezone":99 = the TimeStd/TimeDst rules; anything else ("+01:00") is fixed.
        val rules = tim.opt("Timezone")?.toString()?.trim() == "99"
        return DeviceClock.zoneOf(offset, ZoneId.systemDefault(), instant, observesDst = rules)
    }

    /**
     * One `TimeStd`/`TimeDst` rule: the clock changes on the [week]th (0 = last)
     * [day] (1 = Sunday … 7 = Saturday) of [month], at [hour] o'clock of the
     * wall time in force before the change, to UTC+[offset] minutes.
     */
    data class TimeRule(
        val hemisphere: Int,
        val week: Int,
        val month: Int,
        val day: Int,
        val hour: Int,
        val offset: Int
    ) {
        val command: String get() = "$hemisphere,$week,$month,$day,$hour,$offset"
    }

    /** What the plug's clock should be set to for it to match the phone. */
    sealed class ZoneSetting {
        /** `Timezone +02:00`: a zone without daylight saving time. */
        data class Fixed(val offsetMinutes: Int) : ZoneSetting() {
            val text: String
                get() {
                    val abs = Math.abs(offsetMinutes)
                    val sign = if (offsetMinutes < 0) "-" else "+"
                    return String.format(Locale.US, "%s%02d:%02d", sign, abs / 60, abs % 60)
                }
        }

        /** `Timezone 99` with these daylight-saving rules. */
        data class Rules(val std: TimeRule, val dst: TimeRule) : ZoneSetting()
    }

    /**
     * The Tasmota clock settings for [zone]. Null when the zone's rules do not
     * fit Tasmota's (a change at half past, or on a date Tasmota cannot name):
     * the plug is then left as it is and timers are converted into its clock.
     */
    internal fun zoneSetting(zone: ZoneId, now: Instant): ZoneSetting? {
        val rules = zone.rules
        val transitions = rules.transitionRules
        if (transitions.isEmpty()) {
            return ZoneSetting.Fixed(rules.getOffset(now).totalSeconds / 60)
        }
        if (transitions.size != 2) return null
        val year = now.atZone(zone).year
        val toDst = transitions.firstOrNull { it.offsetAfter.totalSeconds > it.offsetBefore.totalSeconds }
            ?: return null
        val toStd = transitions.firstOrNull { it !== toDst } ?: return null
        // Northern: summer time starts earlier in the year than it ends.
        val hemisphere = if (toDst.month.value < toStd.month.value) 0 else 1
        val dst = timeRule(toDst, hemisphere, year) ?: return null
        val std = timeRule(toStd, hemisphere, year) ?: return null
        return ZoneSetting.Rules(std, dst)
    }

    /**
     * Tasmota's form of one transition. The candidate week ("last" or the
     * Nth) is taken from this year's date and kept only if it gives the same
     * moment in each of the next years too.
     */
    private fun timeRule(rule: java.time.zone.ZoneOffsetTransitionRule, hemisphere: Int, year: Int): TimeRule? {
        val before = rule.createTransition(year).dateTimeBefore
        if (before.minute != 0 || before.second != 0) return null
        val date = before.toLocalDate()
        val day = date.dayOfWeek.value % 7 + 1
        val offset = rule.offsetAfter.totalSeconds / 60
        val nth = (date.dayOfMonth - 1) / 7 + 1
        val candidates = if (nth > 4) listOf(0) else listOf(nth, 0)
        return candidates.map { TimeRule(hemisphere, it, date.monthValue, day, before.hour, offset) }
            .firstOrNull { candidate ->
                (year..year + 7).all { y ->
                    val want = rule.createTransition(y).dateTimeBefore
                    want.hour == candidate.hour && want.minute == 0 &&
                        want.toLocalDate() == ruleDate(candidate, y)
                }
            }
    }

    /** The date a Tasmota rule names in [year]. */
    private fun ruleDate(rule: TimeRule, year: Int): java.time.LocalDate {
        val dow = java.time.DayOfWeek.of((rule.day + 5) % 7 + 1)
        val first = java.time.LocalDate.of(year, rule.month, 1)
        return if (rule.week == 0) {
            first.with(java.time.temporal.TemporalAdjusters.lastInMonth(dow))
        } else {
            first.with(java.time.temporal.TemporalAdjusters.dayOfWeekInMonth(rule.week, dow))
        }
    }

    /** `{"TimeStd":{"Hemisphere":0,"Week":0,"Month":10,"Day":1,"Hour":3,"Offset":60}}`. */
    internal fun timeRuleOf(root: JSONObject, key: String): TimeRule? {
        val o = root.optJSONObject(key) ?: return null
        return TimeRule(
            o.optInt("Hemisphere", -1), o.optInt("Week", -1), o.optInt("Month", -1),
            o.optInt("Day", -1), o.optInt("Hour", -1), o.optInt("Offset", Int.MIN_VALUE)
        )
    }

    /**
     * The commands that give the plug the phone's time zone; empty when it
     * already has it. [timezone] is the plug's `Timezone` ("+01:00" or 99).
     */
    internal fun zoneCommands(
        want: ZoneSetting,
        timezone: String,
        std: TimeRule?,
        dst: TimeRule?
    ): List<String> = when (want) {
        is ZoneSetting.Fixed ->
            if (timezone == want.text) emptyList() else listOf("Timezone ${want.text}")
        is ZoneSetting.Rules ->
            if (timezone == "99" && std == want.std && dst == want.dst) {
                emptyList()
            } else {
                listOf("TimeStd ${want.std.command}", "TimeDst ${want.dst.command}", "Timezone 99")
            }
    }

    /**
     * Gives the plug the phone's time zone, so its clock shows the same time
     * (Tasmota starts at a fixed UTC+1). Written only when it differs: each
     * change is saved to the plug's flash.
     */
    private fun syncZone(ip: String, phone: ZoneId, now: Instant) {
        val want = zoneSetting(phone, now) ?: return
        val timezone = JSONObject(commandText(ip, "Timezone")).opt("Timezone")?.toString()?.trim().orEmpty()
        val std = timeRuleOf(JSONObject(commandText(ip, "TimeStd")), "TimeStd")
        val dst = timeRuleOf(JSONObject(commandText(ip, "TimeDst")), "TimeDst")
        val commands = zoneCommands(want, timezone, std, dst)
        if (commands.isEmpty()) return
        for (c in commands) command(ip, c)
        // Tasmota moves its local time on the next clock tick, not on the
        // command: wait for it, or the timers would go out in the old offset.
        val expected = phone.rules.getOffset(now).totalSeconds
        for (attempt in 1..10) {
            if (deviceZone(ip).offsetSec == expected) return
            Thread.sleep(500)
        }
    }

    private val legacyTime =DateTimeFormatter.ofPattern("EEE MMM d HH:mm:ss yyyy", Locale.US)

    /**
     * `Status 7` times: "2026-11-05T09:10:11" (current firmware, sometimes with
     * a fraction, "Z" or an offset) or "Thu Nov 05 09:10:11 2026" (old builds).
     */
    internal fun parseDeviceTime(raw: String): LocalDateTime? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (text.length >= 19 && text[4] == '-' && text[10] == 'T') {
            return try {
                LocalDateTime.parse(text.substring(0, 19))
            } catch (e: DateTimeParseException) {
                null
            }
        }
        return try {
            LocalDateTime.parse(text.split(Regex("""\s+""")).joinToString(" "), legacyTime)
        } catch (e: DateTimeParseException) {
            null
        }
    }

    /** Switches the relay and returns its new state. */
    suspend fun setPower(ip: String, on: Boolean): Boolean = withContext(Dispatchers.IO) {
        val root = JSONObject(commandText(ip, "Power ${if (on) "ON" else "OFF"}"))
        // The plug accepted the command, so on an unrecognised reply
        // assume it did what was asked.
        powerStateOf(root) ?: on
    }

    /** Reads the relay state: true/false, or null if the plug did not answer. */
    suspend fun readPower(ip: String): Boolean? = withContext(Dispatchers.IO) {
        try {
            powerStateOf(JSONObject(commandText(ip, "Power")))
        } catch (e: Exception) {
            null
        }
    }

    /**
     * New firmware answers `{"Power":"ON"}`, older builds (an S26 often runs
     * Tasmota 8.x–9.x) `{"POWER":"ON"}`, and very old ones may return `"1"`.
     * All variants are handled.
     */
    private fun powerStateOf(root: JSONObject): Boolean? {
        for (key in listOf("Power", "POWER", "POWER1")) {
            when (root.optString(key).uppercase()) {
                "ON", "1" -> return true
                "OFF", "0" -> return false
            }
        }
        return null
    }

    /** Pause/resume the schedule: `Timers 0` / `Timers 1`, and the thermostat rule with it. */
    suspend fun setTimersEnabled(ip: String, on: Boolean, thermostat: Boolean = false) =
        withContext(Dispatchers.IO) {
            commandText(ip, "Timers ${if (on) 1 else 0}")
            if (thermostat) commandText(ip, "Rule$THERMO_RULE ${if (on) 1 else 0}")
            Unit
        }

    /** [action]: [ACTION_OFF], [ACTION_ON] or [ACTION_RULE] (raises Clock#Timer). */
    private fun timerJson(at: DeviceClock.At, action: Int): String =
        JSONObject()
            .put("Enable", 1)
            .put("Mode", 0)
            .put("Time", at.hhmm)
            .put("Window", 0)
            .put("Days", at.mask)
            .put("Repeat", 1)
            .put("Output", 1)
            .put("Action", action)
            .toString()

    private fun command(ip: String, command: String) {
        commandText(ip, command)
    }

    internal fun commandText(ip: String, command: String): String {
        val encoded = URLEncoder.encode(command, "UTF-8")
        val url = "http://$ip/cm?cmnd=$encoded"
        // Tasmota's single-threaded web server sometimes drops a connection,
        // and in a background run the phone's Wi-Fi may still be waking up:
        // retry a few times. All commands sent here are idempotent.
        var text: String? = null
        for (attempt in 1..3) {
            text = httpGet(url, 3000, 7000)
            if (text != null) break
            if (attempt < 3) Thread.sleep(400L * attempt)
        }
        if (text == null) throw IllegalStateException(msg(R.string.e_no_reply, ip, command))
        if (text.contains("\"Command\":\"Unknown\"") || text.contains("\"Command\":\"Error\"")) {
            throw IllegalStateException(msg(R.string.e_rejected, "Tasmota", command))
        }
        return text
    }

    /**
     * OpenBeken prints an empty second SSID in `Status 0` as `"SSId2":""""`,
     * which no JSON parser accepts, so the plug would be skipped by the scan.
     * Four quotes in a row never occur in valid JSON, so collapsing them to
     * an empty string is safe.
     */
    internal fun repairJson(text: String): String = text.replace("\"\"\"\"", "\"\"")

    private fun httpGet(url: String, connectMs: Int, readMs: Int): String? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = connectMs
        conn.readTimeout = readMs
        conn.setRequestProperty("User-Agent", "spotpriceplugs-android")
        return try {
            if (conn.responseCode !in 200..299) {
                null
            } else {
                repairJson(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            }
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
