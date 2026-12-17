package com.bilhaqtech.win11launcher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Environment
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.math.BigInteger
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.thread

/*
 * Phone Link speaks the KDE Connect protocol (version 8, with version 7 peers too), so the tablet pairs
 * with the KDE Connect app on a phone, KDE Connect on a PC, or GSConnect on GNOME: clipboard both ways,
 * files both ways, the phone's notifications and battery, ping and "ring my phone".
 */

/** This device as others see it: an id, a name and a self-signed certificate that pairing pins. */
class LinkIdentity(val deviceId: String, val name: String, val key: PrivateKey, val certificate: X509Certificate) {
    companion object {
        private const val PREFS = "phone_link"

        /** Loads this device's identity, making it the first time. */
        fun load(context: Context): LinkIdentity {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val dir = File(context.filesDir, "phonelink").apply { mkdirs() }
            val keyFile = File(dir, "key.p8")
            val certFile = File(dir, "cert.der")
            val id = prefs.getString("device_id", null)
            if (id != null && keyFile.exists() && certFile.exists()) {
                val restored = runCatching {
                    val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                    val cert = CertificateFactory.getInstance("X.509").generateCertificate(certFile.inputStream()) as X509Certificate
                    LinkIdentity(id, deviceDisplayNameOrModel(context), key, cert)
                }.getOrNull()
                if (restored != null) return restored
            }
            val fresh = create(UUID.randomUUID().toString().replace("-", ""), deviceDisplayNameOrModel(context))
            keyFile.writeBytes(fresh.key.encoded)
            certFile.writeBytes(fresh.certificate.encoded)
            prefs.edit().putString("device_id", fresh.deviceId).apply()
            return fresh
        }

        private fun deviceDisplayNameOrModel(context: Context) = runCatching { deviceDisplayName(context) }.getOrNull()?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL

        /** A new EC P-256 key and a certificate for it, the way KDE Connect makes them (CN = device id). */
        fun create(deviceId: String, name: String): LinkIdentity {
            val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
            val subject = Der.seq(
                Der.set(Der.seq(Der.oid("2.5.4.3"), Der.utf8(deviceId))),
                Der.set(Der.seq(Der.oid("2.5.4.10"), Der.utf8("KDE"))),
                Der.set(Der.seq(Der.oid("2.5.4.11"), Der.utf8("Kde connect"))),
            )
            val algorithm = Der.seq(Der.oid("1.2.840.10045.4.3.2")) // ecdsa-with-SHA256
            val now = System.currentTimeMillis()
            val year = 365L * 24 * 3600 * 1000
            val tbs = Der.seq(
                Der.tag(0xA0, Der.int(BigInteger.valueOf(2))),
                Der.int(BigInteger(64, SecureRandom()).add(BigInteger.ONE)),
                algorithm,
                subject,
                Der.seq(Der.time(Date(now - year)), Der.time(Date(now + 10 * year))),
                subject,
                pair.public.encoded,
            )
            val signature = Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(tbs); sign() }
            val der = Der.seq(tbs, algorithm, Der.tag(0x03, byteArrayOf(0) + signature))
            val cert = CertificateFactory.getInstance("X.509").generateCertificate(der.inputStream()) as X509Certificate
            return LinkIdentity(deviceId, name, pair.private, cert)
        }
    }
}

/** Just enough DER to write a certificate. */
internal object Der {
    fun tag(tag: Int, content: ByteArray): ByteArray {
        val n = content.size
        val length = when {
            n < 0x80 -> byteArrayOf(n.toByte())
            n < 0x100 -> byteArrayOf(0x81.toByte(), n.toByte())
            n < 0x10000 -> byteArrayOf(0x82.toByte(), (n shr 8).toByte(), n.toByte())
            else -> byteArrayOf(0x83.toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte())
        }
        return byteArrayOf(tag.toByte()) + length + content
    }

