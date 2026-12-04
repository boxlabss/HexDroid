/*
* HexDroidIRC - An IRC Client for Android
* Copyright (C) 2026 boxlabs
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package com.boxlabs.hexdroid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlashInputTest {

    @Test
    fun commandsAndText() {
        assertTrue(SlashInput.isCommand("/join #a"))
        assertTrue(SlashInput.isCommand("/me hi\nsecond"))
        assertFalse(SlashInput.isCommand("/usr/bin/env"))
        assertFalse(SlashInput.isCommand("/ hello"))
        assertFalse(SlashInput.isCommand("//join"))
        assertEquals("/join #a", SlashInput.unescape("//join #a"))
    }

    @Test
    fun textAfterWordsKeepsSpacing() {
        assertEquals("hello   world", SlashInput.textAfterWords("msg plop hello   world", 2))
        assertEquals("gone\tfor  tea", SlashInput.textAfterWords("away \tgone\tfor  tea", 1))
        assertEquals("hi", SlashInput.textAfterWords("msg  plop    hi", 2))
        assertEquals("x  y", SlashInput.textAfterWords("topic #a  x  y  ", 2))
        assertEquals("", SlashInput.textAfterWords("msg plop", 2))
        assertEquals("raw  PRIVMSG #a :a  b", SlashInput.textAfterWords("  raw  PRIVMSG #a :a  b", 0))
    }

    @Test
    fun textAfterWordsSplitsLikeTheArguments() {
        for (line in listOf("msg plop hi there", "a\tb  c d", "x", "", "  p q  r ", "kick #c reason with  two")) {
            val parts = line.trim().split(Regex("\\s+"))
            for (n in 1..4) {
                val words = SlashInput.textAfterWords(line, n).split(Regex("\\s+")).filter { it.isNotEmpty() }
                assertEquals(line, parts.drop(n).filter { it.isNotEmpty() }, words)
            }
        }
    }
}
