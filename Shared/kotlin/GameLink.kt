package com.falloutlondon.companion

import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.net.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

enum class Reply { INVALID, BUSY, AVAILABLE }

internal fun discoveryReply(bytes: ByteArray, length: Int = bytes.size): Reply {
    val text = String(bytes, 0, length, Charsets.UTF_8).trim { it <= ' ' }
    val data = runCatching { JSONObject(text) }.getOrNull() ?: return Reply.INVALID
    val busy = data.opt("IsBusy")
    if (busy == true || busy == 1 || busy == "true") return Reply.BUSY
    if (data.optString("MachineType").isBlank() && busy != false && busy != 0) return Reply.INVALID
    return Reply.AVAILABLE
}

internal fun discoveryTargets(): Set<InetAddress> {
    val addresses = linkedSetOf(InetAddress.getByName("127.0.0.1"))
    // A global broadcast often goes to a VPN or a container bridge. Try each
    // interface's own directed broadcast as well, without assuming a /24.
    runCatching {
        for (net in Collections.list(NetworkInterface.getNetworkInterfaces())) {
            runCatching {
                if (net.isUp && !net.isLoopback && !net.isPointToPoint) {
                    for (a in net.interfaceAddresses) a.broadcast?.let { addresses.add(it) }
                }
            }
        }
    }
    addresses.add(InetAddress.getByName("255.255.255.255"))
    return addresses
}

internal fun readFrame(input: DataInputStream): Pair<Int, ByteArray> {
    val length = Integer.reverseBytes(input.readInt())
    if (length !in 0..16_777_216) throw IOException("Invalid companion frame size")
    val type = input.readUnsignedByte()
    // readFully handles fragmented TCP payloads and works on API 23 Fire TV.
    val data = ByteArray(length)
    input.readFully(data)
    return type to data
}

internal data class LinkStatus(val label: String, val host: String? = null, val error: Boolean = false)

/** A single cancellable session owns discovery, TCP, writes and all retries.
 * Changing world, demo mode or host disposes this instance, including blocking reads.
 */
