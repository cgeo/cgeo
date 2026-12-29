package cgeo.geocaching.storage;

import androidx.annotation.NonNull;

import java.io.EOFException;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;

import btools.util.RandomAccessInput;
import org.apache.commons.io.IOUtils;

/**
 * Positioned read access to files when only a {@link FileInputStream} is available (as with SAF)
 */
public class FileByteReader implements RandomAccessInput {

    private final FileInputStream stream;
    private final FileChannel fileChannel;

    /** Takes ownership of the given stream, it will be closed together with this reader */
    public FileByteReader(@NonNull final FileInputStream fis) {
        this.stream = fis;
        this.fileChannel = fis.getChannel();
    }

    /**
     * Reads bytes from a file
     *
     * @param position position to read from in the file
     * @param buffer   buffer to store read bytes in
     * @param offset   position in buffer to store the first byte at
     * @param length   number of bytes to read
     * @throws IOException in case anything goes wrong, especially if less than length bytes are available
     */
    @Override
    public void readFully(final long position, @NonNull final byte[] buffer, final int offset, final int length) throws IOException {
        final ByteBuffer bb = ByteBuffer.wrap(buffer, offset, length);
        long currentPosition = position;
        // a single read may return less bytes than requested
        while (bb.hasRemaining()) {
            final int readBytes = fileChannel.read(bb, currentPosition);
            if (readBytes < 0) {
                throw new EOFException("Could not read requested number of bytes (" + length + "), read only " + (length - bb.remaining()) + " bytes");
            }
            currentPosition += readBytes;
        }
    }

    @Override
    public long length() throws IOException {
        return fileChannel.size();
    }

    @Override
    public void close() {
        IOUtils.closeQuietly(fileChannel);
        IOUtils.closeQuietly(stream);
    }
}
