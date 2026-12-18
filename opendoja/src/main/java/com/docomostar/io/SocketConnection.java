package com.docomostar.io;

import java.io.IOException;
import javax.microedition.io.StreamConnection;

/**
 * Star peer-to-peer socket connection, as games such as Itadaki Street, Bomberman WIDE and
 * Puyo Puyo DX use for their versus modes.
 *
 * <p>The emulator has no peer network, so {@code Connector.open} refuses socket URLs with an
 * exception the games already handle, and their single-player modes keep working. The methods
 * are declared so the games' connection classes load.</p>
 */
public interface SocketConnection extends StreamConnection {
    void close() throws IOException;

    void connect() throws IOException;

    void connect(String address, int port) throws IOException;

    void listen(String address, int port) throws IOException;

    void openRemotePort() throws IOException;

    String getAddress();

    int getPort();

    String getLocalAddress();

    int getLocalPort();
}
