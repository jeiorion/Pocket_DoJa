package com.docomostar.io;

import com.docomostar.fs.StarExceptions;

import java.io.IOException;

/**
 * Random-access reader for a Star file, backed by the DoJa one.
 */
public class FileDataInput implements java.io.DataInput {
    private final com.nttdocomo.io.FileDataInput delegate;

    FileDataInput(com.nttdocomo.io.FileDataInput delegate) {
        this.delegate = delegate;
    }

    public long getSize() throws IOException {
        try {
            return delegate.getSize();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public long getPosition() throws IOException {
        try {
            return delegate.getPosition();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void setPosition(long position) throws IOException {
        try {
            delegate.setPosition(position);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void setPositionRelative(long position) throws IOException {
        try {
            delegate.setPositionRelative(position);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void close() throws IOException {
        try {
            delegate.close();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public String readString() throws IOException {
        try {
            return delegate.readString();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public String readString(int bytes) throws IOException {
        try {
            return delegate.readString(bytes);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public boolean readBoolean() throws IOException {
        try {
            return delegate.readBoolean();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public byte readByte() throws IOException {
        try {
            return delegate.readByte();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public char readChar() throws IOException {
        try {
            return delegate.readChar();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public double readDouble() throws IOException {
        try {
            return delegate.readDouble();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public float readFloat() throws IOException {
        try {
            return delegate.readFloat();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void readFully(byte[] b, int off, int len) throws IOException {
        try {
            delegate.readFully(b, off, len);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void readFully(byte[] b) throws IOException {
        try {
            delegate.readFully(b);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public int readInt() throws IOException {
        try {
            return delegate.readInt();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public String readLine() throws IOException {
        try {
            return delegate.readLine();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public long readLong() throws IOException {
        try {
            return delegate.readLong();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public short readShort() throws IOException {
        try {
            return delegate.readShort();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public int readUnsignedByte() throws IOException {
        try {
            return delegate.readUnsignedByte();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public int readUnsignedShort() throws IOException {
        try {
            return delegate.readUnsignedShort();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public String readUTF() throws IOException {
        try {
            return delegate.readUTF();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public int skipBytes(int n) throws IOException {
        try {
            return delegate.skipBytes(n);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }
}
