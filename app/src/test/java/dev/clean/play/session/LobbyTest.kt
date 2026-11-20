package dev.clean.play.session

import dev.clean.play.net.LocalNetwork
import dev.clean.play.session.ClientSession.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LobbyTest {
    private val net = LocalNetwork(record = true)
    private val host = HostSession(net.host, "Hana", Random(1)).also { it.start() }

    private fun join(name: String, id: String = "id-$name", code: String = host.joinCode): Pair<ClientSession, LocalNetwork.Client> {
        val transport = net.newClient()
        val session = ClientSession(transport, name, id)
        session.start()
        session.join(session.hosts.single().id, code)
        return session to transport
    }

    @Test fun `player finds the host by name before joining`() {
        val session = ClientSession(net.newClient(), "Ben", "id-Ben")
        session.start()
        assertEquals(Status.SEARCHING, session.status)
        assertEquals("Hana", session.hosts.single().name)
    }

    @Test fun `a game that starts hosting later is still found`() {
        val lateNet = LocalNetwork(record = true)
        val session = ClientSession(lateNet.newClient(), "Ben", "id-Ben")
        session.start()
        assertTrue(session.hosts.isEmpty())
        HostSession(lateNet.host, "Hana", Random(1)).start()
        assertEquals("Hana", session.hosts.single().name)
    }

    @Test fun `joining puts the player in everyone's list`() {
        val (ben, _) = join("Ben")
        val (cy, _) = join("Cy")
        assertEquals(Status.IN_LOBBY, ben.status)
        assertEquals(listOf("Hana", "Ben", "Cy"), host.players.map { it.name })
        assertEquals(host.players, ben.players)
        assertEquals(host.players, cy.players)
        assertTrue(host.players.first().isHost)
        assertTrue(host.players.all { it.connected && !it.ready })
    }

    @Test fun `ready status reaches every phone`() {
        val (ben, _) = join("Ben")
        val (cy, _) = join("Cy")
        ben.setReady(true)
        host.setReady(true)
        val expected = mapOf("Hana" to true, "Ben" to true, "Cy" to false)
        for (view in listOf(host.players, ben.players, cy.players)) {
            assertEquals(expected, view.associate { it.name to it.ready })
        }
        ben.setReady(false)
        assertFalse(cy.players.single { it.name == "Ben" }.ready)
    }

    @Test fun `twelve players fit and the thirteenth is turned away`() {
        val sessions = (2..MAX_PLAYERS).map { join("P$it").first }
        assertEquals(MAX_PLAYERS, host.players.size)
        assertTrue(sessions.all { it.status == Status.IN_LOBBY && it.players == host.players })
        val (ninth, transport) = join("Late")
        assertEquals(Status.REJECTED, ninth.status)
        assertEquals(RejectReason.FULL, ninth.rejectReason)
        assertNull("rejected phone hangs up", transport.peerId)
        assertEquals(MAX_PLAYERS, host.players.size)
    }

    @Test fun `test message reaches all eight phones`() {
        val sessions = (2..8).map { join("P$it").first }
        sessions[3].ping("hello")
        host.ping("from host")
        val expected = listOf("P5: hello", "Hana: from host")
        assertEquals(expected, host.pings)
        sessions.forEach { assertEquals(expected, it.pings) }
    }

    @Test fun `duplicate names are told apart`() {
        join("Hana", "id-1")
        join("Hana", "id-2")
        assertEquals(listOf("Hana", "Hana 2", "Hana 3"), host.players.map { it.name })
    }

    @Test fun `dropped player keeps their seat and can rejoin`() {
        val (ben, benTransport) = join("Ben")
        val (cy, _) = join("Cy")
        ben.setReady(true)
        benTransport.dropConnection()
        assertEquals(Status.LOST, ben.status)
        val dropped = cy.players.single { it.name == "Ben" }
        assertFalse(dropped.connected)
        assertFalse(dropped.ready)
        assertEquals(3, host.players.size)

        ben.searchAgain()
        assertEquals(Status.SEARCHING, ben.status)
        ben.join(ben.hosts.single().id)
        assertEquals(Status.IN_LOBBY, ben.status)
        assertEquals(listOf("Hana", "Ben", "Cy"), host.players.map { it.name })
        assertTrue(cy.players.single { it.name == "Ben" }.connected)
        assertEquals(host.players, ben.players)
    }

    @Test fun `a full lobby still lets a dropped player back in`() {
        val joined = (2..MAX_PLAYERS).map { join("P$it") }
        joined[0].second.dropConnection()
        assertEquals(Status.REJECTED, join("Late").first.status)
        joined[0].first.searchAgain()
        joined[0].first.join(LocalNetwork.HOST_ENDPOINT)
        assertEquals(Status.IN_LOBBY, joined[0].first.status)
        assertTrue(host.players.all { it.connected })
    }

    @Test fun `player who leaves on purpose shows as disconnected`() {
        val (ben, _) = join("Ben")
        val (cy, _) = join("Cy")
        ben.close()
        assertFalse(cy.players.single { it.name == "Ben" }.connected)
    }

    @Test fun `host can remove a player`() {
        val (ben, _) = join("Ben")
        val (cy, _) = join("Cy")
        host.remove(host.players.single { it.name == "Ben" }.id)
        assertEquals(Status.REJECTED, ben.status)
        assertEquals(RejectReason.REMOVED, ben.rejectReason)
        assertEquals(listOf("Hana", "Cy"), cy.players.map { it.name })
        host.remove(HostSession.HOST_ID)
        assertEquals(2, host.players.size)
    }

    @Test fun `host closing the game tells every player`() {
        val (ben, _) = join("Ben")
        host.close()
        assertEquals(Status.LOST, ben.status)
        ben.searchAgain()
        assertTrue(ben.hosts.isEmpty())
    }

    @Test fun `phone on a different app version is refused`() {
        val transport = net.newClient()
        val session = ClientSession(transport, "Older", "id-Older")
        session.start()
        // Connect at the radio level without the session's own (current-version) Hello,
        // then introduce ourselves as a different app version.
        transport.peerId = "peer-x"
        transport.sendRaw(Codec.encode(Message.Hello(PROTOCOL_VERSION + 1, "id-Older", "Older", host.joinCode)))
        assertEquals(Status.REJECTED, session.status)
        assertEquals(RejectReason.VERSION, session.rejectReason)
        assertEquals(1, host.players.size)
    }

    @Test fun `garbage and out-of-turn messages are ignored`() {
        val (ben, _) = join("Ben")
        val stranger = net.newClient()
        stranger.startDiscovery(NoopClientListener)
        stranger.peerId = "peer-stranger"
        stranger.sendRaw(byteArrayOf(0, 1, 2, -1))
        stranger.sendRaw(ByteArray(100_000))
        stranger.sendRaw(Codec.encode(Message.SetReady(true)))        // no seat yet
        stranger.sendRaw(Codec.encode(Message.Ping("spam")))          // no seat yet
        stranger.sendRaw(Codec.encode(Message.Lobby(emptyList())))    // only hosts send this
        assertEquals(listOf("Hana", "Ben"), host.players.map { it.name })
        assertTrue(host.pings.isEmpty())
        assertEquals(host.players, ben.players)
    }

    @Test fun `join code is four digits and a wrong or missing one is refused`() {
        assertTrue(Regex("\\d{4}").matches(host.joinCode))
        val wrong = if (host.joinCode == "0000") "1111" else "0000"
        for (code in listOf(wrong, "")) {
            val (stranger, transport) = join("Stranger", code = code)
            assertEquals(Status.REJECTED, stranger.status)
            assertEquals(RejectReason.WRONG_CODE, stranger.rejectReason)
            assertNull(transport.peerId)
            assertNull(net.sentToPeer.values.flatten().firstOrNull { Codec.decode(it) is Message.Lobby })
        }
        assertEquals(listOf("Hana"), host.players.map { it.name })
    }

    @Test fun `join code changes after five wrong guesses and the old one stops working`() {
        val first = host.joinCode
        val wrong = if (first == "0000") "1111" else "0000"
        repeat(HostSession.MAX_WRONG_CODES - 1) { join("Guess$it", code = wrong) }
        assertEquals(first, host.joinCode)
        join("Guess-last", code = wrong)
        assertTrue(host.joinCode != first)
        assertEquals(Status.REJECTED, join("Late", code = first).first.status)
        assertEquals(Status.IN_LOBBY, join("Friend").first.status)
        assertEquals(listOf("Hana", "Friend"), host.players.map { it.name })
    }

    @Test fun `removed player cannot get back in with the old code`() {
        val (ben, _) = join("Ben")
        val (cy, cyTransport) = join("Cy")
        val oldCode = host.joinCode
        host.remove(host.players.single { it.name == "Ben" }.id)
        assertTrue(host.joinCode != oldCode)

        ben.searchAgain()
        ben.join(LocalNetwork.HOST_ENDPOINT, oldCode)   // old code
        assertEquals(RejectReason.WRONG_CODE, ben.rejectReason)
        ben.searchAgain()
        ben.join(LocalNetwork.HOST_ENDPOINT)            // rejoin key alone no longer works either
        assertEquals(RejectReason.WRONG_CODE, ben.rejectReason)
        assertEquals(listOf("Hana", "Cy"), host.players.map { it.name })

        // Someone still in the lobby who drops is not affected by the new code.
        cyTransport.dropConnection()
        cy.searchAgain()
        cy.join(LocalNetwork.HOST_ENDPOINT)
        assertEquals(Status.IN_LOBBY, cy.status)

        // If the host shares the new code, the removed player is welcome back.
        ben.searchAgain()
        ben.join(LocalNetwork.HOST_ENDPOINT, host.joinCode)
        assertEquals(Status.IN_LOBBY, ben.status)
    }

    @Test fun `host can reset the join code without disturbing the lobby`() {
        val (ben, _) = join("Ben")
        val oldCode = host.joinCode
        host.resetCode()
        assertTrue(host.joinCode != oldCode)
        assertEquals(Status.IN_LOBBY, ben.status)
        assertEquals(listOf("Hana", "Ben"), host.players.map { it.name })
        assertEquals(RejectReason.WRONG_CODE, join("Old", code = oldCode).first.rejectReason)
        assertEquals(Status.IN_LOBBY, join("New").first.status)
    }

    @Test fun `a full lobby does not tell strangers it is full`() {
        (2..8).forEach { join("P$it") }
        val wrong = if (host.joinCode == "0000") "1111" else "0000"
        assertEquals(RejectReason.WRONG_CODE, join("Stranger", code = wrong).first.rejectReason)
    }

    @Test fun `rejoin keys are never sent to other phones`() {
        val (_, benTransport) = join("Ben", "secret-key-ben")
        val (cy, cyTransport) = join("Cy", "secret-key-cy")
        host.setReady(true)
        cy.ping("hi")
        val everythingSent = net.sentToPeer.values.flatten().joinToString("|") { String(it, Charsets.UTF_8) }
        assertFalse(everythingSent.contains("secret-key"))
        assertTrue(net.sentToPeer.getValue(benTransport.peerId!!).isNotEmpty())
        assertTrue(net.sentToPeer.getValue(cyTransport.peerId!!).isNotEmpty())
    }

    @Test fun `knowing a player's public id is not enough to take their seat`() {
        val (ben, benTransport) = join("Ben")
        val benPublicId = host.players.single { it.name == "Ben" }.id
        assertEquals(benPublicId, ben.myId)
        val (thief, _) = join("Thief", benPublicId) // tries the public id as a rejoin key
        assertEquals(listOf("Hana", "Ben", "Thief"), host.players.map { it.name })
        assertTrue(thief.myId != benPublicId)
        ben.setReady(true) // Ben's own connection still controls Ben's seat
        assertTrue(host.players.single { it.name == "Ben" }.ready)
        assertTrue(benTransport.peerId != null)
    }

    @Test fun `a phone only receives lobby traffic once it has a seat`() {
        join("Ben")
        val lurker = net.newClient()
        lurker.startDiscovery(NoopClientListener)
        lurker.connect(LocalNetwork.HOST_ENDPOINT, "Lurker") // connects at the radio level, never says Hello
        val lurkerPeer = lurker.peerId!!
        host.setReady(true)
        host.ping("secret")
        assertNull(net.sentToPeer[lurkerPeer])
    }
}

private object NoopClientListener : dev.clean.play.net.ClientListener {
    override fun onHostFound(host: dev.clean.play.net.FoundHost) {}
    override fun onHostLost(hostId: String) {}
    override fun onConnected() {}
    override fun onConnectFailed(message: String) {}
    override fun onDisconnected() {}
    override fun onMessage(bytes: ByteArray) {}
    override fun onError(message: String) {}
}
