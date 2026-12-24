package com.somnia.domain

import com.somnia.domain.game.CreatureTalk
import com.somnia.domain.game.DreamCreatureCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatureTalkTest {
    @Test fun everyCreatureHasItsOwnShortLines() {
        val creatures = DreamCreatureCatalog.all + DreamCreatureCatalog.eventCreatures + DreamCreatureCatalog.moonCreatures
        val said = creatures.flatMap { c ->
            assertEquals("${c.name} ♥", CreatureTalk.line(c, 1))
            assertEquals(CreatureTalk.line(c, 1), CreatureTalk.line(c, 5))
            (2..4).map { CreatureTalk.line(c, it) }
        }
        assertEquals("phrases en double", said.size, said.toSet().size)
        said.forEach { assertTrue("trop long : $it", it.length <= CreatureTalk.MAX) }
    }
}
