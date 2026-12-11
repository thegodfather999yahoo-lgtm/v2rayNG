package com.v2ray.ang.core

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CoreConfigManagerTrafficStatsTest {

    @Test
    fun `custom config removes traffic counters but preserves unrelated policy data`() {
        val json = JsonParser.parseString(
            """
            {
              "stats": {},
              "policy": {
                "levels": { "0": { "connIdle": 300 } },
                "system": {
                  "statsOutboundUplink": true,
                  "statsOutboundDownlink": true,
                  "statsUserUplink": true
                }
              }
            }
            """.trimIndent()
        ).asJsonObject

        CoreConfigManager.stripTrafficStatisticsFromCustomConfig(json)

        assertFalse(json.has("stats"))
        val policy = json.getAsJsonObject("policy")
        assertTrue(policy.has("levels"))
        val system = policy.getAsJsonObject("system")
        assertFalse(system.has("statsOutboundUplink"))
        assertFalse(system.has("statsOutboundDownlink"))
        assertTrue(system.get("statsUserUplink").asBoolean)
    }

    @Test
    fun `custom config removes empty stats-only policy after counters are stripped`() {
        val json = JsonParser.parseString(
            """
            {
              "stats": {},
              "policy": {
                "system": {
                  "statsOutboundUplink": true,
                  "statsOutboundDownlink": true
                }
              }
            }
            """.trimIndent()
        ).asJsonObject

        CoreConfigManager.stripTrafficStatisticsFromCustomConfig(json)

        assertFalse(json.has("stats"))
        assertFalse(json.has("policy"))
    }
}
