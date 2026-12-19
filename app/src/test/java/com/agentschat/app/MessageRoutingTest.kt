package com.agentschat.app

import com.agentschat.app.data.ChatRouter
import com.agentschat.app.model.Agent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Message routing rules:
 * - the message reaches every enabled agent
 * - an instruction for one agent reaches that agent only
 */
class MessageRoutingTest {

    private val pally = Agent(
        id = "pally",
        name = "Pally",
        endpointUrl = "https://pally.invalid/mcp",
        toolName = "chat",
        defaultInstruction = "be brief"
    )

    private val mews = Agent(
        id = "mews",
        name = "Mews",
        endpointUrl = "https://mews.invalid/mcp",
        toolName = "chat"
    )

    private val disabled = Agent(
        id = "off",
        name = "Off",
        endpointUrl = "https://off.invalid/mcp",
        enabled = false
    )

    private fun agents() = listOf(pally, mews, disabled)

    @Test
    fun messageReachesEveryEnabledAgent() {
        val requests = ChatRouter.buildRequests("hello all", agents(), emptyMap())
        assertEquals(listOf("pally", "mews"), requests.map { it.agentId })
    }

    @Test
    fun disabledAgentIsSkipped() {
        val requests = ChatRouter.buildRequests("hello", agents(), emptyMap())
        assertTrue(requests.none { it.agentId == "off" })
    }

    @Test
    fun perAgentInstructionOnlyReachesThatAgent() {
        val requests = ChatRouter.buildRequests(
            "summarise the news",
            agents(),
            mapOf("mews" to "answer in one line")
        )
        val pallyRequest = requests.first { it.agentId == "pally" }
        val mewsRequest = requests.first { it.agentId == "mews" }

        assertFalse(pallyRequest.argumentsJson.contains("answer in one line"))
        assertTrue(mewsRequest.argumentsJson.contains("answer in one line"))
        assertEquals("answer in one line", mewsRequest.instruction)
    }

    @Test
    fun everyAgentGetsTheMessageText() {
        val requests = ChatRouter.buildRequests(
            "what changed today?",
            agents(),
            mapOf("mews" to "be short")
        )
        requests.forEach { request ->
            assertTrue(request.argumentsJson.contains("what changed today?"))
        }
    }

    @Test
    fun defaultInstructionAppliesWhenNoPerMessageInstruction() {
        val requests = ChatRouter.buildRequests("hi", agents(), emptyMap())
        val pallyRequest = requests.first { it.agentId == "pally" }
        val mewsRequest = requests.first { it.agentId == "mews" }

        assertTrue(pallyRequest.argumentsJson.contains("be brief"))
        assertEquals("be brief", pallyRequest.instruction)
        assertEquals("", mewsRequest.instruction)
    }

    @Test
    fun quotesAndNewlinesStayValidJson() {
        val message = "line one\nline \"two\" backslash \\ end"
        val requests = ChatRouter.buildRequests(message, agents(), mapOf("pally" to "keep it short"))

        requests.forEach { request ->
            val parsed: JsonObject = Json.parseToJsonElement(request.argumentsJson).jsonObject
            val text = parsed["message"]?.jsonPrimitive?.content.orEmpty()
            assertTrue(text.contains("line \"two\""))
            assertTrue(text.startsWith("line one"))
        }
    }

    @Test
    fun instructionPlaceholderIsFilledForTheOwningAgentOnly() {
        val templated = Agent(
            id = "tpl",
            name = "Tpl",
            endpointUrl = "https://tpl.invalid/mcp",
            toolName = "chat",
            toolArgumentsTemplate = "{\"m\":\"{{message}}\",\"i\":\"{{instruction}}\"}"
        )
        val requests = ChatRouter.buildRequests("ping", listOf(templated, mews), mapOf("tpl" to "only here"))
        val templatedRequest = requests.first { it.agentId == "tpl" }
        val mewsRequest = requests.first { it.agentId == "mews" }

        val parsed = Json.parseToJsonElement(templatedRequest.argumentsJson).jsonObject
        assertEquals("ping", parsed["m"]?.jsonPrimitive?.content)
        assertEquals("only here", parsed["i"]?.jsonPrimitive?.content)

        assertFalse(mewsRequest.argumentsJson.contains("only here"))
        assertFalse(requests.any { it.argumentsJson.contains("{{") })
    }

    @Test
    fun emptyMessageStillProducesAParsableRequest() {
        val requests = ChatRouter.buildRequests("", agents(), emptyMap())
        requests.forEach { request ->
            Json.parseToJsonElement(request.argumentsJson).jsonObject
        }
    }
}
