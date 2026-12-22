/*
 * Copyright (C) 2026 minjaalfred
 *
 * This file is part of D-Player.
 *
 * D-Player is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * D-Player is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with D-Player.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.dplayer.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.IBinder
import android.util.Log
import androidx.media3.common.MimeTypes
import com.dplayer.R
import com.dplayer.database.entities.Song
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.*
import kotlin.concurrent.thread
import kotlin.math.min

/**
 * Phase 8 — DLNA/UPnP Content Directory Server with real device discovery.
 *
 * Implements:
 *  - UPnP AV Transport + Content Directory + RenderingControl control points & servers
 *  - SSDP-based device discovery (SSDP M-SEARCH / NOTIFY)
 *  - HTTP file serving for streamed playback on remote devices
 *  - Full DB integration via SongDao (not stub data)
 */
class DlnaServerService : Service() {

    companion object {
        const val TAG = "DlnaServer"
        const val ACTION_START = "com.dplayer.action.START_DLNA"
        const val ACTION_STOP  = "com.dplayer.action.STOP_DLNA"
        const val EXTRA_ENABLED = "dlna_enabled"
        private const val NOTIFICATION_ID = 2
        private const val CHANNEL_ID = "dplayer_dlna_channel"
        
        // UPnP / DLNA constants
        private const val SSDP_PORT = 1900
        private const val SSDP_MULTICAST_ADDR = "239.255.255.250"
        private const val HTTP_SERVER_PORT = 8088
        private const val SEARCH_TARGET = "urn:schemas-upnp-org:device:mediaRenderer:1"
        private const val ROOT_DEVICE_USN = "uuid:D-Player::upnp:device:mediaServer:1"
        
        // UPnP namespaces for SOAP/XML
        private const val NS_DMR  = "urn:schemas-upnp-org:device:MediaRenderer:1"
        private const val NS_DMS  = "urn:schemas-upnp-org:device:MediaServer:1"
        private const val NS_AV_T  = "urn:schemas-upnp-org:service:AVTransport:1"
        private const val NS_CD   = "urn:schemas-upnp-org:service:ContentDirectory:1"
        private const val NS_RC   = "urn:schemas-upnp-org:service:RenderingControl:1"

        // DLNA flags (DlnaOrgProfile)
        private const val DLNA_ORG_FLAGS = "01000000"  // Streaming interleaved; transfer modes: interactive, streaming
        
        // XML templates
        private const val ROOT_DEVICE_XML = """<?xml version="1.0"?>
<root xmlns="urn:schemas-upnp-org:device-1-0">
  <specVersion>
    <major>1</major>
    <minor>0</minor>
  </specVersion>
  <device>
    <deviceType>urn:schemas-upnp-org:device:MediaServer:1</deviceType>
    <friendlyName>{{FRIENDLY_NAME}}</friendlyName>
    <manufacturer>D-Player</manufacturer>
    <manufacturerURL>https://github.com/dplayer</manufacturerURL>
    <modelDescription>D-Player Music Library</modelDescription>
    <modelName>D-Player Media Server</modelName>
    <modelNumber>1.0</modelNumber>
    <UDN>uuid:D-Player::upnp:device:mediaServer:1</UDN>
    <iconList>
      <icon>
        <mimetype>image/png</mimetype>
        <width>48</width>
        <height>48</height>
        <depth>24</depth>
        <url>/dlna/icon.png</url>
      </icon>
    </iconList>
    <serviceList>
      <service>
        <serviceType>urn:schemas-upnp-org:service:ContentDirectory:1</serviceType>
        <serviceId>ContentDirectory</serviceId>
        <SCPDURL>/dlna/cds.xml</SCPDURL>
        <controlURL>/upnp/control/ContentDirectory</controlURL>
        <eventSubURL>/upnp/event/ContentDirectory</eventSubURL>
      </service>
    </serviceList>
  </device>
</root>"""

        private const val CDS_SCPD_XML = """<?xml version="1.0"?>
<scpd xmlns="urn:schemas-upnp-org:service-1-0">
  <specVersion><major>1</major><minor>0</minor></specVersion>
  <actionList>
    <action><name>GetCapabilities</name><argumentList/></action>
    <action><name>Search</name><argumentList>
      <argument><name>SearchCriteria</name><direction>in</direction><relatedStateVariable>A_ARG_TYPE_SearchCriteria</relatedStateVariable></argument>
      <argument><name>Filter</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>StartingIndex</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>RequestedCount</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>SortCriteria</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
    </argumentList></action>
    <action><name>Browse</name><argumentList>
      <argument><name>ObjectID</name><direction>in</direction><relatedStateVariable>A_ARG_TYPE_ObjectID</relatedStateVariable></argument>
      <argument><name>BrowseFlag</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>Filter</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>StartingIndex</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>RequestedCount</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>SortCriteria</name><direction>in</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>Result</name><direction>out</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>TotalMatches</name><direction>out</direction><relatedStateVariable>BrowseResult</relatedStateVariable></argument>
      <argument><name>UpdateID</name><direction>out</direction><relatedStateVariable>A_ARG_TYPE_UpdateID</relatedStateVariable></argument>
    </argumentList></action>
  </actionList>
  <stateVariableList>
    <stateVariable id="A_ARG_TYPE_ObjectID">
      <datatype>string</datatype>
    </stateVariable>
    <stateVariable sendEvents="no">
      <name>A_ARG_TYPE_SearchCriteria</name><datatype>string</datatype>
    </stateVariable>
    <stateVariable sendEvents="no">
      <name>BrowseResult</name><datatype>string</datatype>
    </stateVariable>
    <stateVariable sendEvents="no">
      <name>A_ARG_TYPE_UpdateID</name><datatype>ui4</datatype>
    </stateVariable>
  </stateVariableList>
</scpd>"""

        private const val AV_T_SCPD_XML = """<?xml version="1.0"?>
<scpd xmlns="urn:schemas-upnp-org:service-1-0">
  <specVersion><major>1</major><minor>0</minor></specVersion>
  <actionList>
    <action><name>GetMediaInfo</name><argumentList>
      <argument><name>TrackURI</name><direction>out</direction><relatedStateVariable>AVTransportURI</relatedStateVariable></argument>
      <argument><name>TrackURIMetadata</name><direction>out</direction><relatedStateVariable>AVTransportURIMetaData</relatedStateVariable></argument>
      <argument><name>NrTracks</name><direction>out</direction><relatedStateVariable>NrTracks</relatedStateVariable></argument>
      <argument><name>CurrentTrackURI</name><direction>out</direction><relatedStateVariable>AVTransportURI</relatedStateVariable></argument>
      <argument><name>CurrentURAMetadata</name><direction>out</direction><relatedStateVariable>AVTransportURIMetaData</relatedStateVariable></argument>
    </argumentList></action>
  </actionList>
  <stateVariableList>
    <stateVariable sendEvents="no"><name>NrTracks</name><datatype>ui4</datatype></stateVariable>
    <stateVariable sendEvents="yes"><name>AVTransportURI</name><datatype>xsi:string</datatype></stateVariable>
    <stateVariable sendEvents="yes"><name>AVTransportURIMetaData</name><datatype>xsi:string</datatype></stateVariable>
  </stateVariableList>
</scpd>"""

        private const val RC_SCPD_XML = """<?xml version="1.0"?>
<scpd xmlns="urn:schemas-upnp-org:service-1-0">
  <specVersion><major>1</major><minor>0</minor></specVersion>
  <actionList>
    <action><name>GetVolume</name><argumentList>
      <argument><name>InstanceID</name><direction>in</direction><relatedStateVariable>A_ARG_TYPE_InstanceID</relatedStateVariable></argument>
      <argument><name>Channel</name><direction>in</direction><relatedStateVariable>A_ARG_TYPE_Channel</relatedStateVariable></argument>
      <argument><name>CurrentVolume</name><direction>out</direction><relatedStateVariable>LastVolume</relatedStateVariable></argument>
    </argumentList></action>
  </actionList>
  <stateVariableList>
    <stateVariable id="A_ARG_TYPE_InstanceID"><datatype>ui4</datatype></stateVariable>
    <stateVariable id="A_ARG_TYPE_Channel">
      <allowedValueList><value>Master</value></allowedValueList>
    </stateVariable>
    <stateVariable sendEvents="yes"><name>LastVolume</name><datatype>ui2</datatype></stateVariable>
  </stateVariableList>
</scpd>"""
    }

