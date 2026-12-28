package createzoetrope;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * How one frame is posed.
 *
 * @param height how far it is raised off the deck, in pixels
 * @param tilt   clockwise lean as seen by the viewer, in degrees
 * @param turn   spin around its own upright axis, in degrees
 */
public record FramePose(int height, int tilt, int turn) {
    public static final int MAX_HEIGHT = 16;
    public static final int MAX_ANGLE = 180;
    public static final FramePose DEFAULT = new FramePose(0, 0, 0);

    public static final Codec<FramePose> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.optionalFieldOf("height", 0).forGetter(FramePose::height),
        Codec.INT.optionalFieldOf("tilt", 0).forGetter(FramePose::tilt),
        Codec.INT.optionalFieldOf("turn", 0).forGetter(FramePose::turn)
    ).apply(instance, FramePose::new));

    public static final StreamCodec<ByteBuf, FramePose> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, FramePose::height,
        ByteBufCodecs.VAR_INT, FramePose::tilt,
        ByteBufCodecs.VAR_INT, FramePose::turn,
        FramePose::new);

    /** Out-of-range values are clamped, so neither a packet nor an edited item can break the renderer. */
    public FramePose {
        height = Mth.clamp(height, 0, MAX_HEIGHT);
        tilt = Mth.clamp(tilt, -MAX_ANGLE, MAX_ANGLE);
        turn = Mth.clamp(turn, -MAX_ANGLE, MAX_ANGLE);
    }
}
