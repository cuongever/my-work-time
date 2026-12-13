package vn.notplayer.lame;

import java.io.IOException;
import java.io.OutputStream;

import mp3.BRHist;
import mp3.BitStream;
import mp3.GainAnalysis;
import mp3.GetAudio;
import mp3.ID3Tag;
import mp3.Lame;
import mp3.LameGlobalFlags;
import mp3.Parse;
import mp3.Presets;
import mp3.Quantize;
import mp3.QuantizePVT;
import mp3.Reservoir;
import mp3.Takehiro;
import mp3.VBRTag;
import mp3.Version;
import mpg.Common;
import mpg.Interface;
import mpg.MPGLib;

/**
 * Small wrapper around jump3r (a pure-Java port of LAME 3.98.4) that turns 16-bit PCM into a
 * constant-bitrate MP3 stream.
 */
public final class Mp3Encoder implements AutoCloseable {
    private final Lame lame;
    private final LameGlobalFlags gfp;
    private final int channels;
    private byte[] mp3Buffer = new byte[0];
    private int[] left = new int[0];
    private int[] right = new int[0];
    private boolean closed;

    /**
     * @param sampleRate input sample rate in Hz (for example 44100 or 48000)
     * @param channels   1 or 2
     * @param bitrate    output bitrate in kbit/s (for example 128, 192, 320)
     * @param quality    0 (best, slowest) to 9 (worst, fastest); 5 is a good default
     */
    public Mp3Encoder(int sampleRate, int channels, int bitrate, int quality) {
        if (channels < 1 || channels > 2) {
            throw new IllegalArgumentException("Only mono or stereo input is supported");
        }
        this.channels = channels;

        lame = new Lame();
        GetAudio gaud = new GetAudio();
        GainAnalysis ga = new GainAnalysis();
        BitStream bs = new BitStream();
        Presets p = new Presets();
        QuantizePVT qupvt = new QuantizePVT();
        Quantize qu = new Quantize();
        VBRTag vbr = new VBRTag();
        Version ver = new Version();
        ID3Tag id3 = new ID3Tag();
        Reservoir rv = new Reservoir();
        Takehiro tak = new Takehiro();
        Parse parse = new Parse();
        new BRHist();
        MPGLib mpg = new MPGLib();
        Interface intf = new Interface();
        Common common = new Common();

        lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg);
        bs.setModules(ga, mpg, ver, vbr);
        id3.setModules(bs, ver);
        p.setModules(lame);
        qu.setModules(bs, rv, qupvt, tak);
        qupvt.setModules(tak, rv, lame.enc.psy);
        rv.setModules(bs);
        tak.setModules(qupvt);
        vbr.setModules(lame, bs, ver);
        gaud.setModules(parse, mpg);
        parse.setModules(ver, id3, p);
        mpg.setModules(intf, common);
        intf.setModules(vbr, common);

        gfp = lame.lame_init();
        gfp.num_channels = channels;
        gfp.in_samplerate = sampleRate;
        gfp.brate = (sampleRate < 32000 && bitrate > 160) ? 160 : bitrate;
        gfp.quality = quality;
        id3.id3tag_init(gfp);
        gfp.write_id3tag_automatic = false;
        gfp.findReplayGain = false;

        int rc = lame.lame_init_params(gfp);
        if (rc < 0) {
            throw new IllegalArgumentException("LAME rejected the parameters (" + rc + ")");
        }
    }

    /**
     * Encodes {@code frames} frames of interleaved 16-bit samples and writes the MP3 bytes.
     */
    public void encode(short[] interleaved, int frames, OutputStream out) throws IOException {
        if (frames <= 0) return;
        if (left.length < frames) {
            left = new int[frames];
            right = new int[frames];
        }
        if (channels == 2) {
            for (int i = 0, j = 0; i < frames; i++, j += 2) {
                left[i] = interleaved[j] << 16;
                right[i] = interleaved[j + 1] << 16;
            }
        } else {
            for (int i = 0; i < frames; i++) {
                int s = interleaved[i] << 16;
                left[i] = s;
                right[i] = s;
            }
        }
        int needed = (int) (1.25 * frames) + 7200;
        if (mp3Buffer.length < needed) mp3Buffer = new byte[needed];
        int n = lame.lame_encode_buffer_int(gfp, left, right, frames, mp3Buffer, 0, mp3Buffer.length);
        if (n < 0) throw new IOException("MP3 encoding failed (" + n + ")");
        if (n > 0) out.write(mp3Buffer, 0, n);
    }

    /** Flushes the last frames. Call once, after the final {@link #encode}. */
    public void finish(OutputStream out) throws IOException {
        if (mp3Buffer.length < 7200) mp3Buffer = new byte[7200];
        int n = lame.lame_encode_flush(gfp, mp3Buffer, 0, mp3Buffer.length);
        if (n > 0) out.write(mp3Buffer, 0, n);
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            lame.lame_close(gfp);
        }
    }
}
