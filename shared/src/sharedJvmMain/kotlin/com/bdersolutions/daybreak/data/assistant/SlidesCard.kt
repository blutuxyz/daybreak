package com.bdersolutions.daybreak.data.assistant

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * A PowerPoint the assistant wrote (create_slides). The deck stays here as plain text; the .pptx file is
 * built by the Daybreak server only when the student taps Open or Share (`POST /v1/slides`), so a saved chat
 * can make the file again later. The limits equal the server's `SLIDE_LIMITS` (update-server/src/slides.js).
 */
data class SlidesCard(
    val title: String,
    val subtitle: String?,
    val theme: String,
    val slides: List<Slide>,
) : AssistantCard {
    data class Slide(
        val title: String,
        val bullets: List<String>,
        val notes: String?,
        /** [Slides.LAYOUT_BULLETS] or [Slides.LAYOUT_SECTION]. */
        val layout: String,
    )

    /** The page count of the file: the title slide the server adds plus the slides. */
    val pageCount: Int get() = slides.size + 1

    // A deck can be long; keep it out of logs and toString.
    override fun toString(): String = "SlidesCard($title, ${slides.size} slides)"
}

/** Reading, clipping and serialising a deck. Pure, so tests can run it without a phone. */
object Slides {
    const val MAX_SLIDES = 30
    const val MAX_TITLE = 120
    const val MAX_SUBTITLE = 160
    const val MAX_BULLETS = 8
    const val MAX_BULLET = 240
    const val MAX_NOTES = 1500

    const val LAYOUT_BULLETS = "bullets"
    const val LAYOUT_SECTION = "section"

    /** The themes the server knows, the first one is the default. */
    val THEMES = listOf("daybreak", "forest", "sunset", "night")

    sealed interface Parsed {
        data class Deck(val card: SlidesCard) : Parsed

        /** Text for the model, telling it what to fix. */
        data class Problem(val message: String) : Parsed
    }

    /**
     * The deck from the model's tool arguments. Over-long texts are cut to the server's limits instead of
     * refused, so the file always builds; a missing title, no slides or too many slides is a [Parsed.Problem]
     * (a call cut off by the output limit arrives as no arguments at all).
     */
    fun parse(args: JsonObject): Parsed {
        val title = clean(args.str("title"), MAX_TITLE)
        val rawSlides = (args.get("slides") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (title.isEmpty() || rawSlides.isEmpty()) {
            return Parsed.Problem(
                "Error: the presentation was empty or cut off, so nothing was shown. Call create_slides again with a title and a shorter deck " +
                    "(about 6 to 10 slides, short bullets, brief notes).",
            )
        }
        if (rawSlides.size > MAX_SLIDES) {
            return Parsed.Problem("Error: too many slides (the limit is $MAX_SLIDES). Call create_slides again with fewer slides.")
        }
        val slides = rawSlides.map { slide ->
            val layout = if (slide.str("layout") == LAYOUT_SECTION) LAYOUT_SECTION else LAYOUT_BULLETS
            SlidesCard.Slide(
                title = clean(slide.str("title"), MAX_TITLE).ifEmpty { title },
                bullets = (slide.get("bullets") as? JsonArray)
                    ?.mapNotNull { (it as? com.google.gson.JsonPrimitive)?.takeIf { p -> p.isString }?.asString }
                    ?.map { clean(it, MAX_BULLET) }
                    ?.filter { it.isNotEmpty() }
                    ?.take(MAX_BULLETS)
                    .orEmpty(),
                notes = clean(slide.str("notes"), MAX_NOTES).ifEmpty { null },
                layout = layout,
            )
        }
        val theme = args.str("theme")?.takeIf { it in THEMES } ?: THEMES.first()
        return Parsed.Deck(SlidesCard(title, clean(args.str("subtitle"), MAX_SUBTITLE).ifEmpty { null }, theme, slides))
    }

    /** The body of `POST /v1/slides`. */
    fun requestBody(card: SlidesCard): String = JsonObject().apply {
        addProperty("title", card.title)
        card.subtitle?.let { addProperty("subtitle", it) }
        addProperty("theme", card.theme)
        add(
            "slides",
            JsonArray().also { array ->
                card.slides.forEach { slide ->
                    array.add(
                        JsonObject().apply {
                            addProperty("title", slide.title)
                            addProperty("layout", slide.layout)
                            add("bullets", JsonArray().also { bullets -> slide.bullets.forEach(bullets::add) })
                            slide.notes?.let { addProperty("notes", it) }
                        },
                    )
                }
            },
        )
    }.toString()

    /** A file name for the saved .pptx: letters and digits only, never empty. */
    fun fileName(title: String): String {
        val base = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFKD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .take(60)
        return "${base.ifEmpty { "Daybreak-slides" }}.pptx"
    }

    private fun JsonObject.str(key: String): String? =
        (get(key) as? com.google.gson.JsonPrimitive)?.takeIf { it.isString }?.asString

    private fun clean(text: String?, max: Int): String =
        text.orEmpty().replace("\r\n", "\n").filter { it == '\n' || it == '\t' || it >= ' ' && it != '\u007F' }.trim().take(max)
}
