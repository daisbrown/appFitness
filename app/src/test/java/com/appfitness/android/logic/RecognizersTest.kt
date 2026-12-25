package com.appfitness.android.logic

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RecognizersTest {
    @Test
    fun chosenFirstThenTheRestInListOrder() {
        assertEquals(
            listOf(Recognizer.GEMINI_LITE),
            Recognizer.order(Recognizer.DEFAULT) { true },
        )
    }

    @Test
    fun providersWithoutKeySkipped() {
        assertTrue(Recognizer.order(Recognizer.DEFAULT) { false }.isEmpty())
    }

    @Test
    fun storedKeysReadBack() {
        Recognizer.entries.forEach { assertEquals(it, Recognizer.byKey(it.key)) }
        assertEquals(Recognizer.DEFAULT, Recognizer.byKey(null))
        assertEquals(Recognizer.DEFAULT, Recognizer.byKey("sonnet-9"))
    }

    private class Gone(val who: Recognizer) : Exception()
    private class Busy : Exception()

    private val all = listOf(Recognizer.GEMINI_LITE)

    @Test
    fun otherFailureEndsTheRound() = runBlocking {
        val asked = mutableListOf<Recognizer>()
        var failedBy: Recognizer? = null
        val busy = Busy()
        try {
            askInOrder(all, { it is Gone }, { _, _ -> }, { r, _ -> failedBy = r }) { r ->
                asked += r
                throw busy
            }
            fail("no exception")
        } catch (e: Busy) {
            assertSame(busy, e)
        }
        assertEquals(listOf(Recognizer.GEMINI_LITE), asked)
        assertEquals(Recognizer.GEMINI_LITE, failedBy)
    }

    @Test
    fun allGoneThrowsTheFirst() = runBlocking {
        try {
            askInOrder(all, { it is Gone }, { _, _ -> }, { _, _ -> }) { r -> throw Gone(r) }
            fail("no exception")
        } catch (e: Gone) {
            assertEquals(Recognizer.GEMINI_LITE, e.who)
        }
    }

    @Test
    fun fallbackSurvivesTheDetailColumn() {
        val f = Fallback(Recognizer.GEMINI_LITE, Recognizer.GEMINI_LITE, "OVERLOADED")
        assertEquals(f, Fallback.decode(f.encode()))
        assertNull(Fallback.decode(null))
        assertNull(Fallback.decode("some error text from the API"))
    }
}
