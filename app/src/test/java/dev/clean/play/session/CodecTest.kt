package dev.clean.play.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodecTest {
    private fun roundTrip(message: Message) = assertEquals(message, Codec.decode(Codec.encode(message)))

    @Test fun `every message survives the trip`() {
        roundTrip(Message.Hello(PROTOCOL_VERSION, "3f2a-id", "Ben", "0427"))
        roundTrip(Message.Hello(PROTOCOL_VERSION, "3f2a-id", "Ben", ""))
        roundTrip(Message.SetReady(true))
        roundTrip(Message.SetReady(false))
        roundTrip(Message.Ping("hello there"))
        roundTrip(Message.Ping(""))
        roundTrip(Message.Welcome("3f2a-id"))
        RejectReason.entries.forEach { roundTrip(Message.Rejected(it)) }
        roundTrip(Message.Lobby(emptyList()))
        roundTrip(Message.Lobby(List(MAX_PLAYERS) { Player("id$it", "Player $it", it % 2 == 0, it % 3 != 0, it == 0) }))
        roundTrip(Message.PingFrom("Zoë 🎲", "¡hola! 你好"))
    }

    @Test fun `names are cleaned so they cannot break the format`() {
        val decoded = Codec.decode(Codec.encode(Message.Hello(1, "id", "  Be\u001Fn\n\u0000  ", "12x34567"))) as Message.Hello
        assertEquals("Ben", decoded.name)
        assertEquals("1234", decoded.code)
        assertEquals("Player", cleanName(" \u001F "))
        assertEquals(MAX_NAME_LENGTH, cleanName("x".repeat(200)).length)
    }

    @Test fun `malformed input decodes to nothing`() {
        val sep = "\u001F"
        val bad = listOf(
            "", "Z", "H", "H${sep}1${sep}id", "H${sep}one${sep}id${sep}Ben${sep}1234", "H${sep}1${sep} ${sep}Ben${sep}1234",
            "H${sep}1${sep}id${sep}Ben", "H${sep}1${sep}id${sep}Ben${sep}12a4", "H${sep}1${sep}id${sep}Ben${sep}12345",
            "R${sep}yes", "X${sep}NOPE", "L${sep}9", "L${sep}-1", "L${sep}2${sep}a${sep}b${sep}1${sep}1${sep}0",
            "L${sep}1${sep}id${sep}Ben${sep}2${sep}1${sep}0", "Q${sep}Ben", "W${sep}", "P${sep}a${sep}b",
            "H${sep}1${sep}id${sep}" + "x".repeat(MAX_NAME_LENGTH + 1) + "${sep}1234",
        )
        bad.forEach { assertNull("should reject: $it", Codec.decode(it.toByteArray())) }
        assertNull(Codec.decode(ByteArray(9000) { 'P'.code.toByte() }))
        assertNull(Codec.decode(byteArrayOf(-1, -2, -3)))
    }
}