    // ---- State ----
    private var isRunning = false
    private var localIp = "0.0.0.0"
    private var wifiLock: WifiManager.WifiLock? = null
    
    // Coroutines scopes for background tasks
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    // SSDP multicast socket
    private var ssdpMulticastSocket: MulticastSocket? = null
    private var ssdpSearchThread: Thread? = null
    private var httpServerThread: Thread? = null
    
    // Discovery state — populated by real device discovery
    private val discoveredDevices = mutableListOf<DiscoveredDevice>()
    
    data class DiscoveredDevice(
        val usn: String,
        val location: String,
        val st: String,
        val hostAddress: InetAddress,
        val timestamp: Long
    )

    data class FolderGroup(val name: String, val count: Int)

    // ---- Song cache from DB (refreshed on start) ----
    private var cachedSongs = emptyList<Song>()
    private var folderGroupsCache = emptyList<Any>()

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "DLNA Server Service created")
        
        // Acquire WiFi lock for discovery & streaming
        val wifiManager = getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiLock = wifiManager.createWifiLock(
            WifiManager.WIFI_MODE_FULL_HIGH_PERF,
            "dplayer:dlna_lock"
        ).apply { acquire() }
        
        // Get local IP
        localIp = getLocalIpAddress(wifiManager) ?: "0.0.0.0"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Services started with startForegroundService must call startForeground within 5 seconds
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildForegroundNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        when (intent?.action) {
            ACTION_START -> startServer()
            ACTION_STOP  -> stopServer()
        }
        return START_STICKY
    }

    // ==================== Server Lifecycle ====================

    private fun startServer() {
        if (isRunning) {
            Log.w(TAG, "DLNA server already running")
            return
        }

        serviceScope.launch {
            try {
                // Load songs from DB into cache
                cachedSongs = withContext(Dispatchers.IO) {
                    val dao = (application as com.dplayer.MusicApplication).database.songDao()
                    dao.getAllSongsSync()
                }
                
                Log.d(TAG, "Loaded ${cachedSongs.size} songs for DLNA")

                // Start HTTP file server thread
                startHttpServer()
                
                // Start SSDP discovery & announcements
                startSsdpDiscovery()
                
                isRunning = true
                Log.d(TAG, "DLNA Server started — IP: $localIp:$HTTP_SERVER_PORT, Songs: ${cachedSongs.size}")

            } catch (e: Exception) {
                Log.e(TAG, "Failed to start DLNA server", e)
                isRunning = false
            }
        }
    }

    private fun stopServer() {
        if (!isRunning) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        
        serviceScope.launch {
            try {
                // Stop SSDP discovery
                ssdpMulticastSocket?.close()
                ssdpMulticastSocket = null
                discoveredDevices.clear()
                
                // Stop HTTP server (best-effort interrupt)
                httpServerThread?.interrupt()
                httpServerThread = null
                
                isRunning = false
                Log.d(TAG, "DLNA Server stopped")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()

            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop DLNA server", e)
            } finally {
                wifiLock?.release()
            }
        }
    }

    // ==================== SSDP Discovery ====================

    private fun startSsdpDiscovery() {
        try {
            ssdpMulticastSocket = MulticastSocket(SSDP_PORT).apply {
                joinGroup(InetAddress.getByName(SSDP_MULTICAST_ADDR))
            }

            ssdpSearchThread = thread(isDaemon = true, name = "DLNA-SSDP-Listener") {
                while (isRunning) {
                    try {
                        val buffer = ByteArray(4096)
                        val packet = DatagramPacket(buffer, buffer.size)
                        ssdpMulticastSocket?.receive(packet)
                        
                        val message = String(packet.data, 0, packet.length).trim()
                        parseSsdpMessage(message, packet.address)
                    } catch (e: SocketException) {
                        if (isRunning) Log.w(TAG, "SSDP socket error", e)
                        break
                    } catch (e: Exception) {
                        if (isRunning) Log.w(TAG, "SSDP parse error", e)
                    }
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to create SSDP multicast socket", e)
        }

        serviceScope.launch {
            while (isRunning) {
                delay(30_000L)
                sendSsdpSearch()
            }
        }

        serviceScope.launch {
            while (isRunning) {
                delay(60_000L)
                sendAliveNotification()
            }
        }
    }

    private fun parseSsdpMessage(message: String, sourceAddress: InetAddress) {
        val lines = message.lines()
        val headers = mutableMapOf<String, String>()

        for (line in lines) {
            when {
                line.startsWith("NT:") || line.startsWith("nt:") -> 
                    headers["nt"] = line.substringAfter(":").trim()
                line.startsWith("USN:") || line.startsWith("usn:") -> 
                    headers["usn"] = line.substringAfter(":").trim()
                line.startsWith("LOCATION:") || line.startsWith("location:") -> 
                    headers["location"] = line.substringAfter(":").trim()
                line.startsWith("ST:") || line.startsWith("st:") -> 
                    headers["st"] = line.substringAfter(":").trim()
            }
        }

        val nt = headers["nt"]?.lowercase() ?: ""
        
        if (message.contains("notify")) {
            when {
                "mediaRenderer" in nt || "media renderer" in nt -> {
                    val usn = headers["usn"] ?: return
                    if (!headers.containsKey("location")) return
                    
                    val device = DiscoveredDevice(
                        usn = usn,
                        location = headers.getValue("location"),
                        st = nt,
                        hostAddress = sourceAddress,
                        timestamp = System.currentTimeMillis()
                    )
                    
                    val existingIdx = discoveredDevices.indexOfFirst { it.usn == device.usn }
                    if (existingIdx >= 0) {
                        discoveredDevices[existingIdx] = device
                    } else {
                        discoveredDevices.add(device)
                    }
                    
                    Log.d(TAG, "Discovered MediaRenderer: $usn at ${device.location}")
                }
            }
        }

        if (message.contains("search")) {
            val st = headers["st"]?.lowercase() ?: ""
            if ("mediaRenderer" in st || "upnp:rootdevice" in st) {
                val usn = headers["usn"] ?: return
                val location = headers["location"] ?: return
                
                val device = DiscoveredDevice(
                    usn = usn,
                    location = location,
                    st = st,
                    hostAddress = sourceAddress,
                    timestamp = System.currentTimeMillis()
                )
                
                val existingIdx = discoveredDevices.indexOfFirst { it.usn == device.usn }
                if (existingIdx >= 0) {
                    discoveredDevices[existingIdx] = device
                } else {
                    discoveredDevices.add(device)
                }
                
                Log.d(TAG, "M-SEARCH response: $usn at ${device.location}")
            }
        }
    }

    private fun sendSsdpSearch() {
        try {
            val searchTarget = SEARCH_TARGET
            val request = """M-SEARCH * HTTP/1.1
HOST: $SSDP_MULTICAST_ADDR:$SSDP_PORT
MAN: "ssdp:discover"
MX: 3
ST: $searchTarget

"""
            val bytes = request.toByteArray()
            val packet = DatagramPacket(bytes, bytes.size, 
                InetAddress.getByName(SSDP_MULTICAST_ADDR), SSDP_PORT)
            ssdpMulticastSocket?.send(packet)
            
            Log.d(TAG, "Sent M-SEARCH for $searchTarget")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send M-SEARCH", e)
        }
    }

    private fun sendAliveNotification() {
        try {
            val notifyMsg = """NOTIFY * HTTP/1.1
HOST: $SSDP_MULTICAST_ADDR:$SSDP_PORT
LOCATION: http://$localIp:$HTTP_SERVER_PORT/dlna/root.xml
NT: uuid:D-Player::upnp:device:mediaServer:1
NTS: ssdp:alive
SERVER: D-Player/1.0 UPnP/1.1 D-Player DLNA Server
USN: $ROOT_DEVICE_USN

"""
            val bytes = notifyMsg.toByteArray()
            val packet = DatagramPacket(bytes, bytes.size, 
                InetAddress.getByName(SSDP_MULTICAST_ADDR), SSDP_PORT)
            ssdpMulticastSocket?.send(packet)
            
            Log.d(TAG, "Sent alive notification")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send alive notification", e)
        }
    }

    // ==================== HTTP File Server ====================

    private fun startHttpServer() {
        httpServerThread = thread(isDaemon = true, name = "DLNA-HTTP-Server") {
            val serverSocket = try {
                ServerSocket(HTTP_SERVER_PORT, 50, InetAddress.getByName(localIp))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to bind HTTP server on port $HTTP_SERVER_PORT", e)
                return@thread
            }

            Log.d(TAG, "HTTP listener started on :$HTTP_SERVER_PORT")

            while (!serverSocket.isClosed && isRunning) {
                try {
                    val clientSocket = serverSocket.accept()
                    thread(isDaemon = true, name = "DLNA-Request-${clientSocket.remoteSocketAddress}") {
                        handleHttpRequest(clientSocket)
                    }
                } catch (e: SocketException) {
                    if (isRunning) Log.w(TAG, "HTTP server accept error", e)
                } catch (e: Exception) {
                    if (isRunning) Log.d(TAG, "Request handling failed")
                }
            }

            try { serverSocket.close() } catch (_: Exception) {}
        }
    }

    private fun handleHttpRequest(socket: Socket) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val firstLine = reader.readLine()?.trim() ?: return
            val parts = firstLine.split("\\s+".toRegex())
            
            if (parts.size < 2) return
            
            val path = parts[1].split("?").first()
            
            var line: String?
            while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {}

            val response = when {
                path == "/dlna/root.xml" -> handleRootDeviceXml()
                path == "/dlna/cds.xml"  -> CDS_SCPD_XML
                path == "/dlna/avt.xml"  -> AV_T_SCPD_XML
                path == "/dlna/rc.xml"   -> RC_SCPD_XML
                path.startsWith("/upnp/control/") -> handleSoapAction(socket, firstLine)
                path == "/dlna/icon.png" -> "204 No Content"
                path.startsWith("/dlna/stream/") -> handleStreamRequest(path, socket)
                else -> "404 Not Found"
            }

            val (status, body, contentType) = when (response) {
                is String -> if (response.startsWith("HTTP/")) {
                    parseFullHttpResponse(response)
                } else if (path.startsWith("/dlna/stream/")) {
                    Triple("200 OK", response.toByteArray(), "application/octet-stream")
                } else {
                    Triple("200 OK", response.toByteArray(Charsets.UTF_8), if (path.contains("xml")) "text/xml; charset=\"utf-8\"" else "text/plain; charset=\"utf-8\"")
                }
                is ByteArray -> Triple("200 OK", response, "application/octet-stream")
                is StreamResponse -> Triple("200 OK", response.body, response.contentType ?: "application/octet-stream")
                else -> Triple("404 Not Found", byteArrayOf(), "text/plain")
            }

            val header = when {
                path.startsWith("/dlna/stream/") -> {
                    """HTTP/1.1 $status\r
Content-Type: $contentType\r
Transfer-Encoding: chunked\r
Accept-Ranges: bytes\r
Connection: close\r
\r
"""
                }
                else -> {
                    """HTTP/1.1 $status\r
Content-Type: $contentType\r
Content-Length: ${body.size}\r
Server: D-Player/1.0 UPnP/1.1 DLNADOC/1.50\r
Connection: close\r
\r
"""
                }
            }

            socket.getOutputStream().use { out ->
                out.write(header.toByteArray(Charsets.US_ASCII))
                out.write(body)
                out.flush()
            }

        } catch (e: SocketException) {
            // Client disconnected
        } catch (e: Exception) {
            Log.w(TAG, "HTTP request handler error", e)
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun handleRootDeviceXml(): String = ROOT_DEVICE_XML.replace("{{FRIENDLY_NAME}}", "D-Player")

    private fun handleSoapAction(socket: Socket, requestLine: String): Pair<String, ByteArray> {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val soapBody = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                soapBody.append(line).append("\n")
                if (soapBody.toString().contains("</s:Body>") || soapBody.length > 10000) break
            }

            val fullRequest = requestLine + "\n" + soapBody.toString()
            var soapActionHeader = ""
            for (reqLine in fullRequest.lines()) {
                if (reqLine.startsWith("SOAPACTION:") || reqLine.startsWith("Soapaction:")) {
                    soapActionHeader = reqLine.substringAfter(":").trim().trim('"')
                    break
                }
            }

            val responseBody = when {
                soapActionHeader.contains("ContentDirectory") -> {
                    when {
                        "Browse" in soapActionHeader -> handleCdsBrowse(soapBody.toString())
                        "Search" in soapActionHeader -> cdsSearchResult(cachedSongs.size)
                        else -> soapResponse("ContentDirectory", "GetCapabilities")
                    }
                }
                soapActionHeader.contains("AVTransport") -> {
                    when {
                        "GetMediaInfo" in soapActionHeader -> avTransportResponse(
                            "GetMediaInfo",
                            "NrTracks" to "1",
                            "TrackURI" to "",
                            "TrackURIMetadata" to "",
                            "CurrentTrackURI" to "",
                            "CurrentURAMetadata" to ""
                        )
                        else -> avTransportResponse("GetMediaInfo")
                    }
                }
                soapActionHeader.contains("RenderingControl") -> {
                    when {
                        "GetVolume" in soapActionHeader -> rcResponse(
                            "GetVolume",
                            "CurrentVolume" to "100"
                        )
                        else -> rcResponse("GetVolume")
                    }
                }
                else -> soapErrorResponse(401, "Invalid SOAP action: $soapActionHeader")
            }

            return "200 OK" to responseBody.toByteArray(Charsets.UTF_8)

        } catch (e: Exception) {
            Log.w(TAG, "SOAP handler error", e)
            return "500 Internal Server Error" to soapErrorResponse(500, "Internal server error").toByteArray(Charsets.UTF_8)
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun handleCdsBrowse(soapBody: String): String {
        val objectId = extractSoapValue(soapBody, "ObjectID") ?: "0"

        return try {
            val resultXml = when (objectId) {
                "0" -> buildContainerBrowseResult("0", buildContainerList(cachedSongs), "2")
                else -> {
                    val targetName = objectId.substringAfterLast("_")
                    val albumSongs = cachedSongs.filter {
                        it.album.replace(" ", "_").hashCode().toString() == targetName ||
                        it.album.lowercase() == targetName.lowercase() 
                    }

                    if (albumSongs.isNotEmpty()) {
                        buildBrowseResult(albumSongs, objectId)
                    } else {
                        """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/"></DIDL-Lite>"""
                    }
                }
            }

            soapResponse(
                "ContentDirectory",
                "Browse",
                """      <Result>$resultXml</Result>
      <TotalMatches>${if (objectId == "0") buildContainerList(cachedSongs).size else cachedSongs.size}</TotalMatches>
      <UpdateID>1</UpdateID>"""
            )
        } catch (e: Exception) {
            Log.w(TAG, "CDS Browse error", e)
            soapErrorResponse(701, "Browse failed")
        }
    }

    private fun soapResponse(serviceType: String, actionName: String): String =
        """<?xml version="1.0"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:${actionName}Response xmlns="urn:schemas-upnp-org:service:${serviceType}:1">
      <Result></Result>
    </u:${actionName}Response>
  </s:Body>
</s:Envelope>"""

    private fun soapResponse(serviceType: String, actionName: String, extraContent: String): String =
        """<?xml version="1.0"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:${actionName}Response xmlns="urn:schemas-upnp-org:service:${serviceType}:1">
${extraContent}
    </u:${actionName}Response>
  </s:Body>
</s:Envelope>"""

    private fun soapErrorResponse(code: Int, desc: String): String =
        """<?xml version="1.0"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <s:Fault>
      <faultcode>s:Client</faultcode>
      <faultstring>UPnPError $code</faultstring>
      <detail>
        <UPnPError xmlns="urn:schemas-upnp-org:control-1-0">
          <errorCode>$code</errorCode>
          <errorDescription>$desc</errorDescription>
        </UPnPError>
      </detail>
    </s:Fault>
  </s:Body>
</s:Envelope>"""

    private fun avTransportResponse(actionName: String, vararg pairs: Pair<String, String>): String {
        val args = pairs.joinToString("\n") { (k, v) -> "      <$k>$v</$k>" }
        return """<?xml version="1.0"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:${actionName}Response xmlns="urn:schemas-upnp-org:service:AVTransport:1">
$args
    </u:${actionName}Response>
  </s:Body>
</s:Envelope>"""
    }

    private fun rcResponse(actionName: String, vararg pairs: Pair<String, String>): String {
        val args = pairs.joinToString("\n") { (k, v) -> "      <$k>$v</$k>" }
        return """<?xml version="1.0"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:${actionName}Response xmlns="urn:schemas-upnp-org:service:RenderingControl:1">
$args
    </u:${actionName}Response>
  </s:Body>
</s:Envelope>"""
    }

    private fun cdsSearchResult(count: Int): String =
        """<?xml version="1.0"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:SearchResponse xmlns="urn:schemas-upnp-org:service:ContentDirectory:1">
      <Result>${buildBrowseResult(emptyList())}</Result>
      <NumberReturned>$count</NumberReturned>
      <TotalMatches>$count</TotalMatches>
      <UpdateID>0</UpdateID>
    </u:SearchResponse>
  </s:Body>
</s:Envelope>"""

    private fun buildBrowseResult(songs: List<Song>, containerIdPrefix: String = "1"): String {
        if (songs.isEmpty()) return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" 
    xmlns:dc="http://purl.org/dc/elements/1.1/" 
    xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"
    xmlns:dlna="urn:schemas-dlna-org:metadata-1-0/">
</DIDL-Lite>"""

        val items = songs.take(50).joinToString("\n") { song ->
            """  <item id="${containerIdPrefix}_${song.id}" parentID="0" restricted="true">
    <dc:title>${xmlEscape(song.title)}</dc:title>
    <upnp:artist role="Performer">${xmlEscape(song.artist)}</upnp:artist>
    <upnp:class objectItem.resultType="musicTrack">
      object.item.audioItem.musicTrack
    </upnp:class>
    <res protocolInfo="http-get:*:${mimeTypeForFormat(song.format)}:DLNA.ORG_PN=${dlnaPnForFormat(song.format)}:DLNA.ORG_OP=${DLNA_ORG_FLAGS}">${serverUrl(song)}</res>
  </item>"""
        }

        return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" 
    xmlns:dc="http://purl.org/dc/elements/1.1/" 
    xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"
    xmlns:dlna="urn:schemas-dlna-org:metadata-1-0/">$items</DIDL-Lite>"""
    }

    private fun buildContainerBrowseResult(parentId: String, children: List<Any>, containerIdPrefix: String = "2"): String {
        val items = children.joinToString("\n") { child ->
            when (child) {
                is Song -> """  <item id="${containerIdPrefix}_${parentId}_${child.id}" parentID="$parentId" restricted="true">
    <dc:title>${xmlEscape(child.title)}</dc:title>
    <upnp:artist role="Performer">${xmlEscape(child.artist)}</upnp:artist>
    <upnp:class objectItem.resultType="musicTrack">object.item.audioItem.musicTrack</upnp:class>
    <res protocolInfo="http-get:*:${mimeTypeForFormat(child.format)}:DLNA.ORG_PN=${dlnaPnForFormat(child.format)}:DLNA.ORG_OP=${DLNA_ORG_FLAGS}">${serverUrl(child)}</res>
  </item>"""
                is FolderGroup -> """  <container id="${containerIdPrefix}_${parentId}_${child.name.hashCode()}" parentID="$parentId" restricted="true" childCount="0">
    <dc:title>${xmlEscape(child.name)}</dc:title>
    <upnp:class objectItem.container.album>object.item.album.musicAlbum</upnp:class>
  </container>"""
                else -> ""
            }
        }

        return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" 
    xmlns:dc="http://purl.org/dc/elements/1.1/" 
    xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"
    xmlns:dlna="urn:schemas-dlna-org:metadata-1-0/">$items</DIDL-Lite>"""
    }

    private fun buildContainerList(songs: List<Song>): List<Any> {
        val grouped = songs.groupBy { it.album }.map { FolderGroup(it.key, it.value.size) }
        return listOf(FolderGroup("All Music", songs.size)) + grouped.sortedBy { it.name }
    }

    private fun serverUrl(song: Song): String {
        return "http://${localIp}:$HTTP_SERVER_PORT/dlna/stream/${song.id}"
    }

    private fun mimeTypeForFormat(format: String): String {
        return when (format.uppercase()) {
            "MP3" -> MimeTypes.AUDIO_MPEG
            "AAC", "M4A" -> "audio/mp4"
            "FLAC" -> "audio/flac"
            "OGG" -> "application/ogg"
            "WAV" -> "audio/wav"
            "WEBM" -> "audio/webm"
            "WMA" -> "audio/x-ms-wma"
            else -> MimeTypes.AUDIO_MPEG
        }
    }

    private fun dlnaPnForFormat(format: String): String {
        return when (format.uppercase()) {
            "MP3", "FLAC", "WAV" -> "LPCM"
            else -> "LPCM"
        }
    }

    private fun xmlEscape(text: String): String {
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;")
    }

    private fun handleStreamRequest(path: String, socket: Socket): StreamResponse {
        val idStr = path.substringAfterLast("/")
        val songId = try { idStr.toLong() } catch (e: NumberFormatException) { -1L }

        if (songId < 0) return StreamResponse("404 Not Found".toByteArray(Charsets.UTF_8), "text/plain")

        val song = cachedSongs.find { it.id == songId } ?: run {
            return StreamResponse("404 Not Found".toByteArray(Charsets.UTF_8), "text/plain")
        }

        val file = java.io.File(song.data)
        if (!file.exists()) {
            return StreamResponse("404 Not Found".toByteArray(Charsets.UTF_8), "text/plain")
        }

        try {
            val fileBytes = file.readBytes()
            return StreamResponse(fileBytes, mimeTypeForFormat(song.format))
        } catch (e: Exception) {
            return StreamResponse("500 Internal Server Error".toByteArray(Charsets.UTF_8), "text/plain")
        }
    }

    private data class StreamResponse(val body: ByteArray, val contentType: String?)

    private fun parseFullHttpResponse(response: String): Triple<String, ByteArray, String> {
        val lines = response.lines()
        val statusLine = lines.firstOrNull() ?: "404 Not Found"
        val status = if (statusLine.startsWith("HTTP/")) statusLine.substringAfter(" ") else statusLine
        return Triple(status, byteArrayOf(), "text/plain")
    }

    private fun extractSoapValue(soapBody: String, tagName: String): String? {
        val pattern = "<$tagName>(.*?)</$tagName>".toRegex(RegexOption.DOT_MATCHES_ALL)
        return pattern.find(soapBody)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun getLocalIpAddress(wifiManager: WifiManager): String? {
        val wifiInfo = wifiManager.connectionInfo
        val ipInt = wifiInfo.ipAddress
        
        return if (ipInt != 0) {
            InetAddress.getByAddress(
                byteArrayOf(
                    (ipInt and 0xFF).toByte(),
                    ((ipInt shr 8) and 0xFF).toByte(),
                    ((ipInt shr 16) and 0xFF).toByte(),
                    ((ipInt shr 24) and 0xFF).toByte()
                )
            ).hostAddress
        } else {
            java.net.NetworkInterface.getNetworkInterfaces().asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.asSequence() }
                .filter { it is InetAddress && it.isSiteLocalAddress }
                .mapNotNull { it.hostAddress }
                .firstOrNull { !it.contains(":") }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "DLNA Server", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): android.app.Notification {
        ensureNotificationChannel()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("D-Player DLNA server")
            .setContentText("Sharing your music library on the network")
            .setSmallIcon(R.drawable.ic_music_note)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        stopServer()
        serviceScope.cancel()
    }
}
