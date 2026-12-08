package com.craftflowtechnologies.meetingmind.core.work.pages

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The lenient parser: unknown types and bindings are dropped and counted, never half-kept. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PageSpecParserTest {

    @Test
    fun unknownTypesAndBindingsAreDroppedAndCounted() {
        val root = JSONObject(
            """
            {"title":"Board status","components":[
              {"id":"h","type":"STATUS_HEADER","binding":"PROJECT_HEALTH"},
              {"id":"x","type":"HOLOGRAM","binding":"PROJECT_HEALTH"},
              {"id":"y","type":"METRIC_TILES","binding":"SECRET_QUERY"},
              {"id":"t","type":"TASK_LIST","binding":"OPEN_TASKS","filter":{"window":"OVERDUE"}}
            ]}
            """.trimIndent()
        )
        val parsed = PageSpecParser.parse(root)
        assertEquals("Board status", parsed.title)
        assertEquals(listOf("h", "t"), parsed.components.map { it.id })
        assertEquals(2, parsed.dropped)
        assertEquals(PageWindow.OVERDUE, parsed.components.last().filter.window)
    }

    @Test
    fun missingIdsAreFilledAndChartKindIsRead() {
        val root = JSONObject("""{"components":[{"type":"CHART","binding":"TASKS_BY_OWNER","chart":"donut","title":"By owner"}]}""")
        val part = PageSpecParser.parse(root) { "generated" }.components.single()
        assertEquals("generated", part.id)
        assertEquals(ChartKind.DONUT, part.chart)
        assertEquals("By owner", part.title)
    }

    @Test
    fun storedSpecRoundTrips() {
        val parts = listOf(
            PageComponent(id = "h", type = ComponentType.STATUS_HEADER, binding = Binding.PROJECT_HEALTH),
            PageComponent(
                id = "c", type = ComponentType.CHART, title = "Done", binding = Binding.TASKS_DONE_PER_WEEK,
                chart = ChartKind.LINE
            ),
            PageComponent(
                id = "w", type = ComponentType.WHERE_IT_STANDS, text = "On plan.", citations = listOf("project:p1"),
                filter = BindingFilter(window = PageWindow.LAST_4_WEEKS, ownerName = "Priya")
            )
        )
        val back = PageSpecParser.decodeStored(PageSpecParser.encodeComponents(parts))
        assertEquals(parts, back)
    }

    @Test
    fun corruptStoredSpecReadsAsNoParts() {
        assertTrue(PageSpecParser.decodeStored("not json").isEmpty())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PageRulesTest {
    private val known = setOf("project:p1", "item:d1")

    @Test
    fun uncitedProseIsDropped() {
        val kept = PageRules.check(
            listOf(
                PageComponent(id = "a", type = ComponentType.WHERE_IT_STANDS, text = "Going well."),
                PageComponent(id = "b", type = ComponentType.WHERE_IT_STANDS, text = "Cited.", citations = listOf("item:d1"))
            ),
            known
        )
        assertEquals(listOf("b"), kept.map { it.id })
    }

    @Test
    fun citationsThatDoNotExistAreRemovedAndAProseWithNoneLeftIsDropped() {
        val kept = PageRules.check(
            listOf(
                PageComponent(id = "a", type = ComponentType.CALLOUT, text = "Invented.", citations = listOf("item:made-up")),
                PageComponent(id = "b", type = ComponentType.CALLOUT, text = "Mixed.", citations = listOf("made-up", "project:p1"))
            ),
            known
        )
        assertEquals(listOf("b"), kept.map { it.id })
        assertEquals(listOf("project:p1"), kept.single().citations)
    }

    @Test
    fun chartWithANonSeriesBindingIsDropped() {
        val kept = PageRules.check(
            listOf(PageComponent(id = "c", type = ComponentType.CHART, binding = Binding.OPEN_TASKS)),
            known
        )
        assertTrue(kept.isEmpty())
    }

    @Test
    fun donutOnATimeSeriesBecomesABar() {
        val kept = PageRules.check(
            listOf(PageComponent(id = "c", type = ComponentType.CHART, binding = Binding.MEETINGS_PER_WEEK, chart = ChartKind.DONUT)),
            known
        ).single()
        assertEquals(ChartKind.BAR, kept.chart)
    }

    @Test
    fun aBindingNotAllowedForItsTypeIsDropped() {
        val kept = PageRules.check(
            listOf(
                PageComponent(id = "t", type = ComponentType.TASK_LIST, binding = Binding.METRICS),
                PageComponent(id = "tab", type = ComponentType.TABLE, binding = Binding.METRICS)
            ),
            known
        )
        assertEquals(listOf("tab"), kept.map { it.id })
    }

    @Test
    fun componentCountIsCappedAndIdsAreUnique() {
        val many = (1..20).map { PageComponent(id = "m$it", type = ComponentType.METRIC_TILES, binding = Binding.METRICS) }
        assertEquals(PageRules.MAX_COMPONENTS, PageRules.check(many, known).size)
        val dup = listOf(
            PageComponent(id = "same", type = ComponentType.METRIC_TILES, binding = Binding.METRICS),
            PageComponent(id = "same", type = ComponentType.TASK_LIST, binding = Binding.OPEN_TASKS)
        )
        assertEquals(1, PageRules.check(dup, known).size)
        assertNull(PageRules.check(listOf(PageComponent(id = "p", type = ComponentType.QUOTE, text = "  ")), known).firstOrNull())
    }
}
