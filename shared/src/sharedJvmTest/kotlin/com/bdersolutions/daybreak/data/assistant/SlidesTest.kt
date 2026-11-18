package com.bdersolutions.daybreak.data.assistant

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidesTest {
    private fun obj(json: String): JsonObject = JsonParser.parseString(json).asJsonObject

    private fun deck(json: String): SlidesCard = (Slides.parse(obj(json)) as Slides.Parsed.Deck).card

    private fun problem(json: String): String = (Slides.parse(obj(json)) as Slides.Parsed.Problem).message

    @Test
    fun aDeckIsReadWithItsSlides() {
        val card = deck(
            """{"title":"Die Zelle","subtitle":"Bio 9b","theme":"forest","slides":[
              {"title":"Aufbau","bullets":["Kern","Membran"],"notes":"Langsam"},
              {"title":"Teil 2","layout":"section"}]}""",
        )
        assertEquals("Die Zelle", card.title)
        assertEquals("Bio 9b", card.subtitle)
        assertEquals("forest", card.theme)
        assertEquals(2, card.slides.size)
        assertEquals(3, card.pageCount)
        assertEquals(listOf("Kern", "Membran"), card.slides[0].bullets)
        assertEquals("Langsam", card.slides[0].notes)
        assertEquals(Slides.LAYOUT_SECTION, card.slides[1].layout)
        assertEquals(Slides.LAYOUT_BULLETS, card.slides[0].layout)
    }

    @Test
    fun unknownThemesFallBackAndLongTextIsCut() {
        val card = deck(
            """{"title":"T","theme":"neon","slides":[{"title":"${"x".repeat(500)}","bullets":["${"y".repeat(500)}","","b","c","d","e","f","g","h","i"]}]}""",
        )
        assertEquals("daybreak", card.theme)
        assertEquals(Slides.MAX_TITLE, card.slides[0].title.length)
        assertEquals(Slides.MAX_BULLETS, card.slides[0].bullets.size)
        assertEquals(Slides.MAX_BULLET, card.slides[0].bullets[0].length)
    }

    @Test
    fun anEmptyOrCutOffCallAsksForAShorterDeck() {
        assertTrue(problem("{}").contains("shorter"))
        assertTrue(problem("""{"title":"T","slides":[]}""").contains("create_slides again"))
        assertTrue(problem("""{"slides":[{"title":"A"}]}""").contains("cut off"))
        val many = (1..Slides.MAX_SLIDES + 1).joinToString(",") { """{"title":"S$it"}""" }
        assertTrue(problem("""{"title":"T","slides":[$many]}""").contains("too many"))
    }

    @Test
    fun controlCharactersAreDropped() {
        val card = deck("""{"title":"A\u0001B","slides":[{"title":"S\u0007"}]}""")
        assertEquals("AB", card.title)
        assertEquals("S", card.slides[0].title)
    }

    @Test
    fun theRequestBodyHasWhatTheServerReads() {
        val body = obj(Slides.requestBody(deck("""{"title":"T","slides":[{"title":"A","bullets":["x"],"notes":"n"}]}""")))
        assertEquals("T", body.get("title").asString)
        assertEquals("daybreak", body.get("theme").asString)
        assertNull(body.get("subtitle"))
        val slide = body.getAsJsonArray("slides")[0].asJsonObject
        assertEquals("A", slide.get("title").asString)
        assertEquals("bullets", slide.get("layout").asString)
        assertEquals("n", slide.get("notes").asString)
        assertEquals("x", slide.getAsJsonArray("bullets")[0].asString)
    }

    @Test
    fun theFileNameIsSafe() {
        assertEquals("Die-Zelle-Aufbau.pptx", Slides.fileName("Die Zelle: Aufbau"))
        assertEquals("Ubung.pptx", Slides.fileName("Übung"))
        assertEquals("Daybreak-slides.pptx", Slides.fileName("???"))
    }

    @Test
    fun theSlidesCardSurvivesSavingAChat() {
        val card = deck(
            """{"title":"Die Zelle","subtitle":"Bio","theme":"night","slides":[{"title":"A","bullets":["x","y"],"notes":"n"},{"title":"B","layout":"section"}]}""",
        )
        val chat = SavedChat(
            id = 3,
            title = "Folien",
            titleSource = TitleSource.AUTO,
            updatedAt = 1,
            messages = listOf(ChatMessage(1, ChatRole.USER, "Mach Folien")),
            cards = mapOf("call_1" to card),
        )
        val back = ChatArchive.decode(ChatArchive.encode(chat))
        assertEquals(card, back?.cards?.get("call_1"))
    }

    @Test
    fun theToolRunnerAnswersWithACard() {
        val data = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AssistantData::class.java)) { _, _, _ ->
            error("create_slides reads no school data")
        } as AssistantData
        val runner = AssistantToolRunner(data)
        val ok = runBlocking { runner.run(ToolCall("c1", "create_slides", """{"title":"T","slides":[{"title":"A"}]}""")) }
        val card = (ok as ToolOutcome.Card)
        assertNotNull(card.card as? SlidesCard)
        assertTrue(card.content.contains("Do not repeat"))
        val empty = runBlocking { runner.run(ToolCall("c2", "create_slides", "{")) }
        assertTrue((empty as ToolOutcome.Result).content.startsWith("Error"))
    }
}
