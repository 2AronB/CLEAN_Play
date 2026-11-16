package dev.clean.play.session

import dev.clean.play.net.FakeNetwork
import dev.clean.play.session.ClientSession.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyTest {
    private val net = FakeNetwork()
    private val host = HostSession(net.host, "Hana").also { it.start() }

    private fun join(name: String, id: String = "id-$name"): Pair<ClientSession, FakeNetwork.Client> {
        val transport = net.newClient()
        val session = ClientSession(transport, name, id)
        session.start()
        session.join(session.hosts.single().id)
        return session to transport
    }

    @Test fun `player finds the host by name before joining`() {
        val session = ClientSession(net.newClient(), "Ben", "id-Ben")
        session.start()
        assertEquals(Status.SEARCHING, session.status)
        assertEquals("Hana", session.hosts.single().name)
    }

    @Test fun `a game that starts hosting later is still found`() {
        val lateNet = FakeNetwork()
        val session = ClientSession(lateNet.newClient(), "Ben", "id-Ben")
        session.start()
        assertTrue(session.hosts.isEmpty())
        HostSession(lateNet.host, "Hana").start()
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

    @Test fun `eight players fit and the ninth is turned away`() {
        val sessions = (2..8).map { join("P$it").first }
        assertEquals(8, host.players.size)
        assertTrue(sessions.all { it.status == Status.IN_LOBBY && it.players == host.players })
        val (ninth, transport) = join("Late")
        assertEquals(Status.REJECTED, ninth.status)
        assertEquals(RejectReason.FULL, ninth.rejectReason)
        assertNull("rejected phone hangs up", transport.peerId)
        assertEquals(8, host.players.size)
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
        val joined = (2..8).map { join("P$it") }
        joined[0].second.dropConnection()
        assertEquals(Status.REJECTED, join("Late").first.status)
        joined[0].first.searchAgain()
        joined[0].first.join(FakeNetwork.HOST_ENDPOINT)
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
        transport.sendRaw(Codec.encode(Message.Hello(PROTOCOL_VERSION + 1, "id-Older", "Older")))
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
        lurker.connect(FakeNetwork.HOST_ENDPOINT, "Lurker") // connects at the radio level, never says Hello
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
