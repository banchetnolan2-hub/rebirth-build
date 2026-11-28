package rebirth.plus.client;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Decodeur MP3 (JLayer) -> PCM 16 bits pour le moteur son de Minecraft. */
public final class Mp3Stream implements AudioStream {
    private final Bitstream bits;
    private final Decoder dec = new Decoder();
    private final AudioFormat fmt;
    private short[] pending = null;
    private int pendingLen = 0, pendingPos = 0;
    private boolean eof = false;

    public Mp3Stream(byte[] data) throws IOException {
        bits = new Bitstream(new ByteArrayInputStream(data));
        // premiere trame : frequence et canaux
        try {
            Header h = bits.readFrame();
            if (h == null) throw new IOException("MP3 vide");
            SampleBuffer sb = (SampleBuffer) dec.decodeFrame(h, bits);
            bits.closeFrame();
            fmt = new AudioFormat(sb.getSampleFrequency(), 16, sb.getChannelCount(), true, false);
            pending = sb.getBuffer().clone();
            pendingLen = sb.getBufferLength();
        } catch (Exception e) {
            throw new IOException("MP3 illisible", e);
        }
    }

    @Override public AudioFormat getFormat() { return fmt; }

    @Override
    public ByteBuffer read(int size) throws IOException {
        ByteBuffer out = org.lwjgl.BufferUtils.createByteBuffer(size + 4608 * 2);
        out.order(ByteOrder.LITTLE_ENDIAN);
        while (out.position() < size) {
            if (pending != null && pendingPos < pendingLen) {
                while (pendingPos < pendingLen && out.remaining() >= 2) out.putShort(pending[pendingPos++]);
                continue;
            }
            if (eof) break;
            try {
                Header h = bits.readFrame();
                if (h == null) { eof = true; break; }
                SampleBuffer sb = (SampleBuffer) dec.decodeFrame(h, bits);
                bits.closeFrame();
                pending = sb.getBuffer();
                pendingLen = sb.getBufferLength();
                pendingPos = 0;
            } catch (Exception e) {
                eof = true;
            }
        }
        out.flip();
        return out;
    }

    @Override
    public void close() throws IOException {
        try { bits.close(); } catch (Exception ignored) {}
    }
}