    fun seq(vararg parts: ByteArray) = tag(0x30, parts.fold(ByteArray(0)) { a, b -> a + b })
    fun set(vararg parts: ByteArray) = tag(0x31, parts.fold(ByteArray(0)) { a, b -> a + b })
    fun int(value: BigInteger) = tag(0x02, value.toByteArray())
    fun utf8(text: String) = tag(0x0C, text.toByteArray())

    fun oid(dotted: String): ByteArray {
        val parts = dotted.split('.').map { it.toLong() }
        val out = ByteArrayOutputStream()
        out.write((parts[0] * 40 + parts[1]).toInt())
        parts.drop(2).forEach { v ->
            val bytes = ArrayList<Int>()
            var x = v
            do { bytes.add(0, (x and 0x7F).toInt()); x = x shr 7 } while (x > 0)
            bytes.forEachIndexed { i, b -> out.write(if (i < bytes.size - 1) b or 0x80 else b) }
        }
        return tag(0x06, out.toByteArray())
    }

    fun time(date: Date): ByteArray {
        val utc = TimeZone.getTimeZone("UTC")
        val year = java.util.Calendar.getInstance(utc).apply { time = date }.get(java.util.Calendar.YEAR)
        // UTCTime until 2049, GeneralizedTime after, as RFC 5280 asks
        val (t, pattern) = if (year < 2050) 0x17 to "yyMMddHHmmss'Z'" else 0x18 to "yyyyMMddHHmmss'Z'"
        val text = SimpleDateFormat(pattern, Locale.US).apply { timeZone = utc }.format(date)
        return tag(t, text.toByteArray(Charsets.US_ASCII))
    }
}

/** One protocol packet: a line of JSON. */
class LinkPacket(val type: String, val body: JSONObject = JSONObject(), val payloadSize: Long = -1, val payloadPort: Int? = null) {
    fun serialize(): String {
        val o = JSONObject().put("id", System.currentTimeMillis()).put("type", type).put("body", body)
        if (payloadSize >= 0) {
            o.put("payloadSize", payloadSize)
            payloadPort?.let { o.put("payloadTransferInfo", JSONObject().put("port", it)) }
        }
        return o.toString() + "\n"
    }

    companion object {
        fun parse(line: String): LinkPacket? = runCatching {
            val o = JSONObject(line)
            LinkPacket(
                o.getString("type"), o.optJSONObject("body") ?: JSONObject(),
                o.optLong("payloadSize", -1), o.optJSONObject("payloadTransferInfo")?.optInt("port"),
            )
        }.getOrNull()
    }
}

data class PhoneNotification(val id: String, val app: String, val title: String, val text: String, val time: Long)

/** A device seen on the network or paired before. */
data class LinkDevice(
    val id: String,
    val name: String,
    val type: String = "phone",
    val connected: Boolean = false,
    val paired: Boolean = false,
    /** They asked to pair; waiting for the user here. */
    val incomingPair: Boolean = false,
    /** We asked to pair; waiting for them. */
    val outgoingPair: Boolean = false,
    val battery: Int? = null,
    val charging: Boolean = false,
    val notifications: List<PhoneNotification> = emptyList(),
)

/** What arrived from a device, for the window to show. */
sealed interface LinkEvent {
    data class Ping(val device: String) : LinkEvent
    data class FileReceived(val device: String, val file: File) : LinkEvent
    data class TextReceived(val device: String, val text: String) : LinkEvent
}

/** Paired devices and the certificates they paired with. */
class PairStore(private val context: Context) {
    private val prefs get() = context.getSharedPreferences("phone_link_paired", Context.MODE_PRIVATE)

    fun all(): Map<String, Pair<String, String>> = prefs.all.mapNotNull { (id, v) ->
        runCatching { JSONObject(v as String).let { id to (it.getString("name") to it.getString("cert")) } }.getOrNull()
    }.toMap()

