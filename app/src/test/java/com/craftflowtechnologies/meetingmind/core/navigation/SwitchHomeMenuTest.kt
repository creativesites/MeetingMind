package com.craftflowtechnologies.meetingmind.core.navigation

import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Switch home" moved from the header into the app menu; the menu opened from a home carries the switch. */
class SwitchHomeMenuTest {
    @Test fun `the menu has Switch home in the everyday section`() {
        val everyday = AppMenuModel.sections(setOf(NotebookSpace.WORK, NotebookSpace.FAITH)).single { it.id == "everyday" }
        val entry = everyday.entries.single { it.label == "Switch home" }
        assertEquals(MenuTarget.SwitchHome, entry.target)
    }

    @Test fun `opening the menu from a home hands over that home's switch`() {
        val state = AppMenuState()
        var switched = 0
        state.controller.open(null, null, switchHome = { switched++ })
        assertTrue(state.open)
        state.switchHome?.invoke()
        assertEquals(1, switched)
    }

    @Test fun `opening the menu from elsewhere has no switch to hand over`() {
        val state = AppMenuState()
        state.controller.open()
        assertTrue(state.open)
        assertEquals(null, state.switchHome)
    }
}