internal class GameLink(
    private val udpPort: Int = 28000, private val tcpPort: Int = 27000,
    private val targets: () -> Set<InetAddress> = ::discoveryTargets,
    private val windowMs: Long = 4200, private val initialDelay: Long = 1000,
    private val desktop: Boolean = false, private val idleIntervalMs: Long = 20000
) : AutoCloseable {
    @Volatile private var socket: Socket? = null
    @Volatile private var discovery: DatagramSocket? = null
    @Volatile private var stopped = false
    @Volatile private var ready: Socket? = null
    private var rpcId = 0L
    private var failures = 0
    private val writer = Any()

    override fun close() {
        stopped = true
        ready = null
        discovery?.close()
        runCatching { socket?.close() }
    }

    private fun discover(saved: String?): String {
        DatagramSocket().use { udp ->
            discovery = udp
            if (stopped) throw CancellationException()
            udp.broadcast = true
            val destinations = targets().toMutableSet()
            if (!saved.isNullOrBlank()) runCatching { destinations.add(InetAddress.getByName(saved)) }
            val request = """{"cmd": "autodiscover"}""".toByteArray()
            val reply = DatagramPacket(ByteArray(8192), 8192)
            var busy = false
            var sent = false
            repeat(3) {
                for (destination in destinations) {
                    if (stopped) throw CancellationException()
                    try {
                        udp.send(DatagramPacket(request, request.size, destination, udpPort))
                        sent = true
                    } catch (_: IOException) { /* other interfaces can still work */ }
                }
                if (!sent) throw IOException("Check local network permission and Wi-Fi")
                val deadline = System.nanoTime() + windowMs * 1_000_000 / 3
                while (!stopped) {
                    val remaining = (deadline - System.nanoTime()) / 1_000_000
                    if (remaining < 1) break
                    udp.soTimeout = remaining.toInt()
                    reply.length = reply.data.size
                    try { udp.receive(reply) } catch (_: SocketTimeoutException) { break }
                    when (discoveryReply(reply.data, reply.length)) {
                        Reply.AVAILABLE -> return reply.address.hostAddress ?: continue
                        Reply.BUSY -> busy = true
                        Reply.INVALID -> continue
                    }
                }
            }
            if (busy) throw IOException("Game busy. Disconnect the other companion")
            if (!saved.isNullOrBlank()) return saved
            if (desktop) return "127.0.0.1"
            throw IOException("No reply on UDP 28000. Check game settings or enter PC IP")
        }
    }

    suspend fun run(
        manual: String?, saved: String?, status: suspend (LinkStatus) -> Unit,
        update: suspend (PipboyUpdate) -> Unit
    ) = withContext(Dispatchers.IO) {
        var lastGood = saved
        while (isActive && !stopped) {
            try {
                val host = manual ?: run {
                    status(LinkStatus("SEARCHING FOR GAME"))
                    val result = if (failures % 2 == 0 && !lastGood.isNullOrBlank()) lastGood!!
                        else discover(lastGood)
                    discovery = null
                    result
                }
                if (stopped) break
                status(LinkStatus("CONNECTING · $host"))
                Socket().use { tcp ->
                    socket = tcp
                    if (stopped) throw CancellationException()
                    tcp.connect(InetSocketAddress(host, tcpPort), 4500)
                    tcp.tcpNoDelay = true
                    tcp.soTimeout = 10000
                    val input = DataInputStream(tcp.getInputStream().buffered())
                    var accepted = false
                    val lastSent = java.util.concurrent.atomic.AtomicLong(System.nanoTime())
                    // While a game is paused the reader may block. Heartbeats must
                    // continue on that exact connection, independently of incoming data.
                    val heartbeat = launch {
                        while (isActive && !stopped) {
                            delay(idleIntervalMs)
                            if (System.nanoTime() - lastSent.get() < idleIntervalMs * 1_000_000L) continue
                            try {
                                frame(tcp, 0, ByteArray(0))
                                lastSent.set(System.nanoTime())
                            } catch (_: Exception) {
                                runCatching { tcp.close() }
                                break
                            }
                        }
                    }
                    try {
                        while (isActive && !stopped) {
                            val (type, payload) = readFrame(input)
                            if (type == 0 || System.nanoTime() - lastSent.get() >= 2_000_000_000L) {
                                frame(tcp, 0, ByteArray(0))
                                lastSent.set(System.nanoTime())
                            }
                            if (type == 0) continue
                            val message = PipboyPacketDecoder.decode(type, payload) ?: continue
                            if (message is PipboyUpdate.Refused) throw IOException("Game refused link. Check for another companion")
                            if (message is PipboyUpdate.Handshake && runCatching { JSONObject(message.json.trimEnd('\u0000')) }.isFailure)
                                throw IOException("Invalid game handshake")
                            if (!accepted) {
                                if (message !is PipboyUpdate.Handshake && message !is PipboyUpdate.Data) continue
                                accepted = true
                                tcp.soTimeout = 65000
                                failures = 0
                                lastGood = host
                                status(LinkStatus("CONNECTED · $host", host))
                            }
                            if (message is PipboyUpdate.Data && message.records.isNotEmpty()) ready = tcp
                            update(message)
                        }
                    } finally {
                        heartbeat.cancel()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ready = null
                if (stopped || !isActive) break
                val wait = minOf(30000L, initialDelay shl minOf(failures++, 5))
                val reason = when (error) {
                    is EOFException -> "Game closed the connection"
                    is SocketTimeoutException -> "Game timed out"
                    else -> error.message ?: "Communication failed"
                }
                status(LinkStatus("$reason · retry in ${(wait + 999) / 1000}s", error = true))
                delay(wait)
            } finally {
                ready = null
                discovery = null
                socket = null
            }
        }
    }

    fun send(scope: CoroutineScope, type: Int, args: List<Any>, result: (String) -> Unit) {
        val target = ready ?: return result("Live game data required")
        scope.launch {
            val sent = withContext(Dispatchers.IO) {
                runCatching {
                    synchronized(writer) {
                        check(ready === target && !stopped)
                        val body = JSONObject().put("id", ++rpcId).put("type", type).put("args", JSONArray(args))
                        frame(target, 5, body.toString().toByteArray())
                    }
                }.isSuccess
            }
            if (!stopped && ready === target) result(if (sent) "Request sent · awaiting game update" else "Command failed")
        }
    }

    private fun frame(target: Socket, type: Int, payload: ByteArray) = synchronized(writer) {
        check(!stopped && target === socket)
        val out = target.getOutputStream()
        out.write(ByteBuffer.allocate(5).order(ByteOrder.LITTLE_ENDIAN).putInt(payload.size).put(type.toByte()).array())
        out.write(payload)
        out.flush()
    }
}