    fun add(id: String, name: String, cert: X509Certificate) =
        prefs.edit().putString(id, JSONObject().put("name", name).put("cert", Base64.encodeToString(cert.encoded, Base64.NO_WRAP)).toString()).apply()

    fun remove(id: String) = prefs.edit().remove(id).apply()

    fun certificate(id: String): ByteArray? = all()[id]?.second?.let { Base64.decode(it, Base64.NO_WRAP) }
}

/**
 * Trust is decided after the handshake by comparing the peer's certificate with the one pinned at
 * pairing (see [PhoneLinkEngine.accept]); during the handshake any certificate is let through,
 * because an unpaired device can only ask to pair.
 */
@SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
private object PinLaterTrust : X509TrustManager {
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

class PhoneLinkEngine(
    private val context: Context,
    val identity: LinkIdentity,
    private val store: PairStore = PairStore(context),
) : Closeable {
    companion object {
        const val PROTOCOL_VERSION = 8
        const val PORT = 1716
        private const val PORT_MAX = 1764
        private const val PAYLOAD_PORT_MIN = 1739
        private val INCOMING = listOf(
            "kdeconnect.ping", "kdeconnect.clipboard", "kdeconnect.clipboard.connect", "kdeconnect.battery",
            "kdeconnect.share.request", "kdeconnect.notification",
        )
        private val OUTGOING = listOf(
            "kdeconnect.ping", "kdeconnect.clipboard", "kdeconnect.clipboard.connect", "kdeconnect.battery",
            "kdeconnect.share.request", "kdeconnect.findmyphone.request",
        )
    }

    private val _devices = MutableStateFlow(store.all().mapValues { (id, v) -> LinkDevice(id, v.first, paired = true) })
    val devices: StateFlow<Map<String, LinkDevice>> = _devices

    private val _events = MutableStateFlow<List<LinkEvent>>(emptyList())
    /** Recent things that arrived, newest last. */
    val events: StateFlow<List<LinkEvent>> = _events

    /** Where received files go. */
    var downloads: File = run {
        val public = File(StorageAccess.root, Environment.DIRECTORY_DOWNLOADS)
        if (StorageAccess.granted(context)) public else context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    }

    /** Text copied on a paired device; the launcher puts it on the clipboard. */
    var onClipboard: (String) -> Unit = {}

    var tcpPort = 0; private set
    private var server: ServerSocket? = null
    private var udp: DatagramSocket? = null
    private val links = ConcurrentHashMap<String, Link>()
    @Volatile private var closed = false

    private val tls: SSLContext = SSLContext.getInstance("TLS").apply {
        val ks = KeyStore.getInstance("PKCS12").apply { load(null); setKeyEntry("me", identity.key, CharArray(0), arrayOf(identity.certificate)) }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, CharArray(0)) }
        init(kmf.keyManagers, arrayOf(PinLaterTrust), SecureRandom())
    }

    fun identityBody(): JSONObject = JSONObject()
        .put("deviceId", identity.deviceId)
        .put("deviceName", identity.name)
        .put("deviceType", "tablet")
        .put("protocolVersion", PROTOCOL_VERSION)
        .put("incomingCapabilities", JSONArray(INCOMING))
        .put("outgoingCapabilities", JSONArray(OUTGOING))
        .put("tcpPort", tcpPort)

    private fun identityPacket() = LinkPacket("kdeconnect.identity", identityBody())

    /** Listens for devices: TCP on the first free port from 1716, and their UDP announcements. */
    fun start(ports: IntRange = PORT..PORT_MAX, listenUdp: Boolean = true) {
        val s = ports.firstNotNullOfOrNull { p -> runCatching { ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(p)) } }.getOrNull() }
            ?: ServerSocket(0)
        server = s
        tcpPort = s.localPort
        thread(name = "phonelink-tcp", isDaemon = true) {
            while (!closed) {
                val socket = runCatching { s.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { incoming(socket) }.onFailure { runCatching { socket.close() } } }
            }
        }
        if (listenUdp) runCatching {
            val u = DatagramSocket(null).apply { reuseAddress = true; broadcast = true; bind(InetSocketAddress(PORT)) }
            udp = u
            thread(name = "phonelink-udp", isDaemon = true) {
                val buffer = ByteArray(64 * 1024)
                while (!closed) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    runCatching { u.receive(packet) }.onFailure { if (closed) return@thread }
                    val text = String(packet.data, 0, packet.length)
                    runCatching { onAnnouncement(text, packet.address) }
                }
            }
        }
    }

    /** Tells the network (or one address) that we are here; devices that hear it connect to us. */
    fun announce(to: InetAddress? = null) = thread(isDaemon = true) {
        val lock = (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
            ?.createMulticastLock("phonelink")?.apply { setReferenceCounted(false) }
        runCatching {
            lock?.acquire()
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val bytes = identityPacket().serialize().toByteArray()
                val target = to ?: InetAddress.getByName("255.255.255.255")
                socket.send(DatagramPacket(bytes, bytes.size, target, PORT))
            }
        }
        runCatching { lock?.release() }
    }

    /** Another device announced itself: connect to it, and be the TLS server, as the protocol says. */
    internal fun onAnnouncement(text: String, from: InetAddress) {
        val packet = LinkPacket.parse(text) ?: return
        if (packet.type != "kdeconnect.identity") return
        val peerId = packet.body.optString("deviceId")
        if (peerId.isBlank() || peerId == identity.deviceId || links.containsKey(peerId)) return
        val port = packet.body.optInt("tcpPort", PORT)
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(from, port), 5000)
            socket.getOutputStream().apply { write(identityPacket().serialize().toByteArray()); flush() }
            secure(socket, packet.body, serverMode = true)
        } catch (e: Exception) {
            runCatching { socket.close() }
        }
    }

    /** A device connected to us after hearing our announcement: it sends its identity, then we are the TLS client. */
    private fun incoming(socket: Socket) {
        socket.soTimeout = 10_000
        val line = readLine(socket.getInputStream()) ?: return socket.close()
        val packet = LinkPacket.parse(line) ?: return socket.close()
        if (packet.type != "kdeconnect.identity") return socket.close()
        secure(socket, packet.body, serverMode = false)
    }

    /** Plain bytes up to a newline, without reading past it (TLS starts right after). */
    private fun readLine(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) return null
            if (b == '\n'.code) return out.toString("UTF-8")
            out.write(b)
            if (out.size() > 512 * 1024) return null
        }
    }

    private fun secure(plain: Socket, peerIdentity: JSONObject, serverMode: Boolean) {
        val ssl = tls.socketFactory.createSocket(plain, plain.inetAddress.hostAddress, plain.port, true) as SSLSocket
        ssl.useClientMode = !serverMode
        if (serverMode) ssl.needClientAuth = true
        ssl.soTimeout = 10_000
        ssl.startHandshake()
        val peerCert = ssl.session.peerCertificates.firstOrNull() as? X509Certificate ?: return ssl.close()
        var peer = peerIdentity
        val version = minOf(PROTOCOL_VERSION, peer.optInt("protocolVersion", 7))
        val reader = BufferedReader(InputStreamReader(ssl.inputStream, Charsets.UTF_8))
        if (version >= 8) {
            // Version 8: identities again, now that nobody can tamper with them
            ssl.outputStream.apply { write(identityPacket().serialize().toByteArray()); flush() }
            val again = LinkPacket.parse(reader.readLine() ?: return ssl.close()) ?: return ssl.close()
            if (again.type != "kdeconnect.identity" || again.body.optString("deviceId") != peer.optString("deviceId")) return ssl.close()
            peer = again.body
        }
        ssl.soTimeout = 0
        accept(ssl, reader, peer, peerCert)
    }

    /** The link is up: pin the certificate of paired devices, then start reading packets. */
    private fun accept(ssl: SSLSocket, reader: BufferedReader, peer: JSONObject, cert: X509Certificate) {
        val id = peer.optString("deviceId")
        val pinned = store.certificate(id)
        if (pinned != null && !pinned.contentEquals(cert.encoded)) {
            // Same id, different certificate: not the device we paired with
            ssl.close()
            return
        }
        val link = Link(id, ssl, cert)
        links.put(id, link)?.close()
        val name = peer.optString("deviceName", id)
        _devices.update { all ->
            val known = all[id]
            all + (id to (known ?: LinkDevice(id, name)).copy(name = name, type = peer.optString("deviceType", "phone"), connected = true, paired = pinned != null))
        }
        if (pinned != null) onPaired(link)
        thread(name = "phonelink-$id", isDaemon = true) {
            runCatching {
                while (!closed) {
                    val line = reader.readLine() ?: break
                    LinkPacket.parse(line)?.let { handle(link, it) }
                }
            }
            if (links.remove(id, link)) {
                link.close()
                _devices.update { all ->
                    val d = all[id] ?: return@update all
                    if (d.paired) all + (id to d.copy(connected = false, incomingPair = false, outgoingPair = false)) else all - id
                }
            }
        }
    }

    private inner class Link(val id: String, val socket: SSLSocket, val cert: X509Certificate) : Closeable {
        private val out = Executors.newSingleThreadExecutor { r -> Thread(r, "phonelink-out").apply { isDaemon = true } }
        val address: InetAddress get() = socket.inetAddress

        fun send(packet: LinkPacket) = out.execute {
            runCatching { socket.outputStream.apply { write(packet.serialize().toByteArray()); flush() } }
        }

        override fun close() {
            out.shutdown()
            runCatching { socket.close() }
        }
    }

    private fun device(id: String) = _devices.value[id]
    private fun change(id: String, block: (LinkDevice) -> LinkDevice) = _devices.update { all -> all[id]?.let { all + (id to block(it)) } ?: all }
    private fun event(e: LinkEvent) = _events.update { (it + e).takeLast(30) }

    private fun handle(link: Link, packet: LinkPacket) {
        val id = link.id
        if (packet.type == "kdeconnect.pair") {
            val wantsPair = packet.body.optBoolean("pair")
            val d = device(id) ?: return
            when {
                wantsPair && d.outgoingPair -> { store.add(id, d.name, link.cert); change(id) { it.copy(paired = true, outgoingPair = false) }; onPaired(link) }
                wantsPair && !d.paired -> change(id) { it.copy(incomingPair = true) }
                wantsPair -> link.send(LinkPacket("kdeconnect.pair", JSONObject().put("pair", true)))
                else -> { store.remove(id); change(id) { it.copy(paired = false, incomingPair = false, outgoingPair = false) } }
            }
            return
        }
        // Everything else only from paired devices
        if (device(id)?.paired != true) return
        val body = packet.body
        when (packet.type) {
            "kdeconnect.ping" -> event(LinkEvent.Ping(id))
            "kdeconnect.clipboard", "kdeconnect.clipboard.connect" -> body.optString("content").takeIf { it.isNotEmpty() }?.let { text ->
                lastRemoteClip = text
                onClipboard(text)
            }
            "kdeconnect.battery" -> change(id) { it.copy(battery = body.optInt("currentCharge", -1).takeIf { c -> c >= 0 }, charging = body.optBoolean("isCharging")) }
            "kdeconnect.notification" -> {
                val nid = body.optString("id")
                change(id) { d ->
                    val rest = d.notifications.filter { it.id != nid }
                    if (body.optBoolean("isCancel")) d.copy(notifications = rest)
                    else d.copy(notifications = (rest + PhoneNotification(nid, body.optString("appName"), body.optString("title"), body.optString("text", body.optString("ticker")), body.optLong("time", System.currentTimeMillis()))).takeLast(50))
                }
            }
            "kdeconnect.share.request" -> when {
                body.has("text") -> event(LinkEvent.TextReceived(id, body.optString("text")))
                body.has("url") -> event(LinkEvent.TextReceived(id, body.optString("url")))
                packet.payloadSize >= 0 && packet.payloadPort != null -> thread(isDaemon = true) {
                    runCatching { receiveFile(link, body.optString("filename", "file"), packet.payloadSize, packet.payloadPort) }
                }
            }
        }
    }

    /** Freshly paired or reconnected: say hello the way the plugins expect. */
    private fun onPaired(link: Link) {
        batteryPacket()?.let(link::send)
    }

    private fun batteryPacket(): LinkPacket? {
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level < 0) return null
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return LinkPacket("kdeconnect.battery", JSONObject().put("currentCharge", level * 100 / scale).put("isCharging", plugged).put("thresholdEvent", 0))
    }

    /** The sender is the TLS server for a file; we connect and read exactly [size] bytes. */
    private fun receiveFile(link: Link, name: String, size: Long, port: Int) {
        val safe = name.substringAfterLast('/').substringAfterLast('\\').ifBlank { "file" }
        downloads.mkdirs()
        var target = File(downloads, safe)
        var n = 2
        while (target.exists()) target = File(downloads, "${safe.substringBeforeLast('.')} (${n++})" + safe.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" })
        val plain = Socket().apply { connect(InetSocketAddress(link.address, port), 10_000) }
        val ssl = tls.socketFactory.createSocket(plain, link.address.hostAddress, port, true) as SSLSocket
        ssl.useClientMode = true
        ssl.soTimeout = 30_000
        ssl.use { s ->
            s.startHandshake()
            if (!(s.session.peerCertificates.firstOrNull() as? X509Certificate)?.encoded.contentEquals(link.cert.encoded)) return
            target.outputStream().use { out -> copy(s.inputStream, out, size) }
        }
        if (target.length() == size) event(LinkEvent.FileReceived(link.id, target)) else target.delete()
    }

    private fun copy(input: InputStream, out: OutputStream, size: Long) {
        val buffer = ByteArray(64 * 1024)
        var left = size
        while (left > 0) {
            val r = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (r < 0) break
            out.write(buffer, 0, r)
            left -= r
        }
    }

    // What the user does

    fun requestPair(id: String) {
        val link = links[id] ?: return
        change(id) { it.copy(outgoingPair = true) }
        link.send(LinkPacket("kdeconnect.pair", JSONObject().put("pair", true).put("timestamp", System.currentTimeMillis() / 1000)))
    }

    fun answerPair(id: String, accept: Boolean) {
        val link = links[id] ?: return
        val d = device(id) ?: return
        link.send(LinkPacket("kdeconnect.pair", JSONObject().put("pair", accept)))
        if (accept) {
            store.add(id, d.name, link.cert)
            change(id) { it.copy(paired = true, incomingPair = false) }
            onPaired(link)
        } else change(id) { it.copy(incomingPair = false) }
    }

    fun unpair(id: String) {
        links[id]?.send(LinkPacket("kdeconnect.pair", JSONObject().put("pair", false)))
        store.remove(id)
        _devices.update { all -> all[id]?.let { d -> if (d.connected) all + (id to d.copy(paired = false)) else all - id } ?: all }
    }

    private fun pairedLinks() = links.values.filter { device(it.id)?.paired == true }

    fun ping(id: String) = links[id]?.takeIf { device(id)?.paired == true }?.send(LinkPacket("kdeconnect.ping"))

    fun ring(id: String) = links[id]?.takeIf { device(id)?.paired == true }?.send(LinkPacket("kdeconnect.findmyphone.request"))

    private var lastRemoteClip: String? = null

    /** Sends what was copied here to every paired device (not back what one of them just sent). */
    fun shareClipboard(text: String) {
        if (text.isEmpty() || text == lastRemoteClip) return
        pairedLinks().forEach { it.send(LinkPacket("kdeconnect.clipboard", JSONObject().put("content", text))) }
    }

    fun sendText(id: String, text: String) =
        links[id]?.takeIf { device(id)?.paired == true }?.send(LinkPacket("kdeconnect.share.request", JSONObject().put("text", text)))

    /** Offers a file on a payload port; the device connects and we are the TLS server. */
    fun sendFile(id: String, name: String, size: Long, open: () -> InputStream): Boolean {
        val link = links[id]?.takeIf { device(id)?.paired == true } ?: return false
        val payload = (PAYLOAD_PORT_MIN..PORT_MAX).firstNotNullOfOrNull { p -> runCatching { ServerSocket(p) }.getOrNull() } ?: ServerSocket(0)
        payload.soTimeout = 60_000
        thread(isDaemon = true) {
            payload.use { server ->
                runCatching {
                    val plain = server.accept()
                    val ssl = tls.socketFactory.createSocket(plain, plain.inetAddress.hostAddress, plain.port, true) as SSLSocket
                    ssl.useClientMode = false
                    ssl.needClientAuth = true
                    ssl.use { s ->
                        s.startHandshake()
                        open().use { input -> copy(input, s.outputStream, size) }
                        s.outputStream.flush()
                    }
                }
            }
        }
        val body = JSONObject().put("filename", name).put("numberOfFiles", 1).put("totalPayloadSize", size)
        link.send(LinkPacket("kdeconnect.share.request", body, payloadSize = size, payloadPort = payload.localPort))
        return true
    }

    fun dismissEvent(e: LinkEvent) = _events.update { it - e }

    override fun close() {
        closed = true
        runCatching { server?.close() }
        runCatching { udp?.close() }
        links.values.forEach { it.close() }
        links.clear()
    }
}

