package com.spotpriceplugs.net

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasmotaThermostatTest {
    @Test fun sensorOfTh16() {
        val sensor = Tasmota.sensorOf(
            JSONObject(
                """{"StatusSNS":{"Time":"2026-12-09T10:00:00",""" +
                    """"SI7021":{"Temperature":19.4,"Humidity":41.0,"DewPoint":5.9},"TempUnit":"C"}}"""
            )
        )
        assertNotNull(sensor)
        assertEquals("SI7021", sensor!!.name)
        assertEquals(19.4, sensor.value, 1e-9)
        assertFalse(sensor.fahrenheit)
    }

    @Test fun sensorOfSeveralDs18b20TakesTheFirst() {
        val sensor = Tasmota.sensorOf(
            JSONObject(
                """{"StatusSNS":{"Time":"t","DS18B20-1":{"Id":"01","Temperature":18.0},""" +
                    """"DS18B20-2":{"Id":"02","Temperature":30.0},"TempUnit":"F"}}"""
            )
        )
        assertEquals("DS18B20-1", sensor!!.name)
        assertTrue(sensor.fahrenheit)
    }

    @Test fun sensorOfPowerMeterOnlyIsNull() {
        val root = JSONObject(
            """{"StatusSNS":{"Time":"t","ENERGY":{"Power":120,"Voltage":230}}}"""
        )
        assertNull(Tasmota.sensorOf(root))
        assertNull(Tasmota.sensorOf(JSONObject("{}")))
    }

    @Test fun bands() {
        val t = Tasmota.Thermostat(heatTo = 21.0, keepAbove = 15.0)
        assertEquals(20.5 to 21.5, t.band(planned = true))
        assertEquals(14.5 to 15.5, t.band(planned = false))
        // No protection: outside the planned hours the relay only goes off.
        val noFloor = Tasmota.Thermostat(heatTo = 21.0, keepAbove = 0.0).band(planned = false)
        assertTrue(noFloor.first < -40.0 && noFloor.second < -40.0)
    }

    @Test fun ruleText() {
        val rule = Tasmota.thermostatRule("SI7021", Tasmota.Thermostat(21.0, 15.0), fahrenheit = false)
        assertEquals(
            "ON System#Boot DO Backlog Var4 14.5; Var5 15.5 ENDON " +
                "ON Clock#Timer<9 DO Backlog Var4 20.5; Var5 21.5 ENDON " +
                "ON Clock#Timer>8 DO Backlog Var4 14.5; Var5 15.5 ENDON " +
                "ON SI7021#Temperature<%var4% DO Power1 1 ENDON " +
                "ON SI7021#Temperature>%var5% DO Power1 0 ENDON",
            rule
        )
        // Tasmota keeps at most 511 characters in a rule set.
        assertTrue(rule.length < 511)
        assertTrue(Tasmota.isThermostatRule(rule))
    }

    @Test fun ruleInFahrenheit() {
        val rule = Tasmota.thermostatRule("DS18B20", Tasmota.Thermostat(20.0, 10.0), fahrenheit = true)
        // 19.5 °C = 67.1 °F, 20.5 °C = 68.9 °F
        assertTrue(rule.contains("Var4 67.1; Var5 68.9"))
    }

    @Test fun userRulesAreNotOurs() {
        assertFalse(Tasmota.isThermostatRule(""))
        assertFalse(
            Tasmota.isThermostatRule(
                "ON SI7021#Temperature<20 DO Power1 1 ENDON ON SI7021#Temperature>22 DO Power1 0 ENDON"
            )
        )
    }
}
