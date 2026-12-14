package com.docomostar.io;

import com.docomostar.fs.StarExceptions;

import java.io.IOException;

/**
 * Random-access writer for a Star file, backed by the DoJa one.
 */
public class FileDataOutput implements java.io.DataOutput {
    private final com.nttdocomo.io.FileDataOutput delegate;

    FileDataOutput(com.nttdocomo.io.FileDataOutput delegate) {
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

    public void truncate(long size) throws IOException {
        try {
            delegate.truncate(size);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void flush() throws IOException {
        try {
            delegate.flush();
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeString(String s) throws IOException {
        try {
            delegate.writeString(s);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeString(String s, int bytes) throws IOException {
        try {
            delegate.writeString(s, bytes);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void write(byte[] b, int off, int len) throws IOException {
        try {
            delegate.write(b, off, len);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void write(byte[] b) throws IOException {
        try {
            delegate.write(b);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void write(int b) throws IOException {
        try {
            delegate.write(b);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeBoolean(boolean v) throws IOException {
        try {
            delegate.writeBoolean(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeByte(int v) throws IOException {
        try {
            delegate.writeByte(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeBytes(String s) throws IOException {
        try {
            delegate.writeBytes(s);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeChar(int v) throws IOException {
        try {
            delegate.writeChar(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeChars(String s) throws IOException {
        try {
            delegate.writeChars(s);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeDouble(double v) throws IOException {
        try {
            delegate.writeDouble(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeFloat(float v) throws IOException {
        try {
            delegate.writeFloat(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeInt(int v) throws IOException {
        try {
            delegate.writeInt(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeLong(long v) throws IOException {
        try {
            delegate.writeLong(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeShort(int v) throws IOException {
        try {
            delegate.writeShort(v);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }

    public void writeUTF(String s) throws IOException {
        try {
            delegate.writeUTF(s);
        } catch (IOException exception) {
            throw StarExceptions.translate(exception);
        }
    }
}
