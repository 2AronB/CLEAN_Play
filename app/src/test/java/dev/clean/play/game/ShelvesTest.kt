package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelvesTest {
    @Test
    fun everyGameIsOnExactlyOneShelf() {
        val shelved = Games.shelves.flatMap { it.second }
        assertEquals(Games.all.map { it.id }.sorted(), shelved.map { it.id }.sorted())
        assertEquals(shelved.size, shelved.toSet().size)
        assertTrue(Games.shelves.all { it.second.isNotEmpty() })
    }
}
