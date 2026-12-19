package com.swonal.kiosk.server

import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** Keeps the raw TCP socket beneath TLS so shutdown never has to wait for a TLS close alert. */
internal class AbortableTlsServerSocket(private val tlsFactory: SSLSocketFactory) : ServerSocket() {
    private val transportLock = Any()
    private val transports = mutableSetOf<Socket>()

    override fun accept(): Socket {
        val transport = super.accept()
        synchronized(transportLock) {
            if (isClosed) {
                transport.close()
                throw SocketException("TLS listener is closed")
            }
            transports.removeAll { it.isClosed }
            transports.add(transport)
        }
        try {
            return (tlsFactory.createSocket(transport, transport.inetAddress.hostAddress, transport.port, true) as SSLSocket).apply {
                useClientMode = false
                enabledProtocols = supportedProtocols
                wantClientAuth = false
                needClientAuth = false
            }
        } catch (error: Exception) {
            synchronized(transportLock) { transports.remove(transport) }
            runCatching { transport.close() }
            throw IOException("Could not establish TLS transport", error)
        }
    }

    override fun close() {
        synchronized(transportLock) {
            try {
                super.close()
            } finally {
                transports.forEach { runCatching { it.close() } }
                transports.clear()
            }
        }
    }
}
