package dev.clean.play.session

import dev.clean.play.net.LocalNetwork
import kotlin.random.Random

/**
 * A whole table on one phone, for trying games without a second device (R-011, D-038).
 * A real [HostSession] and real [ClientSession]s talk over an in-memory network, so each
 * seat still gets only its own view through the same messages real phones use; the
 * screen just lets one person look at each seat in turn.
 *
 * Seat 0 is the host; seats 1.. are the simulated players. It proves nothing about
 * real radios.
 */
class PracticeTable(hostName: String, players: Int, random: Random) {
    private val network = LocalNetwork()
    private val radios: List<LocalNetwork.Client>

    val host: HostSession
    val clients: List<ClientSession>

    init {
        require(players in 2..MAX_PLAYERS)
        host = HostSession(network.host, hostName, random)
        host.start()
        radios = List(players - 1) { network.newClient() }
        clients = radios.mapIndexed { i, radio -> ClientSession(radio, "Player ${i + 2}", "practice-$i-${random.nextLong()}") }
        clients.forEach {
            it.start()
            it.join(it.hosts.single().id, host.joinCode)
            it.setReady(true)
        }
    }

    val seats: Int get() = clients.size + 1

    /** The session behind a simulated seat; null for the host's seat or a seat that does not exist. */
    fun client(seat: Int): ClientSession? = clients.getOrNull(seat - 1)

    /** Breaks a simulated player's connection, as if their phone had dropped out. */
    fun drop(seat: Int) {
        radios.getOrNull(seat - 1)?.dropConnection()
    }

    fun close() {
        clients.forEach { it.close() }
        host.close()
    }
}