/** The launcher's Phone Link, running for as long as the launcher does. */
object PhoneLink {
    private val _engine = MutableStateFlow<PhoneLinkEngine?>(null)
    val engine: StateFlow<PhoneLinkEngine?> = _engine

    fun start(context: Context) {
        if (_engine.value != null) return
        val app = context.applicationContext
        thread(name = "phonelink-start", isDaemon = true) {
            runCatching {
                val e = PhoneLinkEngine(app, LinkIdentity.load(app))
                e.onClipboard = { text ->
                    androidx.core.content.ContextCompat.getMainExecutor(app).execute {
                        app.getSystemService(android.content.ClipboardManager::class.java)
                            ?.setPrimaryClip(android.content.ClipData.newPlainText("Phone Link", text))
                    }
                }
                e.start()
                e.announce()
                _engine.value = e
                // Copying here sends it to paired devices; Android only tells the app in front, which the launcher usually is
                androidx.core.content.ContextCompat.getMainExecutor(app).execute {
                    val clipboard = app.getSystemService(android.content.ClipboardManager::class.java) ?: return@execute
                    clipboard.addPrimaryClipChangedListener {
                        if (!clipboardSync(app)) return@addPrimaryClipChangedListener
                        val text = runCatching { clipboard.primaryClip?.getItemAt(0)?.coerceToText(app)?.toString() }.getOrNull()
                        if (!text.isNullOrEmpty()) thread(isDaemon = true) { e.shareClipboard(text) }
                    }
                }
            }
        }
    }

    /** At launch: only when something is paired, so nobody who never uses Phone Link pays for it. */
    fun startIfPaired(context: Context) {
        if (context.getSharedPreferences("phone_link_paired", Context.MODE_PRIVATE).all.isNotEmpty()) start(context)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("phone_link", Context.MODE_PRIVATE)
    fun clipboardSync(context: Context) = prefs(context).getBoolean("clipboard_sync", true)
    fun setClipboardSync(context: Context, on: Boolean) = prefs(context).edit().putBoolean("clipboard_sync", on).apply()
}
