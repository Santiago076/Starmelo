package app.lumen.net

import app.lumen.creature.Emotion
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.UUID

/** Otra criatura detectada en la red local. */
data class Peer(val id: String, val emotion: Emotion?, val appearance: Int, val lastSeenMs: Long)

/**
 * Detección de otras criaturas Lumen en la misma red (Wi-Fi/Ethernet) mediante UDP.
 *
 * Por qué no Bluetooth: Java en Windows no tiene API de Bluetooth LE sin bibliotecas nativas
 * externas, así que se usa la red local, que funciona en cualquier PC. Cada criatura anuncia cada
 * 3 s un paquete diminuto con un identificador aleatorio, su emoción y su color. No se envía
 * ningún dato personal y NO sale de la red local.
 */
class PeerLink(
    private val port: Int = DEFAULT_PORT,
    val selfId: String = UUID.randomUUID().toString().substring(0, 8),
    private val broadcastAddr: String = "255.255.255.255",
    private val onPeerUp: (Peer) -> Unit,
    private val onPeerDown: (Peer) -> Unit
) {
    companion object {
        const val DEFAULT_PORT = 47813
        private const val MAGIC = "LUMEN1"
        private val ID_FORMAT = Regex("[A-Za-z0-9]{4,16}")
        private const val TIMEOUT_MS = 9000L
        private const val INTERVAL_MS = 3000L
    }

    @Volatile private var running = false
    private var rx: Thread? = null
    private var tx: Thread? = null
    private var socket: DatagramSocket? = null
    private val peers = HashMap<String, Peer>()

    @Volatile var emotion: Emotion = Emotion.RELAXED
    @Volatile var appearance: Int = 0
    @Volatile var lastError: String? = null
        private set

    val isRunning: Boolean get() = running

    fun start(): Boolean {
        if (running) return true
        lastError = null
        val s = try {
            DatagramSocket(null).also {
                it.reuseAddress = true
                it.broadcast = true
                it.soTimeout = 1000
                it.bind(java.net.InetSocketAddress(port))
            }
        } catch (e: Exception) {
            lastError = "No se pudo abrir el puerto de red $port."
            return false
        }
        socket = s
        running = true

        rx = Thread({
            val buf = ByteArray(128)
            while (running) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    s.receive(pkt)
                    handle(String(pkt.data, 0, pkt.length, Charsets.UTF_8))
                } catch (_: SocketTimeoutException) {
                } catch (_: Exception) {
                    if (!running) break
                }
                expire()
            }
        }, "lumen-peer-rx").also { it.isDaemon = true; it.start() }

        tx = Thread({
            val dest = try { InetAddress.getByName(broadcastAddr) } catch (_: Exception) { null }
            while (running) {
                try {
                    if (dest != null) {
                        val msg = "$MAGIC|$selfId|${emotion.ordinal}|$appearance".toByteArray(Charsets.UTF_8)
                        s.send(DatagramPacket(msg, msg.size, dest, port))
                    }
                    Thread.sleep(INTERVAL_MS)
                } catch (_: InterruptedException) {
                    break
                } catch (_: Exception) {
                    try { Thread.sleep(INTERVAL_MS) } catch (_: InterruptedException) { break }
                }
            }
        }, "lumen-peer-tx").also { it.isDaemon = true; it.start() }
        return true
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
        tx?.interrupt()
        synchronized(peers) {
            val gone = peers.values.toList()
            peers.clear()
            gone.forEach { onPeerDown(it) }
        }
    }

    fun handle(text: String) {
        val parts = text.split("|")
        if (parts.size != 4 || parts[0] != MAGIC) return
        val id = parts[1]
        if (id == selfId || !ID_FORMAT.matches(id)) return
        // Un paquete con emoción o color fuera de rango se descarta entero.
        val emo = parts[2].toIntOrNull()?.let { Emotion.entries.getOrNull(it) } ?: return
        val look = parts[3].toIntOrNull()?.takeIf { it in 0..63 } ?: return
        val now = System.currentTimeMillis()
        val peer = Peer(id, emo, look, now)
        val isNew: Boolean
        synchronized(peers) {
            isNew = !peers.containsKey(id)
            peers[id] = peer
        }
        if (isNew) onPeerUp(peer)
    }

    private fun expire() {
        val now = System.currentTimeMillis()
        val gone = ArrayList<Peer>()
        synchronized(peers) {
            val it = peers.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                if (now - e.value.lastSeenMs > TIMEOUT_MS) {
                    gone.add(e.value); it.remove()
                }
            }
        }
        gone.forEach { onPeerDown(it) }
    }

    fun peerCount(): Int = synchronized(peers) { peers.size }
}
