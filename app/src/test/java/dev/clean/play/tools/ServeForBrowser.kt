package dev.clean.play.tools

import dev.clean.play.net.WebHostTransport
import dev.clean.play.session.HostSession
import dev.clean.play.game.Games
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * Not a test: a way to try the real page with several browsers on this computer, now that
 * the practice table is gone (D-047). Skipped unless CLEAN_SERVE names a folder:
 *
 *   $env:CLEAN_SERVE = "<folder>"; .\gradlew.bat :app:testDebugUnitTest --tests '*ServeForBrowser*' --rerun
 *
 * It hosts on port 8099 (or CLEAN_PORT) and writes `<folder>/host.txt` with the join code
 * and the host's page address. Guests open http://localhost:8099/#CODE, http://127.0.0.1:8099/#CODE
 * and so on: each host name is its own browser storage, so its own player. The host's
 * lobby is the app, so it is driven by writing one command per line to `<folder>/cmd.txt`:
 * `game <id>`, `option <n>`, `start`, `end`, `stop`. Runs until `stop` or CLEAN_MINUTES (60).
 */
class ServeForBrowser {
    @Test fun serve() {
        val dir = System.getenv("CLEAN_SERVE")?.let(::File)
        assumeTrue(dir != null)
        dir!!.mkdirs()
        val port = System.getenv("CLEAN_PORT")?.toIntOrNull() ?: 8099
        val main = Executors.newSingleThreadExecutor()
        fun <T> onMain(block: () -> T): T = main.submit(Callable { block() }).get()
        val page = File("src/main/assets/web/index.html").readBytes()
        val web = WebHostTransport(page, post = { main.execute(it) }, games = Games.all.map { it.id }.toSet(), preferredPort = port)
        val host = onMain { HostSession(web, "Host", Random(System.nanoTime())).also { it.start() } }
        val cmd = File(dir, "cmd.txt").apply { writeText("") }
        val status = File(dir, "host.txt")
        fun report(note: String) = onMain {
            status.writeText(
                "code ${host.joinCode}\nhost http://127.0.0.1:$port/#host=${host.hostKey}\ngame ${host.gameId} option ${host.option}\n" +
                    "players ${host.players.joinToString { it.name + if (it.ready) "+" else "" }}\nproblem ${host.startProblem}\nplaying ${host.gameView != null} over ${host.gameOver}\nlast $note\n",
            )
        }
        report("started")
        val until = System.currentTimeMillis() + 60_000L * (System.getenv("CLEAN_MINUTES")?.toLongOrNull() ?: 60)
        var done = 0
        var last = System.currentTimeMillis()
        while (System.currentTimeMillis() < until) {
            Thread.sleep(250)
            val now = System.currentTimeMillis()
            onMain { host.tick(now - last) }
            last = now
            val lines = cmd.readLines().filter { it.isNotBlank() }
            if (lines.size <= done) { if (now / 1000 % 2 == 0L) report("tick"); continue }
            for (line in lines.drop(done)) {
                val (word, arg) = (line.trim().split(" ", limit = 2) + "").let { it[0] to it[1] }
                when (word) {
                    "game" -> onMain { host.selectGame(arg) }
                    "option" -> onMain { host.selectOption(arg.toInt()) }
                    "start" -> onMain { host.startGame() }
                    "end" -> onMain { host.endGame() }
                    "stop" -> { onMain { host.close() }; main.shutdown(); return }
                }
                report(line)
            }
            done = lines.size
        }
        onMain { host.close() }
        main.shutdown()
    }
}
