package dev.aya.teamspeakmodern;

/** Envelope compressor and continuous soft knee on the playback mix, before AEC reference capture. */
final class PlaybackDynamics {
    private float envelope, attack, release;
    private boolean compress, limit;

    void configure(boolean compress, boolean limit) {
        if (this.compress != compress) reset();
        this.compress = compress;
        this.limit = limit;
    }

    void reset() {
        envelope = 0;
    }

    void open(int rate) {
        envelope = 0;
        attack = (float) Math.exp(-1.0 / (.003 * rate));
        release = (float) Math.exp(-1.0 / (.18 * rate));
    }

    void process(short[] samples, int length) {
        if (!compress && !limit) return;
        for (int i = 0; i < length; i++) {
            float x = samples[i];
            if (compress) {
                float peak = Math.abs(x);
                float decay = peak > envelope ? attack : release;
                envelope = peak + decay * (envelope - peak);
                // Above -18 dBFS, reduce changes in level by a factor of three.
                float gain = envelope > 4096 ? (float) Math.pow(4096 / envelope, 2.0 / 3) : 1;
                x *= 1.4f * gain;
            }
            float excess = Math.abs(x) - 16384;
            if (limit && excess > 0)
                x = Math.copySign(16384 + excess / (1 + excess / 8192), x);
            samples[i] = (short) Math.round(Math.max(-32768, Math.min(32767, x)));
        }
    }
}
